package com.adityakumkar.daymark

import android.content.Context
import androidx.compose.ui.platform.LocalContext
import android.provider.ContactsContract
import android.net.Uri
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.cancelAndJoin
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.Instant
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

enum class EventSource { MANUAL, VTOP_SUBJECT }

data class Classmate(val id: String, val name: String, val phone: String, val note: String = "")

private fun subjectKey(event: CalendarEvent): String = event.courseCode.trim().uppercase(Locale.ROOT).ifBlank { event.title.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ") }

data class CalendarEvent(
    val id: Long,
    val title: String,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val color: Color,
    val recurringDays: Set<Int> = emptySet(),
    val room: String = "",
    val serialNumber: String = "", val classGroup: String = "", val courseCode: String = "",
    val credits: String = "", val category: String = "", val courseOption: String = "",
    val classId: String = "", val faculty: String = "", val registeredAt: String = "",
    val attendance: String = "", val statusRef: String = "", val source: EventSource = EventSource.MANUAL
) {
    val displayTitle: String
        get() = when (title.trim().lowercase(Locale.ROOT)) {
            "computational fluid dynamics" -> "CFD"
            "manufacturing planning and control" -> "MPC"
            "quality control and improvement" -> "QCI"
            "computer aided design and finite element" -> "CAD/FEA"
            "lean manufacturing" -> "Lean"
            "mechatronics and measurement systems" -> "Mechatronics"
            else -> title
        }
}


private fun loadClassmates(p: SharedPreferences): Map<String, List<Classmate>> {
    val raw = p.getString("subjectClassmates", null) ?: return emptyMap()
    return runCatching {
        val root = JSONObject(raw)
        root.keys().asSequence().associateWith { key ->
            val a = root.optJSONArray(key) ?: JSONArray()
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                Classmate(o.optString("id", "$key-$i"), o.optString("name"), o.optString("phone"), o.optString("note"))
            }
        }
    }.getOrDefault(emptyMap())
}

private fun saveClassmates(p: SharedPreferences, all: Map<String, List<Classmate>>) {
    val root = JSONObject()
    all.forEach { (key, people) ->
        root.put(key, JSONArray().apply { people.forEach { person ->
            put(JSONObject().apply { put("id", person.id); put("name", person.name); put("phone", person.phone); put("note", person.note) })
        } })
    }
    p.edit().putString("subjectClassmates", root.toString()).apply()
}
private data class ExamDate(val name: String, val date: LocalDate)

private fun loadExamDates(p: SharedPreferences): List<ExamDate> {
    val raw = p.getString("examDates", null) ?: return emptyList()
    return runCatching {
        val a = JSONArray(raw)
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            runCatching { ExamDate(o.getString("name"), LocalDate.parse(o.getString("date"))) }.getOrNull()
        }
    }.getOrDefault(emptyList())
}

private fun saveExamDates(p: SharedPreferences, exams: List<ExamDate>) {
    val a = JSONArray()
    exams.forEach { exam -> a.put(JSONObject().apply {
        put("name", exam.name)
        put("date", exam.date.toString())
    }) }
    p.edit().putString("examDates", a.toString()).apply()
}

private data class TaskItem(
    val id: String, val title: String, val subjectId: String = "",
    val dueDate: LocalDate? = null, val reminderTime: LocalTime? = null,
    val isCompleted: Boolean = false, val notes: String = "", val type: String = "todo"
)
private fun loadTasks(p: SharedPreferences): List<TaskItem> {
    val raw = p.getString("tasks", null) ?: return emptyList()
    return runCatching { val a = JSONArray(raw); (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        val dueRaw = if (o.isNull("dueDate")) "" else o.optString("dueDate", "")
        val reminderRaw = if (o.isNull("reminderTime")) "" else o.optString("reminderTime", "")
        TaskItem(o.getString("id"), o.getString("title"), o.optString("subjectId", ""),
            dueRaw.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) },
            reminderRaw.takeIf { it.isNotBlank() }?.let { LocalTime.parse(it) },
            o.optBoolean("isCompleted", false), o.optString("notes", ""), o.optString("type", "todo"))
    } }.getOrDefault(emptyList())
}
private fun saveTasks(p: SharedPreferences, tasks: List<TaskItem>) {
    val a = JSONArray()
    tasks.forEach { t -> a.put(JSONObject().apply {
        put("id",t.id); put("title",t.title); put("subjectId",t.subjectId)
        put("dueDate",t.dueDate?.toString() ?: JSONObject.NULL)
        put("reminderTime",t.reminderTime?.format(timeFormat) ?: JSONObject.NULL)
        put("isCompleted",t.isCompleted); put("notes",t.notes); put("type",t.type)
    }) }
    p.edit().putString("tasks",a.toString()).apply()
}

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
                // New files store standard ARGB. Keep a legacy fallback for earlier builds.
                if (item.has("colorArgb")) Color(item.getInt("colorArgb"))
                else Color(item.getLong("color").toULong().toLong()),
                (0 until (item.optJSONArray("days")?.length() ?: 0)).map { item.getJSONArray("days").getInt(it) }.toSet(),
                item.optString("room", ""), item.optString("serialNumber", ""),
                item.optString("classGroup", ""), item.optString("courseCode", ""), item.optString("credits", ""),
                item.optString("category", ""), item.optString("courseOption", ""), item.optString("classId", ""),
                item.optString("faculty", ""), item.optString("registeredAt", ""), item.optString("attendance", ""),
                item.optString("statusRef", ""), runCatching { EventSource.valueOf(item.optString("source", "MANUAL")) }.getOrDefault(EventSource.MANUAL)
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
            // Persist portable ARGB rather than Compose's internal packed colour representation.
            put("colorArgb", event.color.toArgb())
            put("days", JSONArray().apply { event.recurringDays.sorted().forEach { put(it) } })
            put("room", event.room)
            put("serialNumber", event.serialNumber); put("classGroup", event.classGroup)
            put("courseCode", event.courseCode); put("credits", event.credits); put("category", event.category)
            put("courseOption", event.courseOption); put("classId", event.classId); put("faculty", event.faculty)
            put("registeredAt", event.registeredAt); put("attendance", event.attendance); put("statusRef", event.statusRef)
            put("source", event.source.name)
        })
    }
    preferences.edit().putString("events", array.toString()).apply()
}

