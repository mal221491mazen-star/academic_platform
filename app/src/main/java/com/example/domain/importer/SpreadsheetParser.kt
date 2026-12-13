package com.example.domain.importer

import java.io.ByteArrayInputStream
import java.io.StringReader
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource

data class ParsedSpreadsheet(
    val fileName: String,
    val formatLabel: String,
    val sheetName: String,
    val headers: List<String>,
    val rows: List<SpreadsheetRow>
)

data class SpreadsheetRow(
    val rowNumber: Int, // 1-based Excel row index (headers are row 1, first data row is usually >= 2)
    val cells: List<String>
)

object SpreadsheetParser {
    const val MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024 // 5 MB
    const val MAX_UNCOMPRESSED_XML_BYTES = 15 * 1024 * 1024 // 15 MB zip-bomb ceiling
    const val MAX_DATA_ROWS = 5000

    fun parse(fileName: String, bytes: ByteArray): Result<ParsedSpreadsheet> {
        val cleanName = fileName.trim().ifBlank { "import.xlsx" }
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("الملف المختار فارغ ولا يحتوي على بيانات."))
        }
        if (bytes.size > MAX_FILE_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح (5 ميجابايت)."))
        }

        val lower = cleanName.lowercase(Locale.ROOT)
        if (lower.endsWith(".xls")) {
            return Result.failure(IllegalArgumentException("صيغة .xls القديمة غير مدعومة؛ يرجى حفظ الملف بصيغة .xlsx أو .csv."))
        }

        val looksLikeZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte()

        val looksLikeLegacyOle = bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()

        if (looksLikeLegacyOle) {
            return Result.failure(IllegalArgumentException("الملف بصيغة .xls الثنائية القديمة؛ يرجى حفظه بصيغة Excel حديثة (.xlsx) أو CSV."))
        }

        return when {
            lower.endsWith(".xlsx") || looksLikeZip -> {
                if (!looksLikeZip) {
                    Result.failure(IllegalArgumentException("ملف XLSX تالف أو غير صالح (توقيع ZIP مفقود)."))
                } else {
                    parseXlsx(cleanName, bytes)
                }
            }
            lower.endsWith(".csv") || lower.endsWith(".tsv") -> parseCsv(cleanName, bytes)
            else -> Result.failure(IllegalArgumentException("يرجى اختيار ملف بصيغة .xlsx أو .csv فقط."))
        }
    }

    private fun parseXlsx(fileName: String, bytes: ByteArray): Result<ParsedSpreadsheet> = runCatching {
        val entries = linkedMapOf<String, ByteArray>()
        var totalUncompressed = 0L

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val entryName = entry.name.trimStart('/')
                if (!entry.isDirectory &&
                    (entryName == "xl/sharedStrings.xml" ||
                        entryName == "xl/workbook.xml" ||
                        entryName == "xl/_rels/workbook.xml.rels" ||
                        entryName.startsWith("xl/worksheets/"))
                ) {
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = zis.read(buf)
                        if (read <= 0) break
                        totalUncompressed += read
                        if (totalUncompressed > MAX_UNCOMPRESSED_XML_BYTES) {
                            throw IllegalArgumentException("محتوى ملف Excel مضغوط بشكل مفرط أو يتجاوز الحد المسموح.")
                        }
                        out.write(buf, 0, read)
                    }
                    entries[entryName] = out.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val (sheetName, sheetPath) = resolveFirstWorksheet(entries)
        val sheetBytes = entries[sheetPath]
            ?: throw IllegalArgumentException("لم يتم العثور على ورقة بيانات صالحة داخل ملف Excel.")

        val rawRows = parseWorksheetRows(sheetBytes, sharedStrings)
        val nonEmptyRows = rawRows.filter { row -> row.cells.any { it.isNotBlank() } }
        if (nonEmptyRows.isEmpty()) {
            throw IllegalArgumentException("ورقة العمل الأولى في ملف Excel فارغة.")
        }

        val headerRow = nonEmptyRows.first()
        val headers = headerRow.cells.map { it.trim() }
        if (headers.all { it.isBlank() }) {
            throw IllegalArgumentException("صف العناوين الأول في الملف فارغ.")
        }

        val dataRows = nonEmptyRows.drop(1)
            .take(MAX_DATA_ROWS)
            .map { row ->
                val padded = if (row.cells.size < headers.size) {
                    row.cells + List(headers.size - row.cells.size) { "" }
                } else {
                    row.cells
                }
                SpreadsheetRow(rowNumber = row.rowNumber, cells = padded)
            }

        ParsedSpreadsheet(
            fileName = fileName,
            formatLabel = "XLSX",
            sheetName = sheetName,
            headers = headers,
            rows = dataRows
        )
    }

    private fun parseCsv(fileName: String, bytes: ByteArray): Result<ParsedSpreadsheet> = runCatching {
        val text = decodeUtf8WithBom(bytes)
        val rawLines = splitCsvRecords(text)
        val nonEmpty = rawLines.filter { it.isNotBlank() }
        if (nonEmpty.isEmpty()) {
            throw IllegalArgumentException("ملف CSV فارغ.")
        }
        val delimiter = detectDelimiter(nonEmpty.first())
        val parsed = nonEmpty.mapIndexedNotNull { idx, line ->
            val cells = parseCsvLine(line, delimiter).map { it.trim() }
            if (cells.all { it.isBlank() }) null else SpreadsheetRow(idx + 1, cells)
        }
        if (parsed.isEmpty()) {
            throw IllegalArgumentException("ملف CSV لا يحتوي على صفوف صالحة.")
        }
        val headers = parsed.first().cells
        val dataRows = parsed.drop(1).take(MAX_DATA_ROWS).map { row ->
            val padded = if (row.cells.size < headers.size) {
                row.cells + List(headers.size - row.cells.size) { "" }
            } else {
                row.cells
            }
            SpreadsheetRow(row.rowNumber, padded)
        }
        ParsedSpreadsheet(
            fileName = fileName,
            formatLabel = "CSV",
            sheetName = "CSV",
            headers = headers,
            rows = dataRows
        )
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val doc = newSecureDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
        val items = doc.getElementsByTagName("si")
        val list = ArrayList<String>(items.length)
        for (i in 0 until items.length) {
            val node = items.item(i)
            list.add(extractAllText(node))
        }
        return list
    }

    private fun resolveFirstWorksheet(entries: Map<String, ByteArray>): Pair<String, String> {
        var sheetName = "Sheet1"
        var targetRelId = ""
        entries["xl/workbook.xml"]?.let { wbBytes ->
            val doc = newSecureDocumentBuilder().parse(ByteArrayInputStream(wbBytes))
            val sheets = doc.getElementsByTagName("sheet")
            if (sheets.length > 0) {
                val first = sheets.item(0) as? Element
                sheetName = first?.getAttribute("name")?.takeIf { it.isNotBlank() } ?: sheetName
                targetRelId = first?.getAttribute("r:id")
                    ?.takeIf { it.isNotBlank() }
                    ?: first?.getAttributeNS(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                        "id"
                    ).orEmpty()
            }
        }
        if (targetRelId.isNotBlank()) {
            entries["xl/_rels/workbook.xml.rels"]?.let { relBytes ->
                val relDoc = newSecureDocumentBuilder().parse(ByteArrayInputStream(relBytes))
                val rels = relDoc.getElementsByTagName("Relationship")
                for (i in 0 until rels.length) {
                    val el = rels.item(i) as? Element ?: continue
                    if (el.getAttribute("Id") == targetRelId) {
                        val target = el.getAttribute("Target").trimStart('/')
                        val normalized = if (target.startsWith("xl/")) target else "xl/$target"
                        if (entries.containsKey(normalized)) {
                            return sheetName to normalized
                        }
                    }
                }
            }
        }
        val fallback = entries.keys.firstOrNull { it == "xl/worksheets/sheet1.xml" }
            ?: entries.keys.filter { it.startsWith("xl/worksheets/") }.sorted().firstOrNull()
            ?: "xl/worksheets/sheet1.xml"
        return sheetName to fallback
    }

    private fun parseWorksheetRows(
        xmlBytes: ByteArray,
        sharedStrings: List<String>
    ): List<SpreadsheetRow> {
        val doc = newSecureDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
        val rowNodes = doc.getElementsByTagName("row")
        val parsedRows = ArrayList<SpreadsheetRow>(rowNodes.length)

        for (i in 0 until rowNodes.length) {
            if (parsedRows.size > MAX_DATA_ROWS + 1) break
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val explicitRowNum = rowEl.getAttribute("r").toIntOrNull() ?: (i + 1)
            val rowCells = mutableMapOf<Int, String>()
            var maxCol = -1
            var sequentialCol = 0

            val children = rowEl.childNodes
            for (j in 0 until children.length) {
                val cellNode = children.item(j) as? Element ?: continue
                if (cellNode.localName != "c" && cellNode.tagName != "c") continue

                val cellRef = cellNode.getAttribute("r")
                val colIndex = if (cellRef.isNotBlank()) columnIndexFromRef(cellRef) else sequentialCol
                sequentialCol = colIndex + 1
                if (colIndex > maxCol) maxCol = colIndex

                val value = extractCellValue(cellNode, sharedStrings).trim()
                rowCells[colIndex] = value
            }

            if (maxCol >= 0) {
                val list = MutableList(maxCol + 1) { col -> rowCells[col].orEmpty() }
                parsedRows.add(SpreadsheetRow(rowNumber = explicitRowNum, cells = list))
            }
        }
        return parsedRows
    }

    private fun extractCellValue(cellEl: Element, sharedStrings: List<String>): String {
        val type = cellEl.getAttribute("t")
        var vText = ""
        var inlineText = ""

        val children = cellEl.childNodes
        for (k in 0 until children.length) {
            val child = children.item(k) as? Element ?: continue
            when (child.tagName.substringAfter(':')) {
                "v" -> vText = child.textContent.orEmpty()
                "is" -> inlineText = extractAllText(child)
            }
        }

        return when (type) {
            "s" -> {
                val idx = vText.trim().toIntOrNull() ?: return ""
                sharedStrings.getOrElse(idx) { "" }
            }
            "inlineStr" -> inlineText
            "str", "e" -> vText
            "b" -> if (vText.trim() == "1") "true" else "false"
            else -> formatNumericCell(vText)
        }
    }

    private fun formatNumericCell(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val asDouble = trimmed.toDoubleOrNull() ?: return trimmed
        // Strip trailing ".0" from integer IDs/student numbers exported as numeric cells
        if (asDouble % 1.0 == 0.0 && asDouble in -9.0e14..9.0e14) {
            return asDouble.toLong().toString()
        }
        // Convert Excel fractional-day serial time (e.g. 0.3541666 -> 08:30)
        if (asDouble > 0.0 && asDouble < 1.0) {
            val totalMinutes = Math.round(asDouble * 24.0 * 60.0).toInt().coerceIn(0, 1439)
            val hh = totalMinutes / 60
            val mm = totalMinutes % 60
            return String.format(Locale.US, "%02d:%02d", hh, mm)
        }
        return trimmed
    }

    private fun extractAllText(node: Node): String {
        val sb = StringBuilder()
        fun walk(n: Node) {
            if (n is Element && (n.tagName == "t" || n.tagName.endsWith(":t"))) {
                sb.append(n.textContent.orEmpty())
                return
            }
            val list = n.childNodes
            for (i in 0 until list.length) {
                walk(list.item(i))
            }
        }
        walk(node)
        return sb.toString()
    }

    private fun columnIndexFromRef(ref: String): Int {
        var result = 0
        for (ch in ref) {
            if (!ch.isLetter()) break
            val upper = ch.uppercaseChar()
            if (upper in 'A'..'Z') {
                result = result * 26 + (upper - 'A' + 1)
            }
        }
        return (result - 1).coerceAtLeast(0)
    }

    private fun newSecureDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { isXIncludeAware = false }
        runCatching { isExpandEntityReferences = false }
    }.newDocumentBuilder().apply {
        setEntityResolver { _, _ -> InputSource(StringReader("")) }
    }

    private fun decodeUtf8WithBom(bytes: ByteArray): String {
        val offset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) 3 else 0
        return String(bytes, offset, bytes.size - offset, Charset.forName("UTF-8"))
    }

    private fun splitCsvRecords(text: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    inQuotes = !inQuotes
                    current.append(ch)
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    records.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            i++
        }
        if (current.isNotEmpty()) records.add(current.toString())
        return records
    }

    private fun detectDelimiter(headerLine: String): Char {
        val commas = headerLine.count { it == ',' }
        val semis = headerLine.count { it == ';' }
        val tabs = headerLine.count { it == '\t' }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    out.add(cur.toString())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
