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

private fun theory(day: Int, time: String) = SlotMeeting(day, time, when (time) {
    "19:01" -> "19:50"
    else -> LocalTime.parse(time).plusMinutes(50).toString().take(5)
})

private fun lab(day: Int, start: String, end: String) = SlotMeeting(day, start, end)

private val slotSchedule: Map<String, List<SlotMeeting>> = buildMap {
    // Theory slots: the official VIT weekly slot template supplied by the user.
    put("A1", listOf(theory(1,"08:00"), theory(3,"09:00")))
    put("A2", listOf(theory(1,"14:00"), theory(3,"15:00")))
    put("B1", listOf(theory(2,"08:00"), theory(4,"09:00")))
    put("B2", listOf(theory(2,"14:00"), theory(4,"15:00")))
    put("C1", listOf(theory(3,"08:00"), theory(5,"09:00")))
    put("C2", listOf(theory(3,"14:00"), theory(5,"15:00")))
    put("D1", listOf(theory(1,"10:00"), theory(4,"08:00")))
    put("D2", listOf(theory(1,"16:00"), theory(4,"14:00")))
    put("E1", listOf(theory(2,"10:00"), theory(5,"08:00")))
    put("E2", listOf(theory(2,"16:00"), theory(5,"14:00")))
    put("F1", listOf(theory(1,"09:00"), theory(3,"10:00")))
    put("F2", listOf(theory(1,"15:00"), theory(3,"16:00")))
    put("G1", listOf(theory(2,"09:00"), theory(4,"10:00")))
    put("G2", listOf(theory(2,"15:00"), theory(4,"16:00")))
    put("TA1", listOf(theory(5,"10:00"))); put("TA2", listOf(theory(5,"16:00")))
    put("TAA1", listOf(theory(2,"12:00"))); put("TAA2", listOf(theory(2,"18:00")))
    put("TB1", listOf(theory(1,"11:00"))); put("TB2", listOf(theory(1,"17:00")))
    put("TBB2", listOf(theory(3,"18:00")))
    put("TC1", listOf(theory(2,"11:00"))); put("TC2", listOf(theory(2,"17:00")))
    put("TCC1", listOf(theory(4,"12:00"))); put("TCC2", listOf(theory(4,"18:00")))
    put("TD1", listOf(theory(5,"12:00"))); put("TD2", listOf(theory(3,"17:00")))
    put("TDD2", listOf(theory(5,"18:00")))
    put("TE1", listOf(theory(4,"11:00"))); put("TE2", listOf(theory(4,"17:00")))
    put("TF1", listOf(theory(5,"11:00"))); put("TF2", listOf(theory(5,"17:00")))
    put("TG1", listOf(theory(1,"12:00"))); put("TG2", listOf(theory(1,"18:00")))
    put("V1", listOf(theory(3,"11:00"))); put("V2", listOf(theory(3,"12:00")))
    (3..7).forEach { n -> put("V$n", listOf(theory(n - 2,"19:01"))) }

    // Lab slots are 50-minute sessions with the exact gaps shown in the supplied template.
    val labTimes = listOf(
        "08:00" to "08:50", "08:51" to "09:40", "09:51" to "10:40",
        "10:41" to "11:30", "11:40" to "12:30", "12:31" to "13:20",
        "14:00" to "14:50", "14:51" to "15:40", "15:51" to "16:40",
        "16:41" to "17:30", "17:40" to "18:30", "18:31" to "19:20"
    )
    for (day in 1..5) {
        for (index in 0..11) {
            val number = if (index < 6) (day - 1) * 6 + index + 1 else 30 + (day - 1) * 6 + (index - 5)
            val (start, end) = labTimes[index]
            put("L$number", listOf(lab(day, start, end)))
        }
    }
}

private val slotRegex = Regex("\\b(?:TAA|TBB|TCC|TDD|TA|TB|TC|TD|TE|TF|TG|[A-G]|V|L)\\d{1,2}\\b", RegexOption.IGNORE_CASE)

private fun cleanCell(value: String): String = value
    .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<[^>]*>"), " ")
    .replace("&nbsp;", " ")
    .replace("&#x20;", " ")
    .replace(Regex("\\s+"), " ")
    .trim()

