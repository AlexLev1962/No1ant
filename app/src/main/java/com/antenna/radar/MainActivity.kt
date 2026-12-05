package com.antenna.radar

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antenna.radar.data.ExportHelper
import com.antenna.radar.model.AntennaPaper
import com.antenna.radar.model.YearlyCount
import com.antenna.radar.ui.AntennaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AntennaRadarApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntennaRadarApp(vm: AntennaViewModel = viewModel()) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val searchResults by vm.searchResults.collectAsState()
    val savedPapers by vm.savedPapers.collectAsState()
    val trends by vm.yearlyTrends.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("СВЧ Антенна Радар (2006–2026)") }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Поиск") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                    label = { Text("Тренды") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                    label = { Text("База (${savedPapers.size})") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Настройки") }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            statusMsg?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            when (selectedTab) {
                0 -> SearchScreen(vm, searchResults, isLoading)
                1 -> TrendsScreen(trends, searchResults)
                2 -> SavedDatabaseScreen(vm, savedPapers)
                3 -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
fun SearchScreen(vm: AntennaViewModel, results: List<AntennaPaper>, isLoading: Boolean) {
    var query by remember { mutableStateOf("microwave phased array antenna") }
    var yearFrom by remember { mutableIntStateOf(2006) }
    var yearTo by remember { mutableIntStateOf(2026) }
    var useOpenAlex by remember { mutableStateOf(true) }
    var useArxiv by remember { mutableStateOf(true) }
    var useCrossref by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val runSearch = {
        val cleanQuery = query.replace("\n", " ").trim()
        if (cleanQuery.isNotEmpty() && (useOpenAlex || useArxiv || useCrossref)) {
            query = cleanQuery
            keyboard?.hide()
            focusManager.clearFocus()
            vm.search(cleanQuery, yearFrom, yearTo, useOpenAlex, useArxiv, useCrossref)
        }
    }

    val presets = listOf(
        "ФАР / Phased Array" to "microwave phased array antenna",
        "RIS / Метаповерхности" to "metasurface RIS microwave antenna",
        "mmWave / Ka-band" to "millimeter wave Ka-band antenna",
        "Patch / Microstrip" to "microstrip patch microwave antenna",
        "MIMO" to "massive MIMO microwave antenna"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.replace("\n", "") },
                label = { Text("Запрос (англ. для OpenAlex / arXiv)") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Очистить")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { runSearch() },
                    onDone = { runSearch() }
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, q) ->
                    AssistChip(onClick = { query = q }, label = { Text(label) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Годы: $yearFrom – $yearTo", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = yearFrom == 2006, onClick = { yearFrom = 2006; yearTo = 2026 }, label = { Text("20 лет (2006–2026)") })
                FilterChip(selected = yearFrom == 2021, onClick = { yearFrom = 2021; yearTo = 2026 }, label = { Text("5 лет") })
                FilterChip(selected = yearFrom == 2025, onClick = { yearFrom = 2025; yearTo = 2026 }, label = { Text("Новые") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = useOpenAlex, onClick = { useOpenAlex = !useOpenAlex }, label = { Text("OpenAlex") })
                FilterChip(selected = useArxiv, onClick = { useArxiv = !useArxiv }, label = { Text("arXiv") })
                FilterChip(selected = useCrossref, onClick = { useCrossref = !useCrossref }, label = { Text("Crossref") })
            }
            Button(
                onClick = { runSearch() },
                enabled = !isLoading && query.isNotBlank() && (useOpenAlex || useArxiv || useCrossref),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "Идёт поиск..." else "Искать и извлечь параметры")
            }
        }
        itemsIndexed(results, key = { idx, paper -> "${idx}_${paper.id}" }) { _, paper ->
            PaperCard(paper = paper, onSave = { vm.analyzeAndSave(paper) })
        }
    }
}

@Composable
fun PaperCard(
    paper: AntennaPaper,
    onSave: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${paper.year} • ${paper.source} • Цитирований: ${paper.citedByCount}", style = MaterialTheme.typography.labelSmall)
            Text(paper.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("${paper.authors} — ${paper.venue}", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text("Тип: ${paper.antennaType} | Диапазон: ${paper.frequencyBand}", style = MaterialTheme.typography.bodySmall)
            Text("КУ: ${paper.gainDbi} | КСВН/S11: ${paper.vswrOrS11} | Подложка: ${paper.substrate}", style = MaterialTheme.typography.bodySmall)
            if (paper.aiSummary.isNotBlank()) {
                Text("AI: ${paper.aiSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (paper.doiUrl.isNotBlank()) {
                    TextButton(onClick = {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paper.doiUrl)))
                    }) { Text("Открыть DOI/PDF", maxLines = 1) }
                }
                onSave?.let {
                    FilledTonalButton(onClick = it) { Text("В базу", maxLines = 1) }
                }
                onDelete?.let {
                    TextButton(onClick = it) { Text("Удалить", maxLines = 1) }
                }
            }
        }
    }
}

@Composable
fun TrendsScreen(trends: List<YearlyCount>, papers: List<AntennaPaper>) {
    val barColor = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Динамика публикаций (2006–2026)", style = MaterialTheme.typography.titleMedium)
        if (trends.isEmpty()) {
            Text("Выполните поиск по OpenAlex на вкладке «Поиск», чтобы построить график за 20 лет.")
        } else {
            val maxCount = (trends.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
            Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                val barW = size.width / trends.size.coerceAtLeast(1)
                trends.forEachIndexed { idx, item ->
                    val h = (item.count.toFloat() / maxCount) * size.height
                    drawRect(
                        color = barColor,
                        topLeft = Offset(idx * barW + 2f, size.height - h),
                        size = Size((barW - 4f).coerceAtLeast(2f), h)
                    )
                }
            }
            Text(
                "Всего найдено в OpenAlex по годам: ${trends.sumOf { it.count }} публикаций. Пик: ${trends.maxByOrNull { it.count }?.year ?: "—"} г.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        val topCited = papers.sortedByDescending { it.citedByCount }.take(3)
        if (topCited.isNotEmpty()) {
            Text("Топ цитируемых из выборки:", style = MaterialTheme.typography.titleSmall)
            topCited.forEach {
                Text("• [${it.year}, ${it.citedByCount} цит.] ${it.title}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun SavedDatabaseScreen(vm: AntennaViewModel, saved: List<AntennaPaper>) {
    val ctx = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { ExportHelper.exportCsv(ctx, saved) },
                enabled = saved.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("Экспорт CSV") }
            FilledTonalButton(
                onClick = { ExportHelper.exportMarkdownForNotebook(ctx, saved) },
                enabled = saved.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("В NotebookLM (.md)") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(saved, key = { it.id }) { paper ->
                PaperCard(paper = paper, onDelete = { vm.deleteSaved(paper) })
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AntennaViewModel) {
    val currentKey by vm.geminiApiKey.collectAsState()
    val digestEnabled by vm.digestEnabled.collectAsState()
    var keyInput by remember(currentKey) { mutableStateOf(currentKey) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Настройки агента", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = { Text("Gemini API Key (опционально для глубокого AI-разбора)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { vm.saveApiKey(keyInput) }) {
            Text("Сохранить ключ")
        }
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Ежедневный дайджест новых статей", style = MaterialTheme.typography.bodyLarge)
                Text("Фоновая проверка arXiv и уведомления", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = digestEnabled, onCheckedChange = { vm.toggleDigest(it) })
        }
    }
}
