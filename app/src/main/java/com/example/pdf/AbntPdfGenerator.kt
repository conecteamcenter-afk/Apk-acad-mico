package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.R
import com.example.config.ConecteamConfig
import com.example.model.AcademicPlan
import com.example.model.HeaderFooterMode
import com.example.model.InstitutionType
import com.example.model.SchoolClass
import com.example.model.WorkRequest
import com.example.model.WrittenSection
import java.io.ByteArrayOutputStream
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Gerador de PDF A4 segundo normas ABNT (3/2/3/2 cm, Times 12 ou 14 na 1.ª–4.ª,
 * texto justificado, recuo de 1,25 cm, entrelinha 1,5, títulos centralizados 14 pt).
 * Ajusta automaticamente o espaçamento para respeitar a faixa de páginas (6 a 20 páginas).
 */
class AbntPdfGenerator(private val context: Context) {

    companion object {
        // A4 em pontos (72 dpi): 21.0 cm x 29.7 cm
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842

        // Margens ABNT: Esquerda 3 cm, Superior 3 cm, Direita 2 cm, Inferior 2 cm
        private const val MARGIN_LEFT = 85f      // ~3.0 cm
        private const val MARGIN_TOP = 85f       // ~3.0 cm
        private const val MARGIN_RIGHT = 57f     // ~2.0 cm
        private const val MARGIN_BOTTOM = 57f    // ~2.0 cm

        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT // 453 pt
        private const val PARAGRAPH_INDENT = 35.4f // 1.25 cm
        private const val TITLE_FONT_SIZE = 14f
    }

    data class GeneratedPdfResult(
        val pdfBytes: ByteArray,
        val totalPages: Int,
        val sectionPageMap: Map<String, Int>
    )

    private data class LayoutMetrics(
        val bodyFontSize: Float,
        val lineSpacingMultiplier: Float,
        val paragraphGap: Float,
        val sectionSpacing: Float
    )

    private sealed interface PageBlock {
        data class CenteredTitle(val text: String, val tocKey: String? = null) : PageBlock
        data class BodyParagraph(val text: String, val useIndent: Boolean = true) : PageBlock
        data class BulletItem(val text: String) : PageBlock
        data class VerticalSpace(val height: Float) : PageBlock
        data class NoticeBox(val title: String, val text: String) : PageBlock
        data object PageBreak : PageBlock
    }

