package com.vazhniedaty.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vazhniedaty.app.data.ImportantDate
import com.vazhniedaty.app.data.SHORT_DATE_PATTERN
import com.vazhniedaty.app.data.darkThemeKey
import com.vazhniedaty.app.data.dataStore
import com.vazhniedaty.app.data.decodeDates
import com.vazhniedaty.app.data.datesKey
import com.vazhniedaty.app.data.plural
import com.vazhniedaty.app.data.totalDaysFor
import kotlinx.coroutines.flow.map

/**
 * Экран настройки виджета: открывается при добавлении виджета на главный экран
 * и при повторной настройке (долгое нажатие → «Изменить»).
 *
 * Важно: чтобы Android реально поставил виджет, экран обязан завершиться с
 * RESULT_OK и передать обратно appWidgetId.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        // Пока пользователь не нажал «Сохранить», результат — «отмена»:
        // так виджет не появится, если настройку бросили на середине.
        setResult(
            RESULT_CANCELED,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        )

        val appContext = applicationContext
        val existing = WidgetPrefs.load(appContext, widgetId)
        // Фактический размер ячейки, который лаунчер уже выделил этому виджету:
        // по нему и показываем первое превью — «как будет на рабочем столе».
        val realSizes = runCatching {
            val options = AppWidgetManager.getInstance(appContext)
                .getAppWidgetOptions(widgetId)
            val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            if (w > 0 && h > 0) listOf(PreviewSize("ваш размер", w, h)) else emptyList()
        }.getOrDefault(emptyList())

        setContent {
            // Потоки создаём один раз: иначе каждая перерисовка подписывалась
            // бы на DataStore заново.
            val datesFlow = remember(appContext) {
                appContext.dataStore.data.map { decodeDates(it[datesKey]) }
            }
            val darkFlow = remember(appContext) {
                appContext.dataStore.data.map { it[darkThemeKey] ?: false }
            }
            val dates by datesFlow.collectAsState(initial = emptyList())
            val appDarkTheme by darkFlow.collectAsState(initial = false)

            WidgetConfigScreen(
                existing = existing,
                dates = dates,
                appDarkTheme = appDarkTheme,
                realSizes = realSizes,
                onCancel = { finish() },
                onSave = { config ->
                    WidgetPrefs.save(appContext, widgetId, config)
                    DateWidgetProvider.refreshOne(appContext, widgetId)
                    setResult(
                        RESULT_OK,
                        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    )
                    finish()
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Экран
// ---------------------------------------------------------------------------

private data class PreviewSize(val label: String, val widthDp: Int, val heightDp: Int)

/**
 * Размеры для предпросмотра, снятые с ColorOS: лаунчер отдаёт виджету
 * ~78dp на колонку и ~90dp на ряд минус 10dp, поэтому 2×2 — это 146×147dp,
 * а не «126×126» из старой формулы 70·n − 30.
 */
private val PREVIEW_SIZES = listOf(
    PreviewSize("1×1", 66, 58),
    PreviewSize("2×1", 146, 58),
    PreviewSize("2×2", 146, 147),
    PreviewSize("4×2", 302, 147)
)

