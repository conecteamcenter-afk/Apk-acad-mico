package com.example.data

import com.example.model.AcademicPlan
import com.example.model.SchoolClass
import com.example.model.SectionOutline
import com.example.model.Subject
import com.example.model.WorkLevel
import com.example.model.WorkRequest
import com.example.model.WrittenSection
import kotlinx.coroutines.delay

/**
 * Contrato único para o Motor Académico (IA) da Conecteam School.
 * 1.º gera o plano estruturado em JSON;
 * 2.º redige a introdução, cada secção separadamente e a conclusão, adaptando a linguagem à classe.
 */
interface AcademicAiRepository {
    suspend fun generatePlan(request: WorkRequest): AcademicPlan
    suspend fun writeIntroduction(request: WorkRequest, plan: AcademicPlan): List<String>
    suspend fun writeSection(request: WorkRequest, plan: AcademicPlan, section: SectionOutline): WrittenSection
    suspend fun writeConclusion(request: WorkRequest, plan: AcademicPlan): List<String>
}

/**
 * Implementação local de demonstração utilizada enquanto o Firebase AI Logic estiver desativado.
 * Produz conteúdo estruturado claramente identificado como amostra académica local,
 * sem chamadas REST diretas nem chaves de API embutidas.
 */
class PlaceholderAcademicAiRepository : AcademicAiRepository {