    fun generatePdf(
        request: WorkRequest,
        plan: AcademicPlan,
        introducaoParagraphs: List<String>,
        seccoesEscritas: List<WrittenSection>,
        conclusaoParagraphs: List<String>,
        orderNumber: String
    ): GeneratedPdfResult {
        val baseBodyFontSize = if (request.schoolClass.cycle == SchoolClass.Cycle.PRIMARIO_INICIAL) 14f else 12f

        val blocks = buildContentBlocks(
            plan = plan,
            introducaoParagraphs = introducaoParagraphs,
            seccoesEscritas = seccoesEscritas,
            conclusaoParagraphs = conclusaoParagraphs
        )

        // Calibração de espaçamento para manter o PDF dentro da faixa do nível escolhido (6–20 págs)
        val targetMin = request.level.minPages.coerceIn(6, 20)
        val targetMax = request.level.maxPages.coerceIn(targetMin, 20)

        var chosenMetrics = LayoutMetrics(
            bodyFontSize = baseBodyFontSize,
            lineSpacingMultiplier = 1.50f,
            paragraphGap = baseBodyFontSize * 0.65f,
            sectionSpacing = 14f
        )

        var bestPages: List<List<RenderItem>> = emptyList()
        var bestSectionMap: Map<String, Int> = emptyMap()

        val candidates = listOf(1.50f, 1.42f, 1.60f, 1.35f, 1.72f, 1.28f, 1.85f, 1.20f, 1.98f)
        for (mult in candidates) {
            val metrics = LayoutMetrics(
                bodyFontSize = baseBodyFontSize,
                lineSpacingMultiplier = mult,
                paragraphGap = baseBodyFontSize * (0.45f + (mult - 1.2f) * 0.45f),
                sectionSpacing = 10f + (mult - 1.2f) * 14f
            )
            val measured = paginateBlocks(blocks, metrics)
            // Total = 1 (Capa) + 1 (Sumário) + measured.pages.size + 1 (Contracapa)
            val total = 2 + measured.pages.size + 1
            bestPages = measured.pages
            bestSectionMap = measured.sectionMap.mapValues { (_, bodyPageIdx) -> 3 + bodyPageIdx }
            chosenMetrics = metrics
            if (total in targetMin..targetMax) {
                break
            }
            if (total in 6..20 && mult == candidates.last()) {
                break
            }
        }

        // Garantia estrita de 6 a 20 páginas caso algum conteúdo seja muito curto ou longo
        val finalBodyPages = if (bestPages.size + 3 < 6) {
            val padded = bestPages.toMutableList()
            while (padded.size + 3 < 6) {
                padded.add(listOf(RenderItem.BlankSpacer(24f)))
            }
            padded
        } else if (bestPages.size + 3 > 20) {
            bestPages.take(17)
        } else {
            bestPages
        }

        val totalPages = 2 + finalBodyPages.size + 1 // Capa (1) + Sumário (2) + Corpo + Contracapa (última)

        val document = PdfDocument()
        val coverLogo = loadCoverBitmap(request)
        val conecteamLogo = loadDrawableBitmap(R.drawable.img_conecteam_logo)

        try {
            // Página 1: Capa formal (sem cabeçalho/rodapé)
            drawCoverPage(
                document = document,
                pageNumber = 1,
                request = request,
                title = plan.titulo,
                orderNumber = orderNumber,
                institutionLogo = coverLogo
            )

            // Página 2: Sumário com números de páginas reais
            drawTocPage(
                document = document,
                pageNumber = 2,
                totalPages = totalPages,
                request = request,
                sectionPageMap = bestSectionMap,
                metrics = chosenMetrics
            )

            // Páginas de conteúdo (Introdução, Desenvolvimento, Conclusão, Orientações, Referências)
            finalBodyPages.forEachIndexed { index, items ->
                val pageNum = 3 + index
                drawBodyPage(
                    document = document,
                    pageNumber = pageNum,
                    totalPages = totalPages,
                    request = request,
                    items = items,
                    metrics = chosenMetrics
                )
            }

            // Última página: Contracapa formal (sem cabeçalho/rodapé)
            drawBackCoverPage(
                document = document,
                pageNumber = totalPages,
                request = request,
                orderNumber = orderNumber,
                conecteamLogo = conecteamLogo
            )

            val output = ByteArrayOutputStream()
            document.writeTo(output)
            return GeneratedPdfResult(
                pdfBytes = output.toByteArray(),
                totalPages = totalPages,
                sectionPageMap = bestSectionMap
            )
        } finally {
            coverLogo?.recycle()
            conecteamLogo?.recycle()
            document.close()
        }
    }

    private fun buildContentBlocks(
        plan: AcademicPlan,
        introducaoParagraphs: List<String>,
        seccoesEscritas: List<WrittenSection>,
        conclusaoParagraphs: List<String>
    ): List<PageBlock> {
        val list = mutableListOf<PageBlock>()

        list += PageBlock.CenteredTitle("1. INTRODUÇÃO", tocKey = "1. INTRODUÇÃO")
        introducaoParagraphs.forEach { p ->
            list += PageBlock.BodyParagraph(p, useIndent = true)
        }

        seccoesEscritas.forEachIndexed { idx, sec ->
            list += PageBlock.PageBreak
            val num = idx + 2
            val heading = "$num. ${sec.title.uppercase()}"
            list += PageBlock.CenteredTitle(heading, tocKey = heading)
            sec.paragraphs.forEach { p ->
                list += PageBlock.BodyParagraph(p, useIndent = true)
            }
        }

        val conclusionNum = seccoesEscritas.size + 2
        val conclusionHeading = "$conclusionNum. CONCLUSÃO"
        list += PageBlock.PageBreak
        list += PageBlock.CenteredTitle(conclusionHeading, tocKey = conclusionHeading)
        conclusaoParagraphs.forEach { p ->
            list += PageBlock.BodyParagraph(p, useIndent = true)
        }

        val guideNum = conclusionNum + 1
        val guideHeading = "$guideNum. ORIENTAÇÕES DE APRESENTAÇÃO"
        list += PageBlock.PageBreak
        list += PageBlock.CenteredTitle(guideHeading, tocKey = guideHeading)
        list += PageBlock.BodyParagraph("Orientações gerais de estudo e entrega:", useIndent = false)
        plan.orientacoes.forEach { list += PageBlock.BulletItem(it) }
        list += PageBlock.VerticalSpace(10f)
        list += PageBlock.BodyParagraph("Pontos que o professor costuma cobrar na avaliação:", useIndent = false)
        plan.pontosProfessorCobra.forEach { list += PageBlock.BulletItem(it) }
        list += PageBlock.VerticalSpace(10f)
        list += PageBlock.BodyParagraph("Como explicar o trabalho em voz alta (defesa oral):", useIndent = false)
        plan.comoExplicarEmVozAlta.forEach { list += PageBlock.BulletItem(it) }

        val refNum = guideNum + 1
        val refHeading = "$refNum. REFERÊNCIAS BIBLIOGRÁFICAS (ABNT NBR 6023)"
        list += PageBlock.PageBreak
        list += PageBlock.CenteredTitle(refHeading, tocKey = refHeading)
        plan.referenciasAbnt.forEach { ref ->
            list += PageBlock.BodyParagraph(ref, useIndent = false)
        }
        list += PageBlock.VerticalSpace(10f)
        list += PageBlock.NoticeBox(
            title = "NOTA DE VALIDAÇÃO ACADÉMICA",
            text = "O aluno deve conferir todas as referências acima no manual escolar oficial ou junto do seu professor antes da entrega definitiva."
        )

        return list
    }

