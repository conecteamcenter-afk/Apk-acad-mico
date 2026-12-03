package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.OpeningSoundPlayer
import com.example.config.ConecteamConfig
import com.example.data.ConecteamFirestoreRepository
import com.example.data.LocalPreferencesRepository
import com.example.model.CloudUiState
import com.example.security.attemptAutoSignIn
import com.example.security.authStateFlow
import com.example.security.configureAppCheck
import com.example.security.signOutWithCleanup
import com.example.ui.ConecteamViewModel
import com.example.ui.MainTab
import com.example.ui.RequestFlowStage
import com.example.ui.components.AdBannerSlot
import com.example.ui.components.ConecteamTopBar
import com.example.ui.components.FixedContactFooter
import com.example.ui.components.InterstitialAdScreen
import com.example.ui.components.OpeningSoundSettingsDialog
import com.example.ui.screens.AcessoScreen
import com.example.ui.screens.AdminAreaScreen
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.PedidoFormScreen
import com.example.ui.screens.PreviewPaymentScreen
import com.example.ui.screens.UnlockWorkScreen
import com.example.ui.theme.ConecteamSchoolTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val prefsRepo = remember(context) { LocalPreferencesRepository(context.applicationContext) }
            val openingSoundEnabled by prefsRepo.openingSoundEnabledFlow
                .collectAsStateWithLifecycle(initialValue = true)
            val customSoundPair by prefsRepo.customSoundFlow
                .collectAsStateWithLifecycle(initialValue = null to null)
            var showSoundDialog by remember { mutableStateOf(false) }

            val currentUser by Firebase.auth.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            LaunchedEffect(Unit) {
                val enabled = prefsRepo.openingSoundEnabledFlow.first()
                val (customUri, _) = prefsRepo.customSoundFlow.first()
                if (enabled) {
                    OpeningSoundPlayer.playOpeningSound(context, customUri)
                }
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {},
                        onUnauthenticated = {},
                        scope = scope
                    )
                }
            }

            if (showSoundDialog) {
                OpeningSoundSettingsDialog(
                    enabled = openingSoundEnabled,
                    customSoundName = customSoundPair.second,
                    onToggleEnabled = { next ->
                        scope.launch { prefsRepo.setOpeningSoundEnabled(next) }
                    },
                    onPlayPreview = {
                        OpeningSoundPlayer.playOpeningSound(context, customSoundPair.first)
                    },
                    onPickCustomAudioUri = { uri ->
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        var displayName = "Áudio personalizado"
                        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (c.moveToFirst() && idx >= 0) displayName = c.getString(idx) ?: displayName
                        }
                        scope.launch {
                            prefsRepo.saveCustomOpeningSound(uri.toString(), displayName)
                        }
                        OpeningSoundPlayer.playOpeningSound(context, uri.toString())
                    },
                    onRestoreBuiltInSound = {
                        scope.launch { prefsRepo.saveCustomOpeningSound(null, null) }
                        OpeningSoundPlayer.playOpeningSound(context, null)
                    },
                    onDismiss = { showSoundDialog = false }
                )
            }

            val user = currentUser
            if (user == null) {
                ConecteamSchoolTheme(darkTheme = false) {
                    Scaffold(
                        topBar = {
                            ConecteamTopBar(
                                studentName = null,
                                isDarkTheme = false,
                                openingSoundEnabled = openingSoundEnabled,
                                onOpenSoundSettings = { showSoundDialog = true },
                                onToggleTheme = {},
                                onLogout = null
                            )
                        },
                        bottomBar = { FixedContactFooter() }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            GoogleAuthScreen(
                                onAuthSuccess = {},
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                            )
                        }
                    }
                }
            } else {
                val uid = user.uid
                key(uid) {
                    val vm: ConecteamViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY ausente."
                                } as Application
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(databaseId)
                                ConecteamViewModel(
                                    app = app,
                                    firestoreRepo = ConecteamFirestoreRepository(db),
                                    currentUserId = uid
                                )
                            }
                        }
                    )
                    ConecteamAppShell(
                        viewModel = vm,
                        openingSoundEnabled = openingSoundEnabled,
                        onOpenSoundSettings = { showSoundDialog = true },
                        onGoogleSignOut = {
                            signOutWithCleanup(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            OpeningSoundPlayer.stop()
        }
        super.onDestroy()
    }
}