@Composable
private fun WidgetConfigScreen(
    existing: WidgetConfig?,
    dates: List<ImportantDate>,
    appDarkTheme: Boolean,
    realSizes: List<PreviewSize> = emptyList(),
    onCancel: () -> Unit,
    onSave: (WidgetConfig) -> Unit
) {
    val colors = WidgetColors.resolve(WidgetTheme.AUTO, appDarkTheme)
    val background = if (colors.dark) Color(0xFF171B1C) else Color(0xFFF4F5F7)
    val surface = if (colors.dark) Color(0xFF222829) else Color(0xFFFFFFFF)
    val text = Color(colors.text)
    val muted = Color(colors.muted)
    val accent = Color(colors.accent)
    val line = Color(colors.line)

    var mode by remember(existing) { mutableStateOf(existing?.mode ?: WidgetMode.SINGLE) }
    var theme by remember(existing) { mutableStateOf(existing?.theme ?: WidgetTheme.AUTO) }
    var palette by remember(existing) { mutableStateOf(existing?.palette ?: WidgetPalette.DEFAULT) }
    var showStart by remember(existing) { mutableStateOf(existing?.showStart ?: true) }
    var showMilestone by remember(existing) { mutableStateOf(existing?.showMilestone ?: true) }
    var showNotes by remember(existing) { mutableStateOf(existing?.showNotes ?: false) }
    var selected by remember(existing) {
        mutableStateOf(existing?.dateIds?.toList().orEmpty())
    }
    // Превью начинаем с фактического размера виджета, если система его сообщила:
    // иначе настройка показывала бы «чужой» размер и обманывала ожидания.
    val sizes = remember(realSizes) {
        (realSizes + PREVIEW_SIZES).distinctBy { it.widthDp to it.heightDp }
    }
    var previewIndex by remember(sizes) { mutableIntStateOf(0) }

    // Первый осмысленный выбор: если ничего не выбрано — самая старая запись
    // (обычно это и есть «главная» дата: свадьба, покупка, начало счёта).
    LaunchedEffect(dates) {
        // Пока DataStore не отдал список, dates пуст. Фильтровать по нему
        // нельзя: сохранённая дата вычищалась на первом же кадре, и виджет
        // молча переключался на первую запись при сохранении.
        if (dates.isEmpty()) return@LaunchedEffect
        selected = selected.filter { id -> dates.any { it.id == id } }
        if (selected.isEmpty()) selected = listOf(dates.first().id)
    }

    fun toggle(id: Long) {
        selected = if (mode == WidgetMode.SINGLE) {
            listOf(id)
        } else {
            when {
                selected.contains(id) -> selected - id
                selected.size >= 5 -> selected
                else -> selected + id
            }
        }
    }

    MaterialTheme {
        Surface(color = background) {
            // Android 15+ рисует приложение «от края до края»: без этого отступа
            // заголовок уезжал под строку состояния.
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp)
                ) {
                    Text("Виджет", color = text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Одна дата крупным счётом — на главном экране. Размер меняется долгим нажатием на виджет.",
                        color = muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    SectionTitle("Что показывать", text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Одна дата", mode == WidgetMode.SINGLE, accent, text, surface, onSelect = {
                            mode = WidgetMode.SINGLE
                            selected = selected.take(1).ifEmpty { dates.firstOrNull()?.let { listOf(it.id) } ?: emptyList() }
                        })
                        Chip("Несколько дат", mode == WidgetMode.LIST, accent, text, surface, onSelect = {
                            mode = WidgetMode.LIST
                        })
                    }

                    if (dates.isEmpty()) {
                        Text(
                            "В приложении пока нет дат. Добавьте первую запись — и виджет её покажет.",
                            color = muted,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 14.dp)
                        )
                    } else {
                        Text(
                            if (mode == WidgetMode.SINGLE) "Какую дату" else "Какие даты (до 5)",
                            color = muted,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                        )
                        dates.forEach { item ->
                            DateChoiceRow(
                                item = item,
                                checked = selected.contains(item.id),
                                multi = mode == WidgetMode.LIST,
                                text = text,
                                muted = muted,
                                accent = accent,
                                surface = surface,
                                onClick = { toggle(item.id) }
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }

                    SectionTitle("Оформление", text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Как в приложении", theme == WidgetTheme.AUTO, accent, text, surface, onSelect = { theme = WidgetTheme.AUTO })
                        Chip("Светлая", theme == WidgetTheme.LIGHT, accent, text, surface, onSelect = { theme = WidgetTheme.LIGHT })
                        Chip("Тёмная", theme == WidgetTheme.DARK, accent, text, surface, onSelect = { theme = WidgetTheme.DARK })
                    }

                    // Цвет виджета: подложка и цифры. У каждого виджета свой —
                    // на одной странице главного экрана их обычно несколько.
                    Text(
                        "Цвет",
                        color = muted,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WidgetPalette.values().forEach { item ->
                            PaletteDot(
                                palette = item,
                                selected = palette == item,
                                dark = colors.dark,
                                onSelect = { palette = item }
                            )
                        }
                    }
                    Text(
                        palette.title,
                        color = muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    Spacer(Modifier.height(10.dp))
                    SwitchRow("Дата начала", "«с 8 мар 2007» под цифрами", showStart, accent, text, muted, surface) { showStart = it }
                    SwitchRow("Круглая дата", "ближайшие 100, 1000 дней и юбилеи", showMilestone, accent, text, muted, surface) { showMilestone = it }
                    SwitchRow("Заметка", "текст из карточки под цифрами", showNotes, accent, text, muted, surface) { showNotes = it }

                    SectionTitle("Размер и предпросмотр", text)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sizes.forEachIndexed { index, size ->
                            Chip(size.label, previewIndex == index, accent, text, surface) { previewIndex = index }
                        }
                    }

                    val size = sizes[previewIndex.coerceIn(0, sizes.lastIndex)]
                    val previewConfig = WidgetConfig(
                        mode = mode,
                        dateIds = selected,
                        theme = theme,
                        palette = palette,
                        showStart = showStart,
                        showMilestone = showMilestone,
                        showNotes = showNotes
                    )
                    val content = WidgetContentFactory.build(previewConfig, dates, size.widthDp, size.heightDp)
                    val previewColors = WidgetColors.resolve(theme, appDarkTheme, palette)
                    val previewFonts = fontsFor(
                        bucket = content.bucket,
                        widthDp = size.widthDp,
                        heightDp = size.heightDp,
                        cellsCount = content.cellsCount(),
                        maxDigits = content.maxNumeralLength(),
                        titleChars = content.tinyTitleChars()
                    )

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (colors.dark) Color(0xFF101414) else Color(0xFFE9EBEE))
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        WidgetPreviewCard(
                            content = content,
                            colors = previewColors,
                            fonts = previewFonts,
                            widthDp = size.widthDp,
                            heightDp = size.heightDp
                        )
                    }
                    Text(
                        "Размер можно менять на экране: нажмите и удерживайте виджет → «Изменить размер». Подписи и цифры подстроятся сами.",
                        color = muted,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                HorizontalDivider(color = line)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onCancel) {
                        Text("Отмена", color = muted, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            onSave(
                                WidgetConfig(
                                    mode = mode,
                                    dateIds = selected,
                                    theme = theme,
                                    palette = palette,
                                    showStart = showStart,
                                    showMilestone = showMilestone,
                                    showNotes = showNotes
                                )
                            )
                        },
                        enabled = dates.isNotEmpty() && selected.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(if (existing == null) "Поставить" else "Сохранить", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, text: Color) {
    Text(
        title,
        color = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)
    )
}