    private sealed interface RenderItem {
        data class TitleLines(val lines: List<String>, val lineHeight: Float) : RenderItem
        data class JustifiedLine(val words: List<String>, val startX: Float, val maxWidth: Float, val justify: Boolean, val lineHeight: Float) : RenderItem
        data class BulletLine(val text: String, val isFirstLine: Boolean, val lineHeight: Float) : RenderItem
        data class BoxBlock(val title: String, val lines: List<String>, val lineHeight: Float) : RenderItem
        data class BlankSpacer(val height: Float) : RenderItem
    }

    private data class PaginatedOutput(
        val pages: List<List<RenderItem>>,
        val sectionMap: Map<String, Int>
    )

    private fun paginateBlocks(blocks: List<PageBlock>, metrics: LayoutMetrics): PaginatedOutput {
        val bodyPaint = createBodyPaint(metrics.bodyFontSize)
        val titlePaint = createTitlePaint()
        val lineHeight = metrics.bodyFontSize * metrics.lineSpacingMultiplier
        val titleLineHeight = TITLE_FONT_SIZE * 1.4f
        val maxY = PAGE_HEIGHT - MARGIN_BOTTOM - 26f // espaço para rodapé enquadrado

        val pages = mutableListOf<MutableList<RenderItem>>()
        val sectionMap = linkedMapOf<String, Int>()
        var currentPage = mutableListOf<RenderItem>()
        var currentY = MARGIN_TOP + 22f // espaço para cabeçalho enquadrado

        fun startNewPage() {
            if (currentPage.isNotEmpty()) {
                pages.add(currentPage)
            }
            currentPage = mutableListOf()
            currentY = MARGIN_TOP + 22f
        }

        for (block in blocks) {
            when (block) {
                is PageBlock.PageBreak -> {
                    if (currentPage.isNotEmpty()) {
                        startNewPage()
                    }
                }
                is PageBlock.VerticalSpace -> {
                    if (currentY + block.height > maxY) {
                        startNewPage()
                    } else {
                        currentPage.add(RenderItem.BlankSpacer(block.height))
                        currentY += block.height
                    }
                }
                is PageBlock.CenteredTitle -> {
                    val titleLines = wrapText(block.text, titlePaint, CONTENT_WIDTH)
                    val neededHeight = titleLines.size * titleLineHeight + metrics.sectionSpacing
                    if (currentY + neededHeight > maxY && currentPage.isNotEmpty()) {
                        startNewPage()
                    }
                    block.tocKey?.let { key ->
                        sectionMap[key] = pages.size
                    }
                    currentPage.add(RenderItem.TitleLines(titleLines, titleLineHeight))
                    currentY += titleLines.size * titleLineHeight + metrics.sectionSpacing
                }
                is PageBlock.BodyParagraph -> {
                    val lines = wrapParagraphWords(
                        text = block.text,
                        paint = bodyPaint,
                        firstLineWidth = if (block.useIndent) CONTENT_WIDTH - PARAGRAPH_INDENT else CONTENT_WIDTH,
                        otherLineWidth = CONTENT_WIDTH
                    )
                    lines.forEachIndexed { idx, words ->
                        if (currentY + lineHeight > maxY) {
                            startNewPage()
                        }
                        val isFirst = idx == 0 && block.useIndent
                        val isLast = idx == lines.lastIndex
                        val startX = if (isFirst) MARGIN_LEFT + PARAGRAPH_INDENT else MARGIN_LEFT
                        val availW = if (isFirst) CONTENT_WIDTH - PARAGRAPH_INDENT else CONTENT_WIDTH
                        currentPage.add(
                            RenderItem.JustifiedLine(
                                words = words,
                                startX = startX,
                                maxWidth = availW,
                                justify = !isLast && words.size > 1,
                                lineHeight = lineHeight
                            )
                        )
                        currentY += lineHeight
                    }
                    if (currentY + metrics.paragraphGap <= maxY) {
                        currentPage.add(RenderItem.BlankSpacer(metrics.paragraphGap))
                        currentY += metrics.paragraphGap
                    }
                }
                is PageBlock.BulletItem -> {
                    val bulletWidth = CONTENT_WIDTH - 20f
                    val wrapped = wrapText(block.text, bodyPaint, bulletWidth)
                    wrapped.forEachIndexed { idx, line ->
                        if (currentY + lineHeight > maxY) {
                            startNewPage()
                        }
                        currentPage.add(RenderItem.BulletLine(line, isFirstLine = idx == 0, lineHeight = lineHeight))
                        currentY += lineHeight
                    }
                    if (currentY + 4f <= maxY) {
                        currentPage.add(RenderItem.BlankSpacer(4f))
                        currentY += 4f
                    }
                }
                is PageBlock.NoticeBox -> {
                    val boxLines = wrapText(block.text, bodyPaint, CONTENT_WIDTH - 24f)
                    val boxHeight = (boxLines.size + 1) * lineHeight + 20f
                    if (currentY + boxHeight > maxY && currentPage.isNotEmpty()) {
                        startNewPage()
                    }
                    currentPage.add(RenderItem.BoxBlock(block.title, boxLines, lineHeight))
                    currentY += boxHeight
                }
            }
        }

        if (currentPage.isNotEmpty()) {
            pages.add(currentPage)
        }
        return PaginatedOutput(pages, sectionMap)
    }

