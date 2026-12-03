package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.config.ConecteamConfig
import com.example.data.AcademicAiRepository
import com.example.data.ConecteamFirestoreRepository
import com.example.data.GeminiAcademicAiRepository
import com.example.data.GeminiProofVerifier
import com.example.data.LocalPreferencesRepository
import com.example.model.AcademicWork
import com.example.model.CloudUiState
import com.example.model.CoverAndPageCustomization
import com.example.model.EducationTrack
import com.example.model.FirestoreWorkOrder
import com.example.model.OrderChatMessage
import com.example.model.PdfReleaseStatus
import com.example.model.ProofAttachment
import com.example.model.ProofVerificationResult
import com.example.model.SavedProtectedOrder
import com.example.model.SchoolClass
import com.example.model.StudentProfile
import com.example.model.Subject
import com.example.model.WorkLevel
import com.example.model.WorkRequest
import com.example.pdf.AbntPdfGenerator
import com.example.security.CryptoEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class MainTab(val label: String) {
    PEDIDO("Novo Trabalho"),
    LIBERAR("Abrir Liberado"),
    ADMIN("Painel & Chat")
}

enum class RequestFlowStage {
    FORM,
    INTERSTITIAL_AD,
    PREVIEW_PAYMENT
}

enum class OrderQueueSortMode(val label: String) {
    ARRIVAL("Ordem de Chegada"),
    TOPIC("Por Tema (A–Z)")
}

data class GenerationProgress(
    val isGenerating: Boolean = false,
    val stepTitle: String = "",
    val progressFraction: Float = 0f,
    val errorMessage: String? = null
)

data class UnlockUiState(
    val selectedFileName: String = "",
    val selectedFileContent: String = "",
    val releaseCodeInput: String = "",
    val unlockedOrderNumber: String = "",
    val unlockedPdfBytes: ByteArray? = null,
    val isUnlocking: Boolean = false,
    val errorMessage: String? = null
)