@Composable
fun ConecteamAppShell(
    viewModel: ConecteamViewModel,
    openingSoundEnabled: Boolean,
    onOpenSoundSettings: () -> Unit,
    onGoogleSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudOrdersState by viewModel.cloudOrdersState.collectAsStateWithLifecycle()
    val activeChatMessagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun showMessage(msg: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (uiState.isLoggedIn && uiState.activeTab == MainTab.PEDIDO && uiState.flowStage != RequestFlowStage.FORM) {
        BackHandler {
            viewModel.backToForm()
        }
    } else if (uiState.isLoggedIn && uiState.activeTab != MainTab.PEDIDO) {
        BackHandler {
            viewModel.selectTab(MainTab.PEDIDO)
        }
    }

    ConecteamSchoolTheme(darkTheme = uiState.isDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    Column {
                        ConecteamTopBar(
                            studentName = if (uiState.isLoggedIn) uiState.savedProfile?.fullName else null,
                            isDarkTheme = uiState.isDarkTheme,
                            openingSoundEnabled = openingSoundEnabled,
                            onOpenSoundSettings = onOpenSoundSettings,
                            onToggleTheme = viewModel::toggleDarkTheme,
                            onLogout = if (uiState.isLoggedIn) {
                                { viewModel.logout(forgetSavedProfile = false) }
                            } else {
                                null
                            }
                        )
                        AdBannerSlot(
                            slotName = "Topo",
                            slotId = ConecteamConfig.adsense.topBannerSlot,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                },
                bottomBar = {
                    Column {
                        AdBannerSlot(
                            slotName = "Rodapé",
                            slotId = ConecteamConfig.adsense.bottomBannerSlot,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        if (uiState.isLoggedIn && !isWideScreen) {
                            NavigationBar {
                                MainTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        MainTab.PEDIDO -> Icons.Filled.Description
                                        MainTab.LIBERAR -> Icons.Filled.LockOpen
                                        MainTab.ADMIN -> Icons.AutoMirrored.Filled.Chat
                                    }
                                    NavigationBarItem(
                                        selected = uiState.activeTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        FixedContactFooter()
                    }
                }
            ) { innerPadding ->
                if (uiState.isLoadingPrefs) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (uiState.isLoggedIn && isWideScreen) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        MainTab.PEDIDO -> Icons.Filled.Description
                                        MainTab.LIBERAR -> Icons.Filled.LockOpen
                                        MainTab.ADMIN -> Icons.AutoMirrored.Filled.Chat
                                    }
                                    NavigationRailItem(
                                        selected = uiState.activeTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        if (isWideScreen) {
                            Box(
                                modifier = Modifier
                                    .width(170.dp)
                                    .fillMaxHeight()
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AdBannerSlot(
                                    slotName = "Lateral Esquerda",
                                    slotId = ConecteamConfig.adsense.sideBannerSlot,
                                    isVerticalSide = true,
                                    modifier = Modifier.fillMaxHeight()
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val contentModifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)

                            if (!uiState.isLoggedIn) {
                                AcessoScreen(
                                    savedProfile = uiState.savedProfile,
                                    googleDisplayName = uiState.googleDisplayName,
                                    googleEmail = uiState.googleEmail,
                                    isAdminUser = uiState.isAdminUser,
                                    onOneTapLogin = viewModel::oneTapLogin,
                                    onRegisterSubmit = viewModel::registerAndLogin,
                                    onForgetSavedProfile = { viewModel.logout(forgetSavedProfile = true) },
                                    onGoogleSignOut = onGoogleSignOut,
                                    modifier = contentModifier
                                )
                            } else {
                                when (uiState.activeTab) {
                                    MainTab.PEDIDO -> when (uiState.flowStage) {
                                        RequestFlowStage.FORM -> PedidoFormScreen(
                                            defaultStudentName = uiState.savedProfile?.fullName.orEmpty(),
                                            onSubmitRequest = viewModel::submitWorkRequest,
                                            modifier = contentModifier
                                        )
                                        RequestFlowStage.INTERSTITIAL_AD -> InterstitialAdScreen(
                                            elapsedSeconds = uiState.adElapsedSeconds,
                                            generationProgress = uiState.generationProgress,
                                            isWorkReady = uiState.currentWork != null,
                                            onContinue = viewModel::closeInterstitialAd,
                                            onBack = viewModel::backToForm
                                        )
                                        RequestFlowStage.PREVIEW_PAYMENT -> {
                                            val work = uiState.currentWork
                                            if (work != null) {
                                                val cloudOrder = (cloudOrdersState as? CloudUiState.Success)
                                                    ?.data
                                                    ?.firstOrNull { it.orderNumber == work.orderNumber }
                                                PreviewPaymentScreen(
                                                    work = work,
                                                    cloudOrder = cloudOrder,
                                                    selectedPaymentMethodId = uiState.selectedPaymentMethodId,
                                                    proofAttachment = uiState.proofAttachment,
                                                    proofError = uiState.proofError,
                                                    isVerifyingProof = uiState.isVerifyingStudentProof,
                                                    proofVerification = uiState.studentProofVerification,
                                                    proofVerificationError = uiState.studentProofVerificationError,
                                                    inlineReleaseCode = uiState.inlineReleaseCode,
                                                    isInlineUnlocking = uiState.isInlineUnlocking,
                                                    inlineUnlockError = uiState.inlineUnlockError,
                                                    onSelectPaymentMethod = viewModel::selectPaymentMethod,
                                                    onAttachProof = viewModel::attachPaymentProof,
                                                    onClearProof = viewModel::clearProofAttachment,
                                                    onVerifyProof = viewModel::verifyStudentProof,
                                                    onInlineReleaseCodeChange = viewModel::updateInlineReleaseCode,
                                                    onUnlockInline = viewModel::unlockCurrentWorkInline,
                                                    onOpenOrderChat = {
                                                        viewModel.openOrderInChatPanel(
                                                            orderNumber = work.orderNumber,
                                                            orderOwnerId = uiState.currentUserId
                                                        )
                                                    },
                                                    onBackToForm = viewModel::backToForm,
                                                    onGoToUnlockTab = { viewModel.selectTab(MainTab.LIBERAR) },
                                                    onShowToastMessage = ::showMessage,
                                                    modifier = contentModifier
                                                )
                                            }
                                        }
                                    }
                                    MainTab.LIBERAR -> UnlockWorkScreen(
                                        unlockState = uiState.unlockState,
                                        savedOrders = uiState.savedOrders,
                                        onSelectSavedOrder = viewModel::selectSavedProtectedOrder,
                                        onLoadTxtUri = viewModel::loadProtectedTxtUri,
                                        onReleaseCodeChange = viewModel::updateReleaseCodeInput,
                                        onUnlockClick = viewModel::unlockProtectedWork,
                                        onShowMessage = ::showMessage,
                                        modifier = contentModifier
                                    )
                                    MainTab.ADMIN -> AdminAreaScreen(
                                        isAdminUser = uiState.isAdminUser,
                                        adminState = uiState.adminState,
                                        cloudOrdersState = cloudOrdersState,
                                        activeChatMessagesState = activeChatMessagesState,
                                        latestOrderToken = uiState.currentWork?.orderCodeToken
                                            ?: uiState.savedOrders.firstOrNull()?.orderCodeToken,
                                        onSortModeChange = viewModel::setQueueSortMode,
                                        onSearchQueryChange = viewModel::updateQueueSearchQuery,
                                        onSelectChatOrder = viewModel::selectChatOrder,
                                        onChatDraftChange = viewModel::updateChatDraft,
                                        onSendChatMessage = { order -> viewModel.sendChatMessage(order) },
                                        onReleasePdf = viewModel::releasePdfForOrder,
                                        onBlockPdf = { order -> viewModel.blockPdfForOrder(order) },
                                        onOpenLiberatedOrder = viewModel::openLiberatedCloudOrder,
                                        onOrderCodeChange = viewModel::updateAdminOrderCode,
                                        onPrivateKeyChange = viewModel::updateAdminPrivateKey,
                                        onVerifyProofUri = viewModel::verifyAdminProof,
                                        onDecryptOrderCode = viewModel::decryptOrderCodeForAdmin,
                                        onGenerateTestKeyPair = viewModel::generateAndActivateTestKeyPair,
                                        onRestoreDefaultKey = viewModel::restoreDefaultPublicKey,
                                        onShowMessage = ::showMessage,
                                        modifier = contentModifier
                                    )
                                }
                            }
                        }

                        if (isWideScreen) {
                            Box(
                                modifier = Modifier
                                    .width(170.dp)
                                    .fillMaxHeight()
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AdBannerSlot(
                                    slotName = "Lateral Direita",
                                    slotId = ConecteamConfig.adsense.sideBannerSlot,
                                    isVerticalSide = true,
                                    modifier = Modifier.fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