    private fun drawCoverPage(
        document: PdfDocument,
        pageNumber: Int,
        request: WorkRequest,
        title: String,
        orderNumber: String,
        institutionLogo: Bitmap?
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        // Moldura institucional elegante azul-marinho e dourado
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#12307D")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C99A1C")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(36f, 36f, PAGE_WIDTH - 36f, PAGE_HEIGHT - 36f, borderPaint)
        canvas.drawRect(42f, 42f, PAGE_WIDTH - 42f, PAGE_HEIGHT - 42f, innerBorderPaint)

        var y = MARGIN_TOP + 12f
        val centerX = PAGE_WIDTH / 2f

        // Logótipo / Insígnia
        if (institutionLogo != null) {
            val logoSize = 86f
            val dest = RectF(centerX - logoSize / 2f, y, centerX + logoSize / 2f, y + logoSize)
            canvas.drawBitmap(institutionLogo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            y += logoSize + 14f
        }

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 13f
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#12307D")
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = 12f
            textAlign = Paint.Align.CENTER
            color = Color.BLACK
        }

        val instType = request.customization.institutionType
        val instName = request.customization.institutionName.ifBlank {
            if (instType == InstitutionType.PUBLICA) "Escola Pública de Angola" else "Instituição Privada"
        }

        if (instType == InstitutionType.PUBLICA) {
            canvas.drawText("REPÚBLICA DE ANGOLA", centerX, y, headerPaint)
            y += 18f
            canvas.drawText("MINISTÉRIO DA EDUCAÇÃO", centerX, y, headerPaint)
            y += 20f
        }
        canvas.drawText(instName.uppercase(), centerX, y, headerPaint)
        y += 28f

        canvas.drawText(
            "${request.effectiveSubject.uppercase()} · ${request.schoolClass.label.uppercase()}",
            centerX,
            y,
            subHeaderPaint
        )
        if (request.educationTrack != com.example.model.EducationTrack.ENSINO_GERAL || request.courseSpecialty.isNotBlank()) {
            y += 18f
            canvas.drawText(
                request.effectiveCourseDescription.uppercase(),
                centerX,
                y,
                subHeaderPaint
            )
        }

        // Título centralizado Times 14+
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 16f
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#12307D")
        }
        val titleLines = wrapText(title.uppercase(), titlePaint, CONTENT_WIDTH - 30f)
        var titleY = PAGE_HEIGHT * 0.42f - (titleLines.size * 22f) / 2f
        titleLines.forEach { line ->
            canvas.drawText(line, centerX, titleY, titlePaint)
            titleY += 24f
        }

