package com.example.features.schedule.view

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.schedule.model.ScheduleCalendarExporter
import com.example.features.schedule.model.ScheduleChangeStatus
import com.example.features.schedule.model.ScheduleDeliveryMode
import com.example.features.schedule.model.ScheduleException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportedScheduleFile(
    val fileName: String,
    val uri: Uri,
    val locationLabel: String
)

object ScheduleExportManager {

    private fun safeFileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (File) -> Unit
    ): ExportedScheduleFile {
        val cacheDir = File(context.cacheDir, "schedule_exports").apply { mkdirs() }
        val tempFile = File(cacheDir, fileName)
        writer(tempFile)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/AcademicPortal"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("تعذر إنشاء الملف في مجلد التنزيلات.")
            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    tempFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("تعذر فتح مسار الحفظ.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(itemUri, null, null)
                throw e
            }
            ExportedScheduleFile(
                fileName = fileName,
                uri = itemUri,
                locationLabel = "Downloads/AcademicPortal"
            )
        } else {
            val extDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "AcademicPortal"
            ).apply { mkdirs() }
            val destFile = File(extDir, fileName)
            tempFile.copyTo(destFile, overwrite = true)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )
            ExportedScheduleFile(
                fileName = fileName,
                uri = uri,
                locationLabel = "AcademicPortal"
            )
        }
    }

    suspend fun exportScheduleIcs(
        context: Context,
        title: String,
        entries: List<CourseScheduleEntry>,
        exceptions: List<ScheduleException>
    ): Result<ExportedScheduleFile> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "schedule_${safeFileStamp()}.ics"
            val content = ScheduleCalendarExporter.buildCalendarIcs(
                entries = entries,
                exceptions = exceptions,
                calendarName = title
            )
            saveBytesToDownloads(context, fileName, "text/calendar") { file ->
                file.writeText(content, Charsets.UTF_8)
            }
        }
    }

    suspend fun exportSchedulePdf(
        context: Context,
        title: String,
        subtitle: String,
        entries: List<CourseScheduleEntry>,
        exceptions: List<ScheduleException>
    ): Result<ExportedScheduleFile> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "schedule_${safeFileStamp()}.pdf"
            saveBytesToDownloads(context, fileName, "application/pdf") { file ->
                generateWeeklySchedulePdf(
                    title = title,
                    subtitle = subtitle,
                    entries = entries,
                    exceptions = exceptions,
                    outputFile = file
                )
            }
        }
    }

    fun openExportedFile(
        context: Context,
        file: ExportedScheduleFile,
        mimeType: String,
        chooserTitle: String,
        onError: (String) -> Unit
    ) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(file.uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }.onFailure {
            onError("لا يوجد تطبيق مثبت لفتح الملف (${file.fileName}).")
        }
    }

    private fun generateWeeklySchedulePdf(
        title: String,
        subtitle: String,
        entries: List<CourseScheduleEntry>,
        exceptions: List<ScheduleException>,
        outputFile: File
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val document = PdfDocument()
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        val headerBg = Paint().apply { color = Color.parseColor("#0D47A1") }
        val cardBg = Paint().apply { color = Color.parseColor("#F4F7FB") }
        val exceptionBg = Paint().apply { color = Color.parseColor("#FFF8E1") }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3F2FD")
            textSize = 11f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D47A1")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 9.5f
        }

        fun drawStaticText(
            text: String,
            paint: TextPaint,
            width: Int,
            x: Float,
            topY: Float,
            align: Layout.Alignment = Layout.Alignment.ALIGN_OPPOSITE
        ): Float {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
                .setAlignment(align)
                .setLineSpacing(2f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(x, topY)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - margin - 20f) {
                drawStaticText(
                    "صفحة $pageNum",
                    mutedPaint,
                    contentWidth,
                    margin,
                    pageHeight - margin,
                    Layout.Alignment.ALIGN_CENTER
                )
                document.finishPage(page)
                pageNum++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
            }
        }

        // Top banner
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + 74f, 12f, 12f, headerBg)
        val tH = drawStaticText(title.ifBlank { "جدول المحاضرات الأسبوعي" }, titlePaint, contentWidth - 28, margin + 14f, y + 14f)
        drawStaticText(
            subtitle.ifBlank { "تم التصدير بتاريخ ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}" },
            subtitlePaint,
            contentWidth - 28,
            margin + 14f,
            y + 18f + tH
        )
        y += 90f

        val byDay = entries.groupBy { it.dayOfWeek }.toSortedMap(compareBy { it.sortOrder })
        byDay.forEach { (day, dayEntries) ->
            ensureSpace(58f)
            val secH = drawStaticText("${day.arabicLabel} (${dayEntries.size})", sectionPaint, contentWidth, margin, y)
            y += secH + 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 8f

            dayEntries.sortedBy { it.startTime }.forEach { entry ->
                val line1 = "${entry.courseName} (${entry.courseCode}) — ${entry.sessionType.arabicLabel}"
                val line2 = buildList {
                    add("${entry.startTime} - ${entry.endTime}")
                    if (entry.room.isNotBlank()) add("القاعة: ${entry.room}")
                    if (entry.instructorName.isNotBlank()) add(entry.instructorName)
                }.joinToString("  •  ")
                val estimatedH = 44f
                ensureSpace(estimatedH + 8f)
                canvas.drawRoundRect(margin, y, pageWidth - margin, y + estimatedH, 8f, 8f, cardBg)
                val h1 = drawStaticText(line1, bodyPaint, contentWidth - 20, margin + 10f, y + 7f)
                drawStaticText(line2, mutedPaint, contentWidth - 20, margin + 10f, y + 10f + h1)
                y += estimatedH + 6f
            }
            y += 8f
        }

        val visibleExceptions = exceptions.filter {
            it.status == ScheduleChangeStatus.PUBLISHED || it.status == ScheduleChangeStatus.CANCELLED
        }
        if (visibleExceptions.isNotEmpty()) {
            ensureSpace(64f)
            val secH = drawStaticText(
                "محاضرات تعويضية وتغييرات مؤقتة (${visibleExceptions.size})",
                sectionPaint,
                contentWidth,
                margin,
                y
            )
            y += secH + 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 8f

            visibleExceptions.sortedBy { it.eventDateMillis }.forEach { ex ->
                val line1 = "${ex.changeType.arabicLabel}: ${ex.courseName} (${ex.courseCode}) — ${ex.eventDateLabel}"
                val place = if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE) {
                    ex.onlineMeetingUrl.ifBlank { "عن بُعد" }
                } else {
                    ex.newRoom.ifBlank { ex.originalRoom }
                }
                val line2 = buildList {
                    if (ex.newStartTime.isNotBlank()) add("${ex.newStartTime} - ${ex.newEndTime}")
                    if (place.isNotBlank()) add(place)
                    if (ex.reason.isNotBlank()) add("السبب: ${ex.reason}")
                }.joinToString("  •  ")
                val boxH = 48f
                ensureSpace(boxH + 8f)
                canvas.drawRoundRect(margin, y, pageWidth - margin, y + boxH, 8f, 8f, exceptionBg)
                val h1 = drawStaticText(line1, bodyPaint, contentWidth - 20, margin + 10f, y + 7f)
                drawStaticText(line2, mutedPaint, contentWidth - 20, margin + 10f, y + 10f + h1)
                y += boxH + 6f
            }
        }

        drawStaticText(
            "صفحة $pageNum",
            mutedPaint,
            contentWidth,
            margin,
            pageHeight - margin,
            Layout.Alignment.ALIGN_CENTER
        )
        document.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            document.writeTo(out)
        }
        document.close()
    }
}
