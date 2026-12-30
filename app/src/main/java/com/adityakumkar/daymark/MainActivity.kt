package com.adityakumkar.daymark

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF100D0B)
private val Panel = Color(0xFF211711)
private val TextMain = Color(0xFFF5EBDD)
private val TextMuted = Color(0xFFA99B86)
private val Accent = Color(0xFFFF782E)
private val NowColor = Color(0xFFFFA16B)
private val Sage = Color(0xFF789078)
private val HourHeight = 68.dp
private const val StartHour = 6
private const val EndHour = 24
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

private enum class CalendarView(val label: String) { DAY("Day"), THREE_DAY("3 days"), WEEK("Week"), MONTH("Month") }

data class CalendarEvent(
    val id: Long,
    val title: String,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val color: Color,
    val recurringDays: Set<Int> = emptySet()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaymarkApp(getSharedPreferences("daymark", Context.MODE_PRIVATE)) }
    }
}

private fun loadEvents(preferences: SharedPreferences): List<CalendarEvent> {
    val raw = preferences.getString("events", null)
        ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            CalendarEvent(
                item.getLong("id"), item.getString("title"), LocalDate.parse(item.getString("date")),
                LocalTime.parse(item.getString("start")), LocalTime.parse(item.getString("end")),
                Color(item.getLong("color").toULong().toLong()),
                (0 until (item.optJSONArray("days")?.length() ?: 0)).map { item.getJSONArray("days").getInt(it) }.toSet()
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveEvents(preferences: SharedPreferences, events: List<CalendarEvent>) {
    val array = JSONArray()
    events.forEach { event ->
        array.put(JSONObject().apply {
            put("id", event.id); put("title", event.title); put("date", event.date.toString())
            put("start", event.start.format(timeFormat)); put("end", event.end.format(timeFormat))
            put("color", event.color.value.toLong())
            put("days", JSONArray().apply { event.recurringDays.sorted().forEach { put(it) } })
        })
    }
    preferences.edit().putString("events", array.toString()).apply()
}

@Composable
private fun DaymarkApp(preferences: android.content.SharedPreferences) {
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var now by remember { mutableStateOf(LocalTime.now()) }
    var events by remember { mutableStateOf(loadEvents(preferences)) }
    var editing by remember { mutableStateOf<CalendarEvent?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var calendarView by remember { mutableStateOf(CalendarView.THREE_DAY) }

    LaunchedEffect(Unit) {
        while (true) { now = LocalTime.now(); delay(30_000) }
    }

    val dates = when (calendarView) {
        CalendarView.DAY -> listOf(anchor)
        CalendarView.THREE_DAY -> (0..2).map { anchor.plusDays(it.toLong()) }
        CalendarView.WEEK -> {
            val monday = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
            (0..6).map { monday.plusDays(it.toLong()) }
        }
        CalendarView.MONTH -> emptyList()
    }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Accent,
        onBackground = TextMain, onSurface = TextMain
    )) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)
            ) {
                Header(anchor, calendarView,
                    onViewChange = { next -> calendarView = next },
                    onPrevious = {
                        anchor = when (calendarView) {
                            CalendarView.DAY -> anchor.minusDays(1)
                            CalendarView.THREE_DAY -> anchor.minusDays(3)
                            CalendarView.WEEK -> anchor.minusWeeks(1)
                            CalendarView.MONTH -> anchor.minusMonths(1).withDayOfMonth(1)
                        }
                    },
                    onNext = {
                        anchor = when (calendarView) {
                            CalendarView.DAY -> anchor.plusDays(1)
                            CalendarView.THREE_DAY -> anchor.plusDays(3)
                            CalendarView.WEEK -> anchor.plusWeeks(1)
                            CalendarView.MONTH -> anchor.plusMonths(1).withDayOfMonth(1)
                        }
                    },
                    onToday = { anchor = LocalDate.now() }, onImport = { showImport = true })
                if (calendarView == CalendarView.MONTH) {
                    MonthGrid(anchor, events, onDayClick = { date ->
                        anchor = date
                        calendarView = CalendarView.DAY
                    }, onEventClick = { event ->
                        editing = event; showEditor = true
                    })
                } else if (calendarView == CalendarView.WEEK) {
                    WeekOverview(anchor, events, onDayClick = { anchor = it; calendarView = CalendarView.DAY },
                        onEventClick = { editing = it; showEditor = true })
                } else {
                    Timeline(dates, events, now, calendarView, onDateSelected = { anchor = it }, onEventClick = {
                        editing = it; showEditor = true
                    })
                }
            }
            FloatingActionButton(
                onClick = { editing = null; showEditor = true },
                containerColor = Accent, contentColor = Ink,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 20.dp)
            ) { Icon(Icons.Default.Add, contentDescription = "Add event") }

            if (showEditor) {
                EventEditor(
                    initial = editing,
                    defaultDate = anchor,
                    onDismiss = { showEditor = false },
                    onSave = { event ->
                        events = if (editing == null) events + event
                            else events.map { if (it.id == event.id) event else it }
                        saveEvents(preferences, events)
                        showEditor = false
                    },
                    onDelete = {
                        editing?.let { old -> events = events.filterNot { it.id == old.id }; saveEvents(preferences, events) }
                        showEditor = false
                    }
                )
            }
            if (showImport) {
                VtopImportDialog(onDismiss = { showImport = false }, onImport = { imported ->
                    val existing = events.map { listOf(it.title, it.start, it.end, it.recurringDays).joinToString("|") }.toSet()
                    val fresh = imported.filter { listOf(it.title, it.start, it.end, it.recurringDays).joinToString("|") !in existing }
                    events = events + fresh
                    saveEvents(preferences, events)
                    showImport = false
                })
            }
        }
    }
}