@Composable
private fun DaymarkApp(preferences: android.content.SharedPreferences) {
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var now by remember { mutableStateOf(LocalTime.now()) }
    var events by remember { mutableStateOf(loadEvents(preferences)) }
    var tasks by remember { mutableStateOf(loadTasks(preferences)) }
    var examDates by remember { mutableStateOf(loadExamDates(preferences)) }
    var classmates by remember { mutableStateOf(loadClassmates(preferences)) }
    var showExamDates by remember { mutableStateOf(false) }
    var isTasksMode by remember { mutableStateOf(false) }
    var taskFilter by remember { mutableStateOf("Today") }
    var showQuickAdd by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var editing by remember { mutableStateOf<CalendarEvent?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showCopySaturday by remember { mutableStateOf(false) }
    var calendarView by remember { mutableStateOf(CalendarView.THREE_DAY) }
    var userName by remember { mutableStateOf(preferences.getString("userName", "Aditya") ?: "Aditya") }
    var nextJumpEventId by remember { mutableStateOf<Long?>(null) }
    val currentAnchor by rememberUpdatedState(anchor)
    var calendarDragOffset by remember { mutableFloatStateOf(0f) }
    val gestureScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) { now = LocalTime.now(); delay(60_000) }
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
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp).padding(top = 14.dp)) {
                Header(anchor, calendarView, userName, examDates, onUserNameChange = { userName = it; preferences.edit().putString("userName", it).apply() }, onDateJump = { anchor = it }, onSwipe = { direction -> anchor = anchor.plusDays(direction.toLong()) }, onToday = { anchor = LocalDate.now() }, onImport = { showImport = true }, onCopySaturday = { showCopySaturday = true }, onTasks = { isTasksMode = true }, onExamDates = { showExamDates = true })
                if (!isTasksMode) Spacer(Modifier.height(12.dp))
                AnimatedContent(
                    targetState = isTasksMode,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 }) togetherWith
                            (fadeOut(tween(130)) + slideOutVertically(tween(180)) { -it / 18 })
                    },
                    label = "daymark-workspace",
                    modifier = Modifier.weight(1f)
                ) { tasksMode ->
                    if (tasksMode) {
                        TaskListScreen(
                            tasks = tasks, filter = taskFilter, anchor = anchor,
                            onSwipe = { direction -> anchor = anchor.plusDays(direction.toLong()) },
                            onToggle = { t ->
                                // Completion is a one-way action from the hold gesture. Never toggle
                                // here: a repeated gesture callback must not undo a completed task.
                                val updated = tasks.map { if (it.id == t.id) it.copy(isCompleted = true) else it }
                                tasks = updated
                                saveTasks(preferences, updated)
                            },
                            onEdit = { editingTask = it; showQuickAdd = true },
                            onDelete = { t -> tasks = tasks.filterNot { it.id == t.id }; saveTasks(preferences,tasks) }
                        )
                    } else if (calendarView == CalendarView.MONTH) {
                        MonthGrid(anchor, events, tasks, onDayClick = { anchor = it; calendarView = CalendarView.DAY }, onEventClick = { editing = it; showEditor = true })
                    } else if (calendarView == CalendarView.WEEK) {
                        WeekOverview(anchor, events, tasks, onDayClick = { anchor = it; calendarView = CalendarView.DAY }, onEventClick = { editing = it; showEditor = true })
                    } else {
                        Timeline(dates, events, tasks, now, calendarView, nextJumpEventId, calendarDragOffset, onSwipe = { direction ->
                            val step = if (calendarView == CalendarView.DAY) 1L else 3L
                            anchor = anchor.plusDays(direction * step)
                        }, onDragOffset = { calendarDragOffset = it }, onJumpHandled = { nextJumpEventId = null }, onNextUpClick = { event -> anchor = LocalDate.now(); calendarView = CalendarView.DAY; nextJumpEventId = event?.id }, onDateSelected = { anchor = it }, onEmptySlotClick = { date, time -> editing = CalendarEvent(System.currentTimeMillis(), "", date, time, time.plusHours(1), Color(0xFF8A795D)); showEditor = true }, onEventClick = { editing = it; showEditor = true }, onTaskToggle = { t -> tasks = tasks.map { if (it.id == t.id) it.copy(isCompleted = !it.isCompleted) else it }; saveTasks(preferences,tasks) })
                    }
                }
            }
            // A quiet bottom fade keeps timeline labels from visually running into the floating controls.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.72f), Ink)))
            )
            val dueCount = tasks.count { !it.isCompleted && it.dueDate == LocalDate.now() }
            if (fabExpanded && !showQuickAdd && !showEditor) {
                Box(
                    Modifier.fillMaxSize().background(Color(0xFF080604).copy(alpha = 0.48f))
                        .clickable { fabExpanded = false }
                )
            }
            val fabRotation by animateFloatAsState(
                targetValue = if (fabExpanded) 45f else 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "daymark-fab-rotation"
            )
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WorkspaceSwitcher(
                    isTasksMode, calendarView, taskFilter,
                    onCalendarSelect = { calendarView = it }, onTaskFilter = { taskFilter = it },
                    modifier = Modifier.weight(1f).widthIn(max = 260.dp)
                )
                Box(Modifier.wrapContentSize(Alignment.BottomEnd, unbounded = true)) {
                    Column(
                        Modifier.align(Alignment.BottomEnd),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FloatingActionButton(
                            onClick = { fabExpanded = !fabExpanded },
                            containerColor = Accent, contentColor = Ink,
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                if (fabExpanded) Icons.Filled.Close else Icons.Default.Add,
                                contentDescription = if (fabExpanded) "Close quick actions" else "Quick actions",
                                modifier = Modifier.graphicsLayer { rotationZ = fabRotation }
                            )
                        }
                        Box {
                            Surface(
                                onClick = { isTasksMode = !isTasksMode },
                                modifier = Modifier.size(56.dp),
                                color = if (isTasksMode) Accent.copy(alpha = 0.20f) else Color(0xFF211711),
                                shape = CircleShape,
                                border = androidx.compose.foundation.BorderStroke(
                                    if (isTasksMode) 1.5.dp else 1.dp,
                                    if (isTasksMode) Accent.copy(alpha = 0.72f) else Color(0xFF4A3426)
                                ),
                                shadowElevation = if (isTasksMode) 11.dp else 8.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isTasksMode) Icons.Filled.Today else Icons.Rounded.CheckCircleOutline,
                                        if (isTasksMode) "Return to calendar" else "Tasks",
                                        tint = if (isTasksMode) Accent else TextMuted,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                            if (dueCount > 0 && !isTasksMode) {
                                Box(Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
                                    .size(19.dp).clip(CircleShape).background(Accent)
                                    .border(1.5.dp, Ink, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(if (dueCount > 9) "9+" else dueCount.toString(), color = Ink,
                                        fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    SpeedDialMenu(
                        expanded = fabExpanded,
                        onNewEvent = { fabExpanded = false; editing = null; showEditor = true },
                        onNewTask = { fabExpanded = false; editingTask = null; showQuickAdd = true }
                    )
                }
            }

            if (showExamDates) ExamDatesDialog(
                initial = examDates,
                onDismiss = { showExamDates = false },
                onSave = { updated -> examDates = updated; saveExamDates(preferences, updated); showExamDates = false }
            )
            if (showQuickAdd) QuickAddSheet(editingTask, events.map { it.displayTitle }.distinct().sorted(), anchor,
                onDismiss = { showQuickAdd = false; editingTask = null },
                onDelete = {
                    editingTask?.let { task -> tasks = tasks.filterNot { it.id == task.id }; saveTasks(preferences, tasks) }
                    showQuickAdd = false
                    editingTask = null
                },
                onSave = { t -> tasks = if (tasks.any { it.id == t.id }) tasks.map { if (it.id == t.id) t else it } else tasks + t; saveTasks(preferences,tasks); showQuickAdd = false; editingTask = null })
            if (showEditor) {
                EventEditor(
                    initial = editing,
                    defaultDate = anchor,
                    knownRooms = events.map { it.room }.filter { it.isNotBlank() }.distinct(),
                    knownColors = events.associate { it.title.lowercase() to it.color },
                    classmates = editing?.let { classmates[subjectKey(it)] }.orEmpty(),
                    onClassmatesChange = { people -> editing?.let { selected -> val updated = classmates + (subjectKey(selected) to people); classmates = updated; saveClassmates(preferences, updated) } },
                    onDismiss = { showEditor = false },
                    onSave = { event ->
                        val sameTitleColor = events.firstOrNull { it.title.equals(event.title, ignoreCase = true) }?.color
                        val chosen = if (event.color == Color(0xFF8A795D) && sameTitleColor != null) sameTitleColor else event.color
                        val saved = event.copy(color = chosen)
                        val isExistingEvent = events.any { it.id == saved.id }
                        events = if (!isExistingEvent) {
                            (events + saved).map { existing ->
                                if (existing.title.equals(saved.title, ignoreCase = true)) existing.copy(color = saved.color) else existing
                            }
                        } else {
                            events.map { existing ->
                                when {
                                    existing.id == saved.id -> saved
                                    existing.title.equals(saved.title, ignoreCase = true) -> existing.copy(color = saved.color)
                                    else -> existing
                                }
                            }
                        }
                        saveEvents(preferences, events)
                        showEditor = false
                    },
                    onDelete = {
                        editing?.let { old -> events = events.filterNot { it.id == old.id }; saveEvents(preferences, events) }
                        showEditor = false
                    }
                )
            }
            if (showCopySaturday) {
                CopySaturdayDialog(onDismiss = { showCopySaturday = false }, onCopy = { sourceDay, saturday ->
                    val source = events.filter { it.recurringDays.contains(sourceDay) ||
                        (it.recurringDays.isEmpty() && it.date.dayOfWeek.value == sourceDay) }
                    val copies = source.map { it.copy(id = System.nanoTime() + it.id, date = saturday, recurringDays = emptySet()) }
                        .filterNot { copy -> events.any { it.date == saturday && it.title.equals(copy.title, true) && it.start == copy.start && it.end == copy.end } }
                    events = events + copies
                    saveEvents(preferences, events)
                    anchor = saturday; calendarView = CalendarView.DAY; showCopySaturday = false
                })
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
private fun ViewSwitcher(selected: CalendarView, onSelect: (CalendarView) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val widths = listOf(44.dp, 38.dp, 32.dp, 32.dp)
    val labels = listOf("Day", "3D", "W", "M")
    val views = CalendarView.values().toList()
    val selectedIndex = views.indexOf(selected).coerceAtLeast(0)
    val indicatorOffset = widths.take(selectedIndex).fold(0.dp) { total, width -> total + width + 2.dp }
    val animatedOffset by animateDpAsState(indicatorOffset, animationSpec = tween(230), label = "view-switch-indicator")
    Surface(modifier = modifier, color = Color(0xFF1E1814), shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF332922)), shadowElevation = 8.dp) {
        Box(Modifier.padding(4.dp)) {
            Box(Modifier.offset(x = animatedOffset).width(widths[selectedIndex]).height(34.dp)
                .clip(RoundedCornerShape(18.dp)).background(Accent.copy(alpha = 0.19f))
                .border(1.dp, Accent.copy(alpha = 0.16f), RoundedCornerShape(18.dp)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                views.forEachIndexed { index, view ->
                    val active = selected == view
                    Box(Modifier.width(widths[index]).height(34.dp).clip(RoundedCornerShape(18.dp)).clickable {
                        if (selected != view) { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(view) }
                    }, contentAlignment = Alignment.Center) {
                        Text(labels[index], color = if (active) Color(0xFFFFA064) else TextMuted, fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontFamily = FontFamily.SansSerif)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamCountdownChip(exams: List<ExamDate>, onClick: () -> Unit) {
    val next = exams.filter { !it.date.isBefore(LocalDate.now()) }.minByOrNull { it.date } ?: return
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), next.date)
    Surface(onClick = onClick, color = Color(0xFF2A1B13), shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF603820))) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("⌛", fontSize = 11.sp)
            Text("${next.name} · ${if (days == 0L) "TODAY" else "${days}d"}",
                color = NowColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamDatesDialog(initial: List<ExamDate>, onDismiss: () -> Unit, onSave: (List<ExamDate>) -> Unit) {
    val names = listOf("CAT 1", "CAT 2", "FAT")
    val today = LocalDate.now()
    val dates = remember(initial) {
        mutableStateMapOf<String, LocalDate?>().apply {
            names.forEach { name -> put(name, initial.firstOrNull { it.name == name }?.date) }
        }
    }
    var dateTarget by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Exam dates", color = TextMain, fontFamily = FontFamily.Serif) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Set your CAT 1, CAT 2 and FAT dates. Daymark will keep the nearest upcoming exam visible on the calendar home screen.",
                    color = TextMuted, fontSize = 12.sp)
                names.forEach { name ->
                    Surface(
                        onClick = { dateTarget = name },
                        color = Ink.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(name, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(dates[name]?.format(DateTimeFormatter.ofPattern("d MMM yyyy")) ?: "Set date",
                                color = if (dates[name] == null) Accent else NowColor, fontSize = 12.sp)
                            if (dates[name] != null) {
                                IconButton(onClick = { dates[name] = null }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear $name date",
                                        tint = TextMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(names.mapNotNull { name -> dates[name]?.let { ExamDate(name, it) } })
            }) { Text("Save dates", color = Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
    dateTarget?.let { name ->
        val selected = dates[name] ?: today
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selected.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { dateTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        dates[name] = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    dateTarget = null
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { dateTarget = null }) { Text("Cancel") } }
        ) { DatePicker(state = state, showModeToggle = false) }
    }
}

@Composable
private fun WorkspaceSwitcher(
    isTasksMode: Boolean, calendarView: CalendarView, taskFilter: String,
    onCalendarSelect: (CalendarView) -> Unit, onTaskFilter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier.widthIn(max = 260.dp).height(52.dp),
        color = Color(0xFF1E1814), shape = RoundedCornerShape(26.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF332922)),
        shadowElevation = 8.dp
    ) {
        AnimatedContent(
            targetState = isTasksMode,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "bottom-pill-mode"
        ) { tasksMode ->
            Row(Modifier.fillMaxSize().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (tasksMode) {
                    listOf("Today", "Upcoming", "Review").forEach { label ->
                        val active = taskFilter == label
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                            .background(if (active) Accent.copy(alpha = 0.19f) else Color.Transparent)
                            .clickable { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onTaskFilter(label) },
                            contentAlignment = Alignment.Center) {
                            Text(label, color = if (active) NowColor else TextMuted, fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        }
                    }
                } else {
                    val labels = listOf("Day", "3D", "W", "M")
                    CalendarView.values().forEachIndexed { index, view ->
                        val active = calendarView == view
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                            .background(if (active) Accent.copy(alpha = 0.19f) else Color.Transparent)
                            .clickable { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCalendarSelect(view) },
                            contentAlignment = Alignment.Center) {
                            Text(labels[index], color = if (active) NowColor else TextMuted, fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Header(
    anchor: LocalDate,
    view: CalendarView,
    userName: String,
    examDates: List<ExamDate>,
    onUserNameChange: (String) -> Unit,
    onDateJump: (LocalDate) -> Unit,
    onSwipe: (Int) -> Unit,
    onToday: () -> Unit,
    onImport: () -> Unit,
    onCopySaturday: () -> Unit,
    onTasks: () -> Unit,
    onExamDates: () -> Unit
) {
    var settingsExpanded by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var nameDialogOpen by remember { mutableStateOf(false) }
    var editedName by remember(userName) { mutableStateOf(userName) }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 5.dp)) {
        val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
        Text("$greeting, $userName", color = TextMuted, fontSize = 12.sp, fontFamily = FontFamily.SansSerif,
            modifier = Modifier.padding(start = 2.dp, bottom = 1.dp), maxLines = 1)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(anchor.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f).clickable { datePickerOpen = true },
                maxLines = 1)
            if (anchor != LocalDate.now()) {
                TextButton(onClick = onToday, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                    Text("Today", color = Accent, fontSize = 12.sp)
                }
            }
            Box(Modifier.padding(start = 0.dp, end = 1.dp)) { ExamCountdownChip(examDates, onExamDates) }
            Box {
                IconButton(onClick = { settingsExpanded = true }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings and import", tint = TextMuted,
                        modifier = Modifier.size(20.dp))
                }
                DropdownMenu(
                    expanded = settingsExpanded,
                    onDismissRequest = { settingsExpanded = false },
                    modifier = Modifier.clip(RoundedCornerShape(15.dp))
                        .background(Color(0xFF1E1814))
                        .border(1.dp, Color(0xFF332922), RoundedCornerShape(15.dp))
                ) {
                    DropdownMenuItem(text = { Text("Tasks & reminders", fontSize = 13.sp) }, onClick = { settingsExpanded = false; onTasks() }, leadingIcon = { Icon(Icons.Default.Check, null) })
                    DropdownMenuItem(text = { Text("Exam dates & countdown", fontSize = 13.sp) }, onClick = { settingsExpanded = false; onExamDates() }, leadingIcon = { Icon(Icons.Default.Event, null) })
                    DropdownMenuItem(
                        text = { Text("Import VTOP timetable", fontFamily = FontFamily.SansSerif, fontSize = 13.sp) },
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                        onClick = { settingsExpanded = false; onImport() },
                        leadingIcon = { Icon(Icons.Default.FileUpload, null, modifier = Modifier.size(18.dp)) }
                    )
                    DropdownMenuItem(
                        text = { Text("Set greeting name", fontFamily = FontFamily.SansSerif, fontSize = 13.sp) },
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                        onClick = { settingsExpanded = false; nameDialogOpen = true },
                        leadingIcon = { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)) }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy weekday to Saturday", fontFamily = FontFamily.SansSerif, fontSize = 13.sp) },
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                        onClick = { settingsExpanded = false; onCopySaturday() },
                        leadingIcon = { Icon(Icons.Default.Event, null, modifier = Modifier.size(18.dp)) }
                    )
                }
            }
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(72.dp)
                .pointerInput(anchor) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dx = 0f
                        var dy = 0f
                        var finished = false
                        while (!finished) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            dx = change.position.x - down.position.x
                            dy = change.position.y - down.position.y
                            if (!change.pressed) {
                                if (kotlin.math.abs(dx) > size.width * 0.18f &&
                                    kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) {
                                    onSwipe(if (dx < 0f) 1 else -1)
                                }
                                finished = true
                            }
                        }
                    }
                }
        ) {
            val weekStart = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
            val selectedIndex = anchor.dayOfWeek.value - 1
            val span = minOf(3, 7 - selectedIndex)
            val spacing = 4.dp
            val cellWidth = (maxWidth - spacing * 6) / 7
            val startInset = cellWidth * selectedIndex + spacing * selectedIndex
            val spanWidth = cellWidth * span + spacing * (span - 1)
            val endInset = maxWidth - startInset - spanWidth

            Box(Modifier.fillMaxSize()) {
                if (view == CalendarView.THREE_DAY) {
                    Box(
                        Modifier.matchParentSize()
                            .padding(start = startInset, end = endInset)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF302018))
                    )
                }
                Row(
                    Modifier.fillMaxWidth().align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (0..6).forEach { index ->
                        val date = weekStart.plusDays(index.toLong())
                        val selected = date == anchor
                        val today = date == LocalDate.now()
                        Column(
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (view != CalendarView.THREE_DAY && selected)
                                        Accent.copy(alpha = 0.17f)
                                    else Color.Transparent
                                )
                                .clickable { onDateJump(date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                date.dayOfWeek.name.take(1),
                                color = if (selected || today) Accent else TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(if (selected) Accent else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    color = if (selected) Ink else TextMain,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    if (nameDialogOpen) {
        AlertDialog(onDismissRequest = { nameDialogOpen = false }, containerColor = Panel,
            title = { Text("Greeting name", color = TextMain) },
            text = { OutlinedTextField(editedName, { editedName = it }, singleLine = true, placeholder = { Text("Your name") }) },
            confirmButton = { TextButton(onClick = { if (editedName.isNotBlank()) onUserNameChange(editedName.trim()); nameDialogOpen = false }) { Text("Save", color = Accent) } },
            dismissButton = { TextButton(onClick = { nameDialogOpen = false }) { Text("Cancel", color = TextMuted) } }
        )
    }
    if (datePickerOpen) {
        val state = rememberDatePickerState(initialSelectedDateMillis =
            anchor.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { datePickerOpen = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onDateJump(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                datePickerOpen = false
            }) { Text("Open day") }
        }, dismissButton = { TextButton(onClick = { datePickerOpen = false }) { Text("Cancel") } }) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
}

@Composable
private fun NextUpStrip(events: List<CalendarEvent>, now: LocalTime, onClick: (CalendarEvent?) -> Unit) {
    val today = LocalDate.now()
    val remaining = events.filter { (it.date == today || it.recurringDays.contains(today.dayOfWeek.value)) && it.end > now }.sortedBy { it.start }
    val current = remaining.firstOrNull { it.start <= now && it.end > now }
    val next = current ?: remaining.firstOrNull { it.start > now }
    val tomorrow = events.filter { it.date == today.plusDays(1) || it.recurringDays.contains(today.plusDays(1).dayOfWeek.value) }.sortedBy { it.start }.firstOrNull()
    val label = when {
        current != null -> "Now: " + current.displayTitle + (current.room.takeIf { it.isNotBlank() }?.let { " · " + it } ?: "") + " · ends " + current.end.format(timeFormat)
        next != null -> {
            val mins = java.time.Duration.between(now, next.start).toMinutes().coerceAtLeast(0)
            val eta = if (mins >= 60) "${mins / 60}h" + if (mins % 60 > 0) " ${mins % 60}m" else "" else "${mins}m"
            "Next: " + next.displayTitle + (next.room.takeIf { it.isNotBlank() }?.let { " · " + it } ?: "") + " · in " + eta
        }
        tomorrow != null -> "Done for today · First class ${tomorrow.start.format(timeFormat)}"
        else -> "No more classes today"
    }
    Surface(onClick = { onClick(current ?: next) }, modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 0.dp).height(36.dp),
        shape = RoundedCornerShape(12.dp), color = Color(0xFF1A1512)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (next != null) Accent else TextMuted))
            Spacer(Modifier.width(9.dp))
            Text(label, color = if (next != null) TextMain.copy(alpha = 0.9f) else TextMuted, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Timeline(
    dates: List<LocalDate>, events: List<CalendarEvent>, tasks: List<TaskItem>, now: LocalTime, view: CalendarView,
    jumpEventId: Long?,
    dragOffset: Float,
    onSwipe: (Int) -> Unit,
    onDragOffset: (Float) -> Unit,
    onJumpHandled: () -> Unit,
    onNextUpClick: (CalendarEvent?) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onEmptySlotClick: (LocalDate, LocalTime) -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onTaskToggle: (TaskItem) -> Unit
) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val gestureScope = rememberCoroutineScope()
    val latestOnSwipe by rememberUpdatedState(onSwipe)
    val latestOnDragOffset by rememberUpdatedState(onDragOffset)
    var pulseEventId by remember { mutableStateOf<Long?>(null) }
    val today = LocalDate.now()
    val nextClass = events.filter { it.date == today || it.recurringDays.contains(today.dayOfWeek.value) }
        .filter { it.end > now }.minByOrNull { it.start }
    val labelWidth = 60.dp
    // Extra scroll runway lets the final time slots clear the floating navigation controls.
    val totalHeight = HourHeight * (EndHour - StartHour) + 140.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val dayWidth = if (view == CalendarView.DAY) (maxWidth - labelWidth) else 98.dp
    val density = LocalDensity.current
    LaunchedEffect(jumpEventId, dates) {
        val target = jumpEventId?.let { id -> events.firstOrNull { it.id == id } }
        if (target != null && target.date == today) {
            val mins = target.start.hour * 60 + target.start.minute
            val targetPx = with(density) { (HourHeight * ((mins - StartHour * 60) / 60f)).roundToPx() }
            val viewportOffset = with(density) { (maxHeight / 3).roundToPx() }
            vertical.animateScrollTo((targetPx - viewportOffset).coerceAtLeast(0))
            pulseEventId = target.id
            delay(700)
            pulseEventId = null
            onJumpHandled()
        }
    }
    LaunchedEffect(Unit) {
        if (today in dates) {
            val todaysEvents = events.filter { it.date == today || it.recurringDays.contains(today.dayOfWeek.value) }
                .sortedBy { it.start }
            val next = todaysEvents.firstOrNull { it.end > now }
            val targetMinutes = when {
                next != null && next.start > now -> next.start.hour * 60 + next.start.minute
                next != null -> now.hour * 60 + now.minute
                else -> 8 * 60
            }
            val targetPx = with(density) { (HourHeight * ((targetMinutes - StartHour * 60) / 60f)).roundToPx() }
            val viewportOffset = with(density) { (maxHeight / 3).roundToPx() }
            vertical.scrollTo((targetPx - viewportOffset).coerceAtLeast(0))
        }
    }
    Column(Modifier.fillMaxSize()) {
        val schoolDay = events.filter {
                it.date == today || it.recurringDays.contains(today.dayOfWeek.value)
            }
            val firstClass = schoolDay.minOfOrNull { it.start }
            val lastClass = schoolDay.maxOfOrNull { it.end }
            if (firstClass != null && lastClass != null && lastClass > firstClass) {
                val startSeconds = firstClass.toSecondOfDay()
                val endSeconds = lastClass.toSecondOfDay()
                val progress = ((now.toSecondOfDay() - startSeconds).toFloat() /
                    (endSeconds - startSeconds).toFloat()).coerceIn(0f, 1f)
                Box(
                    Modifier.fillMaxWidth().padding(top = 1.dp)
                        .height(1.5.dp).clip(CircleShape)
                        .background(Color(0xFF2A201A))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress).fillMaxHeight()
                            .clip(CircleShape).background(Accent.copy(alpha = 0.88f))
                    )
                }
            }
        NextUpStrip(events, now, onClick = onNextUpClick)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.weight(1f).fillMaxHeight().verticalScroll(vertical)
            .graphicsLayer { translationX = dragOffset }
            .pointerInput(view) {
                var totalDrag = 0f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var dx = 0f
                    var dy = 0f
                    var horizontal = false
                    var finished = false
                    while (!finished) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        dx = change.position.x - down.position.x
                        dy = change.position.y - down.position.y
                        if (!horizontal && kotlin.math.abs(dx) > 12f && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) horizontal = true
                        if (horizontal) {
                            change.consume()
                            latestOnDragOffset(dx * 0.92f)
                        }
                        if (!change.pressed) {
                            finished = true
                            if (horizontal && kotlin.math.abs(dx) > size.width * 0.18f) {
                                val direction = if (dx < 0f) 1 else -1
                                val width = size.width.toFloat()
                                val curve = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                                latestOnSwipe(direction)
                                latestOnDragOffset(if (direction > 0) -width else width)
                                gestureScope.launch {
                                    animate(initialValue = if (direction > 0) -width else width, targetValue = 0f, animationSpec = tween(240, easing = curve)) { value, _ -> latestOnDragOffset(value) }
                                }
                            } else if (horizontal) {
                                gestureScope.launch { animate(initialValue = dx * 0.92f, targetValue = 0f, animationSpec = tween(180, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { value, _ -> latestOnDragOffset(value) } }
                            }
                        }
                    }
                }
            }) {
            Column(Modifier.width(labelWidth).height(totalHeight).padding(start = 8.dp)) {
                repeat(EndHour - StartHour) { index ->
                    Box(Modifier.height(HourHeight), contentAlignment = Alignment.TopStart) {
                        Text(
                            String.format(Locale.getDefault(), "%02d:00", StartHour + index),
                            color = TextMuted.copy(alpha = 0.60f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.offset(y = (-8).dp)
                        )
                    }
                }
            }
            Row(Modifier.weight(1f).height(totalHeight).horizontalScroll(horizontal)) {
                dates.forEach { date ->
                    val isToday = date == today
                    Box(
                        Modifier.width(dayWidth).height(totalHeight)
                            .padding(end = if (view == CalendarView.DAY) 0.dp else 7.dp)
                            .pointerInput(date, dayWidth) {
                                detectTapGestures { tap ->
                                    val hourOffset = (tap.y / with(density) { HourHeight.toPx() }).toInt()
                                    val minuteOffset = ((tap.y / with(density) { HourHeight.toPx() }) - hourOffset) * 60
                                    val snappedMinute = ((minuteOffset / 15).toInt() * 15).coerceIn(0, 45)
                                    val start = LocalTime.of((StartHour + hourOffset).coerceIn(StartHour, EndHour - 1), snappedMinute)
                                    onEmptySlotClick(date, start)
                                }
                            }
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
                                val eventStartMinutes = event.start.hour * 60 + event.start.minute
                                val top = HourHeight * ((eventStartMinutes - StartHour * 60) / 60f)
                                val height = (HourHeight * ((clippedEnd - clippedStart) / 60f)).minus(2.dp).coerceAtLeast(32.dp)
                                EventCard(event, Modifier.offset(y = top).padding(
                                    start = if (view == CalendarView.THREE_DAY) 3.dp else 5.dp,
                                    end = if (view == CalendarView.THREE_DAY) 3.dp else 5.dp
                                ).fillMaxWidth().height(height.coerceAtLeast(28.dp)), showTime = view == CalendarView.DAY,
                            compact = view == CalendarView.THREE_DAY,
                            isNextClass = (date == today && nextClass?.id == event.id) || pulseEventId == event.id,
                            minutesUntil = if (date == today && nextClass?.id == event.id)
                                java.time.Duration.between(now, event.start).toMinutes().coerceAtLeast(0).toInt() else null,
                            onClick = { onEventClick(event) })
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
    tasks: List<TaskItem>,
    onDayClick: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val monday = anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
    val today = LocalDate.now()
    var expandedDays by remember(monday) { mutableStateOf(emptySet<LocalDate>()) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        (0..6).forEach { offset ->
            val date = monday.plusDays(offset.toLong())
            val dayEvents = events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }.sortedBy { it.start }
            val expanded = date in expandedDays
            val dueCount = tasks.count { it.dueDate == date && !it.isCompleted }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (date == today) Accent.copy(alpha = 0.10f) else Panel)
                    .clickable { onDayClick(date) }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(date.dayOfWeek.name.take(3), color = if (date == today) Accent else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(date.dayOfMonth.toString(), color = if (date == today) Accent else TextMain, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    if (dueCount > 0) Text("$dueCount due", color = Accent, fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                if (dayEvents.isEmpty()) {
                    Text("No classes", color = TextMuted.copy(alpha = 0.7f), fontSize = 11.sp)
                } else {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        dayEvents.take(if (expanded) dayEvents.size else 3).forEachIndexed { index, event ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp))
                                    .background(event.color.copy(alpha = 0.17f))
                                    .clickable { onEventClick(event) }.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(5.dp).clip(CircleShape).background(event.color))
                                Text(event.start.format(timeFormat), color = TextMuted, fontSize = 9.sp)
                                Text(event.displayTitle, color = TextMain, fontSize = 10.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (event.room.isNotBlank()) Text(event.room, color = TextMuted, fontSize = 9.sp, maxLines = 1)
                            }
                            val next = dayEvents.getOrNull(index + 1)
                            if (expanded && next != null) {
                                val gap = java.time.Duration.between(event.end, next.start).toMinutes()
                                if (gap >= 30) {
                                    Text("Free · " + event.end.format(timeFormat) + "–" + next.start.format(timeFormat),
                                        color = TextMuted.copy(alpha = 0.62f), fontSize = 9.sp,
                                        modifier = Modifier.padding(start = 18.dp, top = 1.dp, bottom = 1.dp))
                                }
                            }
                        }
                        if (dayEvents.size > 3) {
                            Text(if (expanded) "Show less" else "+ " + (dayEvents.size - 3) + " more",
                                color = Accent.copy(alpha = 0.9f), fontSize = 9.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable {
                                    expandedDays = if (expanded) expandedDays - date else expandedDays + date
                                }.padding(top = 2.dp, bottom = 1.dp))
                        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthGrid(
    anchor: LocalDate,
    events: List<CalendarEvent>,
    tasks: List<TaskItem>,
    onDayClick: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit
) {
    val first = anchor.withDayOfMonth(1)
    val offset = first.dayOfWeek.value - 1
    val days = (0 until 42).map { first.minusDays(offset.toLong()).plusDays(it.toLong()) }
    var selectedDate by remember(anchor.year, anchor.month) { mutableStateOf<LocalDate?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth().height(84.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (column in 0 until 7) {
                    val date = days[week * 7 + column]
                    val inMonth = date.month == anchor.month
                    val dayEvents = events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }.sortedBy { it.start }
                    val recurring = dayEvents.filter { it.recurringDays.isNotEmpty() }
                    val oneOff = dayEvents.filter { it.recurringDays.isEmpty() }
                    val todayCell = date == LocalDate.now()
                    Column(
                        Modifier.weight(1f).fillMaxHeight().padding(bottom = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (todayCell) Accent.copy(alpha = 0.13f) else Panel)
                            .border(if (todayCell) 1.dp else 0.dp,
                                if (todayCell) Accent.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { selectedDate = date }.padding(4.dp)
                    ) {
                        val dueCount = tasks.count { it.dueDate == date && !it.isCompleted }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(date.dayOfMonth.toString(),
                            color = if (!inMonth) TextMuted.copy(alpha = 0.35f) else if (todayCell) Accent else TextMain,
                            fontSize = 11.sp, fontWeight = if (todayCell) FontWeight.Bold else FontWeight.Medium)
                        if (dueCount > 0) Text(if (dueCount > 9) "9+" else dueCount.toString(), color = Accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(5.dp))
                        if (recurring.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                recurring.take(5).forEach { event ->
                                    Box(Modifier.size(5.dp).clip(CircleShape).background(event.color.copy(alpha = 0.42f)))
                                }
                                if (recurring.size > 5) Text("+ " + (recurring.size - 5), color = TextMuted.copy(alpha = 0.5f), fontSize = 7.sp)
                            }
                        }
                        oneOff.take(3).forEach { event ->
                            Box(Modifier.fillMaxWidth(0.78f).padding(top = 3.dp).height(3.dp)
                                .clip(RoundedCornerShape(3.dp)).background(event.color.copy(alpha = 0.92f)))
                        }
                    }
                }
            }
        }
    }
    selectedDate?.let { date ->
        val agenda = events.filter { it.date == date || it.recurringDays.contains(date.dayOfWeek.value) }.sortedBy { it.start }
        ModalBottomSheet(
            onDismissRequest = { selectedDate = null },
            containerColor = Panel,
            contentColor = TextMain
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
                            color = TextMain, fontFamily = FontFamily.Serif, fontSize = 22.sp)
                        Text(if (agenda.isEmpty()) "No scheduled events" else agenda.size.toString() + " scheduled " + if (agenda.size == 1) "event" else "events",
                            color = TextMuted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { selectedDate = null; onDayClick(date) }) { Text("Open day", color = Accent) }
                }
                if (agenda.isEmpty()) {
                    Text("A clear day. Nothing is scheduled here.", color = TextMuted, fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    agenda.forEach { event ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                                .background(event.color.copy(alpha = 0.15f))
                                .clickable { selectedDate = null; onEventClick(event) }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(Modifier.width(3.dp).height(34.dp).clip(RoundedCornerShape(3.dp)).background(event.color))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(event.title, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(event.start.format(timeFormat) + " – " + event.end.format(timeFormat),
                                    color = TextMuted, fontSize = 11.sp)
                            }
                            if (event.room.isNotBlank()) Text(event.room, color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventCard(event: CalendarEvent, modifier: Modifier = Modifier, showTime: Boolean = true, compact: Boolean = false,
    isNextClass: Boolean = false, minutesUntil: Int? = null, onClick: () -> Unit) {
    val durationMinutes = java.time.Duration.between(event.start, event.end).toMinutes()
    val shortEvent = showTime && !compact && durationMinutes < 45
    val tinyEvent = showTime && !compact && durationMinutes < 25
    // Guard against imported or legacy events whose stored colour is transparent/near-black.
    val displayColor = if (event.color.red + event.color.green + event.color.blue < 0.35f) {
        Color(0xFFC87955)
    } else event.color

    // Pre-compose the tint into an opaque surface instead of stacking translucent
    // background modifiers. This makes every saved palette colour visibly distinct.
    val baseSurface = Color(0xFF30241C)
    val tintAmount = if (compact) 0.30f else 0.26f
    val cardSurface = Color(
        red = baseSurface.red * (1f - tintAmount) + displayColor.red * tintAmount,
        green = baseSurface.green * (1f - tintAmount) + displayColor.green * tintAmount,
        blue = baseSurface.blue * (1f - tintAmount) + displayColor.blue * tintAmount,
        alpha = 1f
    )

    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(cardSurface)
            .then(if (isNextClass) Modifier.border(1.dp, NowColor.copy(alpha = 0.72f), RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick)
    ) {
        // Separate overlay avoids Row fillMaxHeight measurement/clipping differences.
        Box(Modifier.align(Alignment.CenterStart).width(4.dp).fillMaxHeight().background(displayColor))
        Column(
            Modifier.fillMaxSize().padding(
                start = if (compact) 11.dp else 14.dp,
                end = if (compact) 4.dp else 8.dp,
                top = if (compact || shortEvent) 3.dp else 4.dp,
                bottom = if (compact || shortEvent) 3.dp else 4.dp
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            horizontalAlignment = Alignment.Start
        ) {
            if (compact) {
                Text(event.displayTitle, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                if (event.room.isNotBlank()) {
                    Text(event.room, color = TextMuted, fontSize = 11.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            } else if (tinyEvent) {
                // Very short events stay tappable, but only show the title until opened.
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Text(event.displayTitle, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else if (shortEvent) {
                // 25–44 minute events use one centered row to avoid vertical clipping.
                Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    Text(event.displayTitle, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (event.room.isNotBlank()) {
                        Text(" · ${event.room}", color = TextMuted, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(" · ${event.start.format(timeFormat)}–${event.end.format(timeFormat)}",
                        color = TextMain.copy(alpha = 0.76f), fontSize = 10.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(event.displayTitle, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                    if (event.room.isNotBlank()) {
                        Text(event.room, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
                    }
                }
                if (showTime) {
                    Text("${event.start.format(timeFormat)} – ${event.end.format(timeFormat)}",
                        color = TextMain.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1)
                }
            }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheet(
    initial: TaskItem?,
    subjects: List<String>,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (TaskItem) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var subject by remember(initial) { mutableStateOf(initial?.subjectId ?: "") }
    var dueDate by remember(initial) { mutableStateOf(initial?.dueDate ?: defaultDate) }
    var hasDueDate by remember(initial) { mutableStateOf(initial?.dueDate != null) }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var type by remember(initial) { mutableStateOf(initial?.type ?: "todo") }
    var chooseDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        focusedContainerColor = Ink.copy(alpha = 0.78f),
        unfocusedContainerColor = Ink.copy(alpha = 0.78f),
        focusedTextColor = TextMain,
        unfocusedTextColor = TextMain,
        focusedPlaceholderColor = TextMuted,
        unfocusedPlaceholderColor = TextMuted,
        cursorColor = Accent
    )
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Panel, contentColor = TextMain) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Text(if (initial == null) "New task" else "Edit task", color = TextMain,
                fontFamily = FontFamily.Serif, fontSize = 28.sp)
            OutlinedTextField(
                title, { title = it; error = "" }, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                placeholder = { Text("Task title...", color = TextMuted, fontSize = 17.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 17.sp),
                singleLine = true, shape = RoundedCornerShape(15.dp), colors = fieldColors
            )
            if (subjects.isNotEmpty()) {
                Text("Subject", color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("General") + subjects).forEach { item ->
                        val value = if (item == "General") "" else item
                        val selected = subject == value
                        Surface(
                            onClick = { subject = value },
                            shape = RoundedCornerShape(50),
                            color = if (selected) Accent.copy(alpha = 0.17f) else Ink.copy(alpha = 0.72f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, if (selected) Accent.copy(alpha = 0.32f) else Color(0xFF332922)
                            )
                        ) {
                            Text(item, Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                color = if (selected) Accent else TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Due date", color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    if (hasDueDate) TextButton(onClick = { hasDueDate = false }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                        Text("Remove", color = TextMuted.copy(alpha = 0.72f), fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().height(42.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val today = LocalDate.now()
                    listOf("Today" to today, "Tomorrow" to today.plusDays(1)).forEach { (label, date) ->
                        val selected = hasDueDate && dueDate == date
                        Surface(
                            onClick = { hasDueDate = true; dueDate = date },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = RoundedCornerShape(50),
                            color = if (selected) Accent.copy(alpha = 0.18f) else Ink.copy(alpha = 0.72f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, if (selected) Accent.copy(alpha = 0.32f) else Color(0xFF332922)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = if (selected) Accent else TextMuted, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                    val picked = hasDueDate && dueDate != today && dueDate != today.plusDays(1)
                    Surface(
                        onClick = { chooseDate = true },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(50),
                        color = if (picked) Accent.copy(alpha = 0.18f) else Ink.copy(alpha = 0.72f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, if (picked) Accent.copy(alpha = 0.32f) else Color(0xFF332922)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(if (picked) dueDate.format(DateTimeFormatter.ofPattern("d MMM")) else "Pick date",
                                color = if (picked) Accent else TextMuted, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
            OutlinedTextField(
                notes, { notes = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Notes (optional)", color = TextMuted) },
                minLines = 2, shape = RoundedCornerShape(15.dp), colors = fieldColors
            )
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Kind", color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                val selectedIndex = if (type == "todo") 0 else 1
                Surface(
                    color = Color(0xFF1E1814),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF332922))
                ) {
                    Row(Modifier.fillMaxWidth().height(52.dp).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf("To-do" to "todo", "Review topic" to "review_topic").forEach { (label, value) ->
                            val selected = type == value
                            Surface(
                                onClick = { type = value },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                color = if (selected) Accent.copy(alpha = 0.19f) else Color.Transparent,
                                shape = RoundedCornerShape(18.dp),
                                border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.16f)) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, color = if (selected) NowColor else TextMuted, fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = NowColor, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically) {
                if (initial != null && onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete task", color = NowColor.copy(alpha = 0.8f), fontSize = 14.sp) }
                    Spacer(Modifier.weight(1f))
                }
                TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = {
                        if (title.isBlank()) error = "Give this task a title."
                        else onSave(TaskItem(
                            initial?.id ?: System.currentTimeMillis().toString(), title.trim(), subject,
                            if (hasDueDate) dueDate else null, initial?.reminderTime,
                            initial?.isCompleted ?: false, notes.trim(), type
                        ))
                    },
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)
                ) { Text("Save task", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    if (chooseDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { chooseDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        dueDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        hasDueDate = true
                    }
                    chooseDate = false
                }) { Text("Set date", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { chooseDate = false }) { Text("Cancel", color = TextMuted) } }
        ) { DatePicker(state = state, showModeToggle = false) }
    }
}

@Composable
private fun SpeedDialMenu(
    expanded: Boolean,
    onNewEvent: () -> Unit,
    onNewTask: () -> Unit
) {
    if (expanded) {
        Popup(
            alignment = Alignment.BottomEnd,
            offset = IntOffset(0, -with(LocalDensity.current) { 148.dp.roundToPx() }),
            onDismissRequest = {}
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                SpeedDialAction(
                    icon = { Icon(Icons.Filled.Event, null, tint = Accent, modifier = Modifier.size(19.dp)) },
                    label = "New Event",
                    onClick = onNewEvent
                )
                SpeedDialAction(
                    icon = { Icon(Icons.Rounded.CheckCircleOutline, null, tint = Accent, modifier = Modifier.size(19.dp)) },
                    label = "New Task",
                    onClick = onNewTask
                )
            }
        }
    }
}

@Composable
private fun SpeedDialAction(icon: @Composable () -> Unit, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Panel,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3A2B21)),
        shadowElevation = 7.dp
    ) {
        Row(
            Modifier.padding(start = 15.dp, end = 13.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(label, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            icon()
        }
    }
}

@Composable
private fun TaskListScreen(
    tasks: List<TaskItem>, filter: String, anchor: LocalDate, onSwipe: (Int) -> Unit,
    onToggle: (TaskItem) -> Unit, onEdit: (TaskItem) -> Unit, onDelete: (TaskItem) -> Unit
) {
    var subjectFilter by remember { mutableStateOf("") }
    val today = anchor
    val filtered = tasks.filter { subjectFilter.isBlank() || it.subjectId == subjectFilter }
    val visible = when (filter) {
        "Today" -> filtered.filter { !it.isCompleted && it.dueDate == today }
        "Upcoming" -> filtered.filter { !it.isCompleted && (it.dueDate == null || it.dueDate > today) }
        else -> filtered.filter { !it.isCompleted && it.type == "review_topic" }
    }
    val overdue = filtered.filter { !it.isCompleted && it.dueDate != null && it.dueDate < today }.sortedBy { it.dueDate }
    val completed = filtered.filter { it.isCompleted }.sortedByDescending { it.dueDate }
    val groups = if (filter == "Today") buildList {
        if (overdue.isNotEmpty()) add("Overdue" to overdue)
        if (visible.isNotEmpty()) add("Today" to visible)
        if (completed.isNotEmpty()) add("Completed" to completed)
    } else buildList {
        if (visible.isNotEmpty()) add(filter to visible)
        if (completed.isNotEmpty()) add("Completed" to completed)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .pointerInput(anchor) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dx = 0f
                    var dy = 0f
                    var finished = false
                    while (!finished) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        dx = change.position.x - down.position.x
                        dy = change.position.y - down.position.y
                        if (!change.pressed) {
                            if (kotlin.math.abs(dx) > size.width * 0.22f && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) {
                                onSwipe(if (dx < 0f) 1 else -1)
                            }
                            finished = true
                        }
                    }
                }
            }.padding(bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your tasks", color = TextMain, fontFamily = FontFamily.Serif, fontSize = 21.sp)
                Text("${visible.size} due ${if (filter == "Today") "today" else filter.lowercase(Locale.ROOT)} · ${filtered.count { !it.isCompleted }} total",
                    color = TextMuted, fontSize = 12.sp)
            }
        }
        if (tasks.any { it.subjectId.isNotBlank() }) {
            val subjects = listOf("All") + tasks.map { it.subjectId }
                .filter { it.isNotBlank() }.distinct().sorted()
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .width(IntrinsicSize.Max)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Panel)
                        .border(1.dp, Color(0xFF3A2B21), RoundedCornerShape(20.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    subjects.forEach { subject ->
                        val selected = if (subject == "All") subjectFilter.isBlank() else subjectFilter == subject
                        Box(
                            Modifier
                                .defaultMinSize(minWidth = 76.dp, minHeight = 44.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color(0xFF4A2818) else Color.Transparent)
                                .clickable { subjectFilter = if (subject == "All") "" else subject }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                subject,
                                color = if (selected) NowColor else TextMuted,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = 0.2.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        groups.forEach { (heading, items) ->
            if (items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(heading, color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    items.forEach { task ->
                        var isCompleting by remember(task.id) { mutableStateOf(false) }
                        val progress by animateFloatAsState(
                            targetValue = if (isCompleting) 1f else 0f,
                            animationSpec = tween(durationMillis = 650),
                            label = "task-completion-fill"
                        )
                        val haptics = LocalHapticFeedback.current
                        // Key only on the gesture state. Do not restart this coroutine on
                        // every animation frame; the previous progress-keyed effect could
                        // be cancelled repeatedly while the fill was moving.
                        LaunchedEffect(isCompleting, task.id) {
                            if (isCompleting) {
                                delay(700)
                                runCatching {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                delay(180)
                                onDelete(task)
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Panel)
                                .drawBehind {
                                    if (progress > 0f) {
                                        drawRect(
                                            color = Accent.copy(alpha = 0.78f),
                                            size = androidx.compose.ui.geometry.Size(size.width * progress, size.height)
                                        )
                                    }
                                }
                                .pointerInput(task.id) {
                                    detectTapGestures(
                                        onTap = { if (!isCompleting) onEdit(task) },
                                        onLongPress = { if (!isCompleting) isCompleting = true }
                                    )
                                }
                        ) {
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = 72.dp)
                                    .padding(horizontal = 15.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    task.title, fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (isCompleting || task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                                    color = if (task.isCompleted) TextMuted else TextMain
                                )
                                val meta = listOfNotNull(
                                    task.subjectId.takeIf { it.isNotBlank() },
                                    task.dueDate?.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                                    task.notes.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (meta.isNotBlank()) Text(meta, color = TextMuted, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassmatesSection(people: List<Classmate>, onChange: (List<Classmate>) -> Unit, editable: Boolean) {
    val context = LocalContext.current
    var editingContact by remember { mutableStateOf<Classmate?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Classmates", color = NowColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (editable) TextButton(onClick = { editingContact = null; showAdd = true }) {
                Text("+ Add classmate", color = Accent, fontSize = 12.sp)
            }
        }
        if (people.isEmpty()) Text("No classmates added yet", color = TextMuted, fontSize = 12.sp)
        people.forEach { person ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Ink.copy(alpha = 0.62f))
                .clickable(enabled = editable) { editingContact = person; showAdd = true }
                .padding(start = 12.dp, end = 5.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(person.name, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (person.note.isNotBlank()) Text(person.note, color = TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = {
                    val clean = person.phone.trim().replace(Regex("[^+0-9]"), "")
                    if (clean.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
                }) { Icon(Icons.Default.Call, contentDescription = "Dial ${person.name}", tint = TextMuted) }
                IconButton(onClick = {
                    var digits = person.phone.filter { it.isDigit() }
                    if (digits.length == 10) digits = "91" + digits
                    if (digits.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))) }
                }) { Icon(Icons.Default.Chat, contentDescription = "WhatsApp ${person.name}", tint = TextMain) }
            }
        }
    }
    if (showAdd) {
        ClassmateSheet(editingContact = editingContact, onDismiss = { showAdd = false; editingContact = null },
            onSave = { saved ->
                val current = editingContact
                onChange(if (current == null) people + saved else people.map { if (it.id == current.id) saved else it })
                showAdd = false; editingContact = null
            },
            onDelete = {
                editingContact?.let { target -> onChange(people.filterNot { it.id == target.id }) }
                showAdd = false; editingContact = null
            })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassmateSheet(
    editingContact: Classmate?,
    onDismiss: () -> Unit,
    onSave: (Classmate) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(editingContact?.id) { mutableStateOf(editingContact?.name.orEmpty()) }
    var phone by remember(editingContact?.id) { mutableStateOf(editingContact?.phone.orEmpty()) }
    var note by remember(editingContact?.id) { mutableStateOf(editingContact?.note.orEmpty()) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                runCatching {
                    context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            name = cursor.getString(0).orEmpty()
                            phone = cursor.getString(1).orEmpty()
                        }
                    }
                }
            }
        }
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Accent.copy(alpha = 0.8f), unfocusedBorderColor = Color.Transparent,
        focusedContainerColor = Ink.copy(alpha = 0.88f), unfocusedContainerColor = Ink.copy(alpha = 0.88f),
        focusedTextColor = TextMain, unfocusedTextColor = TextMain,
        focusedLabelColor = Accent, unfocusedLabelColor = TextMuted, cursorColor = Accent
    )
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Panel, contentColor = TextMain,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), dragHandle = {
            Box(Modifier.padding(top = 10.dp).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(TextMuted.copy(alpha = 0.45f)))
        }) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Text(if (editingContact == null) "Add classmate" else "Edit classmate",
                color = TextMain, fontFamily = FontFamily.Serif, fontSize = 26.sp)
            if (editingContact == null) {
                Surface(onClick = {
                    picker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                        .setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE))
                }, color = Color(0xFF302219), shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF594333))) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.PersonSearch, null, tint = NowColor, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Text("Import from contacts", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Name") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp))
            OutlinedTextField(phone, { phone = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Phone number") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(16.dp), colors = fieldColors,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp))
            OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Note (optional)") },
                singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                if (editingContact != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFC47A68), fontSize = 13.sp) }
                } else {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted, fontSize = 13.sp) }
                }
                Button(onClick = {
                    val saved = editingContact?.copy(name = name.trim(), phone = phone.trim(), note = note.trim())
                        ?: Classmate(java.util.UUID.randomUUID().toString(), name.trim(), phone.trim(), note.trim())
                    onSave(saved)
                }, enabled = name.isNotBlank() && phone.any { it.isDigit() },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink,
                        disabledContainerColor = Accent.copy(alpha = 0.25f))) {
                    Text(if (editingContact == null) "Add" else "Save", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditor(
    initial: CalendarEvent?,
    defaultDate: LocalDate,
    knownRooms: List<String>,
    knownColors: Map<String, Color>,
    classmates: List<Classmate>,
    onClassmatesChange: (List<Classmate>) -> Unit,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit,
    onDelete: () -> Unit
) {
    val palette = listOf(
        Color(0xFFC87955), Color(0xFF789078), Color(0xFF718CA8), Color(0xFFD0A45D),
        Color(0xFF967AA8), Color(0xFF5D9A91), Color(0xFF788391), Color(0xFF9A8066)
    )
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var room by remember(initial) { mutableStateOf(initial?.room ?: "") }
    var date by remember(initial) { mutableStateOf(initial?.date ?: defaultDate) }
    var start by remember(initial) { mutableStateOf(initial?.start ?: LocalTime.of(9, 0)) }
    var end by remember(initial) { mutableStateOf(initial?.end ?: LocalTime.of(10, 0)) }
    var selectedColor by remember(initial) { mutableStateOf(initial?.color ?: Color(0xFF8A795D)) }
    var showPalette by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    var customHex by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var timeTarget by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val suggested = knownColors[title.trim().lowercase()]
    val effectiveColor = if (initial == null && suggested != null && selectedColor == Color(0xFF8A795D)) suggested else selectedColor
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Accent.copy(alpha = 0.65f), unfocusedBorderColor = Color.Transparent,
        focusedContainerColor = Ink.copy(alpha = 0.72f), unfocusedContainerColor = Ink.copy(alpha = 0.72f),
        focusedTextColor = TextMain, unfocusedTextColor = TextMain,
        focusedLabelColor = Accent, unfocusedLabelColor = TextMuted
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Panel, contentColor = TextMain) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (initial == null) "New class" else "Edit class", color = TextMain,
                fontFamily = FontFamily.Serif, fontSize = 25.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(effectiveColor).clickable {
                    showPalette = !showPalette
                }, contentAlignment = Alignment.Center) {
                    Text(if (showPalette) "×" else "+", color = Ink, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(title, { title = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("Class title", color = TextMuted) }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), colors = fieldColors)
            }
            if (showPalette) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { swatch ->
                        Box(Modifier.weight(1f).size(32.dp).clip(CircleShape).background(swatch)
                            .then(if (effectiveColor == swatch) Modifier.border(2.dp, TextMain, CircleShape) else Modifier)
                            .clickable { selectedColor = swatch; showPalette = false })
                    }
                    TextButton(onClick = { showCustom = !showCustom }) { Text("＋", color = TextMuted) }
                }
            }
            if (showCustom) {
                OutlinedTextField(customHex, { customHex = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Custom hex colour") }, placeholder = { Text("#8A795D") },
                    singleLine = true, shape = RoundedCornerShape(12.dp), colors = fieldColors)
                TextButton(onClick = {
                    val raw = customHex.trim().removePrefix("#")
                    runCatching { Color(("FF" + raw).toLong(16)) }.onSuccess {
                        selectedColor = it; showCustom = false; showPalette = false
                    }.onFailure { error = "Enter a valid 6-digit hex colour." }
                }) { Text("Apply colour") }
            }
            OutlinedTextField(room, { room = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Room / location", color = TextMuted) }, singleLine = true,
                shape = RoundedCornerShape(12.dp), colors = fieldColors)
            if (knownRooms.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    knownRooms.take(12).forEach { known ->
                        val selected = room.equals(known, ignoreCase = true)
                        Surface(onClick = { room = known }, shape = RoundedCornerShape(50),
                            color = if (selected) Accent.copy(alpha = 0.20f) else Ink.copy(alpha = 0.65f)) {
                            Text(known, Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                color = if (selected) Accent else TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
            Surface(onClick = { showDatePicker = true }, shape = RoundedCornerShape(12.dp),
                color = Ink.copy(alpha = 0.72f)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Event, null, tint = Accent)
                    Spacer(Modifier.width(10.dp))
                    Text(date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault())),
                        color = TextMain, fontSize = 15.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Start" to start, "End" to end).forEach { (label, value) ->
                    Surface(onClick = { timeTarget = label }, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp), color = Ink.copy(alpha = 0.72f)) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                            Text(label, color = TextMuted, fontSize = 11.sp)
                            Text(value.format(timeFormat), color = TextMain, fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (initial?.source == EventSource.VTOP_SUBJECT) ClassmatesSection(classmates, onClassmatesChange, editable = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, "Delete class", tint = MaterialTheme.colorScheme.error)
                    }
                } else Spacer(Modifier.width(48.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
                    Button(onClick = {
                        if (title.isBlank()) error = "Enter a class title."
                        else if (!end.isAfter(start)) error = "End time must be after start time."
                        else onSave(CalendarEvent(initial?.id ?: System.currentTimeMillis(), title.trim(), date,
                            start, end, effectiveColor, initial?.recurringDays ?: emptySet(), room.trim(),
                            initial?.serialNumber ?: "", initial?.classGroup ?: "", initial?.courseCode ?: "",
                            initial?.credits ?: "", initial?.category ?: "", initial?.courseOption ?: "",
                            initial?.classId ?: "", initial?.faculty ?: "", initial?.registeredAt ?: "",
                            initial?.attendance ?: "", initial?.statusRef ?: "", initial?.source ?: EventSource.MANUAL))
                    }, shape = RoundedCornerShape(16.dp)) { Text("Save class") }
                }
            }
        }
    }

    if (showDatePicker) {
        val millis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                }
                showDatePicker = false
            }) { Text("Set date") }
        }, dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }) {
            DatePicker(state = state, showModeToggle = false)
        }
    }
    timeTarget?.let { target ->
        val initialTime = if (target == "Start") start else end
        val state = rememberTimePickerState(initialHour = initialTime.hour, initialMinute = initialTime.minute, is24Hour = true)
        AlertDialog(onDismissRequest = { timeTarget = null },
            title = { Text("Choose $target time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = LocalTime.of(state.hour, state.minute)
                    if (target == "Start") {
                        val duration = java.time.Duration.between(start, end).toMinutes().coerceAtLeast(1)
                        start = chosen
                        end = chosen.plusMinutes(duration)
                    } else end = chosen
                    timeTarget = null
                }) { Text("Set time") }
            },
            dismissButton = { TextButton(onClick = { timeTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CopySaturdayDialog(onDismiss: () -> Unit, onCopy: (Int, LocalDate) -> Unit) {
    val weekdays = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
    var sourceDay by remember { mutableIntStateOf(1) }
    val today = LocalDate.now()
    var saturday by remember { mutableStateOf(today.plusDays(((6 - today.dayOfWeek.value + 7) % 7).let { if (it == 0) 7 else it }.toLong())) }
    var expanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, containerColor = Panel,
        title = { Text("Copy schedule to Saturday", color = TextMain, fontFamily = FontFamily.Serif) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Choose a weekday and a working Saturday. This creates independent, one-off class copies; the original day is untouched.", color = TextMuted, fontSize = 12.sp)
            Box { OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Copy " + weekdays[sourceDay - 1], color = TextMain) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { weekdays.forEachIndexed { i, day -> DropdownMenuItem(text = { Text(day) }, onClick = { sourceDay = i + 1; expanded = false }) } }
            }
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Saturday: " + saturday.format(DateTimeFormatter.ofPattern("dd MMM yyyy")), color = TextMain) }
        } },
        confirmButton = { TextButton(onClick = { onCopy(sourceDay, saturday) }) { Text("Copy schedule", color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = saturday.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { val picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate(); if (picked.dayOfWeek.value == 6) saturday = picked }; showDatePicker = false }) { Text("Set Saturday") } },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }) { DatePicker(state = state, showModeToggle = false) }
    }
}