        // Foco do professor
        if (request.teacherFocus.isNotBlank()) {
            val focusLines = wrapText("Foco: ${request.teacherFocus}", subHeaderPaint, CONTENT_WIDTH - 40f)
            var focusY = titleY + 12f
            focusLines.take(3).forEach { line ->
                canvas.drawText(line, centerX, focusY, subHeaderPaint)
                focusY += 18f
            }
        }

        // Bloco de identificação do aluno e professor
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = 12f
            color = Color.BLACK
        }
        var metaY = PAGE_HEIGHT * 0.66f
        val metaLines = buildList {
            add("Aluno(a): ${request.studentName}")
            add("Classe: ${request.schoolClass.label}")
            add("Curso / Via: ${request.effectiveCourseDescription}")
            add("Disciplina: ${request.effectiveSubject}")
            add("Professor(a): ${request.teacherName.ifBlank { "Docente da Disciplina" }}")
            add("Pedido: $orderNumber")
        }
        metaLines.forEach { line ->
            canvas.drawText(line, MARGIN_LEFT + 30f, metaY, metaPaint)
            metaY += 20f
        }

        // Ano no rodapé da capa
        val year = Calendar.getInstance().get(Calendar.YEAR)
        canvas.drawText("ANGOLA · $year", centerX, PAGE_HEIGHT - MARGIN_BOTTOM - 14f, headerPaint)

        document.finishPage(page)
    }

    private fun drawTocPage(
        document: PdfDocument,
        pageNumber: Int,
        totalPages: Int,
        request: WorkRequest,
        sectionPageMap: Map<String, Int>,
        metrics: LayoutMetrics
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        drawFramedHeaderFooter(canvas, pageNumber, totalPages, request)

        val titlePaint = createTitlePaint()
        val bodyPaint = createBodyPaint(metrics.bodyFontSize)
        var y = MARGIN_TOP + 34f
        canvas.drawText("SUMÁRIO", PAGE_WIDTH / 2f, y, titlePaint)
        y += 32f

        sectionPageMap.forEach { (heading, pNum) ->
            val pageStr = pNum.toString().padStart(2, '0')
            val maxTitleW = CONTENT_WIDTH - 45f
            val truncated = truncateToWidth(heading, bodyPaint, maxTitleW)
            canvas.drawText(truncated, MARGIN_LEFT, y, bodyPaint)
            val pagePaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(pageStr, PAGE_WIDTH - MARGIN_RIGHT, y, pagePaint)
            y += metrics.bodyFontSize * 1.9f
        }

        document.finishPage(page)
    }

    private fun drawBodyPage(
        document: PdfDocument,
        pageNumber: Int,
        totalPages: Int,
        request: WorkRequest,
        items: List<RenderItem>,
        metrics: LayoutMetrics
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        drawFramedHeaderFooter(canvas, pageNumber, totalPages, request)

        val titlePaint = createTitlePaint()
        val bodyPaint = createBodyPaint(metrics.bodyFontSize)
        var y = MARGIN_TOP + 24f

        for (item in items) {
            when (item) {
                is RenderItem.TitleLines -> {
                    item.lines.forEach { line ->
                        canvas.drawText(line, PAGE_WIDTH / 2f, y, titlePaint)
                        y += item.lineHeight
                    }
                    y += metrics.sectionSpacing
                }
                is RenderItem.JustifiedLine -> {
                    drawJustifiedLine(
                        canvas = canvas,
                        words = item.words,
                        startX = item.startX,
                        y = y,
                        maxWidth = item.maxWidth,
                        justify = item.justify,
                        paint = bodyPaint
                    )
                    y += item.lineHeight
                }
                is RenderItem.BulletLine -> {
                    val x = MARGIN_LEFT + 18f
                    if (item.isFirstLine) {
                        canvas.drawText("•", MARGIN_LEFT + 4f, y, bodyPaint)
                    }
                    canvas.drawText(item.text, x, y, bodyPaint)
                    y += item.lineHeight
                }
                is RenderItem.BoxBlock -> {
                    val boxTop = y - metrics.bodyFontSize
                    val boxBottom = boxTop + (item.lines.size + 1) * item.lineHeight + 16f
                    val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#FFF8E6")
                        style = Paint.Style.FILL
                    }
                    val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#C99A1C")
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                    canvas.drawRoundRect(
                        RectF(MARGIN_LEFT, boxTop, PAGE_WIDTH - MARGIN_RIGHT, boxBottom),
                        6f,
                        6f,
                        boxFill
                    )
                    canvas.drawRoundRect(
                        RectF(MARGIN_LEFT, boxTop, PAGE_WIDTH - MARGIN_RIGHT, boxBottom),
                        6f,
                        6f,
                        boxStroke
                    )
                    val boldBody = Paint(bodyPaint).apply {
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        color = Color.parseColor("#12307D")
                    }
                    canvas.drawText(item.title, MARGIN_LEFT + 12f, y + 4f, boldBody)
                    var ly = y + 4f + item.lineHeight
                    item.lines.forEach { line ->
                        canvas.drawText(line, MARGIN_LEFT + 12f, ly, bodyPaint)
                        ly += item.lineHeight
                    }
                    y = boxBottom + 8f
                }
                is RenderItem.BlankSpacer -> {
                    y += item.height
                }
            }
        }

        document.finishPage(page)
    }

    private fun drawBackCoverPage(
        document: PdfDocument,
        pageNumber: Int,
        request: WorkRequest,
        orderNumber: String,
        conecteamLogo: Bitmap?
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#12307D")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(36f, 36f, PAGE_WIDTH - 36f, PAGE_HEIGHT - 36f, borderPaint)

        val centerX = PAGE_WIDTH / 2f
        var y = PAGE_HEIGHT * 0.34f

        if (conecteamLogo != null) {
            val size = 76f
            canvas.drawBitmap(
                conecteamLogo,
                null,
                RectF(centerX - size / 2f, y, centerX + size / 2f, y + size),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            y += size + 20f
        }

        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 14f
            textAlign = Paint.Align.CENTER
            color = Color.parseColor("#12307D")
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = 11.5f
            textAlign = Paint.Align.CENTER
            color = Color.DKGRAY
        }

        canvas.drawText("CONECTEAM SCHOOL", centerX, y, headingPaint)
        y += 22f
        canvas.drawText("Documento formatado segundo as normas ABNT (A4 · 3/2/3/2 cm)", centerX, y, bodyPaint)
        y += 18f
        canvas.drawText("Pedido: $orderNumber · Aluno: ${request.studentName}", centerX, y, bodyPaint)
        y += 18f
        canvas.drawText("Suporte WhatsApp: ${ConecteamConfig.contacts.whatsappLocal} · ${ConecteamConfig.contacts.email}", centerX, y, bodyPaint)

        document.finishPage(page)
    }

    private fun drawFramedHeaderFooter(
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int,
        request: WorkRequest
    ) {
        val mode = request.customization.headerFooterMode
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textSize = 9.5f
            color = Color.DKGRAY
        }
        val rightPaint = Paint(smallPaint).apply { textAlign = Paint.Align.RIGHT }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C99A1C")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val pageText = "Página $pageNumber de $totalPages"

        if (mode == HeaderFooterMode.NENHUM) {
            canvas.drawText(pageText, PAGE_WIDTH - MARGIN_RIGHT, MARGIN_TOP - 10f, rightPaint)
            return
        }

        val headerText = if (mode == HeaderFooterMode.PERSONALIZADO &&
            request.customization.customHeaderText.isNotBlank()
        ) {
            request.customization.customHeaderText.trim()
        } else {
            "${request.customization.institutionName.ifBlank { "Conecteam School" }} · ${request.effectiveSubject}"
        }

        val footerLeftText = if (mode == HeaderFooterMode.PERSONALIZADO &&
            request.customization.customFooterText.isNotBlank()
        ) {
            request.customization.customFooterText.trim()
        } else {
            "${request.studentName} · ${request.schoolClass.label}"
        }

        // Cabeçalho enquadrado
        val headerBox = RectF(MARGIN_LEFT, MARGIN_TOP - 24f, PAGE_WIDTH - MARGIN_RIGHT, MARGIN_TOP - 4f)
        canvas.drawRect(headerBox, framePaint)
        canvas.drawText(
            truncateToWidth(headerText, smallPaint, CONTENT_WIDTH - 16f),
            MARGIN_LEFT + 8f,
            MARGIN_TOP - 10f,
            smallPaint
        )

        // Rodapé enquadrado
        val footerTop = PAGE_HEIGHT - MARGIN_BOTTOM + 4f
        val footerBottom = PAGE_HEIGHT - MARGIN_BOTTOM + 24f
        canvas.drawRect(RectF(MARGIN_LEFT, footerTop, PAGE_WIDTH - MARGIN_RIGHT, footerBottom), framePaint)
        canvas.drawText(
            truncateToWidth(footerLeftText, smallPaint, CONTENT_WIDTH - 110f),
            MARGIN_LEFT + 8f,
            footerTop + 13.5f,
            smallPaint
        )
        canvas.drawText(pageText, PAGE_WIDTH - MARGIN_RIGHT - 8f, footerTop + 13.5f, rightPaint)
    }

    private fun drawJustifiedLine(
        canvas: Canvas,
        words: List<String>,
        startX: Float,
        y: Float,
        maxWidth: Float,
        justify: Boolean,
        paint: Paint
    ) {
        if (words.isEmpty()) return
        if (!justify || words.size == 1) {
            canvas.drawText(words.joinToString(" "), startX, y, paint)
            return
        }
        val wordsWidth = words.sumOf { paint.measureText(it).toDouble() }.toFloat()
        val totalGap = (maxWidth - wordsWidth).coerceAtLeast(0f)
        val gapPerSpace = totalGap / (words.size - 1)
        var x = startX
        words.forEachIndexed { idx, word ->
            canvas.drawText(word, x, y, paint)
            if (idx < words.lastIndex) {
                x += paint.measureText(word) + gapPerSpace
            }
        }
    }

    private fun wrapParagraphWords(
        text: String,
        paint: Paint,
        firstLineWidth: Float,
        otherLineWidth: Float
    ): List<List<String>> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var currentWidth = 0f
        val spaceWidth = paint.measureText(" ")

        for (word in words) {
            val wordWidth = paint.measureText(word)
            val maxW = if (lines.isEmpty()) firstLineWidth else otherLineWidth
            val nextWidth = if (current.isEmpty()) wordWidth else currentWidth + spaceWidth + wordWidth
            if (nextWidth <= maxW || current.isEmpty()) {
                current.add(word)
                currentWidth = nextWidth
            } else {
                lines.add(current)
                current = mutableListOf(word)
                currentWidth = wordWidth
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current.clear()
                current.append(candidate)
            } else {
                lines.add(current.toString())
                current.clear()
                current.append(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 3 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "..."
    }

    private fun createBodyPaint(fontSize: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        textSize = fontSize
        color = Color.BLACK
    }

    private fun createTitlePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = TITLE_FONT_SIZE
        textAlign = Paint.Align.CENTER
        color = Color.parseColor("#12307D")
    }

    private fun loadCoverBitmap(request: WorkRequest): Bitmap? {
        if (request.customization.institutionType == InstitutionType.PUBLICA) {
            return loadDrawableBitmap(ConecteamConfig.insigniaDrawableRes)
        }
        val uriStr = request.customization.customLogoUri
        if (!uriStr.isNullOrBlank()) {
            val loaded = runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
            if (loaded != null) return loaded
        }
        return loadDrawableBitmap(R.drawable.img_conecteam_logo)
    }

    private fun loadDrawableBitmap(resId: Int): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, resId)
    }.getOrNull()
}