@Composable
private fun Header(
    anchor: LocalDate,
    view: CalendarView,
    onViewChange: (CalendarView) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onImport: () -> Unit
 ) {
    var menuExpanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DAYMARK", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                val heading = when (view) {
                    CalendarView.WEEK -> {
                        val monday = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
                        val sunday = monday.plusDays(6)
                        "${monday.format(DateTimeFormatter.ofPattern("d MMM"))} – ${sunday.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}"
                    }
                    CalendarView.MONTH -> anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                    CalendarView.DAY -> anchor.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
                    CalendarView.THREE_DAY -> anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                }
                Text(heading, color = TextMain, fontSize = 21.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Serif)
            }
            TextButton(onClick = onToday, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Text("TODAY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.ChevronLeft, "Previous", tint = TextMuted, modifier = Modifier.size(22.dp)) }
            IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) { Icon(Icons.Default.ChevronRight, "Next", tint = TextMuted, modifier = Modifier.size(22.dp)) }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Calendar options", tint = TextMuted, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Import VTOP timetable") }, onClick = {
                        menuExpanded = false
                        onImport()
                    }, leadingIcon = { Icon(Icons.Default.FileUpload, null) })
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 3.dp).clip(RoundedCornerShape(7.dp)).background(Panel).padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CalendarView.values().forEach { option ->
                val selected = option == view
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(5.dp))
                        .background(if (selected) Accent else Color.Transparent)
                        .clickable { onViewChange(option) }.padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(option.label, color = if (selected) Ink else TextMuted, fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Timeline(
    dates: List<LocalDate>, events: List<CalendarEvent>, now: LocalTime, view: CalendarView,
    onDateSelected: (LocalDate) -> Unit, onEventClick: (CalendarEvent) -> Unit
) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val today = LocalDate.now()
    val labelWidth = 48.dp
    val totalHeight = HourHeight * (EndHour - StartHour)
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val dayWidth = if (view == CalendarView.DAY) (maxWidth - labelWidth) else 98.dp
    val density = LocalDensity.current
    LaunchedEffect(dates, today, maxHeight) {
        if (today in dates) {
            val current = LocalTime.now()
            val nextClass = events.filter { it.date == today || it.recurringDays.contains(today.dayOfWeek.value) }
                .filter { it.start >= current }.minByOrNull { it.start }
            val targetTime = nextClass?.start ?: current
            val hourOffset = (targetTime.hour * 60 + targetTime.minute - StartHour * 60).coerceAtLeast(0)
            val target = with(density) { (HourHeight * (hourOffset / 60f)).roundToPx() }
            val viewport = with(density) { maxHeight.roundToPx() }
            vertical.scrollTo((target - viewport / 3).coerceAtLeast(0))
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 5.dp)) {
            Spacer(Modifier.width(labelWidth))
            Row(Modifier.horizontalScroll(horizontal), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val stripDates = if (view == CalendarView.DAY) (-3L..3L).map { dates.first().plusDays(it) } else dates
                stripDates.forEach { date ->
                    val isToday = date == today
                    val selected = view == CalendarView.DAY && date == dates.first()
                    Column(
                        Modifier.width(if (view == CalendarView.DAY) 39.dp else dayWidth).clip(RoundedCornerShape(7.dp))
                            .background(if (isToday) Accent.copy(alpha = 0.20f) else if (selected) Accent.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { onDateSelected(date) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (view == CalendarView.THREE_DAY) date.dayOfWeek.name.take(3) else date.dayOfWeek.name.take(1),
                            color = if (isToday || selected) Accent else TextMuted,
                            fontSize = if (view == CalendarView.THREE_DAY) 10.sp else 11.sp, fontWeight = FontWeight.Bold)
                        Box(
                            Modifier.size(27.dp).clip(CircleShape)
                                .background(if (isToday) Accent else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(date.dayOfMonth.toString(), color = if (isToday) Color.White else if (selected) Accent else TextMain,
                                fontSize = 14.sp, fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(labelWidth).height(totalHeight).verticalScroll(vertical)) {
                repeat(EndHour - StartHour) { index ->
                    Box(Modifier.height(HourHeight), contentAlignment = Alignment.TopStart) {
                        Text(String.format(Locale.getDefault(), "%02d:00", StartHour + index),
                            color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Row(Modifier.weight(1f).fillMaxHeight().horizontalScroll(horizontal).verticalScroll(vertical)) {
                dates.forEach { date ->
                    val isToday = date == today
                    Box(Modifier.width(dayWidth).height(totalHeight).padding(end = if (view == CalendarView.DAY) 0.dp else 7.dp)
                        ) {
                        Column {
                            repeat(EndHour - StartHour) {
                                Box(Modifier.fillMaxWidth().height(HourHeight)) {
                                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.055f)))
                                }
                            }
                        }
                        events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }.forEach { event ->
                            val startMinutes = event.start.hour * 60 + event.start.minute - StartHour * 60
                            val duration = (event.end.hour * 60 + event.end.minute) -
                                (event.start.hour * 60 + event.start.minute)
                            if (startMinutes < (EndHour - StartHour) * 60 && startMinutes + duration > 0) {
                                val clippedStart = startMinutes.coerceAtLeast(0)
                                val clippedEnd = (startMinutes + duration).coerceAtMost((EndHour - StartHour) * 60)
                                val top = HourHeight * (clippedStart / 60f)
                                val height = (HourHeight * ((clippedEnd - clippedStart) / 60f)).minus(2.dp).coerceAtLeast(32.dp)
                                EventCard(event, Modifier.offset(y = top).padding(start = 5.dp, end = 5.dp)
                                    .fillMaxWidth().height(height), onClick = { onEventClick(event) })
                            }
                        }
                        if (isToday && now.hour in StartHour until EndHour) {
                            val minutes = now.hour * 60 + now.minute - StartHour * 60
                            val y = HourHeight * (minutes / 60f)
                            Row(Modifier.offset(y = y).fillMaxWidth().padding(end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(NowColor))
                                Spacer(Modifier.width(3.dp))
                                Spacer(Modifier.weight(1f).height(1.5.dp).background(NowColor))
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun WeekOverview(
    anchor: LocalDate,
    events: List<CalendarEvent>,
    onDayClick: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val monday = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (0..6).forEach { offset ->
            val date = monday.plusDays(offset.toLong())
            val dayEvents = events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }
                .sortedBy { it.start }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (date == today) Accent.copy(alpha = 0.10f) else Panel)
                    .clickable { onDayClick(date) }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date.dayOfWeek.name.take(3), color = if (date == today) Accent else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(date.dayOfMonth.toString(), color = if (date == today) Accent else TextMain, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                if (dayEvents.isEmpty()) {
                    Text("No classes", color = TextMuted.copy(alpha = 0.7f), fontSize = 11.sp)
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        dayEvents.take(3).forEach { event ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp))
                                    .background(event.color.copy(alpha = 0.17f))
                                    .clickable { onEventClick(event) }.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(5.dp).clip(CircleShape).background(event.color))
                                Spacer(Modifier.width(6.dp))
                                Text(event.start.format(timeFormat), color = TextMuted, fontSize = 9.sp)
                                Spacer(Modifier.width(7.dp))
                                Text(event.title, color = TextMain, fontSize = 10.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            }
                        }
                        if (dayEvents.size > 3) Text("+${dayEvents.size - 3} more", color = TextMuted, fontSize = 9.sp)
                    }
                }
            }
        }
        if ((0..6).all { offset ->
            val date = monday.plusDays(offset.toLong())
            events.none { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }
        }) {
            Text("No classes scheduled this week. Tap + to add an event or import your timetable.", color = TextMuted, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(18.dp))
        }
    }
}

@Composable
private fun MonthGrid(
    anchor: LocalDate,
    events: List<CalendarEvent>,
    onDayClick: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val first = anchor.withDayOfMonth(1)
    val offset = first.dayOfWeek.value - 1
    val days = (0 until 42).map { first.minusDays(offset.toLong()).plusDays(it.toLong()) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (column in 0 until 7) {
                    val date = days[week * 7 + column]
                    val inMonth = date.month == anchor.month
                    val dayEvents = events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().padding(bottom = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (date == LocalDate.now()) Accent.copy(alpha = 0.13f) else Panel)
                            .border(if (date == LocalDate.now()) 1.dp else 0.dp,
                                if (date == LocalDate.now()) Accent.copy(alpha = 0.55f) else Color.Transparent,
                                RoundedCornerShape(8.dp))
                            .clickable { onDayClick(date) }.padding(4.dp)
                    ) {
                        Text(date.dayOfMonth.toString(), color = if (!inMonth) TextMuted.copy(alpha = 0.35f) else if (date == LocalDate.now()) Accent else TextMain,
                            fontSize = 11.sp, fontWeight = if (date == LocalDate.now()) FontWeight.Bold else FontWeight.Medium)
                        dayEvents.take(3).forEach { event ->
                            Box(
                                Modifier.fillMaxWidth().padding(top = 3.dp).clip(RoundedCornerShape(3.dp))
                                    .background(event.color.copy(alpha = 0.65f)).clickable { onEventClick(event) }.padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Text(event.title.split(" ").take(2).joinToString(" ") { it.take(5) }, color = TextMain, fontSize = 7.sp, maxLines = 1)
                            }
                        }
                        if (dayEvents.size > 3) Text("+${dayEvents.size - 3}", color = TextMuted, fontSize = 7.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventCard(event: CalendarEvent, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(event.color.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(event.color))
        Column(Modifier.weight(1f).padding(start = 7.dp, end = 6.dp, top = 6.dp, bottom = 5.dp)) {
            Text(event.title, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, lineHeight = 13.sp)
            Spacer(Modifier.height(3.dp))
            Text("${event.start.format(timeFormat)} – ${event.end.format(timeFormat)}",
                color = TextMain.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun EventEditor(
    initial: CalendarEvent?, defaultDate: LocalDate, onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit, onDelete: () -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var dateText by remember(initial) { mutableStateOf((initial?.date ?: defaultDate).toString()) }
    var startText by remember(initial) { mutableStateOf(initial?.start?.format(timeFormat) ?: "09:00") }
    var endText by remember(initial) { mutableStateOf(initial?.end?.format(timeFormat) ?: "10:00") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(if (initial == null) "New event" else "Edit event", color = TextMain) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Event title") }, singleLine = true)
                OutlinedTextField(dateText, { dateText = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(startText, { startText = it }, label = { Text("Start") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(endText, { endText = it }, label = { Text("End") },
                        singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Use 24-hour time, for example 14:30.", color = TextMuted, fontSize = 11.sp)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = runCatching {
                    val date = LocalDate.parse(dateText.trim())
                    val start = LocalTime.parse(startText.trim(), timeFormat)
                    val end = LocalTime.parse(endText.trim(), timeFormat)
                    require(title.isNotBlank()) { "Enter an event title." }
                    require(end.isAfter(start)) { "End time must be after start time." }
                    Triple(date, start, end)
                }
                if (parsed.isFailure) {
                    error = parsed.exceptionOrNull()?.message ?: "Check the date and times."
                } else {
                    val (date, start, end) = parsed.getOrThrow()
                    onSave(CalendarEvent(initial?.id ?: System.currentTimeMillis(), title.trim(), date,
                        start, end, initial?.color ?: Color(0xFF8A795D), initial?.recurringDays ?: emptySet()))
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "Delete event", tint = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