private data class ParsedCourse(val title: String, val slots: List<String>, val labCourse: Boolean, val room: String,
    val serial: String = "", val group: String = "", val code: String = "", val credits: String = "",
    val category: String = "", val option: String = "", val classId: String = "", val faculty: String = "",
    val registered: String = "", val attendance: String = "", val status: String = "")

private fun parseMarkdownRow(line: String): ParsedCourse? {
    if (!line.trimStart().startsWith("|")) return null
    val cells = line.trim().trim('|').split("|")
    if (cells.size < 8) return null
    val courseCell = cleanCell(cells[2])
    val match = Regex("([A-Z]{2,}\\d{3,}[A-Z]?)\\s*-\\s*(.*?)(?:\\s*\\(\\s*(Theory Only|Lab Only|Embedded Theory|Embedded Lab)\\s*\\))?$", RegexOption.IGNORE_CASE).find(courseCell) ?: return null
    val title = match.groupValues[2].trim().ifBlank { match.groupValues[1] }
    val kind = match.groupValues.getOrNull(3).orEmpty()
    val fullSlotCell = cleanCell(cells[7])
    val slotCell = fullSlotCell.substringBefore("-").trim()
    val room = fullSlotCell.substringAfter("-", "").trim()
    val slots = slotRegex.findAll(slotCell.uppercase()).map { it.value.uppercase() }.distinct().toList()
    if (slots.isEmpty()) return null
    return ParsedCourse(title, slots, kind.contains("Lab", true), room)
}

private fun parseTabRow(line: String): ParsedCourse? {
    val cells = line.split("\t").map { it.trim() }
    if (cells.size < 8) return null
    val courseCell = cells[2].replace(Regex("\\s+"), " ")
    val match = Regex("([A-Z]{2,}\\d{3,}[A-Z]?)\\s*-\\s*(.*?)(?:\\s*\\(\\s*(Theory Only|Lab Only|Embedded Theory|Embedded Lab)\\s*\\))?$", RegexOption.IGNORE_CASE).find(courseCell) ?: return null
    val fullSlotCell = cleanCell(cells[7])
    val slotCell = fullSlotCell.substringBefore("-")
    val room = fullSlotCell.substringAfter("-", "").trim()
    val slots = slotRegex.findAll(slotCell.uppercase()).map { it.value.uppercase() }.distinct().toList()
    if (slots.isEmpty()) return null
    return ParsedCourse(match.groupValues[2].trim().ifBlank { match.groupValues[1] }, slots, match.groupValues.getOrNull(3).orEmpty().contains("Lab", true), room)
}

private fun parseVerticalRows(raw: String): List<ParsedCourse> {
    // VTOP's copied mobile/table layout places each registration field on its own line.
    val lines = raw.lineSequence().map { cleanCell(it) }.filter { it.isNotBlank() }.toList()
    val starts = lines.indices.filter { lines[it].matches(Regex("^\\d{1,3}\\.?$")) }
    if (starts.isEmpty()) return emptyList()

    return starts.mapIndexedNotNull { index, start ->
        val end = starts.getOrNull(index + 1) ?: lines.size
        val row = lines.subList(start + 1, end)
        if (row.size < 9) return@mapIndexedNotNull null

        val courseCell = row.getOrNull(1).orEmpty()
        val match = Regex(
            "([A-Z]{2,}\\d{3,}[A-Z]?)\\s*-\\s*(.*?)(?:\\s*\\(\\s*(Theory Only|Lab Only|Embedded Theory|Embedded Lab)\\s*\\))?$",
            RegexOption.IGNORE_CASE
        ).find(courseCell) ?: return@mapIndexedNotNull null

        val slotCell = row.getOrNull(7).orEmpty()
        val slots = slotRegex.findAll(slotCell.uppercase()).map { it.value.uppercase() }.distinct().toList()
        if (slots.isEmpty()) return@mapIndexedNotNull null

        val faculty = listOf(row.getOrNull(9).orEmpty(), row.getOrNull(10).orEmpty())
            .filter { it.isNotBlank() }.joinToString(" · ")
        val attendance = listOf(row.getOrNull(12).orEmpty(), row.getOrNull(13).orEmpty())
            .filter { it.isNotBlank() }.joinToString(" · ")

        ParsedCourse(
            title = match.groupValues[2].trim().ifBlank { match.groupValues[1] },
            slots = slots,
            labCourse = match.groupValues.getOrNull(3).orEmpty().contains("Lab", true),
            room = row.getOrNull(8).orEmpty(),
            serial = lines[start].trimEnd('.'),
            group = row.getOrNull(0).orEmpty(),
            code = match.groupValues[1],
            credits = row.getOrNull(3).orEmpty(),
            category = row.getOrNull(4).orEmpty(),
            option = row.getOrNull(5).orEmpty(),
            classId = row.getOrNull(6).orEmpty(),
            faculty = faculty,
            registered = row.getOrNull(11).orEmpty(),
            attendance = attendance,
            status = row.drop(14).joinToString(" · ")
        )
    }
}

