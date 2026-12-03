package com.example.model

import com.example.config.ConecteamConfig
import java.util.UUID

enum class SchoolClass(
    val label: String,
    val number: Int,
    val cycle: Cycle
) {
    CLASSE_1("1.ª Classe", 1, Cycle.PRIMARIO_INICIAL),
    CLASSE_2("2.ª Classe", 2, Cycle.PRIMARIO_INICIAL),
    CLASSE_3("3.ª Classe", 3, Cycle.PRIMARIO_INICIAL),
    CLASSE_4("4.ª Classe", 4, Cycle.PRIMARIO_INICIAL),
    CLASSE_5("5.ª Classe", 5, Cycle.ENSINO_BASE),
    CLASSE_6("6.ª Classe", 6, Cycle.ENSINO_BASE),
    CLASSE_7("7.ª Classe", 7, Cycle.ENSINO_BASE),
    CLASSE_8("8.ª Classe", 8, Cycle.ENSINO_BASE),
    CLASSE_9("9.ª Classe", 9, Cycle.ENSINO_BASE),
    CLASSE_10("10.ª Classe", 10, Cycle.SECUNDARIO),
    CLASSE_11("11.ª Classe", 11, Cycle.SECUNDARIO),
    CLASSE_12("12.ª Classe", 12, Cycle.SECUNDARIO),
    CLASSE_13("13.ª Classe", 13, Cycle.TECNICO_MEDIO);

    enum class Cycle(val guidanceLabel: String) {
        PRIMARIO_INICIAL("1.ª–4.ª: Linguagem simples, clara e visual (Times 14 pt)"),
        ENSINO_BASE("5.ª–9.ª: Linguagem escolar clara e estruturada (Times 12 pt)"),
        SECUNDARIO("10.ª–12.ª: Rigor académico e argumentação crítica (Times 12 pt)"),
        TECNICO_MEDIO("13.ª Classe: Rigor técnico-profissional, prática e PAP (Times 12 pt)")
    }
}

enum class EducationTrack(
    val shortLabel: String,
    val fullTitle: String,
    val suggestedSpecialties: List<String>
) {
    ENSINO_GERAL(
        shortLabel = "Ensino Geral",
        fullTitle = "Ensino Geral (1.ª–12.ª Classe)",
        suggestedSpecialties = emptyList()
    ),
    IMAG(
        shortLabel = "IMAG",
        fullTitle = "IMAG · Instituto Médio de Administração e Gestão (10.ª–13.ª)",
        suggestedSpecialties = listOf(
            "Contabilidade e Gestão",
            "Gestão Empresarial",
            "Finanças",
            "Comércio e Marketing",
            "Informática de Gestão",
            "Secretariado"
        )
    ),
    PUNIV(
        shortLabel = "PUNIV",
        fullTitle = "PUNIV / Pré-Universitário (10.ª–12.ª)",
        suggestedSpecialties = listOf(
            "Ciências Físicas e Biológicas",
            "Ciências Económicas e Jurídicas",
            "Ciências Humanas"
        )
    ),
    SAUDE(
        shortLabel = "Saúde",
        fullTitle = "Saúde · Instituto Médio de Saúde (10.ª–13.ª)",
        suggestedSpecialties = listOf(
            "Enfermagem Geral",
            "Análises Clínicas",
            "Farmácia",
            "Fisioterapia",
            "Saúde Pública",
            "Estomatologia"
        )
    ),
    TECNICOS(
        shortLabel = "Técnicos",
        fullTitle = "Cursos Técnicos / Politécnicos (10.ª–13.ª)",
        suggestedSpecialties = listOf(
            "Informática",
            "Eletricidade e Instalações",
            "Mecânica",
            "Construção Civil",
            "Telecomunicações",
            "Petróleos e Gás",
            "Agronomia"
        )
    )
}

enum class Subject(val label: String) {
    LINGUA_PORTUGUESA("Língua Portuguesa"),
    MATEMATICA("Matemática"),
    HISTORIA("História"),
    GEOGRAFIA("Geografia"),
    BIOLOGIA("Biologia"),
    QUIMICA("Química"),
    FISICA("Física"),
    INGLES("Inglês"),
    FILOSOFIA("Filosofia"),
    INFORMATICA("Informática"),
    EMPREENDEDORISMO("Empreendedorismo"),
    OUTRA("Outra")
}

