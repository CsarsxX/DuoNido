package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoupleEvent
import com.example.data.model.EventCategory
import com.example.data.model.SharedTask
import com.example.data.model.TaskCategory
import com.example.ui.components.CountdownBanner
import com.example.ui.components.LowPolyCard
import com.example.ui.components.PixelBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaScreen(
    tasks: List<SharedTask>,
    events: List<CoupleEvent>,
    nowMillis: Long,
    onAddTask: (String, TaskCategory, String, Int) -> Unit,
    onToggleTask: (SharedTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddEvent: (String, String, Long, String, EventCategory, Boolean, Boolean) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Tasks, 1 = Calendar & Countdowns
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    val initialCal = remember { Calendar.getInstance() }
    var displayedYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember {
        mutableStateOf(formatDateKey(initialCal.get(Calendar.YEAR), initialCal.get(Calendar.MONTH), initialCal.get(Calendar.DAY_OF_MONTH)))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("agenda_tasks_tab")
                ) {
                    Text("Tareas Diarias")
                }
                SegmentedButton(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("agenda_calendar_tab")
                ) {
                    Text("Calendario y Fechas")
                }
            }

            if (subTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tasks.isEmpty()) {
                        item {
                            LowPolyCard(accentColor = MaterialTheme.colorScheme.secondary) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Filled.TaskAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text("Sin tareas todavía", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Añade tareas del hogar, compras o planes diarios para hacerlos juntos.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(tasks, key = { it.id }) { task ->
                            val cat = TaskCategory.fromRaw(task.category)
                            LowPolyCard(
                                accentColor = if (task.completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.completed,
                                        onCheckedChange = { onToggleTask(task) },
                                        modifier = Modifier.testTag("task_checkbox_${task.id}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cat.emoji} ${task.title}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            text = "${cat.labelEs} · +${task.points} pts${if (task.dueDate.isNotBlank()) " · ${task.dueDate}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteTask(task.id) },
                                        modifier = Modifier.testTag("delete_task_${task.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar tarea")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val countdownEvents = remember(events) { events.filter { it.countdownEnabled } }
                val eventsByDate = remember(events) { events.groupBy { it.eventDateKey } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Monthly Calendar Grid
                    item {
                        MonthCalendarCard(
                            year = displayedYear,
                            month = displayedMonth,
                            selectedDateKey = selectedDateKey,
                            eventsByDate = eventsByDate,
                            onPrevMonth = {
                                if (displayedMonth == 0) {
                                    displayedMonth = 11
                                    displayedYear -= 1
                                } else {
                                    displayedMonth -= 1
                                }
                            },
                            onNextMonth = {
                                if (displayedMonth == 11) {
                                    displayedMonth = 0
                                    displayedYear += 1
                                } else {
                                    displayedMonth += 1
                                }
                            },
                            onSelectDate = { selectedDateKey = it }
                        )
                    }

                    // Active Countdowns
                    if (countdownEvents.isNotEmpty()) {
                        item {
                            Text(
                                text = "Cuentas Regresivas Especiales",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(countdownEvents, key = { "cd_${it.id}" }) { evt ->
                            CountdownBanner(event = evt, nowMillis = nowMillis)
                        }
                    }

                    // Events list
                    item {
                        Text(
                            text = "Eventos en $selectedDateKey y próximos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (events.isEmpty()) {
                        item {
                            LowPolyCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Agrega aniversarios, citas o viajes para ver la cuenta regresiva.")
                                }
                            }
                        }
                    } else {
                        items(events, key = { it.id }) { evt ->
                            val cat = EventCategory.fromRaw(evt.category)
                            LowPolyCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("${cat.emoji} ${evt.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (evt.eventDateKey == selectedDateKey) {
                                                PixelBadge("HOY", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                        }
                                        Text(
                                            text = "${evt.eventDateKey} · ${cat.labelEs}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (evt.description.isNotBlank()) {
                                            Text(
                                                text = evt.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteEvent(evt.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar evento")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (subTab == 0) showAddTaskDialog = true else showAddEventDialog = true
            },
            shape = CutCornerShape(14.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("agenda_add_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = if (subTab == 0) "Añadir tarea" else "Añadir fecha")
        }
    }

    if (showAddTaskDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(TaskCategory.HOGAR) }
        var points by remember { mutableIntStateOf(15) }
        val todayStr = remember {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        }

        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Nueva tarea compartida") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text("¿Qué haremos hoy?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text("${cat.emoji} ${cat.labelEs}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddTask(title, category, todayStr, points)
                            showAddTaskDialog = false
                        }
                    }
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showAddEventDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(EventCategory.ANIVERSARIO) }
        var countdownEnabled by remember { mutableStateOf(true) }
        var dateKeyInput by remember(selectedDateKey) { mutableStateOf(selectedDateKey) }

        AlertDialog(
            onDismissRequest = { showAddEventDialog = false },
            title = { Text("Nueva fecha o plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text("Título (ej: Aniversario)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dateKeyInput,
                        onValueChange = { if (it.length <= 10) dateKeyInput = it },
                        label = { Text("Fecha (AAAA-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { if (it.length <= 200) desc = it },
                        label = { Text("Detalles (opcional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EventCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text("${cat.emoji} ${cat.labelEs}") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Activar cuenta regresiva", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = countdownEnabled, onCheckedChange = { countdownEnabled = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val millis = parseDateKeyToMillis(dateKeyInput)
                        if (title.isNotBlank() && millis != null) {
                            onAddEvent(title, desc, millis, dateKeyInput, category, countdownEnabled, false)
                            showAddEventDialog = false
                        }
                    }
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEventDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MonthCalendarCard(
    year: Int,
    month: Int,
    selectedDateKey: String,
    eventsByDate: Map<String, List<CoupleEvent>>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit
) {
    val cal = remember(year, month) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val monthTitle = remember(year, month) {
        SimpleDateFormat("MMMM yyyy", Locale("es", "ES")).format(cal.time)
            .replaceFirstChar { it.uppercase() }
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    val totalCells = firstDayOffset + daysInMonth
    val weeks = (totalCells + 6) / 7

    LowPolyCard(accentColor = MaterialTheme.colorScheme.primary) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
            }
            Text(monthTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onNextMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("L", "M", "X", "J", "V", "S", "D").forEach { d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        for (w in 0 until weeks) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (d in 0 until 7) {
                    val idx = w * 7 + d
                    val dayNum = idx - firstDayOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val key = formatDateKey(year, month, dayNum)
                        val isSelected = key == selectedDateKey
                        val hasEvents = !eventsByDate[key].isNullOrEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else if (hasEvents) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                                .clickable { onSelectDate(key) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected || hasEvents) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                if (hasEvents) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}

private fun formatDateKey(year: Int, monthZeroBased: Int, day: Int): String =
    "%04d-%02d-%02d".format(year, monthZeroBased + 1, day)

private fun parseDateKeyToMillis(dateKey: String): Long? {
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val parsed = sdf.parse(dateKey.trim()) ?: return null
        Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
    } catch (_: Exception) {
        null
    }
}
