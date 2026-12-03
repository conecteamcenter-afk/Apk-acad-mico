package com.example.security

import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/**
 * Motor criptográfico anti-fraude da Conecteam School:
 * - Cifra o PDF A4 com AES-256-GCM usando uma chave derivada (PBKDF2-SHA256) de um código aleatório de 16 caracteres.
 * - Cifra o código de 16 caracteres com RSA-OAEP (SHA-256) usando a chave pública da Conecteam.
 * - Gera o ficheiro protegido (.txt) e o Código do Pedido para validação no WhatsApp.
 */
object CryptoEngine {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val RELEASE_CODE_LENGTH = 16
    private const val PBKDF2_ITERATIONS = 100_000
    private const val AES_KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val FILE_HEADER = "CONECTEAM_SCHOOL_PROTECTED_V1"

    private val secureRandom = SecureRandom()

    data class ProtectedPdfResult(
        val protectedFileContent: String,
        val orderCodeToken: String
    )

    data class DecryptedPdfResult(
        val orderNumber: String,
        val pdfBytes: ByteArray
    )

    data class DecryptedOrderCode(
        val orderNumber: String,
        val releaseCode: String
    )

    fun generateOrderNumber(): String {
        val digits = (100000..999999).random(kotlin.random.Random(secureRandom.nextLong()))
        return "CS-$digits"
    }

    fun generateReleaseCode(): String {
        val sb = StringBuilder(RELEASE_CODE_LENGTH)
        repeat(RELEASE_CODE_LENGTH) {
            sb.append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun generateRsaKeyPairPem(): Pair<String, String> {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, secureRandom)
        val pair = kpg.generateKeyPair()
        val pubB64 = encodeBase64(pair.public.encoded).chunked(64).joinToString("\n")
        val privB64 = encodeBase64(pair.private.encoded).chunked(64).joinToString("\n")
        val pubPem = "-----BEGIN PUBLIC KEY-----\n$pubB64\n-----END PUBLIC KEY-----"
        val privPem = "-----BEGIN PRIVATE KEY-----\n$privB64\n-----END PRIVATE KEY-----"
        return pubPem to privPem
    }

    fun protectPdf(
        pdfBytes: ByteArray,
        orderNumber: String,
        publicKeyPem: String
    ): Result<ProtectedPdfResult> = runCatching {
        val releaseCode = generateReleaseCode()
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }

        val aesKey = deriveAesKey(releaseCode, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encryptedPdf = cipher.doFinal(pdfBytes)

        val saltB64 = encodeBase64(salt)
        val ivB64 = encodeBase64(iv)
        val dataB64 = encodeBase64(encryptedPdf)

        val fileContent = buildString {
            appendLine(FILE_HEADER)
            appendLine("PEDIDO:$orderNumber")
            appendLine("ALGORITMO:AES-256-GCM+PBKDF2-SHA256")
            appendLine("SALT:$saltB64")
            appendLine("IV:$ivB64")
            appendLine("DADOS:$dataB64")
        }

        val orderCodeToken = encryptReleaseCodeWithRsaOaep(
            releaseCode = releaseCode,
            orderNumber = orderNumber,
            publicKeyPem = publicKeyPem
        ).getOrThrow()

        ProtectedPdfResult(
            protectedFileContent = fileContent,
            orderCodeToken = orderCodeToken
        )
    }

    fun decryptProtectedFile(
        protectedFileContent: String,
        releaseCode: String
    ): Result<DecryptedPdfResult> = runCatching {
        val cleanCode = releaseCode.trim().uppercase().replace("-", "").replace(" ", "")
        require(cleanCode.length == RELEASE_CODE_LENGTH) {
            "O código de libertação deve conter exatamente 16 caracteres."
        }

        val lines = protectedFileContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        require(lines.firstOrNull() == FILE_HEADER) {
            "Ficheiro protegido inválido ou corrompido."
        }

        val map = lines.drop(1).mapNotNull { line ->
            val idx = line.indexOf(':')
            if (idx > 0) line.substring(0, idx) to line.substring(idx + 1) else null
        }.toMap()

        val orderNumber = map["PEDIDO"] ?: error("Número do pedido ausente no ficheiro.")
        val salt = decodeBase64(map["SALT"] ?: error("Salt ausente."))
        val iv = decodeBase64(map["IV"] ?: error("IV ausente."))
        val encryptedData = decodeBase64(map["DADOS"] ?: error("Dados cifrados ausentes."))

        val aesKey = deriveAesKey(cleanCode, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val pdfBytes = cipher.doFinal(encryptedData)

        require(pdfBytes.size > 4 && String(pdfBytes, 0, 4, StandardCharsets.US_ASCII) == "%PDF") {
            "Código incorreto ou ficheiro PDF inválido."
        }

        DecryptedPdfResult(orderNumber = orderNumber, pdfBytes = pdfBytes)
    }

    fun encryptReleaseCodeWithRsaOaep(
        releaseCode: String,
        orderNumber: String,
        publicKeyPem: String
    ): Result<String> = runCatching {
        val publicKey = parsePublicKey(publicKeyPem)
        val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
        val oaepParams = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        )
        cipher.init(Cipher.ENCRYPT_MODE, publicKey, oaepParams)
        val encrypted = cipher.doFinal(releaseCode.toByteArray(StandardCharsets.UTF_8))
        val encoded = encodeBase64(encrypted)
        "CS1|$orderNumber|$encoded"
    }

    fun extractOrderCodeToken(rawInput: String): String? {
        val compact = rawInput.replace("\r", "").replace("\n", "")
        val match = Regex("CS1\\|CS-\\d{6}\\|[A-Za-z0-9+/=]+").find(compact)
        return match?.value
    }

    fun decryptOrderCodeWithRsaOaep(
        orderCodeToken: String,
        privateKeyPem: String
    ): Result<DecryptedOrderCode> = runCatching {
        val extracted = extractOrderCodeToken(orderCodeToken)
            ?: orderCodeToken.trim().replace("\n", "").replace(" ", "")
        val parts = extracted.split("|")
        require(parts.size == 3 && parts[0] == "CS1") {
            "Formato do Código do Pedido inválido. Cole a mensagem completa do WhatsApp ou o código CS1|CS-XXXXXX|..."
        }
        val orderNumber = parts[1]
        val encryptedBytes = decodeBase64(parts[2])

        val privateKey = parsePrivateKey(privateKeyPem)
        val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
        val oaepParams = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            PSource.PSpecified.DEFAULT
        )
        cipher.init(Cipher.DECRYPT_MODE, privateKey, oaepParams)
        val decryptedBytes = cipher.doFinal(encryptedBytes)
        val releaseCode = String(decryptedBytes, StandardCharsets.UTF_8)
        DecryptedOrderCode(orderNumber = orderNumber, releaseCode = releaseCode)
    }

