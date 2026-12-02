package com.vazhniedaty.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.vazhniedaty.app.data.DATE_TIME_PATTERN
import com.vazhniedaty.app.data.ImportantDate
import com.vazhniedaty.app.data.buildExportJson
import com.vazhniedaty.app.data.decodeDates
import com.vazhniedaty.app.data.darkThemeKey
import com.vazhniedaty.app.data.dataStore
import com.vazhniedaty.app.data.datesKey
import com.vazhniedaty.app.data.elapsedFor
import com.vazhniedaty.app.data.elapsedValues
import com.vazhniedaty.app.data.encodeDates
import com.vazhniedaty.app.data.milestoneText
import com.vazhniedaty.app.data.parseDates
import com.vazhniedaty.app.data.plural
import com.vazhniedaty.app.data.totalDaysFor
import com.vazhniedaty.app.widget.DateWidgetProvider
import com.vazhniedaty.app.widget.WidgetConfigActivity
import com.vazhniedaty.app.widget.WidgetPrefs
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LightBackground = Color(0xFFF4F5F7)
private val LightSurface = Color.White
private val LightText = Color(0xFF20242A)
private val LightMuted = Color(0xFF707984)
private val LightLine = Color(0xFFE5E8EB)
private val LightAccent = Color(0xFF5F746D)
private val LightDanger = Color(0xFFA34848)

private val DarkBackground = Color(0xFF171B1C)
private val DarkSurface = Color(0xFF222829)
private val DarkText = Color(0xFFEEF1EF)
private val DarkMuted = Color(0xFFAAB3B1)
private val DarkLine = Color(0xFF343D3D)
private val DarkAccent = Color(0xFF9BB8AE)
private val DarkDanger = Color(0xFFEF9696)

/** Набор цветов текущей темы, чтобы не таскать по 8 параметров в каждую функцию. */
private data class Palette(
    val background: Color,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val danger: Color
)

/** Один выпуск приложения — строка в «Истории версий». Новые выпуски добавляются сверху. */
private data class Release(
    val version: String,
    val date: String,
    val headline: String,
    val changes: List<String>
)

