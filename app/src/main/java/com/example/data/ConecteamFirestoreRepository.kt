package com.example.data

import android.content.Context
import com.example.R
import com.example.model.FirestoreWorkOrder
import com.example.model.OrderChatMessage
import com.example.model.PdfReleaseStatus
import com.example.model.WorkRequest
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ConecteamFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        private val ADMIN_EMAILS = setOf(
            "joelgomeselduque@gmail.com",
            "conecteamcenter@gmail.com"
        )

        fun isAdminUser(auth: FirebaseAuth = Firebase.auth): Boolean {
            val user = auth.currentUser ?: return false
            val email = user.email?.lowercase()?.trim() ?: return false
            return user.isEmailVerified && email in ADMIN_EMAILS
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sessão Google obrigatória antes de aceder à nuvem.")
    }

    fun observeOrders(currentUserId: String, isAdmin: Boolean): Flow<List<FirestoreWorkOrder>> = flow {
        val uid = currentUserId.ifBlank { requireUserId() }
        val path = "orders"
        val query: Query = if (isAdmin) {
            db.collection(path).orderBy("createdAt", Query.Direction.ASCENDING)
        } else {
            db.collection(path).whereEqualTo("userId", uid)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreWorkOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrderMessages(
        orderId: String,
        orderOwnerId: String,
        isAdmin: Boolean
    ): Flow<List<OrderChatMessage>> = flow {
        val uid = requireUserId()
        val path = "orders/$orderId/messages"
        val query: Query = if (isAdmin) {
            db.collection("orders").document(orderId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
        } else {
            db.collection("orders").document(orderId).collection("messages")
                .whereEqualTo("orderOwnerId", orderOwnerId)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        fullName: String,
        whatsappNumber: String,
        email: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            val cleanName = fullName.trim().take(120)
            val cleanWhatsapp = whatsappNumber.trim().take(30)
            val cleanEmail = email.trim().take(160)

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "whatsappNumber" to cleanWhatsapp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanEmail.isNotBlank()) {
                    updates["email"] = cleanEmail
                }
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "whatsappNumber" to cleanWhatsapp,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanEmail.isNotBlank()) {
                    payload["email"] = cleanEmail
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createWorkOrder(
        orderNumber: String,
        request: WorkRequest,
        title: String,
        studentWhatsapp: String,
        totalPages: Int,
        orderCodeToken: String
    ): Result<Unit> {
        var docPath = "orders/$orderNumber"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("orders").document(orderNumber)
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "studentName" to request.studentName.trim().take(120),
                "studentWhatsapp" to studentWhatsapp.trim().ifBlank { "+244 900000000" }.take(30),
                "orderNumber" to orderNumber.take(32),
                "topic" to request.topic.trim().take(240),
                "title" to title.trim().take(240),
                "subject" to request.effectiveSubject.trim().take(100),
                "schoolClass" to request.schoolClass.label.take(40),
                "courseTrack" to request.effectiveCourseDescription.trim().take(120),
                "levelLabel" to request.level.label.take(40),
                "totalPages" to totalPages.coerceIn(1, 100),
                "priceKz" to request.level.priceKz.coerceIn(0, 1_000_000),
                "orderCodeToken" to orderCodeToken.take(2000),
                "pdfStatus" to PdfReleaseStatus.PENDENTE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderProofSummary(
        orderId: String,
        proofSummary: String
    ): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "proofSummary" to proofSummary.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun releaseOrderPdf(
        orderId: String,
        orderOwnerId: String,
        adminName: String,
        releaseCode: String,
        adminNote: String = "Pagamento validado · PDF liberado pela administração."
    ): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            val uid = requireUserId()
            val cleanCode = releaseCode.trim().uppercase().take(32)
            val updates = mutableMapOf<String, Any>(
                "pdfStatus" to PdfReleaseStatus.LIBERADO.name,
                "adminNote" to adminNote.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanCode.isNotBlank()) {
                updates["releaseCode"] = cleanCode
            }
            db.collection("orders").document(orderId).update(updates).await()

            val chatText = if (cleanCode.isNotBlank()) {
                "PDF LIBERADO para $orderId. Código de libertação: $cleanCode"
            } else {
                "PDF LIBERADO para $orderId pela administração Conecteam."
            }
            sendMessageInternal(
                orderId = orderId,
                orderOwnerId = orderOwnerId,
                senderId = uid,
                senderName = adminName.ifBlank { "Administração Conecteam" },
                senderRole = "ADMIN",
                text = chatText,
                messageType = "LIBERACAO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun blockOrderPdf(
        orderId: String,
        orderOwnerId: String,
        adminName: String,
        adminNote: String = "PDF bloqueado pela administração. Verifique o pagamento ou contacte o suporte."
    ): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            val uid = requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "pdfStatus" to PdfReleaseStatus.BLOQUEADO.name,
                    "releaseCode" to "",
                    "adminNote" to adminNote.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            sendMessageInternal(
                orderId = orderId,
                orderOwnerId = orderOwnerId,
                senderId = uid,
                senderName = adminName.ifBlank { "Administração Conecteam" },
                senderRole = "ADMIN",
                text = "PDF BLOQUEADO para $orderId. Motivo: ${adminNote.trim().take(300)}",
                messageType = "BLOQUEIO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendOrderChatMessage(
        orderId: String,
        orderOwnerId: String,
        senderName: String,
        isAdmin: Boolean,
        text: String,
        messageType: String = "CHAT"
    ): Result<Unit> {
        val docPath = "orders/$orderId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Escreva uma mensagem antes de enviar." }
            sendMessageInternal(
                orderId = orderId,
                orderOwnerId = orderOwnerId,
                senderId = uid,
                senderName = senderName.trim().ifBlank { if (isAdmin) "Admin Conecteam" else "Aluno" }.take(100),
                senderRole = if (isAdmin) "ADMIN" else "ALUNO",
                text = cleanText,
                messageType = if (isAdmin) messageType else if (messageType == "COMPROVATIVO") "COMPROVATIVO" else "CHAT"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun sendMessageInternal(
        orderId: String,
        orderOwnerId: String,
        senderId: String,
        senderName: String,
        senderRole: String,
        text: String,
        messageType: String
    ) {
        val msgRef = db.collection("orders").document(orderId).collection("messages").document()
        val payload = mapOf(
            "orderOwnerId" to orderOwnerId,
            "senderId" to senderId,
            "senderName" to senderName.take(100),
            "senderRole" to senderRole,
            "text" to text.take(1000),
            "messageType" to messageType,
            "createdAt" to FieldValue.serverTimestamp()
        )
        msgRef.set(payload).await()
    }
}
