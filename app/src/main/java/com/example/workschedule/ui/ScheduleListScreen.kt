package com.example.workschedule.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.workschedule.data.AppDatabase
import com.example.workschedule.data.ScheduleEntity
import com.example.workschedule.data.ScheduleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Scope, живущий столько же, сколько процесс приложения.
 * Нужен, чтобы сохранение порядка не отменялось при уходе с экрана
 * (Back / навигация), и успевало доехать до БД.
 */
private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleListScreen(
    onOpen: (Long) -> Unit,
    onNew: () -> Unit
) {
    val ctx = LocalContext.current
    val repo = remember {
        val db = AppDatabase.get(ctx)
        ScheduleRepository(db.scheduleDao(), db.ruleDao())
    }
    val items by repo.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    // Локальная копия для мгновенного визуального отклика при drag&drop
    var localItems by remember { mutableStateOf(items) }
    val latestLocal by rememberUpdatedState(localItems)

    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val itemHeights = remember { mutableStateMapOf<Long, Int>() }

    // Синхронизация БД -> UI, но НЕ во время перетаскивания,
    // иначе промежуточные эмиссии Room будут «дёргать» список.
    LaunchedEffect(items, draggingId) {
        if (draggingId == null) {
            // сохраняем displayOrder в локальной копии, чтобы сравнения были корректны
            localItems = items.sortedBy { it.displayOrder }
        }
    }

    /**
     * Переставляет элемент с позиции [from] на [to], обновляет displayOrder
     * локально и сразу пишет новый порядок в БД.
     *
     * Пишем именно в момент swap (в onDrag), а не в onDragEnd — тогда даже
     * жёсткое убийство процесса не потеряет уже сделанные перестановки.
     */
    fun applySwap(from: Int, to: Int) {
        if (from == to) return
        val list = localItems.toMutableList()
        val moved = list.removeAt(from)
        list.add(to, moved)

        val reindexed = list.mapIndexed { i, s -> s.copy(displayOrder = i) }
        localItems = reindexed

        // сохраняем на appScope (переживает уход с экрана)
        appScope.launch {
            reindexed.forEach { s ->
                repo.updateDisplayOrder(s.id, s.displayOrder)
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Расписания") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) {
                Icon(Icons.Default.Add, contentDescription = "New")
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(localItems, key = { _, it -> it.id }) { index, item ->
                val isDragging = draggingId == item.id
                ScheduleRow(
                    item = item,
                    isDragging = isDragging,
                    modifier = Modifier
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffset else 0f
                            shadowElevation = if (isDragging) 8f else 0f
                        }
                        .onGloballyPositioned { coords ->
                            itemHeights[item.id] = coords.size.height
                        }
                        // ❗ ключ — только item.id, без localItems,
                        // иначе pointerInput пересоздаётся на каждом swap
                        // и рвёт текущий жест
                        .pointerInput(item.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingId = item.id
                                    dragOffset = 0f
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    dragOffset += drag.y

                                    val rowH = itemHeights[item.id]
                                        ?: return@detectDragGesturesAfterLongPress
                                    val threshold = rowH * 0.6f

                                    // читаем АКТУАЛЬНЫЙ список, а не замыкание
                                    val cur = latestLocal
                                    val from = cur.indexOfFirst { it.id == item.id }
                                    if (from < 0) return@detectDragGesturesAfterLongPress

                                    if (dragOffset > threshold && from < cur.lastIndex) {
                                        applySwap(from, from + 1)
                                        dragOffset -= rowH
                                    } else if (dragOffset < -threshold && from > 0) {
                                        applySwap(from, from - 1)
                                        dragOffset += rowH
                                    }
                                },
                                onDragEnd = {
                                    draggingId = null
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragOffset = 0f
                                }
                            )
                        },
                    onClick = { onOpen(item.id) },
                    onDelete = {
                        appScope.launch {
                            repo.delete(item)
                            // нормализуем displayOrder оставшихся элементов
                            val remaining = repo.getAllOnce()
                            remaining.forEachIndexed { i, s ->
                                repo.updateDisplayOrder(s.id, i)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ScheduleRow(
    item: ScheduleEntity,
    isDragging: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isDragging, onClick = onClick),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDragging) 8.dp else 1.dp
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.DragHandle,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                if (item.description.isNotBlank())
                    Text(item.description, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDelete, enabled = !isDragging) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}