package com.example.presentation.common

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.PostAttachment
import com.example.domain.model.RegulationDocument
import com.example.domain.storage.StoragePathResolver
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class DownloadedPdfResult(
    val fileName: String,
    val uri: Uri,
    val locationLabel: String
)

object RegulationPdfManager {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun sanitizeFileName(raw: String, fallbackCode: String): String {
        val base = raw.trim().ifBlank { "${fallbackCode.lowercase()}.pdf" }
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        return if (base.endsWith(".pdf", ignoreCase = true)) base else "$base.pdf"
    }

    suspend fun ensureLocalPdfFile(
        context: Context,
        regulation: RegulationDocument,
        departmentName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "regulations").apply { mkdirs() }
            val safeName = sanitizeFileName(regulation.fileName, regulation.documentCode)
            val targetFile = File(cacheDir, "${regulation.id}_$safeName")

            val ref = regulation.pdfUrl.trim()
            when {
                StoragePathResolver.isFirebaseStorageUrl(ref) -> {
                    FirebaseStorage.getInstance()
                        .getReferenceFromUrl(ref)
                        .getFile(targetFile)
                        .await()
                }
                ref.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder().url(ref).build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("فشل تنزيل الملف من الخادم (HTTP ${response.code}).")
                        }
                        val body = response.body ?: throw IllegalStateException("الملف المستلم فارغ.")
                        FileOutputStream(targetFile).use { out ->
                            body.byteStream().copyTo(out)
                        }
                    }
                }
                ref.startsWith("content://", ignoreCase = true) -> {
                    val uri = Uri.parse(ref)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(targetFile).use { out ->
                            input.copyTo(out)
                        }
                    } ?: throw IllegalStateException("تعذر قراءة ملف PDF المحدد.")
                }
                else -> {
                    generateOfficialArabicPdf(
                        context = context,
                        regulation = regulation,
                        departmentName = departmentName,
                        outputFile = targetFile
                    )
                }
            }
            targetFile
        }
    }

    suspend fun ensureLocalAttachmentFile(
        context: Context,
        attachment: PostAttachment
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ref = attachment.urlOrReference.trim()
            val cacheDir = File(context.cacheDir, "attachments").apply { mkdirs() }
            val seed = (ref.hashCode().toUInt()).toString(16)
            val safeName = StoragePathResolver.sanitizeAttachmentFileName(
                rawFileName = attachment.fileName,
                mimeType = attachment.mimeType,
                uniqueSeed = seed
            )
            val targetFile = File(cacheDir, safeName)
            when {
                StoragePathResolver.isFirebaseStorageUrl(ref) -> {
                    FirebaseStorage.getInstance()
                        .getReferenceFromUrl(ref)
                        .getFile(targetFile)
                        .await()
                }
                ref.startsWith("https://", ignoreCase = true) -> {
                    val request = Request.Builder().url(ref).build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("فشل تنزيل المرفق من الخادم (HTTP ${response.code}).")
                        }
                        val body = response.body ?: throw IllegalStateException("المرفق المستلم فارغ.")
                        FileOutputStream(targetFile).use { out ->
                            body.byteStream().copyTo(out)
                        }
                    }
                }
                ref.startsWith("content://", ignoreCase = true) -> {
                    val uri = Uri.parse(ref)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(targetFile).use { out ->
                            input.copyTo(out)
                        }
                    } ?: throw IllegalStateException("تعذر قراءة الملف المرفق.")
                }
                else -> throw IllegalStateException("لا يوجد مسار تنزيل صالح لهذا المرفق.")
            }
            targetFile
        }
    }

    fun openFileWithProvider(
        context: Context,
        file: File,
        mimeType: String,
        onError: (String) -> Unit
    ) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType.trim().ifBlank { "*/*" }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure {
            onError("لا يوجد تطبيق مثبت لفتح هذا النوع من الملفات (${file.name}).")
        }
    }

    suspend fun downloadToDevice(
        context: Context,
        regulation: RegulationDocument,
        departmentName: String
    ): Result<DownloadedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = ensureLocalPdfFile(context, regulation, departmentName).getOrThrow()
            val cleanFileName = sanitizeFileName(regulation.fileName, regulation.documentCode)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, cleanFileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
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
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("تعذر فتح مسار الحفظ.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
                DownloadedPdfResult(
                    fileName = cleanFileName,
                    uri = itemUri,
                    locationLabel = "مجلد التنزيلات (Downloads/AcademicPortal)"
                )
            } else {
                val extDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                    "AcademicPortal"
                ).apply { mkdirs() }
                val destFile = File(extDir, cleanFileName)
                sourceFile.copyTo(destFile, overwrite = true)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    destFile
                )
                DownloadedPdfResult(
                    fileName = cleanFileName,
                    uri = uri,
                    locationLabel = "تنزيلات التطبيق"
                )
            }
        }
    }

    fun openExternalPdfViewer(
        context: Context,
        pdfFile: File,
        onError: (String) -> Unit
    ) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            openPdfUriExternally(context, uri, onError)
        }.onFailure {
            onError("تعذر تجهيز الملف للفتح الخارجي.")
        }
    }

    fun openPdfUriExternally(
        context: Context,
        uri: Uri,
        onError: (String) -> Unit
    ) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }.onFailure {
            onError("لا يوجد عارض PDF خارجي مثبت؛ تم عرض اللائحة داخل التطبيق.")
        }
    }

    suspend fun renderPdfPages(file: File): Result<List<Bitmap>> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val bitmaps = mutableListOf<Bitmap>()
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val width = (page.width * scale).coerceAtLeast(1)
                            val height = (page.height * scale).coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bitmap)
                        }
                    }
                    bitmaps
                }
            }
        }
    }

    private fun generateOfficialArabicPdf(
        context: Context,
        regulation: RegulationDocument,
        departmentName: String,
        outputFile: File
    ) {
        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT

        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#0D4051")
            style = Paint.Style.FILL
        }
        val goldAccentPaint = Paint().apply {
            color = Color.parseColor("#C6922C")
            style = Paint.Style.FILL
        }
        val cardBgPaint = Paint().apply {
            color = Color.parseColor("#FAF7F2")
            style = Paint.Style.FILL
        }
        val cardStrokePaint = Paint().apply {
            color = Color.parseColor("#D5CFC4")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6F2F5")
            textSize = 11f
            typeface = cairoTypeface
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D4051")
            textSize = 17f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#526066")
            textSize = 11f
            typeface = cairoTypeface
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#172226")
            textSize = 12.5f
            typeface = cairoTypeface
        }
        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D4051")
            textSize = 13.5f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#526066")
            textSize = 10f
            typeface = cairoTypeface
        }

        val document = PdfDocument()
        var pageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        // Draw top academic banner on Page 1
        canvas.drawRoundRect(margin, margin, pageWidth - margin, margin + 88f, 14f, 14f, headerBgPaint)
        canvas.drawRect(margin, margin + 84f, pageWidth - margin, margin + 90f, goldAccentPaint)

        val bannerTitleLayout = buildRtlLayout(
            text = "منصة القسم الأكاديمي — الوثيقة الرسمية المعتمدة",
            paint = headerTitlePaint,
            width = contentWidth - 32
        )
        canvas.save()
        canvas.translate(margin + 16f, margin + 16f)
        bannerTitleLayout.draw(canvas)
        canvas.restore()

        val scopeText = if (regulation.departmentId.isBlank()) {
            "${regulation.scope.arabicLabel} • ${regulation.documentCode} • ${regulation.versionLabel}"
        } else {
            "${regulation.scope.arabicLabel} ($departmentName) • ${regulation.documentCode} • ${regulation.versionLabel}"
        }
        val bannerSubLayout = buildRtlLayout(
            text = scopeText,
            paint = headerSubPaint,
            width = contentWidth - 32
        )
        canvas.save()
        canvas.translate(margin + 16f, margin + 48f)
        bannerSubLayout.draw(canvas)
        canvas.restore()

        var yCursor = margin + 110f

        // Title
        val titleLayout = buildRtlLayout(regulation.title, titlePaint, contentWidth)
        canvas.save()
        canvas.translate(margin, yCursor)
        titleLayout.draw(canvas)
        canvas.restore()
        yCursor += titleLayout.height + 8f

        // Level & Version metadata
        val metaText = "المستوى الأكاديمي: ${regulation.academicLevel.arabicLabel}   |   رقم الوثيقة: ${regulation.documentCode}"
        val metaLayout = buildRtlLayout(metaText, metaPaint, contentWidth)
        canvas.save()
        canvas.translate(margin, yCursor)
        metaLayout.draw(canvas)
        canvas.restore()
        yCursor += metaLayout.height + 14f

        // Summary box
        val descLayout = buildRtlLayout(regulation.description, bodyPaint, contentWidth - 28)
        val boxHeight = descLayout.height + 24f
        canvas.drawRoundRect(margin, yCursor, pageWidth - margin, yCursor + boxHeight, 10f, 10f, cardBgPaint)
        canvas.drawRoundRect(margin, yCursor, pageWidth - margin, yCursor + boxHeight, 10f, 10f, cardStrokePaint)
        canvas.save()
        canvas.translate(margin + 14f, yCursor + 12f)
        descLayout.draw(canvas)
        canvas.restore()
        yCursor += boxHeight + 20f

        // Section Heading
        val secLayout = buildRtlLayout("المواد والبنود التنظيمية المعتمدة", sectionHeaderPaint, contentWidth)
        canvas.save()
        canvas.translate(margin, yCursor)
        secLayout.draw(canvas)
        canvas.restore()
        yCursor += secLayout.height + 12f

        val clauses = regulation.articleHighlights
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        clauses.forEach { clause ->
            val clauseLayout = buildRtlLayout(clause, bodyPaint, contentWidth - 16)
            if (yCursor + clauseLayout.height + 44f > pageHeight - margin) {
                drawFooter(canvas, pageNum, margin, pageWidth, pageHeight, footerPaint)
                document.finishPage(page)
                pageNum += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                yCursor = margin + 12f
            }
            canvas.save()
            canvas.translate(margin + 8f, yCursor)
            clauseLayout.draw(canvas)
            canvas.restore()
            yCursor += clauseLayout.height + 12f
        }

        drawFooter(canvas, pageNum, margin, pageWidth, pageHeight, footerPaint)
        document.finishPage(page)

        FileOutputStream(outputFile).use { out ->
            document.writeTo(out)
        }
        document.close()
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNum: Int,
        margin: Float,
        pageWidth: Int,
        pageHeight: Int,
        paint: TextPaint
    ) {
        val footerLayout = buildRtlLayout(
            "وثيقة صادرة عن منصة القسم الأكاديمي — صفحة $pageNum",
            paint,
            pageWidth - (margin * 2).toInt()
        )
        canvas.save()
        canvas.translate(margin, pageHeight - margin - footerLayout.height)
        footerLayout.draw(canvas)
        canvas.restore()
    }

    private fun buildRtlLayout(
        text: String,
        paint: TextPaint,
        width: Int
    ): StaticLayout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width.coerceAtLeast(100))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(4f, 1.15f)
        .setIncludePad(true)
        .build()
}
