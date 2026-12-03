package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CloudUiState
import com.example.model.FirestoreWorkOrder
import com.example.model.OrderChatMessage
import com.example.model.PdfReleaseStatus
import com.example.ui.AdminUiState
import com.example.ui.OrderQueueSortMode
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EstudonautaCyan
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.MonoFontFamily
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAreaScreen(
    isAdminUser: Boolean,
    adminState: AdminUiState,
    cloudOrdersState: CloudUiState<List<FirestoreWorkOrder>>,
    activeChatMessagesState: CloudUiState<List<OrderChatMessage>>,
    latestOrderToken: String?,
    onSortModeChange: (OrderQueueSortMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectChatOrder: (FirestoreWorkOrder) -> Unit,
    onChatDraftChange: (String) -> Unit,
    onSendChatMessage: (FirestoreWorkOrder) -> Unit,
    onReleasePdf: (FirestoreWorkOrder, String) -> Unit,
    onBlockPdf: (FirestoreWorkOrder) -> Unit,
    onOpenLiberatedOrder: (FirestoreWorkOrder) -> Unit,
    onOrderCodeChange: (String) -> Unit,
    onPrivateKeyChange: (String) -> Unit,
    onVerifyProofUri: (Uri) -> Unit,
    onDecryptOrderCode: () -> Unit,
    onGenerateTestKeyPair: () -> Unit,
    onRestoreDefaultKey: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showToolsExpanded by remember { mutableStateOf(false) }
    var releaseDialogOrder by remember { mutableStateOf<FirestoreWorkOrder?>(null) }
    var releaseDialogManualCode by remember { mutableStateOf("") }

    val adminProofPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onVerifyProofUri(uri)
        }
    }

    // Diálogo rápido quando o admin clica em "Liberar PDF" sem ter a Chave Privada RSA preenchida
    val targetForDialog = releaseDialogOrder
    if (targetForDialog != null) {
        AlertDialog(
            onDismissRequest = { releaseDialogOrder = null },
            title = { Text("Liberar PDF · ${targetForDialog.orderNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tema: ${targetForDialog.topic}\nAluno: ${targetForDialog.studentName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = releaseDialogManualCode,
                        onValueChange = { releaseDialogManualCode = it.uppercase().take(24) },
                        label = { Text("Código de 16 caracteres (opcional)") },
                        placeholder = { Text("Ou cole a Chave Privada RSA nas ferramentas") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReleasePdf(targetForDialog, releaseDialogManualCode)
                        releaseDialogManualCode = ""
                        releaseDialogOrder = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent)
                ) {
                    Text("Confirmar Liberação")
                }
            },
            dismissButton = {
                TextButton(onClick = { releaseDialogOrder = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho do Painel Administrativo e Chat Interno
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (isAdminUser) Icons.Filled.AdminPanelSettings else Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (isAdminUser) "Painel de Comando & Chat" else "Meus Pedidos & Chat Interno",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isAdminUser) {
                            "Pedidos em sequência de chegada e por tema · Liberar ou Bloquear PDF num toque"
                        } else {
                            "Acompanha a fila em tempo real e tira qualquer dúvida com a equipa no chat!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (adminState.errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = adminState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (adminState.infoMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = adminState.infoMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Controlos de Ordenação (Chegada vs Temas) + Pesquisa
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ordenação da Fila de Trabalhos",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OrderQueueSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = adminState.sortMode == mode,
                            onClick = { onSortModeChange(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("sort_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = adminState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = { Text("Filtrar por tema, aluno, disciplina ou CS-...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_search_input")
                )
            }
        }

        // Lista Ordenada e Sequenciada de Pedidos
        when (cloudOrdersState) {
            is CloudUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is CloudUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = cloudOrdersState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            is CloudUiState.Success -> {
                // Sequência de chegada real (1.º, 2.º, 3.º...)
                val arrivalOrdered = cloudOrdersState.data
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    .mapIndexed { idx, order -> (idx + 1) to order }

                val query = adminState.searchQuery.trim().lowercase()
                val filtered = if (query.isBlank()) {
                    arrivalOrdered
                } else {
                    arrivalOrdered.filter { (_, order) ->
                        order.topic.lowercase().contains(query) ||
                            order.title.lowercase().contains(query) ||
                            order.studentName.lowercase().contains(query) ||
                            order.subject.lowercase().contains(query) ||
                            order.orderNumber.lowercase().contains(query)
                    }
                }

                val displayList = when (adminState.sortMode) {
                    OrderQueueSortMode.ARRIVAL -> filtered
                    OrderQueueSortMode.TOPIC -> filtered.sortedWith(
                        compareBy<Pair<Int, FirestoreWorkOrder>>(
                            { it.second.topic.lowercase() },
                            { it.first }
                        )
                    )
                }

                // Resumo numérico rápido
                val totalCount = arrivalOrdered.size
                val pendingCount = arrivalOrdered.count { it.second.resolvedStatus() == PdfReleaseStatus.PENDENTE }
                val releasedCount = arrivalOrdered.count { it.second.resolvedStatus() == PdfReleaseStatus.LIBERADO }
                val blockedCount = arrivalOrdered.count { it.second.resolvedStatus() == PdfReleaseStatus.BLOQUEADO }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QueueStatChip("Total: $totalCount", EstudonautaCyan)
                    QueueStatChip("Pendentes: $pendingCount", GoldSecondary)
                    QueueStatChip("Liberados: $releasedCount", EmeraldAccent)
                    QueueStatChip("Bloqueados: $blockedCount", MaterialTheme.colorScheme.error)
                }

                if (displayList.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Nenhum pedido de trabalho na fila.",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Os pedidos enviados aparecem aqui automaticamente por ordem de chegada e por tema.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    displayList.forEach { (arrivalIndex, order) ->
                        val isChatOpen = adminState.selectedChatOrderId == order.orderNumber
                        WorkOrderQueueCard(
                            arrivalIndex = arrivalIndex,
                            order = order,
                            isAdminUser = isAdminUser,
                            isBusy = adminState.busyOrderId == order.orderNumber,
                            isChatExpanded = isChatOpen,
                            chatMessagesState = if (isChatOpen) activeChatMessagesState else null,
                            chatDraft = adminState.chatDraft,
                            isSendingChat = adminState.isSendingChat,
                            onToggleChat = { onSelectChatOrder(order) },
                            onChatDraftChange = onChatDraftChange,
                            onSendChat = { onSendChatMessage(order) },
                            onReleasePdfClick = {
                                if (adminState.privateKeyPemInput.isNotBlank()) {
                                    onReleasePdf(order, "")
                                } else {
                                    releaseDialogOrder = order
                                }
                            },
                            onBlockPdfClick = { onBlockPdf(order) },
                            onOpenLiberatedClick = { onOpenLiberatedOrder(order) }
                        )
                    }
                }
            }
        }

        // Ferramentas Administrativas RSA + Verificação IA (expansível para manter o painel limpo)
        if (isAdminUser) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    TextButton(
                        onClick = { showToolsExpanded = !showToolsExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Chave Privada RSA & Leitor de Comprovativo (IA)",
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showToolsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null
                        )
                    }

                    AnimatedVisibility(visible = showToolsExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    adminProofPickerLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png"))
                                },
                                enabled = !adminState.isVerifyingProof,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_verify_proof_button")
                            ) {
                                if (adminState.isVerifyingProof) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("A analisar comprovativo...")
                                } else {
                                    Icon(Icons.Filled.FactCheck, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (adminState.proofFileName.isBlank()) {
                                            "Verificar Comprovativo com IA (PDF, JPG ou PNG)"
                                        } else {
                                            "Analisado: ${adminState.proofFileName}"
                                        }
                                    )
                                }
                            }

                            if (adminState.proofVerification != null) {
                                ProofVerificationSummaryCard(result = adminState.proofVerification)
                            }
                            if (adminState.proofVerificationError != null) {
                                Text(
                                    text = adminState.proofVerificationError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            HorizontalDivider()

                            OutlinedTextField(
                                value = adminState.privateKeyPemInput,
                                onValueChange = onPrivateKeyChange,
                                label = { Text("Chave Privada RSA (PKCS#8 PEM — para decifrar código ao liberar)") },
                                placeholder = { Text("-----BEGIN PRIVATE KEY-----\n...\n-----END PRIVATE KEY-----") },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_private_key_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onGenerateTestKeyPair,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Gerar Par RSA")
                                }
                                OutlinedButton(
                                    onClick = onRestoreDefaultKey,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Usar Padrão")
                                }
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        val pasted = clipboard.getText()?.text.orEmpty()
                                        if (pasted.isNotBlank()) {
                                            onOrderCodeChange(pasted)
                                        } else {
                                            onShowMessage("Área de transferência vazia.")
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Colar WhatsApp")
                                }
                                if (!latestOrderToken.isNullOrBlank()) {
                                    TextButton(onClick = { onOrderCodeChange(latestOrderToken) }) {
                                        Text("Usar último pedido")
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = adminState.orderCodeInput,
                                onValueChange = onOrderCodeChange,
                                label = { Text("Decifrar Token Manual (CS1|CS-XXXXXX|...)") },
                                minLines = 2,
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_order_code_input")
                            )

                            Button(
                                onClick = onDecryptOrderCode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_generate_release_button")
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gerar Código Manualmente")
                            }

                            if (adminState.generatedReleaseCode.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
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
                                                text = "Código (${adminState.decryptedOrderNumber}):",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            Text(
                                                text = adminState.generatedReleaseCode,
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButtonCopyAndSend(
                                            orderNumber = adminState.decryptedOrderNumber,
                                            releaseCode = adminState.generatedReleaseCode,
                                            onCopy = {
                                                clipboard.setText(AnnotatedString(adminState.generatedReleaseCode))
                                                onShowMessage("Código copiado!")
                                            },
                                            onSend = {
                                                val msg = "Conecteam School · Pedido ${adminState.decryptedOrderNumber} — Código de Libertação: ${adminState.generatedReleaseCode}"
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, msg)
                                                }
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(share, "Enviar Código"))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkOrderQueueCard(
    arrivalIndex: Int,
    order: FirestoreWorkOrder,
    isAdminUser: Boolean,
    isBusy: Boolean,
    isChatExpanded: Boolean,
    chatMessagesState: CloudUiState<List<OrderChatMessage>>?,
    chatDraft: String,
    isSendingChat: Boolean,
    onToggleChat: () -> Unit,
    onChatDraftChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onReleasePdfClick: () -> Unit,
    onBlockPdfClick: () -> Unit,
    onOpenLiberatedClick: () -> Unit
) {
    val status = order.resolvedStatus()
    val statusColor = when (status) {
        PdfReleaseStatus.PENDENTE -> GoldSecondary
        PdfReleaseStatus.LIBERADO -> EmeraldAccent
        PdfReleaseStatus.BLOQUEADO -> MaterialTheme.colorScheme.error
    }
    val arrivalTimeText = remember(order.createdAt) {
        val date = order.createdAt?.toDate()
        if (date != null) {
            SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(date)
        } else {
            "Agora"
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_queue_card_${order.orderNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Linha de ordem de chegada + Estado + Preço
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "#$arrivalIndex · ${order.orderNumber} · $arrivalTimeText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Tema + Título
            Text(
                text = "Tema: ${order.topic}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = order.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            // Dados do aluno e académicos
            Text(
                text = "${order.studentName} · ${order.studentWhatsapp}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${order.schoolClass} (${order.courseTrack}) · ${order.subject} · ${order.totalPages} págs · ${order.priceKz} Kz",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (order.proofSummary.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Comprovativo (IA): ${order.proofSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (order.releaseCode.isNotBlank() && status == PdfReleaseStatus.LIBERADO) {
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Código de libertação: ${order.releaseCode}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Botão de Chat Interno por pedido
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleChat,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("toggle_chat_button_${order.orderNumber}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isChatExpanded) "Fechar Chat Interno" else "Abrir Chat Interno")
                }

                if (!isAdminUser && status == PdfReleaseStatus.LIBERADO) {
                    Button(
                        onClick = onOpenLiberatedClick,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("student_open_liberated_${order.orderNumber}")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir PDF")
                    }
                }
            }

            // Área expandida do Chat Interno em tempo real
            AnimatedVisibility(visible = isChatExpanded) {
                OrderInternalChatSection(
                    messagesState = chatMessagesState ?: CloudUiState.Loading,
                    chatDraft = chatDraft,
                    isSending = isSendingChat,
                    onDraftChange = onChatDraftChange,
                    onSendClick = onSendChat
                )
            }

            // POR BAIXO DE CADA TRABALHO: OS DOIS BOTÕES OBRIGATÓRIOS — LIBERAR PDF e BLOQUEAR PDF
            if (isAdminUser) {
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onReleasePdfClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("release_pdf_button_${order.orderNumber}")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Liberar PDF")
                        }
                    }

                    Button(
                        onClick = onBlockPdfClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("block_pdf_button_${order.orderNumber}")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bloquear PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderInternalChatSection(
    messagesState: CloudUiState<List<OrderChatMessage>>,
    chatDraft: String,
    isSending: Boolean,
    onDraftChange: (String) -> Unit,
    onSendClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Chat Interno do Pedido",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )

            when (messagesState) {
                is CloudUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }

                is CloudUiState.Error -> {
                    Text(
                        text = messagesState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                is CloudUiState.Success -> {
                    if (messagesState.data.isEmpty()) {
                        Text(
                            text = "Sem mensagens ainda. Envie uma nota sobre o pagamento ou tema.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            messagesState.data.forEach { msg ->
                                val isFromAdmin = msg.senderRole == "ADMIN"
                                val bubbleColor = when (msg.messageType) {
                                    "LIBERACAO" -> EmeraldAccent.copy(alpha = 0.16f)
                                    "BLOQUEIO" -> MaterialTheme.colorScheme.errorContainer
                                    else -> if (isFromAdmin) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    }
                                }
                                Surface(
                                    color = bubbleColor,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "${msg.senderName} (${if (isFromAdmin) "Conecteam" else "Aluno"})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = onDraftChange,
                    placeholder = { Text("Escrever no chat interno...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Button(
                    onClick = onSendClick,
                    enabled = !isSending && chatDraft.isNotBlank(),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("chat_send_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar mensagem")
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueStatChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun IconButtonCopyAndSend(
    orderNumber: String,
    releaseCode: String,
    onCopy: () -> Unit,
    onSend: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar $orderNumber", modifier = Modifier.size(16.dp))
        }
        Button(onClick = onSend) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar $releaseCode", modifier = Modifier.size(16.dp))
        }
    }
}
