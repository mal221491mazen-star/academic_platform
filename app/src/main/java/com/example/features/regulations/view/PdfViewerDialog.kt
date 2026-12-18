package com.example.features.regulations.view

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ui.EmptyAcademicState
import com.example.features.regulations.model.RegulationDocument
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegulationPdfViewerDialog(
    regulation: RegulationDocument,
    departmentName: String,
    onDownload: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pdfFile by remember(regulation.id) { mutableStateOf<File?>(null) }
    var pages by remember(regulation.id) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember(regulation.id) { mutableStateOf(true) }
    var errorMessage by remember(regulation.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(regulation.id, regulation.pdfUrl, regulation.updatedAtMillis) {
        isLoading = true
        errorMessage = null
        val fileResult = RegulationPdfManager.ensureLocalPdfFile(context, regulation, departmentName)
        fileResult.onSuccess { file ->
            pdfFile = file
            RegulationPdfManager.renderPdfPages(file)
                .onSuccess { rendered ->
                    pages = rendered
                    isLoading = false
                }
                .onFailure { err ->
                    errorMessage = err.localizedMessage ?: "تعذر عرض صفحات ملف PDF."
                    isLoading = false
                }
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "تعذر تحميل ملف PDF."
            isLoading = false
        }
    }

    DisposableEffect(regulation.id) {
        onDispose {
            pages.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = regulation.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (pages.isNotEmpty()) {
                                    "${regulation.documentCode} • ${pages.size} صفحات PDF"
                                } else {
                                    "${regulation.documentCode} • ${regulation.fileName}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("pdf_viewer_close")) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق العارض")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onDownload,
                            modifier = Modifier.testTag("pdf_viewer_download")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "تنزيل PDF")
                        }
                        if (pdfFile != null) {
                            IconButton(
                                onClick = {
                                    pdfFile?.let { file ->
                                        RegulationPdfManager.openExternalPdfViewer(context, file, onShowMessage)
                                    }
                                },
                                modifier = Modifier.testTag("pdf_viewer_open_external")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "فتح بتطبيق خارجي")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    isLoading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "جارٍ تجهيز مستند PDF...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    errorMessage != null -> {
                        EmptyAcademicState(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = "تعذر فتح ملف PDF",
                            subtitle = errorMessage!!,
                            actionContent = {
                                if (regulation.pdfUrl.isNotBlank()) {
                                    Button(onClick = onDownload) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("محاولة التنزيل")
                                    }
                                }
                            }
                        )
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(pages) { index, bitmap ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "صفحة ${index + 1} من ${pages.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = regulation.fileName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "صفحة ${index + 1} من ${regulation.title}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(ratio)
                                        )
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}