private fun parseVtopClipboard(raw: String): List<CalendarEvent> {
    val vertical = parseVerticalRows(raw)
    val courses = if (vertical.isNotEmpty()) vertical else raw.lines().mapNotNull { parseMarkdownRow(it) ?: parseTabRow(it) }
    val output = mutableListOf<CalendarEvent>()
    val seen = mutableSetOf<String>()
    courses.forEach { course ->
        course.slots.forEach { slot ->
            slotSchedule[slot].orEmpty().forEach { meeting ->
                val key = "${course.title}|$slot|${meeting.day}|${meeting.start}"
                if (seen.add(key)) {
                    output += CalendarEvent(
                        id = key.hashCode().toLong(),
                        title = course.title,
                        date = LocalDate.now().minusWeeks(1),
                        start = LocalTime.parse(meeting.start),
                        end = LocalTime.parse(meeting.end),
                        color = if (course.labCourse || slot.startsWith("L")) ImportSage else ImportAccent,
                        recurringDays = setOf(meeting.day),
                        room = course.room,
                        serialNumber = course.serial, classGroup = course.group, courseCode = course.code,
                        credits = course.credits, category = course.category, courseOption = course.option,
                        classId = course.classId, faculty = course.faculty, registeredAt = course.registered,
                        attendance = course.attendance, statusRef = course.status,
                        source = EventSource.VTOP_SUBJECT
                    )
                }
            }
        }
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
                Text("Copy the VTOP course-registration table, including the Slot / Venue column, then paste it here.", color = ImportMuted, fontSize = 12.sp)
                OutlinedButton(onClick = { pasted = clipboard.getText()?.text ?: pasted }, modifier = Modifier.fillMaxWidth()) { Text("Paste from clipboard") }
                OutlinedTextField(pasted, { pasted = it }, modifier = Modifier.fillMaxWidth().height(150.dp), placeholder = { Text("Paste VTOP table here…") }, minLines = 5, maxLines = 8)
                HorizontalDivider(color = Color(0xFF594333))
                Text(if (pasted.isBlank()) "Waiting for timetable text" else if (parsed.isEmpty()) "No valid course rows found. Copy the complete course table, including Slot / Venue." else "${parsed.size} class meetings detected from ${parsed.map { it.title }.distinct().size} courses", color = if (parsed.isEmpty()) ImportMuted else ImportSage, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                parsed.take(12).forEach { event ->
                    Column { Text(event.title, color = ImportPaper, fontSize = 12.sp); Text("${DayOfWeek.of(event.recurringDays.first()).name} · ${event.start}–${event.end}", color = ImportMuted, fontSize = 10.sp) }
                }
                if (parsed.size > 12) Text("+ ${parsed.size - 12} more meetings", color = ImportMuted, fontSize = 10.sp)
                Text("Theory and lab slots use their separate VIT timings. Imported classes repeat weekly.", color = ImportMuted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onImport(parsed) }, enabled = parsed.isNotEmpty()) { Text("Import ${parsed.size} meetings", color = ImportAccent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = ImportMuted) } }
    )
}