    override suspend fun generatePlan(request: WorkRequest): AcademicPlan {
        delay(350)
        val topicClean = request.topic.trim().ifBlank { "Tema Escolar de ${request.effectiveSubject}" }
        val focusClean = request.teacherFocus.trim().ifBlank { "Compreensão dos conceitos fundamentais e aplicação prática" }
        val sectionCount = request.level.sectionCount

        val sectionTitles = buildSectionTitles(topicClean, request.effectiveSubject, sectionCount)
        val sections = sectionTitles.mapIndexed { idx, title ->
            SectionOutline(
                number = idx + 1,
                title = title,
                objective = "Analisar $title à luz do tema \"$topicClean\" considerando o foco: $focusClean.",
                keyConcepts = listOf(
                    "Conceito central de $title",
                    "Relação com ${request.effectiveSubject}",
                    "Aplicação no contexto escolar de Angola"
                )
            )
        }

        val orientacoes = listOf(
            "Leia o trabalho completo antes da entrega e confirme o nome do professor (${request.teacherName.ifBlank { "Docente" }}) e a turma na capa.",
            "Destaque os subtemas ligados ao foco indicado: $focusClean.",
            "Reveja as referências bibliográficas ABNT no manual oficial da disciplina antes de imprimir."
        )

        val pontosCobra = listOf(
            "Domínio claro da definição principal de $topicClean.",
            "Ligação direta entre a teoria e o foco exigido: $focusClean.",
            "Clareza na introdução, desenvolvimento organizado e conclusão objetiva.",
            "Uso correto da língua portuguesa e apresentação limpa em formato ABNT."
        )

        val vozAlta = listOf(
            "1. Comece por cumprimentar o professor e a turma, apresentando o tema: \"$topicClean\".",
            "2. Explique em 2 frases por que razão este assunto é importante na disciplina de ${request.effectiveSubject}.",
            "3. Resuma os pontos principais (${sections.joinToString(", ") { it.title }}) com exemplos do dia a dia.",
            "4. Termine respondendo diretamente ao foco do professor: $focusClean."
        )

        val references = buildRealAbntReferences(request.subject, request.effectiveSubject, request.schoolClass)
        val titulo = "$topicClean: Estudo Escolar de ${request.effectiveSubject}"
        val introResumo = "[Amostra] Este trabalho aborda \"$topicClean\" no âmbito de ${request.effectiveSubject} (${request.schoolClass.label}), com foco em $focusClean."
        val conclResumo = "[Amostra] Síntese final dos resultados sobre $topicClean."

        val rawJson = buildString {
            appendLine("{")
            appendLine("  \"modo\": \"AMOSTRA_LOCAL_SEM_FIREBASE\",")
            appendLine("  \"titulo\": \"${escapeJson(titulo)}\",")
            appendLine("  \"classe\": \"${escapeJson(request.schoolClass.label)}\",")
            appendLine("  \"introducao_resumo\": \"${escapeJson(introResumo)}\",")
            appendLine("  \"seccoes\": [")
            sections.forEachIndexed { i, sec ->
                val comma = if (i < sections.lastIndex) "," else ""
                appendLine("    {\"numero\": ${sec.number}, \"titulo\": \"${escapeJson(sec.title)}\", \"objetivo\": \"${escapeJson(sec.objective)}\"}$comma")
            }
            appendLine("  ],")
            appendLine("  \"conclusao_resumo\": \"${escapeJson(conclResumo)}\",")
            appendLine("  \"orientacoes\": [${orientacoes.joinToString(", ") { "\"${escapeJson(it)}\"" }}],")
            appendLine("  \"pontos_professor_cobra\": [${pontosCobra.joinToString(", ") { "\"${escapeJson(it)}\"" }}],")
            appendLine("  \"como_explicar_em_voz_alta\": [${vozAlta.joinToString(", ") { "\"${escapeJson(it)}\"" }}],")
            appendLine("  \"referencias_abnt\": [${references.joinToString(", ") { "\"${escapeJson(it)}\"" }}]")
            append("}")
        }

        return AcademicPlan(
            titulo = titulo,
            introducaoResumo = introResumo,
            seccoes = sections,
            conclusaoResumo = conclResumo,
            orientacoes = orientacoes,
            pontosProfessorCobra = pontosCobra,
            comoExplicarEmVozAlta = vozAlta,
            referenciasAbnt = references,
            rawPlanJson = rawJson,
            isPlaceholderDemo = true
        )
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    override suspend fun writeIntroduction(request: WorkRequest, plan: AcademicPlan): List<String> {
        delay(220)
        val topic = request.topic.trim()
        val focus = request.teacherFocus.trim().ifBlank { "os aspetos essenciais da matéria" }
        val paragraphCount = when (request.level) {
            WorkLevel.RESUMO_CURTO -> 2
            WorkLevel.PADRAO -> 3
            WorkLevel.DETALHADO -> 4
        }
        val baseParagraphs = when (request.schoolClass.cycle) {
            SchoolClass.Cycle.PRIMARIO_INICIAL -> listOf(
                "[Amostra Académica] Este trabalho fala sobre $topic na disciplina de ${request.effectiveSubject}. Foi preparado com carinho para a ${request.schoolClass.label}, usando palavras simples e exemplos fáceis de imaginar no nosso dia a dia em Angola.",
                "Vamos descobrir o que significa $topic, como aparece à nossa volta e por que motivo o professor pediu para prestar atenção a $focus. Cada parte do texto ajuda a aprender passo a passo.",
                "Ao ler estas páginas, o aluno consegue acompanhar ideias curtas e claras, fazer perguntas na sala de aula e lembrar-se do mais importante na hora da explicação oral.",
                "Com este estudo simples e visual, fica muito mais fácil compreender ${request.effectiveSubject} e realizar as tarefas escolares com confiança."
            )
            SchoolClass.Cycle.ENSINO_BASE -> listOf(
                "[Amostra Académica] O presente trabalho escolar tem como tema \"$topic\", inserido no programa curricular de ${request.effectiveSubject} para a ${request.schoolClass.label}. O seu propósito principal é apresentar os conceitos de base de forma clara, organizada e acessível.",
                "A escolha e a estruturação deste conteúdo dão especial atenção ao foco orientado pelo docente: $focus. A compreensão deste eixo permite ligar a teoria aprendida na sala de aula às situações concretas da realidade angolana.",
                "Ao longo do desenvolvimento, são explorados os fundamentos essenciais, a evolução do assunto e a sua importância prática para o percurso formativo do estudante do ensino de base.",
                "Espera-se que este trabalho contribua para consolidar o conhecimento do aluno, apoiando tanto a entrega escrita segundo as normas ABNT como a apresentação oral."
            )
            SchoolClass.Cycle.SECUNDARIO, SchoolClass.Cycle.TECNICO_MEDIO -> listOf(
                "[Amostra Académica] A presente investigação escolar (${request.effectiveCourseDescription}) debruça-se sobre \"$topic\" no quadro teórico e técnico da disciplina de ${request.effectiveSubject} (${request.schoolClass.label}). No contexto do ensino secundário e técnico-profissional em Angola, o tratamento rigoroso desta temática exige articulação entre fundamentação conceptual e prática profissional.",
                "Considerando a diretriz pedagógica definida pelo docente — $focus —, este estudo procura examinar os mecanismos estruturantes, as implicações científicas, clínicas, empresariais ou tecnológicas e os critérios interpretativos associados ao objeto de análise.",
                "A estrutura do trabalho obedece a uma progressão lógica: inicia-se pela delimitação conceptual, avança-se para o desdobramento analítico em secções temáticas numeradas e culmina-se numa síntese conclusiva fundamentada.",
                "Deste modo, pretende-se oferecer ao estudante um instrumento de consulta estruturado segundo a normalização académica vigente, salvaguardando a necessidade de validação bibliográfica junto das fontes oficiais."
            )
        }
        return baseParagraphs.take(paragraphCount)
    }

    override suspend fun writeSection(
        request: WorkRequest,
        plan: AcademicPlan,
        section: SectionOutline
    ): WrittenSection {
        delay(240)
        val topic = request.topic.trim()
        val focus = request.teacherFocus.trim().ifBlank { "aplicação escolar do conteúdo" }
        val paragraphsPerSection = when (request.level) {
            WorkLevel.RESUMO_CURTO -> 3
            WorkLevel.PADRAO -> 4
            WorkLevel.DETALHADO -> 6
        }

        val pool = when (request.schoolClass.cycle) {
            SchoolClass.Cycle.PRIMARIO_INICIAL -> listOf(
                "[Amostra · Secção ${section.number}] Nesta parte vamos estudar \"${section.title}\" dentro do tema $topic. Podemos pensar nisto como um conjunto de peças que trabalham juntas para formar o conhecimento de ${request.effectiveSubject}.",
                "Quando olhamos com atenção para ${section.title}, percebemos como tudo se liga ao foco que o professor destacou: $focus. Um bom exemplo é observar o que acontece na escola, em casa ou na comunidade.",
                "Para nunca esquecer esta lição, vale a pena guardar três ideias simples: observar bem, perguntar quando houver dúvida e praticar com desenhos ou resumos curtos no caderno.",
                "Na sala de aula da ${request.schoolClass.label}, compreender ${section.title} ajuda a responder aos exercícios do manual com rapidez e segurança.",
                "Também podemos comparar ${section.title} com situações conhecidas em Angola, tornando a aprendizagem mais divertida e fácil de explicar aos colegas.",
                "Em resumo desta secção, ${section.title} mostra porque $topic é tão útil no nosso crescimento escolar."
            )
            SchoolClass.Cycle.ENSINO_BASE -> listOf(
                "[Amostra · Secção ${section.number}] O estudo de \"${section.title}\" constitui uma etapa central para entender $topic em ${request.effectiveSubject}. Nesta secção, organizam-se os princípios básicos que sustentam o funcionamento e a interpretação do fenómeno analisado.",
                "Em consonância com o foco indicado pelo professor ($focus), importa destacar como os elementos principais desta área interagem entre si. A observação sistemática permite identificar causas, características e consequências relevantes.",
                "No contexto educativo da ${request.schoolClass.label}, o domínio de ${section.title} facilita a resolução de problemas propostos nos testes e trabalhos em grupo, evitando memorizações mecânicas sem compreensão real.",
                "Além da definição teórica, a aplicação prática no quotidiano angolano demonstra a atualidade do tema $topic e reforça a ligação entre a escola e a sociedade.",
                "Convém igualmente notar que eventuais erros comuns na interpretação de ${section.title} surgem quando se ignora o contexto ou a sequência lógica dos factos e conceitos.",
                "Assim, esta secção consolida os alicerces necessários para avançar com clareza para os tópicos seguintes do trabalho."
            )
            SchoolClass.Cycle.SECUNDARIO, SchoolClass.Cycle.TECNICO_MEDIO -> listOf(
                "[Amostra · Secção ${section.number}] A análise aprofundada de \"${section.title}\" no contexto de $topic (${request.effectiveCourseDescription}) requer um enquadramento conceptual preciso no âmbito de ${request.effectiveSubject}. Na ${request.schoolClass.label}, espera-se que o estudante ultrapasse a mera descrição e estabeleça relações causais, técnicas e estruturais.",
                "Sob a perspetiva do foco académico solicitado ($focus), verifica-se que ${section.title} desempenha um papel determinante na coerência do conjunto temático. Os parâmetros metodológicos adotados permitem avaliar variáveis, pressupostos e limites interpretativos com rigor.",
                "Importa sublinhar que a literatura escolar, técnica e científica distingue dimensões complementares dentro de ${section.title}, exigindo vocabulário técnico adequado e precisão terminológica na redação académica.",
                "Ao transpor esta reflexão para a realidade socioeducativa, empresarial, clínica ou tecnológica de Angola, observa-se como os modelos estudados na ${request.schoolClass.label} fornecem ferramentas concretas para a resolução de problemas reais.",
                "Do ponto de vista avaliativo, a articulação entre os conceitos centrais desta secção e as evidências apresentadas responde diretamente aos critérios de rigor exigidos pelo corpo docente.",
                "Conclui-se, nesta etapa, que ${section.title} aprofunda a compreensão global de $topic e prepara a transição metodológica para a síntese final do trabalho."
            )
        }

        return WrittenSection(
            number = section.number,
            title = section.title,
            paragraphs = pool.take(paragraphsPerSection)
        )
    }

    override suspend fun writeConclusion(request: WorkRequest, plan: AcademicPlan): List<String> {
        delay(220)
        val topic = request.topic.trim()
        val focus = request.teacherFocus.trim().ifBlank { "as metas da disciplina" }
        return when (request.schoolClass.cycle) {
            SchoolClass.Cycle.PRIMARIO_INICIAL -> listOf(
                "[Amostra Académica] Ao terminar este trabalho sobre $topic, aprendemos de forma simples e clara os pontos principais pedidos em ${request.effectiveSubject}.",
                "Vimos também como tudo se liga a $focus e como podemos explicar estas ideias com as nossas próprias palavras na aula da ${request.schoolClass.label}."
            )
            SchoolClass.Cycle.ENSINO_BASE -> listOf(
                "[Amostra Académica] Em conclusão, o percurso realizado ao longo deste trabalho permitiu compreender os aspetos essenciais de $topic na disciplina de ${request.effectiveSubject}.",
                "A atenção dedicada ao foco do professor ($focus) mostrou-se fundamental para ligar a teoria aos exemplos práticos. Recomenda-se ao aluno rever as fontes indicadas no manual escolar antes da entrega."
            )
            SchoolClass.Cycle.SECUNDARIO, SchoolClass.Cycle.TECNICO_MEDIO -> listOf(
                "[Amostra Académica] Em síntese, a análise desenvolvida em torno de $topic evidencia a relevância estrutural desta temática para a formação académica e técnica (${request.effectiveCourseDescription}) na ${request.schoolClass.label} em ${request.effectiveSubject}.",
                "Os objetivos propostos foram alcançados mediante a abordagem sistemática do foco orientado ($focus), oferecendo base sólida para a defesa oral, estágio ou PAP. O aluno deve validar todas as referências bibliográficas antes da submissão final."
            )
        }
    }

    private fun buildSectionTitles(topic: String, subject: String, count: Int): List<String> {
        val base = listOf(
            "Enquadramento e Conceitos Fundamentais de $topic",
            "Evolução e Contexto em $subject",
            "Análise dos Elementos Principais e Aplicações Práticas",
            "Importância no Contexto Escolar e Social de Angola",
            "Desafios Atuais e Boas Práticas de Estudo",
            "Estudo Comparativo e Exemplos Comentados",
            "Síntese Crítica e Perspetivas Futuras"
        )
        return base.take(count)
    }

    private fun buildRealAbntReferences(
        subject: Subject,
        effectiveSubject: String,
        schoolClass: SchoolClass
    ): List<String> {
        val medRef = "ANGOLA. Ministério da Educação (MED). Programa Curricular de $effectiveSubject: ${schoolClass.label}. Luanda: INIDE, s.d. (Validar edição local do manual escolar)."
        val subjectSpecific = when (subject) {
            Subject.LINGUA_PORTUGUESA -> "CUNHA, Celso; CINTRA, Lindley. Nova Gramática do Português Contemporâneo. Rio de Janeiro: Lexikon / Lisboa: João Sá da Costa."
            Subject.MATEMATICA -> "IEZZI, Gelson et al. Fundamentos de Matemática Elementar. São Paulo: Atual."
            Subject.HISTORIA -> "KI-ZERBO, Joseph (ed.). História Geral da África. Brasília: UNESCO."
            Subject.GEOGRAFIA -> "SANTOS, Milton. A Natureza do Espaço: Técnica e Tempo, Razão e Emoção. São Paulo: EDUSP."
            Subject.BIOLOGIA -> "REECE, Jane B. et al. Biologia de Campbell. Porto Alegre: Artmed."
            Subject.QUIMICA -> "ATKINS, Peter; JONES, Loretta. Princípios de Química: Questionando a Vida Moderna e o Meio Ambiente. Porto Alegre: Bookman."
            Subject.FISICA -> "HALLIDAY, David; RESNICK, Robert; WALKER, Jearl. Fundamentos de Física. Rio de Janeiro: LTC."
            Subject.INGLES -> "MURPHY, Raymond. English Grammar in Use. Cambridge: Cambridge University Press."
            Subject.FILOSOFIA -> "CHAUÍ, Marilena. Convite à Filosofia. São Paulo: Ática."
            Subject.INFORMATICA -> "TANENBAUM, Andrew S. Organização Estruturada de Computadores. São Paulo: Pearson."
            Subject.EMPREENDEDORISMO -> "DORNELAS, José. Empreendedorismo: Transformando Ideias em Negócios. Rio de Janeiro: Empreende."
            Subject.OUTRA -> "SEVERINO, Antônio Joaquim. Metodologia do Trabalho Científico. São Paulo: Cortez."
        }
        val abntNorm = "ASSOCIAÇÃO BRASILEIRA DE NORMAS TÉCNICAS (ABNT). NBR 6023: Informação e documentação — Referências — Elaboração. Rio de Janeiro: ABNT."
        return listOf(medRef, subjectSpecific, abntNorm)
    }
}