private val RELEASES = listOf(
    Release(
        version = "1.6",
        date = "30.11.2026",
        headline = "Виджет: настройка с телефона",
        changes = listOf(
            "Если рабочий стол не открыл выбор даты при добавлении, нажатие на виджет открывает выбор даты.",
            "Меню приложения → «Настроить виджет»: список виджетов на экране, у каждого своя дата и оформление.",
            "Заголовок экрана настройки больше не уезжает под строку состояния (Android 15+).",
            "Длинное название в виджете 4×2 больше не съедает строку «всего N дней»."
        )
    ),
    Release(
        version = "1.5",
        date = "30.11.2026",
        headline = "Виджет на главный экран",
        changes = listOf(
            "Виджет показывает выбранную дату на рабочем столе — без открытия приложения.",
            "Размеры: 1×1 — только число дней, 2×1 — название и цифры в строку, 2×2 и больше — подробно.",
            "У каждого виджета своя дата, тема и подписи; размер меняется долгим нажатием.",
            "Цифры обновляются сами — и после каждого изменения в приложении."
        )
    ),
    Release(
        version = "1.4",
        date = "21.11.2026",
        headline = "Своя иконка",
        changes = listOf(
            "Новая иконка приложения — карточка записи на шалфейном фоне вместо стандартной заглушки.",
            "Есть круглая и монохромная версии — подгоняется под форму иконок на телефоне."
        )
    ),
    Release(
        version = "1.3",
        date = "21.11.2026",
        headline = "История версий внизу экрана",
        changes = listOf(
            "Внизу экрана — полоса «История версий»: сразу видно, какая версия стоит сейчас.",
            "Нажатие открывает список всех выпусков: что появилось и когда.",
            "Подсказки в раскрытой карточке приведены в порядок."
        )
    ),
    Release(
        version = "1.2",
        date = "21.11.2026",
        headline = "Меню действий на карточке",
        changes = listOf(
            "Кнопка с тремя точками на каждой карточке: Изменить, Добавить новую, Удалить.",
            "Удаление — с подтверждением; сразу после удаления запись можно вернуть."
        )
    ),
    Release(
        version = "1.1",
        date = "21.11.2026",
        headline = "Широкие карточки и резервные копии",
        changes = listOf(
            "Одна запись — одна широкая карточка, раскрывается нажатием.",
            "Дополнительная информация к записи и круглые даты.",
            "Экспорт и импорт JSON, сохранение PDF, отмена удаления."
        )
    ),
    Release(
        version = "1.0",
        date = "21.11.2026",
        headline = "Первый выпуск",
        changes = listOf(
            "Список важных дат: крупные цифры «сколько прошло» — годы, месяцы, дни, часы, минуты.",
            "Светлая и тёмная тема."
        )
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ImportantDatesApp(dataStore) }
    }

    /**
     * Виджет перерисовывается и при простом выходе приложения на передний
     * план: так цифры обновляются сразу после обновления APK, не дожидаясь
     * таймера лаунчера (который мог уже успеть выйти из расписания).
     */
    override fun onResume() {
        super.onResume()
        DateWidgetProvider.refreshAll(applicationContext)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportantDatesApp(dataStore: DataStore<Preferences>) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val dates by dataStore.data.map { decodeDates(it[datesKey]) }.collectAsState(initial = emptyList())
    val isDark by dataStore.data.map { it[darkThemeKey] ?: false }.collectAsState(initial = false)

    val palette = if (isDark) {
        Palette(DarkBackground, DarkSurface, DarkText, DarkMuted, DarkLine, DarkAccent, DarkDanger)
    } else {
        Palette(LightBackground, LightSurface, LightText, LightMuted, LightLine, LightAccent, LightDanger)
    }

    var expandedId by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<ImportantDate?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ImportantDate?>(null) }
    var importPreview by remember { mutableStateOf<List<ImportantDate>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var widgetHelpOpen by remember { mutableStateOf(false) }
    var widgetSettingsOpen by remember { mutableStateOf(false) }

    // Виджеты, которые уже стоят на главном экране. У каждого своя дата,
    // поэтому настраивать приходится по отдельности.
    val placedWidgetIds = remember(widgetSettingsOpen, dates) {
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, DateWidgetProvider::class.java))
            .toList()
    }

    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "—"
    }

    fun persist(items: List<ImportantDate>) {
        scope.launch {
            dataStore.edit { it[datesKey] = encodeDates(items) }
            // Виджет на главном экране живёт на тех же данных — обновляем сразу,
            // иначе на рабочем столе остались бы старые цифры.
            DateWidgetProvider.refreshAll(context)
        }
    }

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    /** Поставить виджет, не выходя из приложения (Android 8 и новее). */
    fun pinWidget(showHelpOnFailure: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, DateWidgetProvider::class.java)
        val requested = runCatching { manager.requestPinAppWidget(provider, null, null) }
            .getOrDefault(false)
        if (requested) {
            notify("Виджет добавлен на экран")
        } else if (showHelpOnFailure) {
            widgetHelpOpen = true
        } else {
            notify("Рабочий стол не умеет ставить виджет сам: долгое нажатие на нём → «Виджеты» → «Важные даты»")
        }
    }

    /**
     * Открыть экран настройки конкретного виджета.
     *
     * Нужен потому, что не все рабочие столы показывают у виджета пункт
     * «Настроить» (ColorOS, например, предлагает только «Переименовать» и
     * «Удалить»), а при добавлении экран настройки может не открыться вовсе.
     */
    fun openWidgetConfig(widgetId: Int) {
        val intent = Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { notify("Не удалось открыть настройку виджета") }
    }

    fun deleteItem(item: ImportantDate) {
        val snapshot = dates
        persist(dates.filterNot { it.id == item.id })
        if (expandedId == item.id) expandedId = null
        scope.launch {
            val result = snackbar.showSnackbar(
                message = "Удалено: ${item.title}",
                actionLabel = "Вернуть",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) persist(snapshot)
        }
    }

    fun exportJson(items: List<ImportantDate>) = buildExportJson(items)

    fun shareJson(items: List<ImportantDate>) {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, "vazhnye-daty-${LocalDate.now()}.json")
            file.writeText(exportJson(items))
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Важные даты — резервная копия")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Отправить JSON"))
        } catch (e: Exception) {
            notify("Не удалось отправить файл: ${e.message}")
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportJson(dates).toByteArray()) }
            }.onSuccess { notify("JSON сохранён") }
                .onFailure { notify("Ошибка сохранения: ${it.message}") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                val parsed = parseDates(text.orEmpty())
                if (parsed == null) notify("Не удалось прочитать файл — это не экспорт «Важных дат»")
                else if (parsed.isEmpty()) notify("В файле нет записей")
                else importPreview = parsed
            }.onFailure { notify("Ошибка чтения: ${it.message}") }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            runCatching { writePdf(context, uri, dates, palette) }
                .onSuccess { notify("PDF сохранён") }
                .onFailure { notify("Ошибка PDF: ${it.message}") }
        }
    }

    MaterialTheme {
        Scaffold(
            containerColor = palette.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Важные даты", fontWeight = FontWeight.Bold, color = palette.text, fontSize = 23.sp)
                            Text("Важное — наглядно и спокойно", color = palette.muted, fontSize = 12.sp)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            scope.launch {
                                dataStore.edit { it[darkThemeKey] = !isDark }
                                // Виджеты в режиме «Как в приложении» должны
                                // перекраситься вместе с экраном.
                                DateWidgetProvider.refreshAll(context)
                            }
                        }) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Переключить тему",
                                tint = palette.text
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Ещё", tint = palette.text)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Виджет на экран") },
                                    leadingIcon = { Icon(Icons.Default.Widgets, null, Modifier.size(18.dp)) },
                                    onClick = { menuOpen = false; pinWidget(showHelpOnFailure = true) }
                                )
                                if (placedWidgetIds.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Настроить виджет") },
                                        leadingIcon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; widgetSettingsOpen = true }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Экспорт JSON в файл") },
                                    onClick = { menuOpen = false; exportJsonLauncher.launch("vazhnye-daty-${LocalDate.now()}.json") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Отправить JSON в другое приложение") },
                                    onClick = { menuOpen = false; shareJson(dates) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Импорт JSON из файла") },
                                    onClick = { menuOpen = false; importLauncher.launch(arrayOf("*/*")) }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Сохранить PDF") },
                                    onClick = { menuOpen = false; exportPdfLauncher.launch("vazhnye-daty-${LocalDate.now()}.pdf") }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("История версий") },
                                    leadingIcon = { Icon(Icons.Default.History, null, Modifier.size(18.dp)) },
                                    onClick = { menuOpen = false; historyOpen = true }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background)
                )
            },
            bottomBar = {
                HistoryBar(
                    versionName = versionName,
                    palette = palette,
                    onOpen = { historyOpen = true }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { editing = null; showEditor = true },
                    containerColor = palette.accent,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Add, contentDescription = "Добавить дату") }
            }
        ) { padding ->
            if (dates.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text("Нажмите +, чтобы добавить первую важную дату", color = palette.muted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(Modifier.height(4.dp)) }
                    items(dates, key = { it.id }) { item ->
                        DateCard(
                            item = item,
                            expanded = expandedId == item.id,
                            palette = palette,
                            onToggle = { expandedId = if (expandedId == item.id) null else item.id },
                            onEdit = { editing = item; showEditor = true },
                            onAddNew = { editing = null; showEditor = true },
                            onDeleteRequest = { deleteTarget = item }
                        )
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }

        if (showEditor) {
            DateEditorDialog(
                initial = editing,
                palette = palette,
                onDismiss = { showEditor = false },
                onSave = { title, startedAt, notes ->
                    val updated = if (editing == null) {
                        dates + ImportantDate(System.currentTimeMillis(), title, startedAt, notes)
                    } else {
                        dates.map {
                            if (it.id == editing!!.id) it.copy(title = title, startedAt = startedAt, notes = notes)
                            else it
                        }
                    }
                    persist(updated)
                    showEditor = false
                }
            )
        }

        deleteTarget?.let { item ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null },
                containerColor = palette.surface,
                title = { Text("Удалить запись?", color = palette.text, fontSize = 19.sp) },
                text = {
                    Text(
                        "«${item.title}» будет удалена безвозвратно. Сразу после удаления её можно вернуть кнопкой «Вернуть».",
                        color = palette.muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { deleteTarget = null; deleteItem(item) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.danger)
                    ) { Text("Удалить") }
                },
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }) { Text("Отмена", color = palette.muted) }
                }
            )
        }

        importPreview?.let { parsed ->
            AlertDialog(
                onDismissRequest = { importPreview = null },
                containerColor = palette.surface,
                title = { Text("Импорт: ${parsed.size} ${plural(parsed.size, "запись", "записи", "записей")}", color = palette.text) },
                text = { Text("Добавить к текущим (${dates.size}) или заменить всё? Совпадающие по id записи не задвоятся.", color = palette.muted) },
                confirmButton = {
                    Button(
                        onClick = {
                            val merged = (dates + parsed).distinctBy { it.id }
                            persist(merged)
                            importPreview = null
                            notify("Добавлено, всего ${merged.size}")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) { Text("Добавить") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { importPreview = null }) { Text("Отмена", color = palette.muted) }
                        TextButton(onClick = {
                            persist(parsed)
                            importPreview = null
                            notify("Заменено, всего ${parsed.size}")
                        }) { Text("Заменить всё", color = palette.danger) }
                    }
                }
            )
        }

        if (historyOpen) {
            AlertDialog(
                onDismissRequest = { historyOpen = false },
                containerColor = palette.surface,
                title = {
                    Text("История версий", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        Modifier
                            .heightIn(max = 430.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            "Сейчас установлена версия $versionName",
                            color = palette.muted,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        RELEASES.forEachIndexed { index, release ->
                            ReleaseRow(
                                release = release,
                                isCurrent = release.version == versionName,
                                palette = palette
                            )
                            if (index != RELEASES.lastIndex) {
                                Spacer(Modifier.height(12.dp))
                                HorizontalDivider(color = palette.line)
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { historyOpen = false },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) { Text("Понятно") }
                }
            )
        }

        if (widgetHelpOpen) {
            AlertDialog(
                onDismissRequest = { widgetHelpOpen = false },
                containerColor = palette.surface,
                title = {
                    Text("Виджет на главный экран", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            "Выбранная дата живёт на рабочем столе — приложение открывать не нужно. У каждого виджета своя дата и оформление.",
                            color = palette.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        WidgetSizeHint("1×1", "только число дней — как счётчик", palette)
                        WidgetSizeHint("2×1", "название и цифры в одну строку", palette)
                        WidgetSizeHint("2×2 и больше", "подробно: дата начала, разбивка, круглая дата", palette)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Как это устроено:",
                            color = palette.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "• при добавлении обычно сразу открывается выбор даты;\n" +
                                "• если экран настройки не открылся, нажмите на виджет — он покажет выбор даты;\n" +
                                "• у настроенного виджета дату и оформление меняют в приложении: меню → «Настроить виджет»;\n" +
                                "• размер — долгое нажатие на виджет → «Изменить размер» или потянуть за угол;\n" +
                                "• нажатие на настроенный виджет открывает приложение.",
                            color = palette.muted,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { widgetHelpOpen = false; pinWidget(showHelpOnFailure = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                    ) { Text("Поставить виджет") }
                },
                dismissButton = {
                    TextButton(onClick = { widgetHelpOpen = false }) { Text("Закрыть", color = palette.muted) }
                }
            )
        }

        if (widgetSettingsOpen) {
            AlertDialog(
                onDismissRequest = { widgetSettingsOpen = false },
                containerColor = palette.surface,
                title = {
                    Text("Настройка виджета", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            "У каждого виджета на главном экране своя дата и своё оформление.",
                            color = palette.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        placedWidgetIds.forEachIndexed { index, widgetId ->
                            val config = WidgetPrefs.load(context, widgetId)
                            val titles = config?.dateIds.orEmpty().mapNotNull { dateId ->
                                dates.firstOrNull { it.id == dateId }?.title
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Виджет ${index + 1}",
                                        color = palette.text,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        if (titles.isEmpty()) "дата не выбрана" else titles.joinToString(", "),
                                        color = palette.muted,
                                        fontSize = 12.sp
                                    )
                                }
                                TextButton(onClick = {
                                    widgetSettingsOpen = false
                                    openWidgetConfig(widgetId)
                                }) {
                                    Text("Изменить", color = palette.accent, fontSize = 13.sp)
                                }
                            }
                        }
                        if (placedWidgetIds.isEmpty()) {
                            Text(
                                "На главном экране пока нет виджетов: пункт «Виджет на экран» добавит первый.",
                                color = palette.muted,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { widgetSettingsOpen = false }) { Text("Закрыть", color = palette.muted) }
                }
            )
        }
    }
}

/** Строка «размер — что видно» в подсказке про виджет. */
@Composable
private fun WidgetSizeHint(size: String, meaning: String, palette: Palette) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(palette.accent.copy(alpha = 0.14f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(size, color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.size(8.dp))
        Text(meaning, color = palette.muted, fontSize = 12.5.sp, lineHeight = 17.sp)
    }
}

/** Постоянная полоса внизу экрана: какая версия сейчас и вход в список выпусков. */
@Composable
private fun HistoryBar(versionName: String, palette: Palette, onOpen: () -> Unit) {
    Surface(color = palette.surface) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = palette.line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen() }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "История версий",
                    color = palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        "сейчас $versionName",
                        color = palette.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = "Открыть историю версий",
                    tint = palette.muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Один выпуск в диалоге «История версий». */
@Composable
private fun ReleaseRow(release: Release, isCurrent: Boolean, palette: Palette) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Версия ${release.version}",
                color = if (isCurrent) palette.accent else palette.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (isCurrent) {
                Spacer(Modifier.size(8.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        "сейчас",
                        color = palette.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(8.dp))
            Text(release.date, color = palette.muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            release.headline,
            color = palette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp
        )
        release.changes.forEach { change ->
            Text(
                "• $change",
                color = palette.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun DateCard(
    item: ImportantDate,
    expanded: Boolean,
    palette: Palette,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onAddNew: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val elapsed = elapsedFor(item.startedAt)
    val values = elapsedValues(elapsed)
    val totalDays = totalDaysFor(item.startedAt)
    val milestone = milestoneText(item, totalDays)
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier
                .animateContentSize()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(palette.accent))
                Spacer(Modifier.size(10.dp))
                Text(
                    item.title,
                    color = palette.text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(22.dp)
                )
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Действия с записью",
                            tint = palette.muted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Изменить", fontSize = 15.sp) },
                            leadingIcon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp)) },
                            onClick = { menuOpen = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Добавить новую", fontSize = 15.sp) },
                            leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(18.dp)) },
                            onClick = { menuOpen = false; onAddNew() }
                        )
                        HorizontalDivider(color = palette.line)
                        DropdownMenuItem(
                            text = { Text("Удалить", color = palette.danger, fontSize = 15.sp) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, Modifier.size(18.dp), tint = palette.danger) },
                            onClick = { menuOpen = false; onDeleteRequest() }
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Начало: ${item.startedAt.format(DATE_TIME_PATTERN)}",
                color = palette.muted,
                fontSize = 12.5.sp
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                values.forEach { value ->
                    Column(Modifier.weight(1f)) {
                        Text(value.first.toString(), fontSize = 29.sp, fontWeight = FontWeight.Bold, color = palette.text)
                        Text(value.second, color = palette.muted, fontSize = 10.5.sp, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (totalDays >= 0) {
                Text(
                    "всего $totalDays ${plural(totalDays, "день", "дня", "дней")}",
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    "до начала ${-totalDays} ${plural(-totalDays, "день", "дня", "дней")}",
                    color = palette.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (expanded) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.line)
                Spacer(Modifier.height(12.dp))
                Text("Дополнительная информация", color = palette.muted, fontSize = 11.5.sp)
                Spacer(Modifier.height(5.dp))
                Text(
                    item.notes.ifBlank { "Пока ничего не записано. Заполнить можно через меню → «Изменить»." },
                    color = if (item.notes.isBlank()) palette.muted else palette.text,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp
                )
                if (milestone != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(milestone, color = palette.accent, fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Меню действий — три точки справа вверху карточки.",
                    color = palette.muted,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
private fun DateEditorDialog(
    initial: ImportantDate?,
    palette: Palette,
    onDismiss: () -> Unit,
    onSave: (String, LocalDateTime, String) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }
    var selected by remember(initial) { mutableStateOf(initial?.startedAt ?: LocalDateTime.now().withSecond(0).withNano(0)) }
    var error by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun openDatePicker() {
        DatePickerDialog(context, { _, year, month, day ->
            selected = selected.withYear(year).withMonth(month + 1).withDayOfMonth(day)
            TimePickerDialog(context, { _, hour, minute ->
                selected = selected.withHour(hour).withMinute(minute)
            }, selected.hour, selected.minute, true).show()
        }, selected.year, selected.monthValue - 1, selected.dayOfMonth).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(if (initial == null) "Новая важная дата" else "Редактирование", color = palette.text) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = false },
                    label = { Text("Название") },
                    singleLine = true,
                    isError = error
                )
                Spacer(Modifier.height(10.dp))
                Text("Дата и время начала", color = palette.muted, fontSize = 12.sp)
                Text(
                    selected.format(DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale("ru"))),
                    color = palette.accent,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(top = 5.dp).clickable { openDatePicker() }
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Дополнительная информация (необязательно)") },
                    minLines = 3,
                    maxLines = 8
                )
                if (error) Text("Введите название", color = palette.danger, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isBlank()) error = true else onSave(title.trim(), selected, notes.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = palette.muted) } }
    )
}

// ---------------------------------------------------------------------------
// PDF
// ---------------------------------------------------------------------------

private fun writePdf(context: Context, uri: Uri, items: List<ImportantDate>, palette: Palette) {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 40f
    val contentRight = pageWidth - margin
    val contentWidth = contentRight - margin

    val pDocTitle = paint(22f, true, 0xFF20242A.toInt())
    val pSub = paint(9f, false, 0xFF707984.toInt())
    val pCardTitle = paint(13f, true, 0xFF20242A.toInt())
    val pHint = paint(8.5f, false, 0xFF707984.toInt())
    val pNumber = paint(16f, true, 0xFF20242A.toInt())
    val pLabel = paint(7f, false, 0xFF707984.toInt())
    val pAccent = paint(8.5f, true, 0xFF5F746D.toInt())
    val pBody = paint(8.5f, false, 0xFF20242A.toInt())
    val pBorder = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
        color = 0xFFE5E8EB.toInt()
    }
    val pRule = Paint().apply { color = 0xFF5F746D.toInt(); strokeWidth = 1.6f }

    var pageNumber = 1
    var page: PdfDocument.Page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var cursorY = 56f

    fun footer() {
        val p = paint(7.5f, false, 0xFF9AA2A9.toInt())
        canvas.drawText("Важные даты · сформировано ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))} · стр. $pageNumber", margin, pageHeight - 24f, p)
    }

    fun closePage() {
        footer()
        document.finishPage(page)
    }

    fun newPage() {
        closePage()
        pageNumber += 1
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        cursorY = 56f
    }

    fun ensureSpace(needed: Float) {
        if (cursorY + needed > pageHeight - 40f) newPage()
    }

    fun wrapped(text: String, paint: Paint, x: Float, maxWidth: Float) {
        val lineHeight = paint.textSize * 1.45f
        for (paragraph in text.split("\n")) {
            if (paragraph.isBlank()) { cursorY += lineHeight; continue }
            val words = paragraph.split(" ")
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line = StringBuilder(candidate)
                } else {
                    if (cursorY > pageHeight - 46f) { newPage() }
                    canvas.drawText(line.toString(), x, cursorY, paint)
                    cursorY += lineHeight
                    line = StringBuilder(word)
                }
            }
            if (line.isNotEmpty()) {
                if (cursorY > pageHeight - 46f) { newPage() }
                canvas.drawText(line.toString(), x, cursorY, paint)
                cursorY += lineHeight
            }
        }
    }

    // шапка первой страницы
    canvas.drawText("Важные даты", margin, cursorY, pDocTitle)
    cursorY += 16f
    canvas.drawText("Снимок данных приложения · ${items.size} ${plural(items.size, "запись", "записи", "записей")}", margin, cursorY, pSub)
    cursorY += 10f
    canvas.drawLine(margin, cursorY, contentRight, cursorY, pRule)
    cursorY += 24f

    for (item in items) {
        val elapsed = elapsedFor(item.startedAt)
        val values = elapsedValues(elapsed)
        val totalDays = totalDaysFor(item.startedAt)

        val notesLines = if (item.notes.isBlank()) 0 else (item.notes.length / 95) + 1
        ensureSpace(96f + notesLines * 12f)

        val cardTop = cursorY - 12f

        canvas.drawText(item.title, margin + 8f, cursorY, pCardTitle)
        cursorY += 13f
        canvas.drawText("Начало: ${item.startedAt.format(DATE_TIME_PATTERN)}", margin + 8f, cursorY, pHint)
        cursorY += 18f

        var cellX = margin + 8f
        val cellWidth = contentWidth / values.size
        for (value in values) {
            canvas.drawText(value.first.toString(), cellX, cursorY, pNumber)
            canvas.drawText(value.second, cellX, cursorY + 9f, pLabel)
            cellX += cellWidth
        }
        cursorY += 24f

        val total = if (totalDays >= 0) {
            "всего $totalDays ${plural(totalDays, "день", "дня", "дней")}"
        } else {
            "до начала ${-totalDays} ${plural(-totalDays, "день", "дня", "дней")}"
        }
        canvas.drawText(total, margin + 8f, cursorY, pAccent)
        cursorY += 13f

        val milestone = milestoneText(item, totalDays)
        if (milestone != null) {
            canvas.drawText(milestone, margin + 8f, cursorY, pAccent)
            cursorY += 12f
        }

        if (item.notes.isNotBlank()) {
            wrapped(item.notes, pBody, margin + 8f, contentWidth - 16f)
        }

        canvas.drawRoundRect(cardTop - 4f, cardTop - 12f, contentRight - 2f, cursorY + 4f, 7f, 7f, pBorder)
        cursorY += 22f
    }

    closePage()
    context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) }
    document.close()
}

private fun paint(size: Float, bold: Boolean, color: Int): Paint = Paint().apply {
    isAntiAlias = true
    textSize = size
    this.color = color
    typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
}