    fun isValidPublicKeyPem(pem: String): Boolean = runCatching {
        parsePublicKey(pem)
        true
    }.getOrDefault(false)

    private fun deriveAesKey(releaseCode: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(releaseCode.toCharArray(), salt, PBKDF2_ITERATIONS, AES_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun parsePublicKey(pem: String): PublicKey {
        val cleaned = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\s+".toRegex(), "")
        val decoded = decodeBase64(cleaned)
        val spec = X509EncodedKeySpec(decoded)
        return KeyFactory.getInstance("RSA").generatePublic(spec)
    }

    private fun parsePrivateKey(pem: String): PrivateKey {
        val cleaned = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\\s+".toRegex(), "")
        val decoded = decodeBase64(cleaned)
        val spec = PKCS8EncodedKeySpec(decoded)
        return KeyFactory.getInstance("RSA").generatePrivate(spec)
    }

    private const val B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(B64_CHARS[(triple ushr 18) and 0x3F])
            out.append(B64_CHARS[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) B64_CHARS[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) B64_CHARS[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    private fun decodeBase64(input: String): ByteArray {
        val clean = input.filter { it in B64_CHARS || it == '=' }
        require(clean.length % 4 == 0) { "Base64 inválido." }
        val padding = clean.takeLastWhile { it == '=' }.length
        val out = ByteArray((clean.length * 3) / 4 - padding)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = B64_CHARS.indexOf(clean[i])
            val c1 = B64_CHARS.indexOf(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else B64_CHARS.indexOf(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else B64_CHARS.indexOf(clean[i + 3])
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }
}