@Composable
private fun PaletteDot(
    palette: WidgetPalette,
    selected: Boolean,
    dark: Boolean,
    onSelect: () -> Unit
) {
    val accent = Color(palette.accent(dark))
    val surface = Color(palette.surface(dark))
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(surface)
            .border(
                BorderStroke(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = accent.copy(alpha = if (selected) 1f else 0.45f)
                ),
                CircleShape
            )
            .clickable(onClick = onSelect),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(if (selected) 16.dp else 13.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

@Composable
private fun Chip(
    label: String,
    selected: Boolean,
    accent: Color,
    text: Color,
    surface: Color,
    onSelect: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onSelect,
        label = { Text(label, fontSize = 12.5.sp) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = surface,
            labelColor = text,
            selectedContainerColor = accent.copy(alpha = 0.16f),
            selectedLabelColor = accent
        )
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    text: Color,
    muted: Color,
    surface: Color,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = text, fontSize = 13.5.sp)
            Text(subtitle, color = muted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent.copy(alpha = 0.75f),
                uncheckedThumbColor = muted,
                uncheckedTrackColor = muted.copy(alpha = 0.25f),
                uncheckedBorderColor = muted.copy(alpha = 0.4f)
            )
        )
    }
}

@Composable
private fun DateChoiceRow(
    item: ImportantDate,
    checked: Boolean,
    multi: Boolean,
    text: Color,
    muted: Color,
    accent: Color,
    surface: Color,
    onClick: () -> Unit
) {
    val totalDays = totalDaysFor(item.startedAt)
    val subtitle = when {
        totalDays >= 0 -> "с ${item.startedAt.format(SHORT_DATE_PATTERN)} · $totalDays ${plural(totalDays, "день", "дня", "дней")}"
        else -> "будет ${item.startedAt.format(SHORT_DATE_PATTERN)} · через ${-totalDays} ${plural(-totalDays, "день", "дня", "дней")}"
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .background(if (checked) accent.copy(alpha = 0.12f) else surface)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (multi) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onClick() },
                colors = CheckboxDefaults.colors(checkedColor = accent, uncheckedColor = muted)
            )
        } else {
            RadioButton(
                selected = checked,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = accent, unselectedColor = muted)
            )
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
                item.title,
                color = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, color = muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------------------
