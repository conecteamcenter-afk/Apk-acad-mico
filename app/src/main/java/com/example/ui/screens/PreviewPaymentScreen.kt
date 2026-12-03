package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.ConecteamConfig
import com.example.model.AcademicWork
import com.example.model.ProofAttachment
import com.example.model.ProofVerificationResult
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EstudonautaCyan
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreviewPaymentScreen(
    work: AcademicWork,
    cloudOrder: com.example.model.FirestoreWorkOrder?,
    selectedPaymentMethodId: String,
    proofAttachment: ProofAttachment?,
    proofError: String?,
    isVerifyingProof: Boolean,
    proofVerification: ProofVerificationResult?,
    proofVerificationError: String?,
    inlineReleaseCode: String,
    isInlineUnlocking: Boolean,
    inlineUnlockError: String?,
    onSelectPaymentMethod: (String) -> Unit,
    onAttachProof: (Uri) -> Unit,
    onClearProof: () -> Unit,
    onVerifyProof: () -> Unit,
    onInlineReleaseCodeChange: (String) -> Unit,
    onUnlockInline: () -> Unit,
    onOpenOrderChat: () -> Unit,
    onBackToForm: () -> Unit,
    onGoToUnlockTab: () -> Unit,
    onShowToastMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val activeMethod = ConecteamConfig.paymentMethods.firstOrNull { it.id == selectedPaymentMethodId }
        ?: ConecteamConfig.paymentMethods.first()

    val saveProtectedTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(work.protectedFileContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowToastMessage("Ficheiro protegido ${work.protectedFileName} guardado!")
            }.onFailure {
                onShowToastMessage("Não foi possível guardar o ficheiro.")
            }
        }
    }

    val proofPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onAttachProof(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBackToForm) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Novo Pedido")
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Pedido ${work.orderNumber}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        if (work.plan.isPlaceholderDemo) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.ai_firebase_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Pré-visualização curta
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Pré-visualização do Trabalho",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = work.plan.titulo,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${work.request.studentName} · ${work.request.schoolClass.label} (${work.request.effectiveCourseDescription}) · ${work.request.effectiveSubject}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Professor(a): ${work.request.teacherName.ifBlank { "Não especificado" }} · ${work.totalPages} páginas A4 (ABNT)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )

                HorizontalDivider()

                Text(
                    text = "Resumo da Introdução:",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = work.plan.introducaoResumo,
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "Secções (${work.plan.seccoes.size}):",
                    style = MaterialTheme.typography.titleSmall
                )
                work.plan.seccoes.forEach { sec ->
                    Text(
                        text = "• ${sec.number + 1}. ${sec.title}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.abnt_warning),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Pagamento Simplificado em 3 Passos
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = EstudonautaCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pagamento Sem Complicações",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        color = EstudonautaCyan,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${work.request.level.priceKz} ${ConecteamConfig.prices.currencySymbol}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = "O teu trabalho já está pronto e protegido! Segue estes 3 passos simples para o desbloqueares:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Passo 1: Escolher método e copiar com 1 toque
                Text(
                    text = "Passo 1 · Escolhe como pagar e copia o número:",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ConecteamConfig.paymentMethods.forEach { method ->
                        FilterChip(
                            selected = activeMethod.id == method.id,
                            onClick = { onSelectPaymentMethod(method.id) },
                            label = { Text("${method.name} · ${method.accountOrNumber}") },
                            modifier = Modifier.testTag("select_payment_${method.id}")
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeMethod.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeMethod.accountOrNumber,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Valor: ${work.request.level.priceKz} ${ConecteamConfig.prices.currencySymbol} · Ref.: ${work.orderNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(activeMethod.accountOrNumber))
                                onShowToastMessage("${activeMethod.name}: ${activeMethod.accountOrNumber} copiado!")
                            },
                            modifier = Modifier.testTag("copy_payment_${activeMethod.id}")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copiar")
                        }
                    }
                }

                HorizontalDivider()

                // Passo 2: Anexar, pré-verificar e enviar para WhatsApp
                Text(
                    text = "Passo 2 · Anexa o comprovativo e envia:",
                    style = MaterialTheme.typography.titleSmall
                )

                OutlinedButton(
                    onClick = {
                        proofPickerLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_proof_button")
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (proofAttachment == null) {
                            "Anexar Comprovativo (PDF, JPG ou PNG)"
                        } else {
                            "Anexado: ${proofAttachment.displayName}"
                        }
                    )
                }

                if (proofAttachment != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val kb = (proofAttachment.sizeBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "${proofAttachment.displayName} (${kb} KB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Row {
                            TextButton(
                                onClick = onVerifyProof,
                                enabled = !isVerifyingProof,
                                modifier = Modifier.testTag("student_verify_proof_button")
                            ) {
                                if (isVerifyingProof) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("A verificar...")
                                } else {
                                    Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pré-verificar (IA)")
                                }
                            }
                            TextButton(onClick = onClearProof) {
                                Text("Remover")
                            }
                        }
                    }
                }

                if (proofVerification != null) {
                    ProofVerificationSummaryCard(result = proofVerification)
                }

                if (proofVerificationError != null) {
                    Text(
                        text = proofVerificationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (proofError != null) {
                    Text(
                        text = proofError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        val msg = buildWhatsAppOrderMessage(work, activeMethod.name)
                        clipboard.setText(AnnotatedString(msg))
                        shareOrderToWhatsApp(
                            context = context,
                            message = msg,
                            proofUriString = proofAttachment?.uriString,
                            proofMimeType = proofAttachment?.mimeType,
                            onFallbackMessage = {
                                onShowToastMessage("Mensagem e código copiados. Cole no WhatsApp 951449579.")
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_whatsapp_share_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enviar Pedido + Comprovativo (WhatsApp)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { saveProtectedTxtLauncher.launch(work.protectedFileName) },
                        modifier = Modifier.testTag("save_protected_txt_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Guardar .txt")
                    }

                    TextButton(
                        onClick = {
                            val msg = buildWhatsAppOrderMessage(work, activeMethod.name)
                            val url = "https://wa.me/${ConecteamConfig.contacts.whatsappInternational}?text=" +
                                Uri.encode(msg)
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    ) {
                        Text("Abrir link wa.me")
                    }
                }

                HorizontalDivider()

                // Estado em tempo real + atalho direto para o Chat Interno
                val cloudStatus = cloudOrder?.resolvedStatus()
                val statusAccent = when (cloudStatus) {
                    com.example.model.PdfReleaseStatus.LIBERADO -> EmeraldAccent
                    com.example.model.PdfReleaseStatus.BLOQUEADO -> MaterialTheme.colorScheme.error
                    else -> GoldSecondary
                }
                Surface(
                    color = statusAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Estado do Pedido: ${cloudStatus?.label ?: "Na fila — já estamos de olho!"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusAccent,
                            fontWeight = FontWeight.Bold
                        )
                        if (cloudOrder != null && cloudOrder.releaseCode.isNotBlank() && cloudStatus == com.example.model.PdfReleaseStatus.LIBERADO) {
                            Button(
                                onClick = {
                                    onInlineReleaseCodeChange(cloudOrder.releaseCode)
                                    onUnlockInline()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Liberado pela Conecteam! Abrir PDF agora")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenOrderChat,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("preview_open_internal_chat_button")
                        ) {
                            Text("Abrir Chat Interno & Acompanhar Fila")
                        }
                    }
                }

                // Passo 3: Libertar imediatamente aqui sem mudar de ecrã
                Text(
                    text = "Passo 3 · Já tens o código? Abre o teu PDF aqui:",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inlineReleaseCode,
                        onValueChange = onInlineReleaseCodeChange,
                        label = { Text("Código (16 caracteres)") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inline_release_code_input")
                    )
                    Button(
                        onClick = onUnlockInline,
                        enabled = !isInlineUnlocking,
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("inline_unlock_button")
                    ) {
                        if (isInlineUnlocking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Filled.LockOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Abrir")
                        }
                    }
                }

                if (inlineUnlockError != null) {
                    Text(
                        text = inlineUnlockError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                TextButton(
                    onClick = onGoToUnlockTab,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Ou abrir outro ficheiro .txt guardado →")
                }
            }
        }
    }
}

@Composable
fun ProofVerificationSummaryCard(result: ProofVerificationResult) {
    val accent = if (result.pareceValido) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (result.pareceValido) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (result.pareceValido) "Comprovativo Compatível" else "Requer Conferência Manual",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent
                )
            }
            Text("Valor: ${result.valorDetetado} · Destino: ${result.destinoDetetado}", style = MaterialTheme.typography.bodySmall)
            Text("Método: ${result.metodoDetetado} · Estado: ${result.estadoTransacao}", style = MaterialTheme.typography.bodySmall)
            Text("Ref.: ${result.referenciaTransacao}", style = MaterialTheme.typography.bodySmall)
            Text(result.resumo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun buildWhatsAppOrderMessage(work: AcademicWork, selectedMethodName: String): String = buildString {
    appendLine("Olá Conecteam School! Segue o meu pagamento:")
    appendLine("• Pedido: ${work.orderNumber}")
    appendLine("• Valor/Método: ${work.request.level.priceKz} ${ConecteamConfig.prices.currencySymbol} ($selectedMethodName)")
    appendLine("• Aluno: ${work.request.studentName}")
    appendLine("• Classe/Curso: ${work.request.schoolClass.label} (${work.request.effectiveCourseDescription}) · ${work.request.effectiveSubject}")
    appendLine("• Páginas A4: ${work.totalPages}")
    appendLine()
    appendLine("Código do Pedido:")
    appendLine(work.orderCodeToken)
}

private fun shareOrderToWhatsApp(
    context: Context,
    message: String,
    proofUriString: String?,
    proofMimeType: String?,
    onFallbackMessage: () -> Unit
) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = if (proofUriString != null && !proofMimeType.isNullOrBlank()) proofMimeType else "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
        if (proofUriString != null) {
            putExtra(Intent.EXTRA_STREAM, Uri.parse(proofUriString))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    val whatsappPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
        context.packageManager.getLaunchIntentForPackage(pkg) != null
    }

    if (whatsappPackage != null) {
        val targeted = Intent(shareIntent).apply { setPackage(whatsappPackage) }
        val started = runCatching { context.startActivity(targeted) }.isSuccess
        if (started) return
    }

    onFallbackMessage()
    val chooser = Intent.createChooser(shareIntent, "Enviar pedido e comprovativo")
    runCatching { context.startActivity(chooser) }.onFailure {
        val url = "https://wa.me/${ConecteamConfig.contacts.whatsappInternational}?text=${Uri.encode(message)}"
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