data class AdminUiState(
    val sortMode: OrderQueueSortMode = OrderQueueSortMode.ARRIVAL,
    val searchQuery: String = "",
    val selectedChatOrderId: String? = null,
    val chatDraft: String = "",
    val isSendingChat: Boolean = false,
    val orderCodeInput: String = "",
    val privateKeyPemInput: String = "",
    val generatedReleaseCode: String = "",
    val decryptedOrderNumber: String = "",
    val generatedPublicKeyPreview: String = "",
    val proofFileName: String = "",
    val isVerifyingProof: Boolean = false,
    val proofVerification: ProofVerificationResult? = null,
    val proofVerificationError: String? = null,
    val busyOrderId: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

data class ConecteamUiState(
    val isLoadingPrefs: Boolean = true,
    val currentUserId: String = "",
    val googleDisplayName: String = "",
    val googleEmail: String = "",
    val isAdminUser: Boolean = false,
    val savedProfile: StudentProfile? = null,
    val isLoggedIn: Boolean = false,
    val isDarkTheme: Boolean = false,
    val activeTab: MainTab = MainTab.PEDIDO,
    val flowStage: RequestFlowStage = RequestFlowStage.FORM,
    val generationProgress: GenerationProgress = GenerationProgress(),
    val adElapsedSeconds: Int = 0,
    val currentWork: AcademicWork? = null,
    val selectedPaymentMethodId: String = ConecteamConfig.paymentMethods.first().id,
    val proofAttachment: ProofAttachment? = null,
    val proofError: String? = null,
    val isVerifyingStudentProof: Boolean = false,
    val studentProofVerification: ProofVerificationResult? = null,
    val studentProofVerificationError: String? = null,
    val inlineReleaseCode: String = "",
    val isInlineUnlocking: Boolean = false,
    val inlineUnlockError: String? = null,
    val savedOrders: List<SavedProtectedOrder> = emptyList(),
    val activePublicKeyPem: String = ConecteamConfig.DEFAULT_PUBLIC_KEY_PEM,
    val unlockState: UnlockUiState = UnlockUiState(),
    val adminState: AdminUiState = AdminUiState()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ConecteamViewModel(
    private val app: Application,
    private val firestoreRepo: ConecteamFirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val prefsRepo = LocalPreferencesRepository(app)
    private val aiRepo: AcademicAiRepository = GeminiAcademicAiRepository()
    private val proofVerifier = GeminiProofVerifier(app)
    private val pdfGenerator = AbntPdfGenerator(app)

    private val isAdmin = ConecteamFirestoreRepository.isAdminUser(Firebase.auth)
    private val authUser = Firebase.auth.currentUser

    private val _uiState = MutableStateFlow(
        ConecteamUiState(
            currentUserId = currentUserId,
            googleDisplayName = authUser?.displayName.orEmpty(),
            googleEmail = authUser?.email.orEmpty(),
            isAdminUser = isAdmin
        )
    )
    val uiState: StateFlow<ConecteamUiState> = _uiState.asStateFlow()

    val cloudOrdersState: StateFlow<CloudUiState<List<FirestoreWorkOrder>>> =
        if (currentUserId.isBlank()) {
            MutableStateFlow(CloudUiState.Error("Sessão Google não iniciada."))
        } else {
            firestoreRepo.observeOrders(currentUserId = currentUserId, isAdmin = isAdmin)
                .map<List<FirestoreWorkOrder>, CloudUiState<List<FirestoreWorkOrder>>> { list ->
                    CloudUiState.Success(list)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Erro ao observar pedidos na nuvem", rootError)
                    emit(CloudUiState.Error(rootError.message ?: "Falha ao carregar fila de pedidos."))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = CloudUiState.Loading
                )
        }

    private val activeChatTarget = MutableStateFlow<Pair<String, String>?>(null)

    val activeChatMessagesState: StateFlow<CloudUiState<List<OrderChatMessage>>> =
        activeChatTarget
            .flatMapLatest { target ->
                if (target == null || currentUserId.isBlank()) {
                    flowOf<CloudUiState<List<OrderChatMessage>>>(CloudUiState.Success(emptyList()))
                } else {
                    val (orderId, orderOwnerId) = target
                    firestoreRepo.observeOrderMessages(
                        orderId = orderId,
                        orderOwnerId = orderOwnerId,
                        isAdmin = isAdmin
                    )
                        .map<List<OrderChatMessage>, CloudUiState<List<OrderChatMessage>>> { messages ->
                            CloudUiState.Success(messages)
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Erro ao observar chat do pedido", rootError)
                            emit(CloudUiState.Error(rootError.message ?: "Falha ao carregar chat."))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Success(emptyList())
            )

    private var adTimerJob: Job? = null

    init {
        viewModelScope.launch {
            val initialProfile = prefsRepo.studentProfileFlow.first()
            val initialTheme = prefsRepo.isDarkThemeFlow.first() ?: false
            val initialPubKey = prefsRepo.customPublicKeyFlow.first()
                ?: ConecteamConfig.DEFAULT_PUBLIC_KEY_PEM
            _uiState.update {
                it.copy(
                    isLoadingPrefs = false,
                    savedProfile = initialProfile,
                    isDarkTheme = initialTheme,
                    activePublicKeyPem = initialPubKey
                )
            }
        }
        viewModelScope.launch {
            prefsRepo.studentProfileFlow.collect { profile ->
                _uiState.update { it.copy(savedProfile = profile) }
            }
        }
        viewModelScope.launch {
            prefsRepo.savedOrdersFlow.collect { orders ->
                _uiState.update { it.copy(savedOrders = orders) }
            }
        }
        viewModelScope.launch {
            prefsRepo.customPublicKeyFlow.collect { customKey ->
                _uiState.update {
                    it.copy(
                        activePublicKeyPem = customKey?.takeIf { k -> CryptoEngine.isValidPublicKeyPem(k) }
                            ?: ConecteamConfig.DEFAULT_PUBLIC_KEY_PEM
                    )
                }
            }
        }
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.isDarkTheme
        _uiState.update { it.copy(isDarkTheme = next) }
        viewModelScope.launch { prefsRepo.setDarkTheme(next) }
    }

    fun validateAngolaWhatsapp(raw: String): String? {
        val digits = raw.filter { it.isDigit() }.let {
            if (it.startsWith("244") && it.length == 12) it.substring(3) else it
        }
        return if (digits.length == 9 && digits.startsWith("9")) {
            "+244 $digits"
        } else {
            null
        }
    }

    fun isValidOptionalEmail(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        return android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    fun registerAndLogin(name: String, rawWhatsapp: String, email: String): String? {
        val cleanName = name.trim()
        if (cleanName.length < 3) return "Indique o seu nome completo."
        val formattedWhatsapp = validateAngolaWhatsapp(rawWhatsapp)
            ?: return "WhatsApp inválido. Use o indicativo +244 e 9 dígitos (ex.: 923456789)."
        if (!isValidOptionalEmail(email)) return "Endereço de e-mail inválido."

        val resolvedEmail = email.trim().ifBlank { _uiState.value.googleEmail }
        val profile = StudentProfile(
            fullName = cleanName,
            whatsappNumber = formattedWhatsapp,
            email = resolvedEmail
        )
        viewModelScope.launch {
            prefsRepo.saveStudentProfile(profile)
            firestoreRepo.upsertUserProfile(
                fullName = profile.fullName,
                whatsappNumber = profile.whatsappNumber,
                email = profile.email
            )
        }
        _uiState.update { it.copy(savedProfile = profile, isLoggedIn = true) }
        return null
    }

    fun oneTapLogin() {
        val profile = _uiState.value.savedProfile ?: return
        viewModelScope.launch {
            firestoreRepo.upsertUserProfile(
                fullName = profile.fullName,
                whatsappNumber = profile.whatsappNumber,
                email = profile.email.ifBlank { _uiState.value.googleEmail }
            )
        }
        _uiState.update { it.copy(isLoggedIn = true) }
    }

    fun logout(forgetSavedProfile: Boolean = false) {
        if (forgetSavedProfile) {
            viewModelScope.launch { prefsRepo.clearStudentProfile() }
        }
        _uiState.update {
            it.copy(
                isLoggedIn = false,
                flowStage = RequestFlowStage.FORM,
                activeTab = MainTab.PEDIDO
            )
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openOrderInChatPanel(orderNumber: String, orderOwnerId: String) {
        activeChatTarget.value = orderNumber to orderOwnerId
        _uiState.update {
            it.copy(
                activeTab = MainTab.ADMIN,
                adminState = it.adminState.copy(
                    selectedChatOrderId = orderNumber,
                    errorMessage = null
                )
            )
        }
    }

    fun selectChatOrder(order: FirestoreWorkOrder) {
        val currentlySelected = _uiState.value.adminState.selectedChatOrderId
        if (currentlySelected == order.orderNumber) {
            activeChatTarget.value = null
            _uiState.update {
                it.copy(adminState = it.adminState.copy(selectedChatOrderId = null))
            }
        } else {
            activeChatTarget.value = order.orderNumber to order.userId
            _uiState.update {
                it.copy(adminState = it.adminState.copy(selectedChatOrderId = order.orderNumber))
            }
        }
    }

    fun setQueueSortMode(mode: OrderQueueSortMode) {
        _uiState.update {
            it.copy(adminState = it.adminState.copy(sortMode = mode))
        }
    }

    fun updateQueueSearchQuery(query: String) {
        _uiState.update {
            it.copy(adminState = it.adminState.copy(searchQuery = query))
        }
    }

    fun updateChatDraft(text: String) {
        _uiState.update {
            it.copy(adminState = it.adminState.copy(chatDraft = text.take(1000), errorMessage = null))
        }
    }

    fun sendChatMessage(order: FirestoreWorkOrder, messageType: String = "CHAT", overrideText: String? = null) {
        val draft = (overrideText ?: _uiState.value.adminState.chatDraft).trim()
        if (draft.isBlank()) return
        val senderName = if (isAdmin) {
            "Administração Conecteam"
        } else {
            _uiState.value.savedProfile?.fullName?.ifBlank { _uiState.value.googleDisplayName } ?: "Aluno"
        }

        _uiState.update {
            it.copy(adminState = it.adminState.copy(isSendingChat = true, errorMessage = null))
        }
        viewModelScope.launch {
            val result = firestoreRepo.sendOrderChatMessage(
                orderId = order.orderNumber,
                orderOwnerId = order.userId,
                senderName = senderName,
                isAdmin = isAdmin,
                text = draft,
                messageType = messageType
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            isSendingChat = false,
                            chatDraft = if (overrideText == null) "" else it.adminState.chatDraft
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            isSendingChat = false,
                            errorMessage = err.message ?: "Não foi possível enviar a mensagem."
                        )
                    )
                }
            }
        }
    }

    fun releasePdfForOrder(order: FirestoreWorkOrder, manualReleaseCode: String = "") {
        if (!isAdmin) {
            _uiState.update {
                it.copy(adminState = it.adminState.copy(errorMessage = "Apenas a administração Conecteam pode liberar PDFs."))
            }
            return
        }

        val state = _uiState.value
        _uiState.update {
            it.copy(
                adminState = it.adminState.copy(
                    busyOrderId = order.orderNumber,
                    errorMessage = null,
                    infoMessage = null
                )
            )
        }

        viewModelScope.launch {
            var resolvedCode = manualReleaseCode.trim().uppercase().replace("-", "").replace(" ", "")
            if (resolvedCode.isBlank() && state.adminState.privateKeyPemInput.isNotBlank()) {
                val decrypted = withContext(Dispatchers.Default) {
                    CryptoEngine.decryptOrderCodeWithRsaOaep(
                        orderCodeToken = order.orderCodeToken,
                        privateKeyPem = state.adminState.privateKeyPemInput
                    )
                }
                decrypted.onSuccess { res ->
                    resolvedCode = res.releaseCode
                }
            }

            val adminName = state.googleDisplayName.ifBlank { "Administração Conecteam" }
            val result = firestoreRepo.releaseOrderPdf(
                orderId = order.orderNumber,
                orderOwnerId = order.userId,
                adminName = adminName,
                releaseCode = resolvedCode
            )

            result.onSuccess {
                activeChatTarget.value = order.orderNumber to order.userId
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            busyOrderId = null,
                            selectedChatOrderId = order.orderNumber,
                            generatedReleaseCode = resolvedCode,
                            decryptedOrderNumber = order.orderNumber,
                            infoMessage = if (resolvedCode.isNotBlank()) {
                                "PDF ${order.orderNumber} liberado com código $resolvedCode."
                            } else {
                                "PDF ${order.orderNumber} marcado como LIBERADO na fila."
                            }
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            busyOrderId = null,
                            errorMessage = err.message ?: "Falha ao liberar PDF."
                        )
                    )
                }
            }
        }
    }

    fun blockPdfForOrder(order: FirestoreWorkOrder, reason: String = "Bloqueado pela administração. Valide o pagamento no chat.") {
        if (!isAdmin) {
            _uiState.update {
                it.copy(adminState = it.adminState.copy(errorMessage = "Apenas a administração Conecteam pode bloquear PDFs."))
            }
            return
        }
        _uiState.update {
            it.copy(
                adminState = it.adminState.copy(
                    busyOrderId = order.orderNumber,
                    errorMessage = null,
                    infoMessage = null
                )
            )
        }
        viewModelScope.launch {
            val adminName = _uiState.value.googleDisplayName.ifBlank { "Administração Conecteam" }
            val result = firestoreRepo.blockOrderPdf(
                orderId = order.orderNumber,
                orderOwnerId = order.userId,
                adminName = adminName,
                adminNote = reason
            )
            result.onSuccess {
                activeChatTarget.value = order.orderNumber to order.userId
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            busyOrderId = null,
                            selectedChatOrderId = order.orderNumber,
                            infoMessage = "PDF ${order.orderNumber} bloqueado com sucesso."
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            busyOrderId = null,
                            errorMessage = err.message ?: "Falha ao bloquear PDF."
                        )
                    )
                }
            }
        }
    }

    fun openLiberatedCloudOrder(order: FirestoreWorkOrder) {
        if (order.resolvedStatus() == PdfReleaseStatus.BLOQUEADO) {
            _uiState.update {
                it.copy(
                    adminState = it.adminState.copy(
                        errorMessage = "O PDF ${order.orderNumber} está bloqueado pela administração."
                    )
                )
            }
            return
        }
        val saved = _uiState.value.savedOrders.firstOrNull { it.orderNumber == order.orderNumber }
        if (saved != null) {
            selectSavedProtectedOrder(saved)
        }
        if (order.releaseCode.isNotBlank()) {
            updateReleaseCodeInput(order.releaseCode)
        }
        _uiState.update { it.copy(activeTab = MainTab.LIBERAR) }
        if (saved != null && order.releaseCode.isNotBlank()) {
            unlockProtectedWork()
        }
    }

    fun backToForm() {
        adTimerJob?.cancel()
        _uiState.update {
            it.copy(
                flowStage = RequestFlowStage.FORM,
                generationProgress = GenerationProgress()
            )
        }
    }

    fun submitWorkRequest(
        studentName: String,
        schoolClass: SchoolClass,
        educationTrack: EducationTrack,
        courseSpecialty: String,
        subject: Subject,
        customSubjectName: String,
        topic: String,
        teacherFocus: String,
        teacherName: String,
        level: WorkLevel,
        customization: CoverAndPageCustomization
    ) {
        val request = WorkRequest(
            studentName = studentName.trim(),
            schoolClass = schoolClass,
            educationTrack = educationTrack,
            courseSpecialty = courseSpecialty.trim(),
            subject = subject,
            customSubjectName = customSubjectName.trim(),
            topic = topic.trim(),
            teacherFocus = teacherFocus.trim(),
            teacherName = teacherName.trim(),
            level = level,
            customization = customization
        )

        _uiState.update {
            it.copy(
                activeTab = MainTab.PEDIDO,
                flowStage = RequestFlowStage.INTERSTITIAL_AD,
                adElapsedSeconds = 0,
                currentWork = null,
                proofAttachment = null,
                proofError = null,
                studentProofVerification = null,
                studentProofVerificationError = null,
                inlineReleaseCode = "",
                inlineUnlockError = null,
                generationProgress = GenerationProgress(
                    isGenerating = true,
                    stepTitle = "1.º Passo: A estruturar plano académico (JSON)...",
                    progressFraction = 0.12f
                )
            )
        }

        startInterstitialTimer()

        viewModelScope.launch {
            try {
                val plan = aiRepo.generatePlan(request)
                _uiState.update {
                    it.copy(
                        generationProgress = GenerationProgress(
                            isGenerating = true,
                            stepTitle = "2.º Passo: A redigir introdução (${request.schoolClass.label})...",
                            progressFraction = 0.25f
                        )
                    )
                }

                val introParagraphs = aiRepo.writeIntroduction(request, plan)
                val writtenSections = mutableListOf<com.example.model.WrittenSection>()
                val totalSections = plan.seccoes.size.coerceAtLeast(1)

                plan.seccoes.forEachIndexed { idx, section ->
                    _uiState.update {
                        it.copy(
                            generationProgress = GenerationProgress(
                                isGenerating = true,
                                stepTitle = "2.º Passo: A escrever secção ${idx + 1} de $totalSections — ${section.title}",
                                progressFraction = 0.25f + (0.45f * (idx + 1) / totalSections)
                            )
                        )
                    }
                    writtenSections += aiRepo.writeSection(request, plan, section)
                }

                _uiState.update {
                    it.copy(
                        generationProgress = GenerationProgress(
                            isGenerating = true,
                            stepTitle = "2.º Passo: A redigir conclusão e referências ABNT...",
                            progressFraction = 0.78f
                        )
                    )
                }
                val conclusionParagraphs = aiRepo.writeConclusion(request, plan)

                _uiState.update {
                    it.copy(
                        generationProgress = GenerationProgress(
                            isGenerating = true,
                            stepTitle = "3.º Passo: A gerar PDF A4 ABNT e cifrar (AES-256-GCM + RSA-OAEP)...",
                            progressFraction = 0.90f
                        )
                    )
                }

                val orderNumber = CryptoEngine.generateOrderNumber()
                val pdfResult = withContext(Dispatchers.Default) {
                    pdfGenerator.generatePdf(
                        request = request,
                        plan = plan,
                        introducaoParagraphs = introParagraphs,
                        seccoesEscritas = writtenSections,
                        conclusaoParagraphs = conclusionParagraphs,
                        orderNumber = orderNumber
                    )
                }

                val publicKeyPem = _uiState.value.activePublicKeyPem
                val protectedResult = withContext(Dispatchers.Default) {
                    CryptoEngine.protectPdf(
                        pdfBytes = pdfResult.pdfBytes,
                        orderNumber = orderNumber,
                        publicKeyPem = publicKeyPem
                    ).getOrThrow()
                }

                val safeFileName = "Conecteam_${orderNumber}.txt"
                prefsRepo.saveProtectedOrderFile(
                    orderNumber = orderNumber,
                    title = plan.titulo,
                    subject = request.effectiveSubject,
                    schoolClassLabel = request.schoolClass.label,
                    totalPages = pdfResult.totalPages,
                    priceKz = request.level.priceKz,
                    orderCodeToken = protectedResult.orderCodeToken,
                    protectedFileContent = protectedResult.protectedFileContent,
                    fileName = safeFileName
                )

                val studentWhatsapp = _uiState.value.savedProfile?.whatsappNumber.orEmpty()
                firestoreRepo.createWorkOrder(
                    orderNumber = orderNumber,
                    request = request,
                    title = plan.titulo,
                    studentWhatsapp = studentWhatsapp,
                    totalPages = pdfResult.totalPages,
                    orderCodeToken = protectedResult.orderCodeToken
                )

                val work = AcademicWork(
                    orderNumber = orderNumber,
                    request = request,
                    plan = plan,
                    introducaoParagraphs = introParagraphs,
                    seccoesEscritas = writtenSections,
                    conclusaoParagraphs = conclusionParagraphs,
                    totalPages = pdfResult.totalPages,
                    sectionPageMap = pdfResult.sectionPageMap,
                    protectedFileContent = protectedResult.protectedFileContent,
                    protectedFileName = safeFileName,
                    orderCodeToken = protectedResult.orderCodeToken
                )

                _uiState.update {
                    it.copy(
                        currentWork = work,
                        generationProgress = GenerationProgress(
                            isGenerating = false,
                            stepTitle = "Trabalho concluído e enviado para a fila Conecteam!",
                            progressFraction = 1f
                        )
                    )
                }

                if (_uiState.value.adElapsedSeconds >= ConecteamConfig.adsense.interstitialMaxSeconds) {
                    closeInterstitialAd()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        generationProgress = GenerationProgress(
                            isGenerating = false,
                            stepTitle = "Erro na geração",
                            progressFraction = 0f,
                            errorMessage = e.localizedMessage ?: "Falha inesperada ao gerar o trabalho."
                        )
                    )
                }
            }
        }
    }

    private fun startInterstitialTimer() {
        adTimerJob?.cancel()
        adTimerJob = viewModelScope.launch {
            for (sec in 1..ConecteamConfig.adsense.interstitialMaxSeconds) {
                delay(1000L)
                _uiState.update { it.copy(adElapsedSeconds = sec) }
                if (sec >= ConecteamConfig.adsense.interstitialMaxSeconds &&
                    _uiState.value.currentWork != null &&
                    !_uiState.value.generationProgress.isGenerating
                ) {
                    closeInterstitialAd()
                    break
                }
            }
        }
    }

    fun closeInterstitialAd() {
        val state = _uiState.value
        if (state.currentWork != null &&
            state.adElapsedSeconds >= ConecteamConfig.adsense.interstitialMinSeconds
        ) {
            adTimerJob?.cancel()
            _uiState.update { it.copy(flowStage = RequestFlowStage.PREVIEW_PAYMENT) }
        }
    }

    fun attachPaymentProof(uri: Uri) {
        val resolver = app.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        var displayName = "comprovativo"
        var size = 0L

        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }

        val allowedMimes = setOf("application/pdf", "image/jpeg", "image/jpg", "image/png")
        val lowerName = displayName.lowercase()
        val isAllowedExt = lowerName.endsWith(".pdf") || lowerName.endsWith(".jpg") ||
            lowerName.endsWith(".jpeg") || lowerName.endsWith(".png")

        if (mime !in allowedMimes && !isAllowedExt) {
            _uiState.update {
                it.copy(proofError = "Formato não suportado. Envie apenas PDF, JPG ou PNG.")
            }
            return
        }

        if (size > ConecteamConfig.MAX_PROOF_SIZE_BYTES) {
            _uiState.update {
                it.copy(proofError = "O ficheiro excede o limite de 5 MB.")
            }
            return
        }

        _uiState.update {
            it.copy(
                proofAttachment = ProofAttachment(
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = mime.ifBlank { "application/octet-stream" },
                    sizeBytes = size
                ),
                proofError = null,
                studentProofVerification = null,
                studentProofVerificationError = null
            )
        }
    }

    fun selectPaymentMethod(methodId: String) {
        _uiState.update { it.copy(selectedPaymentMethodId = methodId) }
    }

    fun clearProofAttachment() {
        _uiState.update {
            it.copy(
                proofAttachment = null,
                proofError = null,
                studentProofVerification = null,
                studentProofVerificationError = null
            )
        }
    }

    fun verifyStudentProof() {
        val state = _uiState.value
        val proof = state.proofAttachment ?: return
        val work = state.currentWork
        _uiState.update {
            it.copy(
                isVerifyingStudentProof = true,
                studentProofVerification = null,
                studentProofVerificationError = null
            )
        }
        viewModelScope.launch {
            try {
                val result = proofVerifier.verifyProof(
                    uri = Uri.parse(proof.uriString),
                    mimeType = proof.mimeType,
                    expectedAmountKz = work?.request?.level?.priceKz,
                    orderNumber = work?.orderNumber
                )
                if (work != null) {
                    val summaryText = "${if (result.pareceValido) "Compatível" else "Conferir"} · " +
                        "${result.valorDetetado} · ${result.metodoDetetado} · Ref: ${result.referenciaTransacao}"
                    firestoreRepo.updateOrderProofSummary(
                        orderId = work.orderNumber,
                        proofSummary = summaryText
                    )
                }
                _uiState.update {
                    it.copy(
                        isVerifyingStudentProof = false,
                        studentProofVerification = result
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isVerifyingStudentProof = false,
                        studentProofVerificationError = e.localizedMessage ?: "Não foi possível ler o comprovativo."
                    )
                }
            }
        }
    }

    fun updateInlineReleaseCode(code: String) {
        _uiState.update {
            it.copy(
                inlineReleaseCode = code.uppercase().take(24),
                inlineUnlockError = null
            )
        }
    }

    private fun isOrderBlockedInCloud(orderNumber: String): Boolean {
        val cloudState = cloudOrdersState.value
        if (cloudState is CloudUiState.Success) {
            val match = cloudState.data.firstOrNull { it.orderNumber == orderNumber }
            return match?.resolvedStatus() == PdfReleaseStatus.BLOQUEADO
        }
        return false
    }

    fun unlockCurrentWorkInline() {
        val state = _uiState.value
        val work = state.currentWork ?: return
        if (isOrderBlockedInCloud(work.orderNumber)) {
            _uiState.update {
                it.copy(inlineUnlockError = "Este PDF foi bloqueado pela administração Conecteam. Contacte o Chat Interno.")
            }
            return
        }
        val cleanCode = state.inlineReleaseCode
        if (cleanCode.isBlank()) {
            _uiState.update { it.copy(inlineUnlockError = "Cole o código de 16 caracteres recebido.") }
            return
        }
        _uiState.update { it.copy(isInlineUnlocking = true, inlineUnlockError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                CryptoEngine.decryptProtectedFile(
                    protectedFileContent = work.protectedFileContent,
                    releaseCode = cleanCode
                )
            }
            result.onSuccess { decrypted ->
                _uiState.update {
                    it.copy(
                        isInlineUnlocking = false,
                        inlineUnlockError = null,
                        activeTab = MainTab.LIBERAR,
                        unlockState = it.unlockState.copy(
                            selectedFileName = work.protectedFileName,
                            selectedFileContent = work.protectedFileContent,
                            releaseCodeInput = cleanCode,
                            unlockedOrderNumber = decrypted.orderNumber,
                            unlockedPdfBytes = decrypted.pdfBytes,
                            errorMessage = null
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInlineUnlocking = false,
                        inlineUnlockError = err.message ?: "Código incorreto."
                    )
                }
            }
        }
    }

    fun verifyAdminProof(uri: Uri) {
        val resolver = app.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        var displayName = "comprovativo"
        var size = 0L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        if (size > ConecteamConfig.MAX_PROOF_SIZE_BYTES) {
            _uiState.update {
                it.copy(adminState = it.adminState.copy(proofVerificationError = "Ficheiro excede 5 MB."))
            }
            return
        }
        _uiState.update {
            it.copy(
                adminState = it.adminState.copy(
                    proofFileName = displayName,
                    isVerifyingProof = true,
                    proofVerification = null,
                    proofVerificationError = null
                )
            )
        }
        viewModelScope.launch {
            try {
                val result = proofVerifier.verifyProof(uri = uri, mimeType = mime)
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            isVerifyingProof = false,
                            proofVerification = result
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            isVerifyingProof = false,
                            proofVerificationError = e.localizedMessage ?: "Erro ao analisar comprovativo."
                        )
                    )
                }
            }
        }
    }

    fun selectSavedProtectedOrder(order: SavedProtectedOrder) {
        val content = runCatching { File(order.protectedFilePath).readText(Charsets.UTF_8) }.getOrNull()
        if (content.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    unlockState = it.unlockState.copy(
                        errorMessage = "Ficheiro protegido não encontrado no aparelho. Selecione o .txt manualmente."
                    )
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                unlockState = it.unlockState.copy(
                    selectedFileName = "Conecteam_${order.orderNumber}.txt",
                    selectedFileContent = content,
                    unlockedPdfBytes = null,
                    errorMessage = null
                )
            )
        }
    }

    fun loadProtectedTxtUri(uri: Uri) {
        var fileName = "trabalho_protegido.txt"
        app.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) fileName = c.getString(idx) ?: fileName
        }

        val text = runCatching {
            app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()

        if (text.isNullOrBlank()) {
            _uiState.update {
                it.copy(unlockState = it.unlockState.copy(errorMessage = "Não foi possível ler o ficheiro selecionado."))
            }
            return
        }

        _uiState.update {
            it.copy(
                unlockState = it.unlockState.copy(
                    selectedFileName = fileName,
                    selectedFileContent = text,
                    unlockedPdfBytes = null,
                    errorMessage = null
                )
            )
        }
    }

    fun updateReleaseCodeInput(code: String) {
        _uiState.update {
            it.copy(
                unlockState = it.unlockState.copy(
                    releaseCodeInput = code.uppercase().take(24),
                    errorMessage = null
                )
            )
        }
    }

    fun unlockProtectedWork() {
        val current = _uiState.value.unlockState
        if (current.selectedFileContent.isBlank()) {
            _uiState.update {
                it.copy(unlockState = it.unlockState.copy(errorMessage = "Selecione primeiro o ficheiro protegido (.txt)."))
            }
            return
        }
        _uiState.update { it.copy(unlockState = it.unlockState.copy(isUnlocking = true, errorMessage = null)) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                CryptoEngine.decryptProtectedFile(
                    protectedFileContent = current.selectedFileContent,
                    releaseCode = current.releaseCodeInput
                )
            }
            result.onSuccess { decrypted ->
                if (isOrderBlockedInCloud(decrypted.orderNumber)) {
                    _uiState.update {
                        it.copy(
                            unlockState = it.unlockState.copy(
                                isUnlocking = false,
                                unlockedPdfBytes = null,
                                errorMessage = "O PDF ${decrypted.orderNumber} está bloqueado pela administração Conecteam."
                            )
                        )
                    }
                    return@onSuccess
                }
                _uiState.update {
                    it.copy(
                        unlockState = it.unlockState.copy(
                            isUnlocking = false,
                            unlockedOrderNumber = decrypted.orderNumber,
                            unlockedPdfBytes = decrypted.pdfBytes,
                            errorMessage = null
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        unlockState = it.unlockState.copy(
                            isUnlocking = false,
                            unlockedPdfBytes = null,
                            errorMessage = err.message ?: "Código de libertação incorreto ou ficheiro inválido."
                        )
                    )
                }
            }
        }
    }

    fun updateAdminOrderCode(input: String) {
        _uiState.update {
            it.copy(adminState = it.adminState.copy(orderCodeInput = input, errorMessage = null, infoMessage = null))
        }
    }

    fun updateAdminPrivateKey(input: String) {
        _uiState.update {
            it.copy(adminState = it.adminState.copy(privateKeyPemInput = input, errorMessage = null, infoMessage = null))
        }
    }

    fun decryptOrderCodeForAdmin() {
        val admin = _uiState.value.adminState
        if (admin.orderCodeInput.isBlank() || admin.privateKeyPemInput.isBlank()) {
            _uiState.update {
                it.copy(adminState = it.adminState.copy(errorMessage = "Cole o Código do Pedido e a Chave Privada RSA."))
            }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                CryptoEngine.decryptOrderCodeWithRsaOaep(
                    orderCodeToken = admin.orderCodeInput,
                    privateKeyPem = admin.privateKeyPemInput
                )
            }
            result.onSuccess { decrypted ->
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            generatedReleaseCode = decrypted.releaseCode,
                            decryptedOrderNumber = decrypted.orderNumber,
                            errorMessage = null,
                            infoMessage = "Código de libertação gerado para ${decrypted.orderNumber}."
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        adminState = it.adminState.copy(
                            generatedReleaseCode = "",
                            errorMessage = "Falha ao decifrar com RSA-OAEP: ${err.message ?: "verifique a chave privada"}."
                        )
                    )
                }
            }
        }
    }

    fun generateAndActivateTestKeyPair() {
        viewModelScope.launch {
            val (pubPem, privPem) = withContext(Dispatchers.Default) {
                CryptoEngine.generateRsaKeyPairPem()
            }
            prefsRepo.saveCustomPublicKeyPem(pubPem)
            _uiState.update {
                it.copy(
                    activePublicKeyPem = pubPem,
                    adminState = it.adminState.copy(
                        privateKeyPemInput = privPem,
                        generatedPublicKeyPreview = pubPem,
                        errorMessage = null,
                        infoMessage = "Novo par RSA-2048 gerado e chave pública ativada neste aparelho."
                    )
                )
            }
        }
    }

    fun restoreDefaultPublicKey() {
        viewModelScope.launch {
            prefsRepo.saveCustomPublicKeyPem(null)
            _uiState.update {
                it.copy(
                    activePublicKeyPem = ConecteamConfig.DEFAULT_PUBLIC_KEY_PEM,
                    adminState = it.adminState.copy(
                        generatedPublicKeyPreview = "",
                        infoMessage = "Chave pública padrão da Conecteam restaurada."
                    )
                )
            }
        }
    }

    private companion object {
        const val TAG = "ConecteamVM"
    }
}
