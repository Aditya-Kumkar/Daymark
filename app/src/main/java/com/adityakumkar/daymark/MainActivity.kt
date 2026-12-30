package com.adityakumkar.daymark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink = Color(0xFF0B0D14)
private val Panel = Color(0xFF151925)
private val PanelSoft = Color(0xFF1B2231)
private val TextMain = Color(0xFFF2F4FA)
private val TextMuted = Color(0xFF8992A6)
private val Accent = Color(0xFF9B8CFF)
private val NowColor = Color(0xFFFF6B78)
private val HourHeight = 68.dp
private val StartHour = 6
private val EndHour = 24

data class CalendarEvent(
    val title: String,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val color: Color
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaymarkApp() }
    }
}

@Composable
private fun DaymarkApp() {
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var now by remember { mutableStateOf(LocalTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(30_000)
        }
    }

    val dates = (0..2).map { anchor.plusDays(it.toLong()) }
    val sampleEvents = remember(dates) {
        listOf(
            CalendarEvent("Design review", dates[0], LocalTime.of(9, 30), LocalTime.of(10, 30), Color(0xFF8878E8)),
            CalendarEvent("Project work", dates[0], LocalTime.of(11, 0), LocalTime.of(13, 0), Color(0xFF398E9B)),
            CalendarEvent("Lunch", dates[0], LocalTime.of(13, 30), LocalTime.of(14, 15), Color(0xFFB47B52)),
            CalendarEvent("Read & research", dates[1], LocalTime.of(10, 0), LocalTime.of(11, 30), Color(0xFF398E9B)),
            CalendarEvent("Team catch-up", dates[2], LocalTime.of(15, 0), LocalTime.of(16, 0), Color(0xFF8878E8))
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Panel,
        primary = Accent,
        onBackground = TextMain,
        onSurface = TextMain
    )) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                Header(anchor, onPrevious = { anchor = anchor.minusDays(3) },
                    onNext = { anchor = anchor.plusDays(3) },
                    onToday = { anchor = LocalDate.now() })
                Timeline(dates, sampleEvents, now)
            }
            FloatingActionButton(
                onClick = { },
                containerColor = Accent,
                contentColor = Ink,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 20.dp)
            ) { Icon(Icons.Default.Add, contentDescription = "Add event") }
        }
    }
}

@Composable
private fun Header(
    anchor: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DAYMARK", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                    color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Default.Sync, contentDescription = "Google sync not connected", tint = TextMuted)
            Spacer(Modifier.width(10.dp))
            Text("LOCAL", color = TextMuted, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToday, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Text("TODAY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPrevious) { Icon(Icons.Default.ChevronLeft, "Previous three days", tint = TextMuted) }
            IconButton(onClick = onNext) { Icon(Icons.Default.ChevronRight, "Next three days", tint = TextMuted) }
        }
    }
}

@Composable
private fun Timeline(dates: List<LocalDate>, events: List<CalendarEvent>, now: LocalTime) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val today = LocalDate.now()
    val labelWidth = 48.dp
    val dayWidth = 164.dp
    val totalHeight = HourHeight * (EndHour - StartHour)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Spacer(Modifier.width(labelWidth))
            Row(Modifier.horizontalScroll(horizontal)) {
                dates.forEach { date ->
                    val isToday = date == today
                    Column(
                        Modifier.width(dayWidth).padding(end = 7.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Panel)
                            .border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(16.dp))
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(date.dayOfWeek.name.take(3), color = if (isToday) Accent else TextMuted,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(date.dayOfMonth.toString(), color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(labelWidth).height(totalHeight).verticalScroll(vertical),
                verticalArrangement = Arrangement.Top
            ) {
                repeat(EndHour - StartHour) { index ->
                    Box(Modifier.height(HourHeight), contentAlignment = Alignment.TopStart) {
                        Text(String.format(Locale.getDefault(), "%02d:00", StartHour + index),
                            color = TextMuted, fontSize = 10.sp)
                    }
                }
            }

            Row(
                Modifier.weight(1f).fillMaxHeight().horizontalScroll(horizontal)
                    .verticalScroll(vertical)
            ) {
                dates.forEachIndexed { index, date ->
                    val isToday = date == today
                    Box(
                        Modifier.width(dayWidth).height(totalHeight).padding(end = 7.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Panel)
                    ) {
                        Column {
                            repeat(EndHour - StartHour) {
                                Box(Modifier.fillMaxWidth().height(HourHeight)) {
                                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.055f)))
                                }
                            }
                        }
                        events.filter { it.date == date }.forEach { event ->
                            val startMinutes = event.start.hour * 60 + event.start.minute - StartHour * 60
                            val duration = (event.end.hour * 60 + event.end.minute) -
                                (event.start.hour * 60 + event.start.minute)
                            val top = (HourHeight * (startMinutes.coerceAtLeast(0) / 60f))
                            val height = (HourHeight * (duration.coerceAtLeast(30) / 60f)).coerceAtLeast(34.dp)
                            EventCard(event, Modifier.offset(y = top).padding(start = 6.dp, end = 6.dp)
                                .fillMaxWidth().height(height))
                        }
                        if (isToday && now.hour in StartHour until EndHour) {
                            val minutes = now.hour * 60 + now.minute - StartHour * 60
                            val y = HourHeight * (minutes / 60f)
                            Row(
                                Modifier.offset(y = y).fillMaxWidth().padding(end = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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

@Composable
private fun EventCard(event: CalendarEvent, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(9.dp))
            .background(event.color.copy(alpha = 0.22f))
            .border(1.dp, event.color.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(event.title, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
        Text(
            "${event.start.format(DateTimeFormatter.ofPattern("HH:mm"))} – ${event.end.format(DateTimeFormatter.ofPattern("HH:mm"))}",
            color = TextMain.copy(alpha = 0.72f), fontSize = 9.sp
        )
    }
}
