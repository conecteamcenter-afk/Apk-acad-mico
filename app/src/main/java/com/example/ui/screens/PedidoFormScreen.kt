package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.config.ConecteamConfig
import com.example.model.CoverAndPageCustomization
import com.example.model.EducationTrack
import com.example.model.HeaderFooterMode
import com.example.model.InstitutionType
import com.example.model.SchoolClass
import com.example.model.Subject
import com.example.model.WorkLevel
import com.example.ui.theme.EstudonautaCyan
import com.example.ui.theme.EstudonautaDeepSpace
import com.example.ui.theme.GoldBright
import com.example.ui.theme.NavyPrimary
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PedidoFormScreen(
    defaultStudentName: String,
    onSubmitRequest: (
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
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var studentName by remember(defaultStudentName) { mutableStateOf(defaultStudentName) }
    var selectedClass by remember { mutableStateOf(SchoolClass.CLASSE_10) }
    var classDropdownExpanded by remember { mutableStateOf(false) }

    var selectedTrack by remember { mutableStateOf(EducationTrack.ENSINO_GERAL) }
    var courseSpecialty by remember { mutableStateOf("") }

    var selectedSubject by remember { mutableStateOf(Subject.HISTORIA) }
    var subjectDropdownExpanded by remember { mutableStateOf(false) }
    var customSubjectName by remember { mutableStateOf("") }

    var topic by remember { mutableStateOf("") }
    var teacherFocus by remember { mutableStateOf("") }
    var teacherName by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf(WorkLevel.PADRAO) }

    var showCustomization by remember { mutableStateOf(false) }
    var institutionType by remember { mutableStateOf(InstitutionType.PUBLICA) }
    var institutionName by remember { mutableStateOf("Complexo Escolar N.º 1 de Luanda") }
    var customLogoUri by remember { mutableStateOf<String?>(null) }
    var headerFooterMode by remember { mutableStateOf(HeaderFooterMode.PADRAO) }
    var customHeaderText by remember { mutableStateOf("") }
    var customFooterText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            customLogoUri = uri.toString()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, EstudonautaCyan.copy(alpha = 0.5f)),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(EstudonautaDeepSpace, NavyPrimary, EstudonautaCyan.copy(alpha = 0.85f))
                        )
                    )
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.RocketLaunch,
                    contentDescription = null,
                    tint = GoldBright,
                    modifier = Modifier.size(30.dp)
                )
                Column {
                    Text(
                        text = "Missão Académica: Novo Trabalho",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Vamos a isso! Preenche os detalhes abaixo para gerarmos um trabalho estruturado ao nível da tua classe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE3F4FF)
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = studentName,
                    onValueChange = {
                        studentName = it
                        formError = null
                    },
                    label = { Text("Nome do aluno *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_student_name")
                )

                // Seletor de Classe (1.ª a 13.ª)
                ExposedDropdownMenuBox(
                    expanded = classDropdownExpanded,
                    onExpandedChange = { classDropdownExpanded = !classDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedClass.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Classe (1.ª à 13.ª)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classDropdownExpanded) },
                        supportingText = { Text(selectedClass.cycle.guidanceLabel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("order_class_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = classDropdownExpanded,
                        onDismissRequest = { classDropdownExpanded = false }
                    ) {
                        SchoolClass.entries.forEach { schoolClass ->
                            DropdownMenuItem(
                                text = { Text(schoolClass.label) },
                                onClick = {
                                    selectedClass = schoolClass
                                    if (schoolClass == SchoolClass.CLASSE_13 &&
                                        (selectedTrack == EducationTrack.ENSINO_GERAL || selectedTrack == EducationTrack.PUNIV)
                                    ) {
                                        selectedTrack = EducationTrack.TECNICOS
                                    }
                                    classDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Via de Ensino / Curso Técnico Angolano (IMAG, PUNIV, Saúde, Técnicos)
                Text(
                    text = "Via de Ensino / Curso (Angola)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EducationTrack.entries.forEach { track ->
                        FilterChip(
                            selected = selectedTrack == track,
                            onClick = {
                                selectedTrack = track
                                if (track == EducationTrack.ENSINO_GERAL) {
                                    courseSpecialty = ""
                                }
                            },
                            label = { Text(track.shortLabel) },
                            modifier = Modifier.testTag("track_chip_${track.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = selectedTrack.fullTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (selectedTrack != EducationTrack.ENSINO_GERAL) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedTrack.suggestedSpecialties.forEach { suggestion ->
                            FilterChip(
                                selected = courseSpecialty.equals(suggestion, ignoreCase = true),
                                onClick = { courseSpecialty = suggestion },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = courseSpecialty,
                        onValueChange = { courseSpecialty = it },
                        label = { Text("Especialidade / Área do Curso (ex.: ${selectedTrack.suggestedSpecialties.firstOrNull().orEmpty()})") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_course_specialty_input")
                    )
                }

                // Seletor de Disciplina
                ExposedDropdownMenuBox(
                    expanded = subjectDropdownExpanded,
                    onExpandedChange = { subjectDropdownExpanded = !subjectDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSubject.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Disciplina") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("order_subject_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = subjectDropdownExpanded,
                        onDismissRequest = { subjectDropdownExpanded = false }
                    ) {
                        Subject.entries.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj.label) },
                                onClick = {
                                    selectedSubject = subj
                                    subjectDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (selectedSubject == Subject.OUTRA) {
                    OutlinedTextField(
                        value = customSubjectName,
                        onValueChange = {
                            customSubjectName = it
                            formError = null
                        },
                        label = { Text("Qual disciplina? *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = topic,
                    onValueChange = {
                        topic = it
                        formError = null
                    },
                    label = { Text("Tema do trabalho *") },
                    placeholder = { Text("Ex.: Independência de Angola e os seus marcos históricos") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_topic_input")
                )

                OutlinedTextField(
                    value = teacherFocus,
                    onValueChange = { teacherFocus = it },
                    label = { Text("Foco do professor") },
                    placeholder = { Text("Ex.: Datas importantes, consequências sociais e defesa oral") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_focus_input")
                )

                OutlinedTextField(
                    value = teacherName,
                    onValueChange = { teacherName = it },
                    label = { Text("Nome do professor") },
                    placeholder = { Text("Ex.: Prof. Manuel António") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_teacher_input")
                )

                Text(
                    text = "Nível e Extensão do Trabalho",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkLevel.entries.forEach { lvl ->
                        val selected = selectedLevel == lvl
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLevel = lvl },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { selectedLevel = lvl }
                                    )
                                    Column {
                                        Text(
                                            text = lvl.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${lvl.pageRangeLabel} · ${lvl.sectionCount} secções",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${lvl.priceKz} ${ConecteamConfig.prices.currencySymbol}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Secção opcional: Personalizar capa e página
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCustomization = !showCustomization }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Personalizar capa e página (opcional)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${institutionType.label.substringBefore(" (")} · Cabeçalho ${headerFooterMode.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showCustomization) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expandir personalização"
                    )
                }

                AnimatedVisibility(visible = showCustomization) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Tipo de instituição", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InstitutionType.entries.forEach { type ->
                                FilterChip(
                                    selected = institutionType == type,
                                    onClick = { institutionType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = institutionName,
                            onValueChange = { institutionName = it },
                            label = {
                                Text(
                                    if (institutionType == InstitutionType.PUBLICA) {
                                        "Nome da escola pública"
                                    } else {
                                        "Nome da instituição privada"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (institutionType == InstitutionType.PUBLICA) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = ConecteamConfig.insigniaDrawableRes),
                                    contentDescription = "Insígnia da República",
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "A capa exibirá a Insígnia e o cabeçalho \"República de Angola / Ministério da Educação\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (customLogoUri != null) {
                                    AsyncImage(
                                        model = customLogoUri,
                                        contentDescription = "Logótipo da instituição privada",
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (customLogoUri == null) "Escolher logótipo" else "Alterar logótipo")
                                }
                            }
                        }

                        Text("Cabeçalho e rodapé do PDF", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeaderFooterMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = headerFooterMode == mode,
                                    onClick = { headerFooterMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        if (headerFooterMode == HeaderFooterMode.PERSONALIZADO) {
                            OutlinedTextField(
                                value = customHeaderText,
                                onValueChange = { customHeaderText = it },
                                label = { Text("Texto do cabeçalho personalizado") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = customFooterText,
                                onValueChange = { customFooterText = it },
                                label = { Text("Texto do rodapé personalizado") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (formError != null) {
            Text(
                text = formError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                when {
                    studentName.isBlank() -> formError = "Preencha o nome do aluno."
                    selectedSubject == Subject.OUTRA && customSubjectName.isBlank() -> {
                        formError = "Indique o nome da disciplina."
                    }
                    topic.trim().length < 3 -> formError = "Descreva o tema do trabalho."
                    else -> {
                        formError = null
                        onSubmitRequest(
                            studentName,
                            selectedClass,
                            selectedTrack,
                            courseSpecialty,
                            selectedSubject,
                            customSubjectName,
                            topic,
                            teacherFocus,
                            teacherName,
                            selectedLevel,
                            CoverAndPageCustomization(
                                enabled = showCustomization,
                                institutionType = institutionType,
                                institutionName = institutionName,
                                customLogoUri = customLogoUri,
                                headerFooterMode = headerFooterMode,
                                customHeaderText = customHeaderText,
                                customFooterText = customFooterText
                            )
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("generate_work_button")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Gerar Trabalho (${selectedLevel.priceKz} ${ConecteamConfig.prices.currencySymbol})")
        }
    }
}
