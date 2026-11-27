package com.example.workschedule.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.workschedule.data.*
import com.example.workschedule.domain.ConditionParams
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusState

import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown




@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleCard(
    rw: RuleWithIntervals,
    onChange: (RuleWithIntervals) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val rule = rw.rule
    var expanded by rememberSaveable(rule.id) { mutableStateOf(true) }
    val params = remember(rule.conditionType, rule.conditionParams) {
        ConditionParams.parse(rule.conditionType, rule.conditionParams)
    }

    fun updateParams(newParams: ConditionParams) {
        onChange(rw.copy(rule = rule.copy(conditionParams = ConditionParams.toJson(newParams))))
    }

    fun persist(work: List<IntervalEntity>, breaks: List<IntervalEntity>) {
        val newWork   = work.mapIndexed   { i, iv -> iv.copy(displayOrder = i) }
        val newBreaks = breaks.mapIndexed { i, iv -> iv.copy(displayOrder = i) }
        onChange(rw.copy(intervals = newWork + newBreaks))
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ---------- Заголовок правила ----------
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Свернуть" else "Развернуть"
                    )
                }
                Column(Modifier.weight(1f)) {
                    val autoDesc = describeCondition(rule.conditionType, params)
                    Text(
                        rule.label.ifBlank { autoDesc },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1
                    )
                    if (rule.isException) {
                        Text(
                            "Исключение",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onMoveUp)   { Icon(Icons.Default.KeyboardArrowUp,   "Выше") }
                IconButton(onClick = onMoveDown) { Icon(Icons.Default.KeyboardArrowDown, "Ниже") }
                IconButton(onClick = onRemove)   { Icon(Icons.Default.Delete, "Удалить") }
            }

            val workList  = rw.intervals.filter { !it.isBreak }.sortedBy { it.displayOrder }
            val breakList = rw.intervals.filter { it.isBreak  }.sortedBy { it.displayOrder }

            if (expanded) {
                // ---------- Развёрнутый вид правила ----------
                OutlinedTextField(
                    value = rule.label,
                    onValueChange = { newLabel ->
                        onChange(rw.copy(rule = rule.copy(label = newLabel)))
                    },
                    label = { Text("Название (необязательно)") },
                    placeholder = { Text(describeCondition(rule.conditionType, params)) },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Checkbox(
                        checked = rule.isException,
                        onCheckedChange = { checked ->
                            onChange(rw.copy(rule = rule.copy(isException = checked)))
                        }
                    )
                    Column {
                        Text("Исключение", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Перекрывает другие правила. Без интервалов = закрыто.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TypeSelector(
                    current = rule.conditionType,
                    onSelect = { newType ->
                        val newParams = ConditionParams.default(newType)
                        val autoLabel = describeCondition(newType, newParams)
                        val shouldUpdateLabel = rule.label.isBlank() ||
                                rule.label == describeCondition(rule.conditionType, params)
                        onChange(rw.copy(rule = rule.copy(
                            conditionType = newType,
                            conditionParams = ConditionParams.toJson(newParams),
                            label = if (shouldUpdateLabel) autoLabel else rule.label
                        )))
                    }
                )

                when (params) {
                    is ConditionParams.Weekdays -> WeekdayEditor(
                        selected = params.days,
                        onChange = { updateParams(params.copy(days = it)) }
                    )
                    is ConditionParams.DaysOfMonth -> DayOfMonthEditor(
                        selected = params.days,
                        onChange = { updateParams(params.copy(days = it)) }
                    )
                    is ConditionParams.EveryNDays -> EveryNDaysEditor(
                        n = params.n, offset = params.offset,
                        onChange = { n, o -> updateParams(params.copy(n = n, offset = o)) }
                    )
                    is ConditionParams.EveryNWeekday -> EveryNWeekdayEditor(
                        weekday = params.weekday, n = params.n,
                        onChange = { w, n -> updateParams(params.copy(weekday = w, n = n)) }
                    )
                    is ConditionParams.NthWeekdayOfMonth -> NthWeekdayEditor(
                        weekday = params.weekday, nth = params.nth,
                        onChange = { w, n -> updateParams(params.copy(weekday = w, nth = n)) }
                    )
                    is ConditionParams.DateRange -> DateRangeEditor(
                        from = params.from, to = params.to,
                        onChange = { f, t -> updateParams(params.copy(from = f, to = t)) }
                    )
                    ConditionParams.Plugin -> {
                        Text("Плагин (редактор не реализован)",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider()
            }

            // ---------- Рабочие интервалы ----------
            Text("Рабочие интервалы", style = MaterialTheme.typography.titleSmall)
            workList.forEachIndexed { idx, iv ->
                IntervalRow(
                    interval = iv,
                    ruleExpanded = expanded, // <--- передаем флаг
                    canMoveUp = idx > 0,
                    canMoveDown = idx < workList.lastIndex,
                    onChange = { newIv ->
                        persist(workList.toMutableList().also { it[idx] = newIv }, breakList)
                    },
                    onRemove = {
                        persist(workList.toMutableList().also { it.removeAt(idx) }, breakList)
                    },
                    onMoveUp = {
                        val l = workList.toMutableList()
                        val t = l.removeAt(idx); l.add(idx - 1, t)
                        persist(l, breakList)
                    },
                    onMoveDown = {
                        val l = workList.toMutableList()
                        val t = l.removeAt(idx); l.add(idx + 1, t)
                        persist(l, breakList)
                    }
                )
            }
            if (expanded) {
                TextButton(onClick = {
                    val newIv = IntervalEntity(
                        ruleId = rule.id,
                        startMinutes = 9 * 60,
                        durationMinutes = 8 * 60,
                        isBreak = false,
                        displayOrder = workList.size
                    )
                    persist(workList + newIv, breakList)
                }) { Text("+ Рабочий интервал") }
            }

            Spacer(Modifier.height(4.dp))

            // ---------- Перерывы ----------
            Text("Перерывы", style = MaterialTheme.typography.titleSmall)
            breakList.forEachIndexed { idx, iv ->
                BreakRow(
                    interval = iv,
                    ruleExpanded = expanded, // <--- передаем флаг
                    canMoveUp = idx > 0,
                    canMoveDown = idx < breakList.lastIndex,
                    onChange = { newIv ->
                        persist(workList, breakList.toMutableList().also { it[idx] = newIv })
                    },
                    onRemove = {
                        persist(workList, breakList.toMutableList().also { it.removeAt(idx) })
                    },
                    onMoveUp = {
                        val l = breakList.toMutableList()
                        val t = l.removeAt(idx); l.add(idx - 1, t)
                        persist(workList, l)
                    },
                    onMoveDown = {
                        val l = breakList.toMutableList()
                        val t = l.removeAt(idx); l.add(idx + 1, t)
                        persist(workList, l)
                    }
                )
            }
            if (expanded) {
                TextButton(onClick = {
                    val newIv = IntervalEntity(
                        ruleId = rule.id,
                        startMinutes = 14 * 60,
                        durationMinutes = 60,
                        isBreak = true,
                        displayOrder = breakList.size
                    )
                    persist(workList, breakList + newIv)
                }) { Text("+ Перерыв") }
            }
        }
    }
}

/* ---------- Рабочий интервал ---------- */

@Composable
private fun IntervalRow(
    interval: IntervalEntity,
    ruleExpanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (IntervalEntity) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val start = interval.startMinutes
    val duration = interval.durationMinutes
    val end = start + duration

    var expanded by rememberSaveable(interval.id) { mutableStateOf(false) }
    val isActuallyExpanded = expanded && ruleExpanded
    val headerTitle = interval.label.ifBlank { "Работа" }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Заголовок (без изменений)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (ruleExpanded) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Свернуть" else "Развернуть"
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "$headerTitle: ${formatMinutes(start)} – ${formatMinutes(end)} " +
                            "(${formatDurationCard(duration)})",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Default.KeyboardArrowUp, "Выше")
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Default.KeyboardArrowDown, "Ниже")
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, "Удалить")
            }
        }

        if (isActuallyExpanded) {
            OutlinedTextField(
                value = interval.label,
                onValueChange = { onChange(interval.copy(label = it)) },
                label = { Text("Название интервала") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeField(
                    label = "Начало",
                    minutesOfDay = start,
                    onChange = { newStart ->
                        // Если новый старт строго меньше старого конца — фиксируем конец
                        if (newStart < end) {
                            onChange(interval.copy(
                                startMinutes = newStart,
                                durationMinutes = end - newStart
                            ))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                TimeField(
                    label = "Конец",
                    minutesOfDay = end,
                    onChange = { newEnd ->
                        // Если новый конец строго больше начала — фиксируем начало
                        if (newEnd > start && newEnd <= 1439) {
                            onChange(interval.copy(
                                durationMinutes = newEnd - start
                            ))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/* ---------- Перерыв ---------- */

@Composable
private fun BreakRow(
    interval: IntervalEntity,
    ruleExpanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (IntervalEntity) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val start = interval.startMinutes
    val duration = interval.durationMinutes
    val end = start + duration

    var expanded by rememberSaveable(interval.id) { mutableStateOf(false) }

    var durationText by rememberSaveable(interval.id) { mutableStateOf(duration.toString()) }

    // Синхронизация, если длительность меняется извне (например, при смене конца)
    LaunchedEffect(duration) {
        if (durationText != duration.toString()) {
            durationText = duration.toString()
        }
    }

    val isActuallyExpanded = expanded && ruleExpanded
    val headerTitle = interval.label.ifBlank { "Перерыв" }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ---------- ЗАГОЛОВОК ----------
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (ruleExpanded) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Свернуть" else "Развернуть"
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "$headerTitle: ${formatMinutes(start)} – ${formatMinutes(end)} " +
                            "(${formatDurationCard(duration)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Default.KeyboardArrowUp, "Выше")
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Default.KeyboardArrowDown, "Ниже")
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, "Удалить перерыв")
            }
        }

        // ---------- ПОЛЯ РЕДАКТИРОВАНИЯ ----------
        if (isActuallyExpanded) {
            OutlinedTextField(
                value = interval.label,
                onValueChange = { onChange(interval.copy(label = it)) },
                label = { Text("Название перерыва") },
                modifier = Modifier.fillMaxWidth()
            )

            TimeField(
                label = "Начало перерыва",
                minutesOfDay = start,
                onChange = { newStart ->
                    if (newStart < end) {
                        onChange(interval.copy(
                            startMinutes = newStart,
                            durationMinutes = end - newStart
                        ))
                    }
                },
                modifier = Modifier.fillMaxWidth(0.65f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TimeField(
                    label = "Конец перерыва",
                    minutesOfDay = end,
                    onChange = { newEnd ->
                        if (newEnd > start && newEnd <= 1439) {
                            onChange(interval.copy(durationMinutes = newEnd - start))
                        }
                    },
                    modifier = Modifier.weight(0.65f)
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { txt ->
                        durationText = txt
                        txt.toIntOrNull()?.let { d ->
                            if (d > 0 && start + d <= 1439) {
                                onChange(interval.copy(durationMinutes = d))
                            }
                        }
                    },
                    label = { Text("Минут") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.35f)
                        .onFocusChanged { focusState ->
                            // Когда поле теряет фокус, принудительно выставляем валидное значение
                            if (!focusState.isFocused) {
                                durationText = duration.toString()
                            }
                        }
                )
            }
        }
    }
}
/* ---------- Описания и селекторы ---------- */

internal fun describeCondition(type: ConditionType, params: ConditionParams): String {
    return when (params) {
        is ConditionParams.Weekdays -> {
            val labels = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
            val names = params.days.sorted().joinToString(", ") { labels.getOrElse(it - 1) { "?" } }
            "Дни недели: $names"
        }
        is ConditionParams.DaysOfMonth ->
            "Дни месяца: ${params.days.sorted().joinToString(", ")}"
        is ConditionParams.EveryNDays ->
            "Каждый ${params.n}-й день (смещение ${params.offset})"
        is ConditionParams.EveryNWeekday -> {
            val labels = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
            "Каждый ${params.n}-й ${labels.getOrElse(params.weekday - 1) { "?" }} месяца"
        }
        is ConditionParams.NthWeekdayOfMonth -> {
            val labels = listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
            "${params.nth}-й ${labels.getOrElse(params.weekday - 1) { "?" }} месяца"
        }
        is ConditionParams.DateRange -> "С ${params.from} по ${params.to}"
        ConditionParams.Plugin -> "Плагин"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeSelector(current: ConditionType, onSelect: (ConditionType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = current.humanName(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Тип условия") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ConditionType.entries.forEach { t ->
                DropdownMenuItem(
                    text = { Text(t.humanName()) },
                    onClick = {
                        expanded = false
                        if (t != current) onSelect(t)
                    }
                )
            }
        }
    }
}

private fun ConditionType.humanName(): String = when (this) {
    ConditionType.WEEKDAY -> "Дни недели"
    ConditionType.DAY_OF_MONTH -> "Дни месяца"
    ConditionType.EVERY_N_DAYS -> "Каждый N-й день"
    ConditionType.EVERY_N_WEEKDAY -> "Каждый N-й день недели"
    ConditionType.NTH_WEEKDAY_OF_MONTH -> "N-й день недели месяца"
    ConditionType.DATE_RANGE -> "Диапазон дат"
    ConditionType.PLUGIN -> "Плагин"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekdayEditor(selected: Set<Int>, onChange: (Set<Int>) -> Unit) {
    val days = listOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { (iso, label) ->
            val isSelected = iso in selected
            FilterChip(
                selected = isSelected,
                onClick = { onChange(if (isSelected) selected - iso else selected + iso) },
                label = { Text(label) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(Icons.Default.Check, contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize))
                    }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayOfMonthEditor(selected: Set<Int>, onChange: (Set<Int>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..31).forEach { d ->
            val isSelected = d in selected
            FilterChip(
                selected = isSelected,
                onClick = { onChange(if (isSelected) selected - d else selected + d) },
                label = { Text(d.toString()) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(Icons.Default.Check, contentDescription = null,
                            modifier = Modifier.size(14.dp))
                    }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun EveryNDaysEditor(n: Int, offset: Int, onChange: (Int, Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Каждый N-й", n, { onChange(it, offset) }, Modifier.weight(1f))
        NumberField("Смещение", offset, { onChange(n, it) }, Modifier.weight(1f))
    }
}

@Composable
private fun EveryNWeekdayEditor(weekday: Int, n: Int, onChange: (Int, Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WeekdayDropdown(weekday, { onChange(it, n) }, Modifier.weight(1f))
        NumberField("N-й", n, { onChange(weekday, it) }, Modifier.weight(1f))
    }
}

@Composable
private fun NthWeekdayEditor(weekday: Int, nth: Int, onChange: (Int, Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NthDropdown(nth, { onChange(weekday, it) }, Modifier.weight(1f))
        WeekdayDropdown(weekday, { onChange(it, nth) }, Modifier.weight(1f))
    }
}

@Composable
private fun DateRangeEditor(from: String, to: String, onChange: (String, String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = from, onValueChange = { onChange(it, to) },
            label = { Text("С (YYYY-MM-DD)") }, modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = to, onValueChange = { onChange(from, it) },
            label = { Text("По (YYYY-MM-DD)") }, modifier = Modifier.weight(1f)
        )
    }
}

/* ---------- Мелкие компоненты ---------- */

@Composable
private fun NumberField(
    label: String, value: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; it.toIntOrNull()?.let(onChange) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekdayDropdown(
    current: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = labels.getOrElse(current - 1) { "Пн" },
            onValueChange = {}, readOnly = true,
            label = { Text("День недели") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            labels.forEachIndexed { i, l ->
                DropdownMenuItem(
                    text = { Text(l) },
                    onClick = { expanded = false; onSelect(i + 1) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NthDropdown(
    current: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = "${current}-й",
            onValueChange = {}, readOnly = true,
            label = { Text("Какой по счёту") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded, { expanded = false }) {
            (1..5).forEach { n ->
                DropdownMenuItem(
                    text = { Text("$n-й") },
                    onClick = { expanded = false; onSelect(n) }
                )
            }
        }
    }
}

/**
 * 60 → "01:00", 5 → "00:05", 90 → "01:30".
 * В отличие от formatMinutes, всегда 2 знака для часов.
 */
internal fun formatDurationCard(min: Int): String {
    val h = min / 60
    val m = min % 60
    return "%02d:%02d".format(h, m)
}