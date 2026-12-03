package com.example.data

import android.util.Log
import com.example.model.AcademicPlan
import com.example.model.SchoolClass
import com.example.model.SectionOutline
import com.example.model.WorkLevel
import com.example.model.WorkRequest
import com.example.model.WrittenSection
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
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAcademicRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAcademicAiRepository : AcademicAiRepository {

    private val academicPlanSchema = Schema.obj(
        properties = mapOf(
            "titulo" to Schema.string(description = "Título formal e académico do trabalho em português de Angola"),
            "introducao_resumo" to Schema.string(description = "Resumo claro da introdução (2 a 4 frases)"),
            "seccoes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "numero" to Schema.integer(description = "Número sequencial da secção"),
                        "titulo" to Schema.string(description = "Título da secção"),
                        "objetivo" to Schema.string(description = "Objetivo pedagógico da secção"),
                        "conceitos_chave" to Schema.array(items = Schema.string())
                    )
                ),
                description = "Lista ordenada de secções do desenvolvimento"
            ),
            "conclusao_resumo" to Schema.string(description = "Resumo objetivo da conclusão"),
            "orientacoes" to Schema.array(items = Schema.string(), description = "Orientações práticas para o aluno"),
            "pontos_professor_cobra" to Schema.array(items = Schema.string(), description = "Pontos que o professor costuma cobrar na avaliação"),
            "como_explicar_em_voz_alta" to Schema.array(items = Schema.string(), description = "Passos para o aluno explicar o trabalho em voz alta"),
            "referencias_abnt" to Schema.array(
                items = Schema.string(),
                description = "Referências reais formatadas em ABNT NBR 6023, sem inventar autores, ISBN ou URLs"
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            És um orientador pedagógico e redator académico especializado no sistema de ensino de Angola (1.ª à 13.ª classe, incluindo Ensino Geral, PUNIV/Pré-Universitário, IMAG — Instituto Médio de Administração e Gestão, Saúde — Instituto Médio de Saúde e Cursos Técnicos/Politécnicos), escrevendo sempre em português de Angola (ortografia e expressões usadas nas escolas angolanas).
            Regras obrigatórias:
            1. Adapta rigorosamente a linguagem à classe e ao curso do aluno:
               - 1.ª à 4.ª classe: linguagem simples, afetuosa, visual, frases curtas e exemplos concretos do dia a dia.
               - 5.ª à 9.ª classe: linguagem escolar clara, didática, bem organizada e explicativa.
               - 10.ª à 12.ª classe (Ensino Geral / PUNIV): rigor académico, vocabulário técnico preciso e argumentação crítica.
               - 10.ª à 13.ª classe dos Cursos Técnicos (IMAG, Saúde, Politécnicos/Técnicos): rigor técnico-profissional aplicado à realidade angolana (gestão/contabilidade no IMAG, protocolos clínicos/saúde pública na Saúde, engenharia/tecnologia/normas práticas nos Técnicos, e estrutura sólida para estágio ou PAP na 13.ª classe).
            2. Nas referências bibliográficas (ABNT NBR 6023), cita apenas obras reais, clássicas ou documentos oficiais reais do Ministério da Educação de Angola (MED/INIDE/INET), Ministério da Saúde (MINSA) ou da ABNT. NUNCA inventes nomes de autores, datas falsas, números ISBN fictícios nem URLs inventados.
            """.trimIndent()
        )
    }

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = academicPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryPlanModel by lazy {
        createPlanModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createPlanModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryTextModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamText(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        val result = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (result.isBlank()) {
            error("O modelo Gemini devolveu uma resposta vazia.")
        }
        return result
    }

    override suspend fun generatePlan(request: WorkRequest): AcademicPlan {
        val prompt = """
            Elabora o plano em JSON para um trabalho escolar angolano com os seguintes dados:
            - Aluno: ${request.studentName}
            - Classe: ${request.schoolClass.label} (${request.schoolClass.cycle.guidanceLabel})
            - Via de Ensino / Curso: ${request.educationTrack.fullTitle}${if (request.courseSpecialty.isNotBlank()) " — Especialidade: ${request.courseSpecialty}" else ""}
            - Disciplina: ${request.effectiveSubject}
            - Tema: ${request.topic}
            - Foco do professor: ${request.teacherFocus.ifBlank { "Abordagem geral da matéria" }}
            - Nome do professor: ${request.teacherName.ifBlank { "Não informado" }}
            - Nível e extensão pretendida: ${request.level.label} (${request.level.pageRangeLabel})
            - Número exato de secções no desenvolvimento: ${request.level.sectionCount}

            Gera exatamente ${request.level.sectionCount} secções numeradas de 1 a ${request.level.sectionCount}, integrando o enquadramento técnico do curso (${request.effectiveCourseDescription}) sempre que aplicável.
            Inclui orientações práticas, pontos que o professor costuma cobrar, roteiro de explicação em voz alta e 3 a 5 referências reais no padrão ABNT NBR 6023 (sem inventar autores, ISBNs ou URLs).
        """.trimIndent()

        try {
            val jsonString = streamText(primaryPlanModel, fallbackPlanModel, prompt)
            val json = JSONObject(jsonString)

            val titulo = json.getString("titulo")
            val introResumo = json.getString("introducao_resumo")
            val conclResumo = json.getString("conclusao_resumo")

            val secArray = json.getJSONArray("seccoes")
            val sections = (0 until secArray.length()).map { idx ->
                val obj = secArray.getJSONObject(idx)
                val conceptsArr = obj.optJSONArray("conceitos_chave")
                val concepts = if (conceptsArr != null) {
                    (0 until conceptsArr.length()).map { conceptsArr.getString(it) }
                } else {
                    emptyList()
                }
                SectionOutline(
                    number = obj.optInt("numero", idx + 1),
                    title = obj.getString("titulo"),
                    objective = obj.optString("objetivo", ""),
                    keyConcepts = concepts
                )
            }

            fun readStringList(key: String): List<String> {
                val arr = json.getJSONArray(key)
                return (0 until arr.length()).map { arr.getString(it) }
            }

            return AcademicPlan(
                titulo = titulo,
                introducaoResumo = introResumo,
                seccoes = sections,
                conclusaoResumo = conclResumo,
                orientacoes = readStringList("orientacoes"),
                pontosProfessorCobra = readStringList("pontos_professor_cobra"),
                comoExplicarEmVozAlta = readStringList("como_explicar_em_voz_alta"),
                referenciasAbnt = readStringList("referencias_abnt"),
                rawPlanJson = jsonString,
                isPlaceholderDemo = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate academic JSON plan", e)
            throw e
        }
    }

    override suspend fun writeIntroduction(request: WorkRequest, plan: AcademicPlan): List<String> {
        val paragraphCount = when (request.level) {
            WorkLevel.RESUMO_CURTO -> 2
            WorkLevel.PADRAO -> 3
            WorkLevel.DETALHADO -> 4
        }
        val prompt = """
            Escreve APENAS a INTRODUÇÃO (sem título, sem marcadores, sem markdown) para o trabalho "${plan.titulo}".
            Dados do pedido:
            - Classe: ${request.schoolClass.label} (${request.schoolClass.cycle.guidanceLabel})
            - Curso / Via: ${request.effectiveCourseDescription}
            - Disciplina: ${request.effectiveSubject}
            - Tema: ${request.topic}
            - Foco do professor: ${request.teacherFocus.ifBlank { "Conceitos essenciais" }}
            - Resumo planeado: ${plan.introducaoResumo}

            Escreve exatamente $paragraphCount parágrafos coesos e bem desenvolvidos em português de Angola, separados por uma linha em branco.
        """.trimIndent()

        return splitParagraphs(streamText(primaryTextModel, fallbackTextModel, prompt))
    }

    override suspend fun writeSection(
        request: WorkRequest,
        plan: AcademicPlan,
        section: SectionOutline
    ): WrittenSection {
        val paragraphCount = when (request.level) {
            WorkLevel.RESUMO_CURTO -> 3
            WorkLevel.PADRAO -> 4
            WorkLevel.DETALHADO -> 6
        }
        val conceptsHint = section.keyConcepts.joinToString("; ")
        val prompt = """
            Escreve APENAS o texto da secção "${section.title}" (sem repetir o título, sem marcadores com asteriscos, sem markdown) para o trabalho "${plan.titulo}".
            Contexto:
            - Classe: ${request.schoolClass.label} (${request.schoolClass.cycle.guidanceLabel})
            - Curso / Via: ${request.effectiveCourseDescription}
            - Disciplina: ${request.effectiveSubject}
            - Tema: ${request.topic}
            - Foco do professor: ${request.teacherFocus.ifBlank { "Domínio da matéria" }}
            - Objetivo desta secção: ${section.objective}
            - Conceitos a abordar: $conceptsHint

            Escreve exatamente $paragraphCount parágrafos ricos, claros e adaptados à ${request.schoolClass.label} e ao curso ${request.effectiveCourseDescription}, separados por uma linha em branco.
        """.trimIndent()

        val paragraphs = splitParagraphs(streamText(primaryTextModel, fallbackTextModel, prompt))
        return WrittenSection(
            number = section.number,
            title = section.title,
            paragraphs = paragraphs
        )
    }

    override suspend fun writeConclusion(request: WorkRequest, plan: AcademicPlan): List<String> {
        val paragraphCount = if (request.level == WorkLevel.DETALHADO) 3 else 2
        val prompt = """
            Escreve APENAS a CONCLUSÃO (sem título, sem marcadores, sem markdown) para o trabalho "${plan.titulo}".
            Contexto:
            - Classe: ${request.schoolClass.label} (${request.schoolClass.cycle.guidanceLabel})
            - Curso / Via: ${request.effectiveCourseDescription}
            - Disciplina: ${request.effectiveSubject}
            - Tema: ${request.topic}
            - Foco do professor: ${request.teacherFocus.ifBlank { "Objetivos do trabalho" }}
            - Síntese planeada: ${plan.conclusaoResumo}

            Escreve exatamente $paragraphCount parágrafos em português de Angola, separados por uma linha em branco.
        """.trimIndent()

        return splitParagraphs(streamText(primaryTextModel, fallbackTextModel, prompt))
    }

    private fun splitParagraphs(raw: String): List<String> {
        val paragraphs = raw
            .replace("\r\n", "\n")
            .split(Regex("\n\\s*\n+"))
            .map { line ->
                line.trim()
                    .removePrefix("#")
                    .replace(Regex("^\\*+|\\*+$"), "")
                    .trim()
            }
            .filter { it.isNotBlank() }

        return if (paragraphs.isNotEmpty()) paragraphs else listOf(raw.trim())
    }
}
