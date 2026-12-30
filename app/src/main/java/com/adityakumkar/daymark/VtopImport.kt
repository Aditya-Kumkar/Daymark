package com.adityakumkar.daymark

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalClipboardManager
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

private val ImportPanel = Color(0xFF211711)
private val ImportPaper = Color(0xFFF5EBDD)
private val ImportMuted = Color(0xFFA99B86)
private val ImportAccent = Color(0xFFFF782E)
private val ImportSage = Color(0xFF789078)

private data class SlotMeeting(val day: Int, val start: String, val end: String)

private fun meetingsForSlot(slot: String): List<SlotMeeting> {
    val theory = mapOf(
        "A1" to listOf(1 to ("08:00" to "08:50"), 3 to ("09:00" to "09:50")),
        "A2" to listOf(1 to ("14:00" to "14:50"), 3 to ("15:00" to "15:50")),
        "B1" to listOf(2 to ("08:00" to "08:50"), 4 to ("09:00" to "09:50")),
        "B2" to listOf(2 to ("14:00" to "14:50"), 4 to ("15:00" to "15:50")),
        "C1" to listOf(3 to ("08:00" to "08:50"), 5 to ("09:00" to "09:50")),
        "C2" to listOf(3 to ("14:00" to "14:50"), 5 to ("15:00" to "15:50")),
        "D1" to listOf(1 to ("10:00" to "10:50"), 4 to ("08:00" to "08:50")),
        "D2" to listOf(1 to ("16:00" to "16:50"), 4 to ("14:00" to "14:50")),
        "E1" to listOf(2 to ("10:00" to "10:50"), 5 to ("08:00" to "08:50")),
        "E2" to listOf(2 to ("16:00" to "16:50"), 5 to ("14:00" to "14:50")),
        "F1" to listOf(1 to ("09:00" to "09:50"), 3 to ("10:00" to "10:50")),
        "F2" to listOf(1 to ("15:00" to "15:50"), 3 to ("16:00" to "16:50")),
        "G1" to listOf(2 to ("09:00" to "09:50"), 4 to ("10:00" to "10:50")),
        "G2" to listOf(2 to ("15:00" to "15:50"), 4 to ("16:00" to "16:50")),
        "TA1" to listOf(5 to ("10:00" to "10:50")), "TA2" to listOf(5 to ("16:00" to "16:50")),
        "TAA1" to listOf(2 to ("12:00" to "12:50")), "TAA2" to listOf(2 to ("18:00" to "18:50")),
        "TB1" to listOf(1 to ("11:00" to "11:50")), "TB2" to listOf(1 to ("17:00" to "17:50")),
        "TBB2" to listOf(3 to ("18:00" to "18:50")),
        "TC1" to listOf(2 to ("11:00" to "11:50")), "TC2" to listOf(2 to ("17:00" to "17:50")),
        "TCC1" to listOf(4 to ("12:00" to "12:50")), "TCC2" to listOf(4 to ("18:00" to "18:50")),
        "TD1" to listOf(5 to ("12:00" to "12:50")), "TD2" to listOf(3 to ("17:00" to "17:50")),
        "TDD2" to listOf(5 to ("18:00" to "18:50")),
        "TE1" to listOf(4 to ("11:00" to "11:50")), "TE2" to listOf(4 to ("17:00" to "17:50")),
        "TF1" to listOf(5 to ("11:00" to "11:50")), "TF2" to listOf(5 to ("17:00" to "17:50")),
        "TG1" to listOf(1 to ("12:00" to "12:50")), "TG2" to listOf(1 to ("18:00" to "18:50")),
        "V1" to listOf(3 to ("11:00" to "11:50")), "V2" to listOf(3 to ("12:00" to "12:50")),
        "V3" to listOf(1 to ("19:01" to "19:50")), "V4" to listOf(2 to ("19:01" to "19:50")),
        "V5" to listOf(3 to ("19:01" to "19:50")), "V6" to listOf(4 to ("19:01" to "19:50")),
        "V7" to listOf(5 to ("19:01" to "19:50"))
    )
    theory[slot]?.let { return it.map { pair -> SlotMeeting(pair.first, pair.second.first, pair.second.second) } }
    val n = Regex("^L([0-9]{1,2})$").matchEntire(slot)?.groupValues?.get(1)?.toIntOrNull() ?: return emptyList()
    if (n !in 1..60) return emptyList()
    val index = (n - 1) / 2
    val day = index / 6 + 1
    val times = listOf("08:00" to "09:40", "09:51" to "11:30", "11:40" to "13:20", "14:00" to "15:40", "15:51" to "17:30", "17:40" to "19:20")
    return listOf(SlotMeeting(day, times[index % 6].first, times[index % 6].second))
}