// Предпросмотр: те же данные, что получает настоящий виджет
// ---------------------------------------------------------------------------

@Composable
private fun WidgetPreviewCard(
    content: WidgetContent,
    colors: WidgetColors,
    fonts: WidgetFonts,
    widthDp: Int,
    heightDp: Int
) {
    val text = Color(colors.text)
    val muted = Color(colors.muted)
    val accent = Color(colors.accent)
    // В 1×1 вертикальные отступы те же, что у настоящего виджета (6dp):
    // иначе превью обещает больше места, чем лаунчер даёт на экране.
    val vPad = if (content is WidgetContent.Single && content.bucket == SizeBucket.TINY) 6.dp else 8.dp

    Box(
        Modifier
            .size(widthDp.dp, heightDp.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(colors.surface))
            .padding(horizontal = 10.dp, vertical = vPad),
        contentAlignment = when (content) {
            is WidgetContent.Single -> if (content.bucket == SizeBucket.TINY) Alignment.Center else Alignment.CenterStart
            is WidgetContent.Multiple -> Alignment.CenterStart
            is WidgetContent.Empty -> Alignment.Center
        }
    ) {
        when (content) {
            is WidgetContent.Empty -> Text(
                "Дата не выбрана",
                color = muted,
                fontSize = 9.sp,
                textAlign = TextAlign.Center
            )

            is WidgetContent.Multiple -> Column {
                Text("Важные даты", color = muted, fontSize = 8.sp, maxLines = 1)
                content.rows.forEach { row ->
                    Row(
                        Modifier.padding(top = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            row.number,
                            color = accent,
                            fontSize = fonts.number.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(24.dp),
                            textAlign = TextAlign.End,
                            maxLines = 1
                        )
                        Column(Modifier.weight(1f).padding(start = 5.dp)) {
                            Text(
                                row.title,
                                color = text,
                                fontSize = fonts.title.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (content.bucket == SizeBucket.FULL) {
                                Text(
                                    row.sub,
                                    color = muted,
                                    fontSize = fonts.hint.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            is WidgetContent.Single -> when (content.bucket) {
                SizeBucket.TINY -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        content.tinyTitle,
                        color = muted,
                        fontSize = fonts.title.sp,
                        // Длинное название переносится на вторую строку — так же,
                        // как в настоящем виджете (maxLines=2 в widget_tiny.xml).
                        maxLines = fonts.titleLines,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        content.big,
                        color = text,
                        fontSize = fonts.big.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    content.caption?.let {
                        Text(
                            it,
                            color = muted,
                            fontSize = fonts.hint.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                SizeBucket.SHORT -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            content.title,
                            color = text,
                            fontSize = fonts.title.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            // Длинное название занимает две строки — как в макете
                            // widget_short.xml, иначе превью врёт про обрезку.
                            maxLines = fonts.titleLines,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            content.total,
                            color = accent,
                            fontSize = fonts.total.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    PreviewCells(content.cells, fonts, text, muted)
                }

                SizeBucket.FULL -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            content.title,
                            color = text,
                            fontSize = fonts.title.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        content.caption?.let {
                            Text(
                                it,
                                color = muted,
                                fontSize = fonts.hint.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                    content.subtitle?.let {
                        Text(
                            it,
                            color = muted,
                            fontSize = fonts.hint.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    PreviewCells(content.cells, fonts, text, muted)
                    Spacer(Modifier.height(6.dp))
                    Text(content.total, color = accent, fontSize = fonts.total.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    content.milestone?.let {
                        Text(
                            it,
                            color = muted,
                            fontSize = fonts.hint.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    content.notes?.let {
                        Text(
                            it,
                            color = text,
                            fontSize = fonts.notes.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCells(
    cells: List<WidgetCell>,
    fonts: WidgetFonts,
    text: Color,
    muted: Color
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        cells.forEach { cell ->
            Column(Modifier.weight(1f)) {
                Text(
                    cell.number,
                    color = text,
                    fontSize = fonts.number.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    cell.label,
                    color = muted,
                    fontSize = fonts.label.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
