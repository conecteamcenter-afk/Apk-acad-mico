package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.config.ConecteamConfig
import com.example.model.ProofVerificationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val PROOF_TAG = "ProofVerifier"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

class GeminiProofVerifier(private val context: Context) {

    private val proofSchema = Schema.obj(
        properties = mapOf(
            "parece_valido" to Schema.boolean(description = "true se o comprovativo mostrar pagamento legível com valor, destino e estado concluído compatíveis"),
            "valor_detetado" to Schema.string(description = "Valor monetário visível no comprovativo, ex.: 1.000,00 Kz ou Não visível"),
            "destino_detetado" to Schema.string(description = "Número/conta destinatária visível, ex.: 945027212 ou 951449579"),
            "metodo_detetado" to Schema.string(description = "Canal/método identificado, ex.: Multicaixa Express, Unitel Money, Afrimoney, PayPal"),
            "referencia_transacao" to Schema.string(description = "ID ou referência da transação visível"),
            "estado_transacao" to Schema.string(description = "Estado da operação, ex.: Concluída, Efetuada, Pendente ou Não claro"),
            "resumo" to Schema.string(description = "Parecer curto e claro em português de Angola (1 a 2 frases)")
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = proofSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun verifyProof(
        uri: Uri,
        mimeType: String,
        expectedAmountKz: Int? = null,
        orderNumber: String? = null
    ): ProofVerificationResult {
        val bitmap = withContext(Dispatchers.IO) {
            loadProofBitmap(uri, mimeType)
        } ?: error("Não foi possível ler a imagem ou PDF do comprovativo.")

        try {
            val expectedAccounts = ConecteamConfig.paymentMethods
                .joinToString(", ") { "${it.name}: ${it.accountOrNumber}" }
            val expectedAmountText = expectedAmountKz?.let { "$it ${ConecteamConfig.prices.currencySymbol}" }
                ?: "${ConecteamConfig.prices.resumoCurtoKz} / ${ConecteamConfig.prices.padraoKz} / ${ConecteamConfig.prices.detalhadoKz} ${ConecteamConfig.prices.currencySymbol}"

            val promptContent = content {
                image(bitmap)
                text(
                    """
                    Analisa este comprovativo de pagamento em Angola para a Conecteam School.
                    Contas oficiais esperadas: $expectedAccounts.
                    Valor esperado: $expectedAmountText.
                    ${if (!orderNumber.isNullOrBlank()) "Pedido associado: $orderNumber." else ""}
                    Extrai exatamente o que está visível no documento sem inventar dados. Se algo não estiver legível, indica "Não visível".
                    """.trimIndent()
                )
            }

            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                error("O modelo devolveu uma resposta vazia ao verificar o comprovativo.")
            }

            val obj = JSONObject(jsonText)
            return ProofVerificationResult(
                pareceValido = obj.optBoolean("parece_valido", false),
                valorDetetado = obj.optString("valor_detetado", "Não visível"),
                destinoDetetado = obj.optString("destino_detetado", "Não visível"),
                metodoDetetado = obj.optString("metodo_detetado", "Não identificado"),
                referenciaTransacao = obj.optString("referencia_transacao", "Não visível"),
                estadoTransacao = obj.optString("estado_transacao", "Não claro"),
                resumo = obj.optString("resumo", "Verificação concluída.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(PROOF_TAG, "Proof verification failed", e)
            throw e
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(PROOF_TAG, "Primary proof verifier timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(PROOF_TAG, "Primary proof verifier transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "quota", "rate limit").any { it in msg }
        }
        return false
    }

    private fun loadProofBitmap(uri: Uri, mimeType: String): Bitmap? {
        val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
            uri.toString().lowercase().endsWith(".pdf")
        if (isPdf) {
            val tempPdf = File(context.cacheDir, "verify_proof_temp.pdf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempPdf.outputStream().use { output -> input.copyTo(output) }
            } ?: return null

            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            return try {
                pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) return null
                renderer.openPage(0).use { page ->
                    val scale = (1200f / page.width.coerceAtLeast(1)).coerceIn(1f, 2f)
                    val w = (page.width * scale).toInt()
                    val h = (page.height * scale).toInt()
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(Color.WHITE)
                        page.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
                tempPdf.delete()
            }
        }

        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val maxDim = 1280
        return if (raw.width > maxDim || raw.height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
            val scaled = Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== raw) raw.recycle()
            scaled
        } else {
            raw
        }
    }
}