private fun parseVtopClipboard(raw: String): List<CalendarEvent> {
    val slotRegex = Regex("(?<![A-Z0-9])(?:TAA|TBB|TCC|TDD|TEE|TFF|TGG|TA|TB|TC|TD|TE|TF|TG|[A-G]|V|L)[0-9]{1,2}(?![A-Z0-9])", RegexOption.IGNORE_CASE)
    val codeRegex = Regex("\\b[A-Z]{2,}[A-Z0-9]{2,}\\b")
    val output = mutableListOf<CalendarEvent>()
    val seen = mutableSetOf<String>()
    raw.lines().forEach { line ->
        val slots = slotRegex.findAll(line.uppercase()).map { it.value }.distinct().filter { meetingsForSlot(it).isNotEmpty() }.toList()
        if (slots.isEmpty()) return@forEach
        val columns = line.split('\t').map { it.trim() }.filter { it.isNotBlank() }
        val code = codeRegex.find(line.uppercase())?.value
        val codeIndex = if (code == null) -1 else columns.indexOfFirst { it.uppercase().contains(code) }
        val title = columns.getOrNull(codeIndex + 1)?.takeIf { codeIndex >= 0 && it.length > 2 && !slotRegex.containsMatchIn(it.uppercase()) } ?: code ?: "Imported class"
        slots.forEach { slot -> meetingsForSlot(slot).forEach { meeting ->
            val key = listOf(title, slot, meeting.day, meeting.start).joinToString("|")
            if (seen.add(key)) output += CalendarEvent(
                id = key.hashCode().toLong() xor System.nanoTime(),
                title = if (title == "Imported class") "Imported class · $slot" else title,
                date = LocalDate.now(), start = LocalTime.parse(meeting.start), end = LocalTime.parse(meeting.end),
                color = Color(0xFF789078), recurringDays = setOf(meeting.day)
            )
        } }
    }
    return output
}

@Composable
fun VtopImportDialog(onDismiss: () -> Unit, onImport: (List<CalendarEvent>) -> Unit) {
    var pasted by remember { mutableStateOf("") }
    val parsed = remember(pasted) { parseVtopClipboard(pasted) }
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = ImportPanel,
        title = { Column { Text("Import VTOP timetable", color = ImportPaper, fontFamily = FontFamily.Serif); Text("VIT Vellore · paste copied timetable text", color = ImportMuted, fontSize = 11.sp) } },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("In VTOP, select and copy the course/faculty timetable table, including its Slot column. Paste it here.", color = ImportMuted, fontSize = 12.sp)
                OutlinedButton(onClick = { pasted = clipboard.getText()?.text ?: pasted }, modifier = Modifier.fillMaxWidth()) { Text("Paste from clipboard") }
                OutlinedTextField(pasted, { pasted = it }, modifier = Modifier.fillMaxWidth().height(150.dp), placeholder = { Text("Paste VTOP text here…") }, minLines = 5, maxLines = 8)
                HorizontalDivider(color = Color(0xFF594333))
                Text(if (pasted.isBlank()) "Waiting for timetable text" else if (parsed.isEmpty()) "No supported VIT slot codes found. Include the Slot column when copying." else "${parsed.size} class meetings detected", color = if (parsed.isEmpty()) ImportMuted else ImportSage, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                parsed.take(10).forEach { event ->
                    Column { Text(event.title, color = ImportPaper, fontSize = 12.sp); Text("${DayOfWeek.of(event.recurringDays.first()).name} · ${event.start}–${event.end}", color = ImportMuted, fontSize = 10.sp) }
                }
                if (parsed.size > 10) Text("+ ${parsed.size - 10} more meetings", color = ImportMuted, fontSize = 10.sp)
                Text("Classes repeat weekly and stay on this device. Review the preview before importing.", color = ImportMuted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onImport(parsed) }, enabled = parsed.isNotEmpty()) { Text("Import ${parsed.size} meetings", color = ImportAccent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = ImportMuted) } }
    )
}