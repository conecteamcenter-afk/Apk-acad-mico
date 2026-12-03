package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.model.SavedProtectedOrder
import com.example.ui.UnlockUiState
import com.example.ui.theme.MonoFontFamily
import java.io.File

@Composable
fun UnlockWorkScreen(
    unlockState: UnlockUiState,
    savedOrders: List<SavedProtectedOrder>,
    onSelectSavedOrder: (SavedProtectedOrder) -> Unit,
    onLoadTxtUri: (Uri) -> Unit,
    onReleaseCodeChange: (String) -> Unit,
    onUnlockClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val openTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onLoadTxtUri(uri)
        }
    }

    val saveUnlockedPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val pdfBytes = unlockState.unlockedPdfBytes ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pdfBytes) }
            }.onSuccess {
                onShowMessage("PDF liberado guardado com sucesso!")
            }.onFailure {
                onShowMessage("Erro ao guardar o PDF.")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Abrir Trabalho Liberado",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Chegou a melhor parte! Seleciona o ficheiro protegido e cola o teu código de libertação para acederes ao PDF completo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. Seleciona o ficheiro protegido (.txt)",
                    style = MaterialTheme.typography.titleSmall
                )

                if (savedOrders.isNotEmpty()) {
                    Text(
                        text = "Pedidos guardados neste aparelho:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        savedOrders.take(5).forEach { order ->
                            val isSelected = unlockState.selectedFileName == "Conecteam_${order.orderNumber}.txt"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSavedOrder(order) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${order.orderNumber} · ${order.subject}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "${order.title} (${order.totalPages} págs)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { openTxtLauncher.launch(arrayOf("text/plain", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_protected_txt_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (unlockState.selectedFileName.isBlank()) {
                            "Procurar ficheiro .txt no aparelho"
                        } else {
                            "Ficheiro: ${unlockState.selectedFileName}"
                        }
                    )
                }

                Text(
                    text = "2. Cola o Código de Libertação (16 caracteres)",
                    style = MaterialTheme.typography.titleSmall
                )

                OutlinedTextField(
                    value = unlockState.releaseCodeInput,
                    onValueChange = onReleaseCodeChange,
                    label = { Text("Código de Libertação (enviado no WhatsApp)") },
                    placeholder = { Text("Ex.: A7K9M2P4Q8X3Z5W1") },
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_code_input")
                )

                if (unlockState.errorMessage != null) {
                    Text(
                        text = unlockState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = onUnlockClick,
                    enabled = !unlockState.isUnlocking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("unlock_pdf_button")
                ) {
                    if (unlockState.isUnlocking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A decifrar AES-256-GCM...")
                    } else {
                        Icon(Icons.Filled.LockOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Desbloquear e Abrir PDF")
                    }
                }
            }
        }

        // Visualizador integrado do PDF libertado
        val pdfBytes = unlockState.unlockedPdfBytes
        if (pdfBytes != null) {
            UnlockedPdfPreviewCard(
                orderNumber = unlockState.unlockedOrderNumber,
                pdfBytes = pdfBytes,
                onSavePdf = {
                    saveUnlockedPdfLauncher.launch("Trabalho_${unlockState.unlockedOrderNumber}.pdf")
                },
                onSharePdf = {
                    runCatching {
                        val file = File(context.cacheDir, "Trabalho_${unlockState.unlockedOrderNumber}.pdf")
                        file.writeBytes(pdfBytes)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Partilhar PDF Liberado"))
                    }.onFailure {
                        onShowMessage("Não foi possível partilhar o PDF.")
                    }
                }
            )
        }
    }
}

@Composable
private fun UnlockedPdfPreviewCard(
    orderNumber: String,
    pdfBytes: ByteArray,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val context = LocalContext.current
    var currentPageIndex by remember(pdfBytes) { mutableIntStateOf(0) }
    var pageCount by remember(pdfBytes) { mutableIntStateOf(0) }
    var renderedBitmap by remember(pdfBytes) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(pdfBytes, currentPageIndex) {
        val tempFile = File(context.cacheDir, "preview_unlocked_$orderNumber.pdf")
        tempFile.writeBytes(pdfBytes)
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var bmp: Bitmap? = null

        runCatching {
            pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
            pageCount = renderer!!.pageCount
            val safeIdx = currentPageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            if (pageCount > 0) {
                renderer!!.openPage(safeIdx).use { page ->
                    val width = page.width * 2
                    val height = page.height * 2
                    bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(AndroidColor.WHITE)
                    }
                    page.render(bmp!!, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
        renderedBitmap = bmp

        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            bmp?.recycle()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Trabalho Liberado · $orderNumber",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSavePdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_unlocked_pdf_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar PDF")
                }
                OutlinedButton(
                    onClick = onSharePdf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_unlocked_pdf_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partilhar")
                }
            }

            if (renderedBitmap != null && pageCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                        enabled = currentPageIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Página anterior")
                    }
                    Text(
                        text = "Página ${currentPageIndex + 1} de $pageCount",
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { if (currentPageIndex < pageCount - 1) currentPageIndex++ },
                        enabled = currentPageIndex < pageCount - 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próxima página")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(595f / 842f)
                        .background(Color.White)
                ) {
                    Image(
                        bitmap = renderedBitmap!!.asImageBitmap(),
                        contentDescription = "Pré-visualização da página ${currentPageIndex + 1}",
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}
