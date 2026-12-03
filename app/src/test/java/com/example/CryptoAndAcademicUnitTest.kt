package com.example

import com.example.config.ConecteamConfig
import com.example.data.PlaceholderAcademicAiRepository
import com.example.model.SchoolClass
import com.example.model.Subject
import com.example.model.WorkLevel
import com.example.model.WorkRequest
import com.example.security.CryptoEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoAndAcademicUnitTest {

    @Test
    fun defaultPublicKeyIsValidForRsaOaepEncryption() {
        val samplePdf = "%PDF-1.4\n%ConecteamTest\n%%EOF".toByteArray(Charsets.UTF_8)
        val result = CryptoEngine.protectPdf(
            pdfBytes = samplePdf,
            orderNumber = "CS-123456",
            publicKeyPem = ConecteamConfig.DEFAULT_PUBLIC_KEY_PEM
        )
        assertTrue("Default public key must encrypt cleanly: ${result.exceptionOrNull()}", result.isSuccess)
    }

    @Test
    fun aesGcmAndRsaOaepFullRoundTripWorksAndRejectsWrongCode() {
        val (pubPem, privPem) = CryptoEngine.generateRsaKeyPairPem()
        val originalPdf = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".toByteArray(Charsets.UTF_8)
        val orderNumber = "CS-654321"

        val protectedPkg = CryptoEngine.protectPdf(
            pdfBytes = originalPdf,
            orderNumber = orderNumber,
            publicKeyPem = pubPem
        ).getOrThrow()

        val decryptedOrder = CryptoEngine.decryptOrderCodeWithRsaOaep(
            orderCodeToken = protectedPkg.orderCodeToken,
            privateKeyPem = privPem
        ).getOrThrow()

        assertEquals(orderNumber, decryptedOrder.orderNumber)
        assertEquals(16, decryptedOrder.releaseCode.length)

        val unlocked = CryptoEngine.decryptProtectedFile(
            protectedFileContent = protectedPkg.protectedFileContent,
            releaseCode = decryptedOrder.releaseCode
        ).getOrThrow()

        assertEquals(orderNumber, unlocked.orderNumber)
        assertArrayEquals(originalPdf, unlocked.pdfBytes)

        val wrongCodeResult = CryptoEngine.decryptProtectedFile(
            protectedFileContent = protectedPkg.protectedFileContent,
            releaseCode = "WRONG1234567890A"
        )
        assertTrue(wrongCodeResult.isFailure)
    }

    @Test
    fun academicRepositoryGeneratesPlanAndGradeAdaptedSections() = runTest {
        val repo = PlaceholderAcademicAiRepository()
        val request = WorkRequest(
            studentName = "Ana Luísa",
            schoolClass = SchoolClass.CLASSE_3,
            subject = Subject.HISTORIA,
            topic = "Cultura Angolana",
            teacherFocus = "Tradições e música",
            teacherName = "Prof. João",
            level = WorkLevel.RESUMO_CURTO
        )
        val plan = repo.generatePlan(request)
        assertTrue(plan.isPlaceholderDemo)
        assertEquals(3, plan.seccoes.size)
        assertTrue(plan.referenciasAbnt.isNotEmpty())

        val intro = repo.writeIntroduction(request, plan)
        assertTrue(intro.isNotEmpty())

        val sec1 = repo.writeSection(request, plan, plan.seccoes.first())
        assertTrue(sec1.paragraphs.isNotEmpty())

        val conclusion = repo.writeConclusion(request, plan)
        assertTrue(conclusion.isNotEmpty())
    }

    @Test
    fun supportsThirteenthGradeAndAngolanTechnicalTracks() = runTest {
        val repo = PlaceholderAcademicAiRepository()
        val request = WorkRequest(
            studentName = "Carlos Mateus",
            schoolClass = SchoolClass.CLASSE_13,
            educationTrack = com.example.model.EducationTrack.SAUDE,
            courseSpecialty = "Enfermagem Geral",
            subject = Subject.BIOLOGIA,
            topic = "Protocolos de Biossegurança Hospitalar",
            teacherFocus = "Prevenção de infeções e prática clínica",
            teacherName = "Prof.ª Domingas",
            level = WorkLevel.PADRAO
        )
        assertEquals("Saúde — Enfermagem Geral", request.effectiveCourseDescription)
        val plan = repo.generatePlan(request)
        assertEquals(5, plan.seccoes.size)
        val intro = repo.writeIntroduction(request, plan)
        assertTrue(intro.first().contains("Saúde — Enfermagem Geral"))
    }

    @Test
    fun extractsAndDecryptsOrderTokenFromFullWhatsappMessage() {
        val (pubPem, privPem) = CryptoEngine.generateRsaKeyPairPem()
        val originalPdf = "%PDF-1.4\n%ConecteamWA\n%%EOF".toByteArray(Charsets.UTF_8)
        val orderNumber = "CS-987654"

        val protectedPkg = CryptoEngine.protectPdf(
            pdfBytes = originalPdf,
            orderNumber = orderNumber,
            publicKeyPem = pubPem
        ).getOrThrow()

        val whatsappMessage = """
            *CONECTEAM SCHOOL — Comprovativo de Pagamento*
            Pedido: $orderNumber
            Aluno: João Baptista (12.ª Classe)
            Valor: 1.000 Kz
            Método: Multicaixa Express (945027212)

            Código do Pedido (para validação Conecteam):
            ${protectedPkg.orderCodeToken.chunked(48).joinToString("\n")}
        """.trimIndent()

        val extracted = CryptoEngine.extractOrderCodeToken(whatsappMessage)
        assertEquals(protectedPkg.orderCodeToken, extracted)

        val decrypted = CryptoEngine.decryptOrderCodeWithRsaOaep(
            orderCodeToken = whatsappMessage,
            privateKeyPem = privPem
        ).getOrThrow()

        assertEquals(orderNumber, decrypted.orderNumber)
        assertEquals(16, decrypted.releaseCode.length)
    }
}

