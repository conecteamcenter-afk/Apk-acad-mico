package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.config.ConecteamConfig
import com.example.ui.GenerationProgress
import com.example.ui.theme.EstudonautaCyan
import com.example.ui.theme.EstudonautaCyanBright
import com.example.ui.theme.EstudonautaDeepSpace
import com.example.ui.theme.GoldBright
import com.example.ui.theme.NavyPrimary

@Composable
fun ConecteamTopBar(
    studentName: String?,
    isDarkTheme: Boolean,
    openingSoundEnabled: Boolean = true,
    onOpenSoundSettings: (() -> Unit)? = null,
    onToggleTheme: () -> Unit,
    onLogout: (() -> Unit)?
) {
    Surface(
        color = Color.Transparent,
        contentColor = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            EstudonautaDeepSpace,
                            NavyPrimary,
                            EstudonautaCyan.copy(alpha = 0.88f)
                        )
                    )
                )
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_conecteam_logo),
                    contentDescription = "Logótipo Conecteam School",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (!studentName.isNullOrBlank()) {
                            "Olá, $studentName! Pronto para estudar?"
                        } else {
                            "1.ª à 13.ª Classe · Aprende & Conquista"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onOpenSoundSettings != null) {
                    IconButton(
                        onClick = onOpenSoundSettings,
                        modifier = Modifier.testTag("open_sound_settings_button")
                    ) {
                        Icon(
                            imageVector = if (openingSoundEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = "Configurar som de abertura",
                            tint = Color(0xFFFFEFC7)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (isDarkTheme) "Mudar para tema claro" else "Mudar para tema escuro",
                        tint = Color(0xFFFFEFC7)
                    )
                }
                if (onLogout != null) {
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Terminar sessão",
                            tint = Color.White
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(EstudonautaCyanBright, GoldBright, EstudonautaCyanBright)
                    )
                )
        )
        }
    }
}

@Composable
fun OpeningSoundSettingsDialog(
    enabled: Boolean,
    customSoundName: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onPlayPreview: () -> Unit,
    onPickCustomAudioUri: (Uri) -> Unit,
    onRestoreBuiltInSound: () -> Unit,
    onDismiss: () -> Unit
) {
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickCustomAudioUri(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Som de Abertura") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Por motivos de direitos de autor, a aplicação inclui um hino motivacional próprio inspirado no estilo energético de \"Unstoppable\". Pode também selecionar um ficheiro de áudio guardado no seu aparelho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tocar ao abrir a app",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled
                    )
                }

                Text(
                    text = "Áudio ativo: ${customSoundName ?: "Hino de Abertura Conecteam"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Button(
                    onClick = onPlayPreview,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ouvir Som de Abertura")
                }

                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escolher áudio do aparelho")
                }

                if (!customSoundName.isNullOrBlank()) {
                    TextButton(
                        onClick = onRestoreBuiltInSound,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restaurar som padrão Conecteam")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
fun AdBannerSlot(
    slotName: String,
    slotId: String,
    modifier: Modifier = Modifier,
    isVerticalSide: Boolean = false
) {
    val context = LocalContext.current
    val hasConfiguredSlot = ConecteamConfig.adsense.client.isNotBlank() && slotId.isNotBlank()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                val url = "https://wa.me/${ConecteamConfig.contacts.whatsappInternational}?text=" +
                    Uri.encode("Olá Conecteam! Tenho interesse em anunciar no espaço $slotName da Conecteam School.")
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            },
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
    ) {
        if (isVerticalSide) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = "Espaço Publicitário",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (hasConfiguredSlot) "AdSense ($slotId)" else ConecteamConfig.adsense.fallbackLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = "Publicidade",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasConfiguredSlot) "Google AdSense · Slot $slotId" else ConecteamConfig.adsense.fallbackLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FixedContactFooter(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clickable {
                        val url = "https://wa.me/${ConecteamConfig.contacts.whatsappInternational}"
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Phone,
                    contentDescription = "WhatsApp Conecteam",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "WhatsApp ${ConecteamConfig.contacts.whatsappLocal}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = " · ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .clickable {
                        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${ConecteamConfig.contacts.email}")
                        }
                        runCatching { context.startActivity(mailIntent) }
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Email,
                    contentDescription = "E-mail Conecteam",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = ConecteamConfig.contacts.email,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun InterstitialAdScreen(
    elapsedSeconds: Int,
    generationProgress: GenerationProgress,
    isWorkReady: Boolean,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    val minSeconds = ConecteamConfig.adsense.interstitialMinSeconds
    val maxSeconds = ConecteamConfig.adsense.interstitialMaxSeconds
    val canContinue = isWorkReady && elapsedSeconds >= minSeconds
    val remainingToMin = (minSeconds - elapsedSeconds).coerceAtLeast(0)
    val remainingToAuto = (maxSeconds - elapsedSeconds).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(1.dp, EstudonautaCyan.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "A montar o teu Trabalho Escolar...",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Respira fundo! A nossa equipa digital está a estruturar cada secção para apresentares com confiança.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = generationProgress.stepTitle.ifBlank { "A processar..." },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = EstudonautaCyan
                )
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { generationProgress.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = EstudonautaCyan
                )

                if (generationProgress.errorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = generationProgress.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onBack) {
                        Text("Voltar ao Formulário")
                    }
                }
            }
        }

        // Espaço de anúncio intersticial (5s mínimo, fecha automaticamente aos 15s se pronto)
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.5.dp, EstudonautaCyan.copy(alpha = 0.7f)),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                EstudonautaDeepSpace.copy(alpha = 0.08f),
                                EstudonautaCyan.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = "Anúncio Conecteam",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ESPAÇO PARCEIRO CONECTEAM",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (ConecteamConfig.adsense.client.isNotBlank() &&
                        ConecteamConfig.adsense.interstitialSlot.isNotBlank()
                    ) {
                        "Google AdSense · Slot ${ConecteamConfig.adsense.interstitialSlot}"
                    } else {
                        ConecteamConfig.adsense.fallbackLabel
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = when {
                        !isWorkReady -> "A concluir geração ABNT e proteção AES-256-GCM..."
                        remainingToMin > 0 -> "Quase lá! Pré-visualização pronta em ${remainingToMin}s..."
                        else -> "Trabalho pronto! Vamos avançar automaticamente em ${remainingToAuto}s."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Button(
            onClick = onContinue,
            enabled = canContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("continue_after_ad_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            if (isWorkReady) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = when {
                    canContinue -> "Ver Pré-visualização do Trabalho"
                    isWorkReady -> "Aguarde ${remainingToMin}s..."
                    else -> "A gerar trabalho..."
                }
            )
        }
    }
}