enum class WorkLevel(
    val label: String,
    val pageRangeLabel: String,
    val minPages: Int,
    val maxPages: Int,
    val sectionCount: Int,
    val priceKz: Int
) {
    RESUMO_CURTO(
        label = "Resumo curto",
        pageRangeLabel = "6–7 páginas",
        minPages = 6,
        maxPages = 7,
        sectionCount = 3,
        priceKz = ConecteamConfig.prices.resumoCurtoKz
    ),
    PADRAO(
        label = "Padrão",
        pageRangeLabel = "10–13 páginas",
        minPages = 10,
        maxPages = 13,
        sectionCount = 5,
        priceKz = ConecteamConfig.prices.padraoKz
    ),
    DETALHADO(
        label = "Detalhado",
        pageRangeLabel = "17–20 páginas",
        minPages = 17,
        maxPages = 20,
        sectionCount = 7,
        priceKz = ConecteamConfig.prices.detalhadoKz
    )
}

enum class InstitutionType(val label: String) {
    PUBLICA("Escola Pública (Insígnia da República)"),
    PRIVADA("Instituição Privada (Nome + Logótipo)")
}

enum class HeaderFooterMode(val label: String) {
    PADRAO("Padrão"),
    PERSONALIZADO("Personalizado"),
    NENHUM("Nenhum (só número da página)")
}

data class StudentProfile(
    val fullName: String,
    val whatsappNumber: String,
    val email: String = ""
)

data class CoverAndPageCustomization(
    val enabled: Boolean = false,
    val institutionType: InstitutionType = InstitutionType.PUBLICA,
    val institutionName: String = "Complexo Escolar Conecteam",
    val customLogoUri: String? = null,
    val headerFooterMode: HeaderFooterMode = HeaderFooterMode.PADRAO,
    val customHeaderText: String = "",
    val customFooterText: String = ""
)

data class WorkRequest(
    val studentName: String,
    val schoolClass: SchoolClass,
    val educationTrack: EducationTrack = EducationTrack.ENSINO_GERAL,
    val courseSpecialty: String = "",
    val subject: Subject,
    val customSubjectName: String = "",
    val topic: String,
    val teacherFocus: String,
    val teacherName: String,
    val level: WorkLevel,
    val customization: CoverAndPageCustomization = CoverAndPageCustomization()
) {
    val effectiveSubject: String
        get() = if (subject == Subject.OUTRA && customSubjectName.isNotBlank()) {
            customSubjectName.trim()
        } else {
            subject.label
        }

    val effectiveCourseDescription: String
        get() = buildString {
            append(educationTrack.shortLabel)
            if (courseSpecialty.isNotBlank()) {
                append(" — ${courseSpecialty.trim()}")
            }
        }
}

data class SectionOutline(
    val number: Int,
    val title: String,
    val objective: String,
    val keyConcepts: List<String>
)

data class AcademicPlan(
    val titulo: String,
    val introducaoResumo: String,
    val seccoes: List<SectionOutline>,
    val conclusaoResumo: String,
    val orientacoes: List<String>,
    val pontosProfessorCobra: List<String>,
    val comoExplicarEmVozAlta: List<String>,
    val referenciasAbnt: List<String>,
    val rawPlanJson: String,
    val isPlaceholderDemo: Boolean = true
)

data class WrittenSection(
    val number: Int,
    val title: String,
    val paragraphs: List<String>
)

data class AcademicWork(
    val id: String = UUID.randomUUID().toString(),
    val orderNumber: String,
    val request: WorkRequest,
    val plan: AcademicPlan,
    val introducaoParagraphs: List<String>,
    val seccoesEscritas: List<WrittenSection>,
    val conclusaoParagraphs: List<String>,
    val totalPages: Int,
    val sectionPageMap: Map<String, Int>,
    val protectedFileContent: String,
    val protectedFileName: String,
    val orderCodeToken: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SavedProtectedOrder(
    val orderNumber: String,
    val title: String,
    val subject: String,
    val schoolClassLabel: String,
    val totalPages: Int,
    val priceKz: Int,
    val orderCodeToken: String,
    val protectedFilePath: String,
    val createdAtMillis: Long
)

data class ProofAttachment(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long
)

data class ProofVerificationResult(
    val pareceValido: Boolean,
    val valorDetetado: String,
    val destinoDetetado: String,
    val metodoDetetado: String,
    val referenciaTransacao: String,
    val estadoTransacao: String,
    val resumo: String
)
