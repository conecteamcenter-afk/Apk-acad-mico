package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PdfReleaseStatus(val label: String) {
    PENDENTE("Pendente"),
    LIBERADO("PDF Liberado"),
    BLOQUEADO("PDF Bloqueado")
}

@Keep
@IgnoreExtraProperties
data class FirestoreWorkOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val studentWhatsapp: String = "",
    val orderNumber: String = "",
    val topic: String = "",
    val title: String = "",
    val subject: String = "",
    val schoolClass: String = "",
    val courseTrack: String = "",
    val levelLabel: String = "",
    val totalPages: Long = 0L,
    val priceKz: Long = 0L,
    val orderCodeToken: String = "",
    val pdfStatus: String = PdfReleaseStatus.PENDENTE.name,
    val releaseCode: String = "",
    val proofSummary: String = "",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): PdfReleaseStatus =
        enumValues<PdfReleaseStatus>().firstOrNull { it.name == pdfStatus } ?: PdfReleaseStatus.PENDENTE
}

@Keep
@IgnoreExtraProperties
data class OrderChatMessage(
    @DocumentId val id: String = "",
    val orderOwnerId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "ALUNO",
    val text: String = "",
    val messageType: String = "CHAT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}
