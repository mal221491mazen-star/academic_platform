package com.example.presentation.common

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.importer.ParsedSpreadsheet
import com.example.domain.importer.SpreadsheetParser
import java.io.ByteArrayOutputStream
import java.util.Locale

object SpreadsheetUriReader {

    fun readAndParse(context: Context, uri: Uri): Result<ParsedSpreadsheet> = runCatching {
        val resolver = context.contentResolver
        var fileName = "import.xlsx"
        var declaredSize = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { fileName = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    declaredSize = cursor.getLong(sizeIdx)
                }
            }
        }

        val mime = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
        val lowerName = fileName.lowercase(Locale.ROOT)
        if (lowerName.endsWith(".xls") && !lowerName.endsWith(".xlsx")) {
            throw IllegalArgumentException("صيغة Excel القديمة (.xls) غير مدعومة؛ يرجى حفظ الملف بصيغة .xlsx أو .csv.")
        }
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".csv") && !lowerName.endsWith(".tsv")) {
            fileName = when {
                mime.contains("spreadsheetml") -> "$fileName.xlsx"
                mime.contains("csv") || mime.contains("text/plain") -> "$fileName.csv"
                else -> fileName
            }
        }

        if (declaredSize > SpreadsheetParser.MAX_FILE_SIZE_BYTES) {
            throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح (5 ميجابايت).")
        }

        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > SpreadsheetParser.MAX_FILE_SIZE_BYTES) {
                    throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح (5 ميجابايت).")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalStateException("تعذر فتح الملف المختار من وحدة التخزين.")

        SpreadsheetParser.parse(fileName, bytes).getOrThrow()
    }
}
