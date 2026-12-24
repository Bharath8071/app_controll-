package com.bharath.focusguard.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.data.local.entities.NotionTask
import com.bharath.focusguard.ui.theme.KatonColors
import com.bharath.focusguard.ui.theme.KatonFonts
import com.bharath.focusguard.ui.theme.KatonRadius
import com.bharath.focusguard.ui.theme.KatonThemeState
import com.bharath.focusguard.ui.theme.katonStyle

/**
 * Tab 03 (NOTES): Option 4 — Thumb-First Minimal Checklist.
 * - Clean Local | Notion toggle at the top
 * - Borderless dot-grid list with hairline dividers (no remaining counter)
 * - Order-based priority from High (01) to Low
 * - Swappable rows (drag handle + up/down swap)
 * - Nested sub-checklist support on local tasks
 * - Bottom-docked "+ New checklist item" bar for one-handed thumb entry
 */
@Composable
fun NotesChecklistScreen(
    source: String,
    onSelectSource: (String) -> Unit,
    localItems: List<LocalChecklistItem>,
    onAddLocal: (String) -> Unit,
    onToggleLocal: (String) -> Unit,
    onDeleteLocal: (String) -> Unit,
    onSwapLocal: (Int, Int) -> Unit,
    onAddLocalSub: (String, String) -> Unit,
    onToggleLocalSub: (String, String) -> Unit,
    onDeleteLocalSub: (String, String) -> Unit,
    notionTasks: List<NotionTask>,
    notionConnected: Boolean,
    isSyncingNotion: Boolean,
    onSyncNotion: () -> Unit,
    onOpenNotionSettings: () -> Unit,
    onToggleNotion: (NotionTask) -> Unit,
    onSwapNotion: (Int, Int) -> Unit,
) {
    val colors = KatonThemeState.colors
    var newItemText by remember { mutableStateOf("") }
    var activeSubInputParentId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 8.dp),
    ) {
        // ── Top Local | Notion Toggle + Optional Notion Sync ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SourceToggleBar(
                source = source,
                colors = colors,
                onSelect = onSelectSource,
                modifier = Modifier.weight(1f),
            )
            if (source == "notion") {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(KatonRadius.Control))
                        .background(colors.cardBg)
                        .border(1.5.dp, colors.border, RoundedCornerShape(KatonRadius.Control))
                        .clickable {
                            if (notionConnected) onSyncNotion() else onOpenNotionSettings()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync Notion",
                            tint = colors.teal,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = when {
                                !notionConnected -> "CONNECT"
                                isSyncingNotion -> "SYNCING"
                                else -> "SYNC"
                            },
                            style = katonStyle(KatonFonts.Display, 11.sp, colors.teal),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // ── Borderless Thumb-First Paper List (Order = Priority High -> Low) ──
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (source == "local") {
                if (localItems.isEmpty()) {
                    item(key = "empty_local") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Add your first task below",
                                style = katonStyle(KatonFonts.Ui, 13.sp, colors.muted),
                            )
                        }
                    }
                } else {
                    itemsIndexed(localItems, key = { _, item -> item.id }) { index, item ->
                        LocalChecklistRow(
                            index = index,
                            total = localItems.size,
                            item = item,
                            colors = colors,
                            showSubInput = activeSubInputParentId == item.id,
                            onToggleSubInput = {
                                activeSubInputParentId =
                                    if (activeSubInputParentId == item.id) null else item.id
                            },
                            onToggle = { onToggleLocal(item.id) },
                            onDelete = { onDeleteLocal(item.id) },
                            onMoveUp = { if (index > 0) onSwapLocal(index, index - 1) },
                            onMoveDown = { if (index < localItems.lastIndex) onSwapLocal(index, index + 1) },
                            onAddSub = { text ->
                                onAddLocalSub(item.id, text)
                                activeSubInputParentId = null
                            },
                            onToggleSub = { subId -> onToggleLocalSub(item.id, subId) },
                            onDeleteSub = { subId -> onDeleteLocalSub(item.id, subId) },
                        )
                        HorizontalDivider(color = colors.borderHairline, thickness = 1.dp)
                    }
                }
            } else {
                if (notionTasks.isEmpty()) {
                    item(key = "empty_notion") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (notionConnected) "Tap SYNC to pull Notion tasks" else "Tap CONNECT to link Notion",
                                style = katonStyle(KatonFonts.Ui, 13.sp, colors.muted),
                            )
                        }
                    }
                } else {
                    itemsIndexed(notionTasks, key = { _, task -> task.notionPageId }) { index, task ->
                        NotionChecklistRow(
                            index = index,
                            total = notionTasks.size,
                            task = task,
                            colors = colors,
                            onToggle = { onToggleNotion(task) },
                            onMoveUp = { if (index > 0) onSwapNotion(index, index - 1) },
                            onMoveDown = { if (index < notionTasks.lastIndex) onSwapNotion(index, index + 1) },
                        )
                        HorizontalDivider(color = colors.borderHairline, thickness = 1.dp)
                    }
                }
            }
        }

        // ── Bottom-Docked "+ New checklist item" Bar (Thumb-Friendly, Local Mode) ──
        if (source == "local") {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(KatonRadius.Card))
                        .background(colors.cardBg)
                        .border(1.5.dp, colors.border, RoundedCornerShape(KatonRadius.Card))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (newItemText.isEmpty()) {
                        Text(
                            text = "+ New checklist item...",
                            style = katonStyle(KatonFonts.Ui, 13.sp, colors.subtle, FontWeight.Medium),
                        )
                    }
                    BasicTextField(
                        value = newItemText,
                        onValueChange = { newItemText = it },
                        singleLine = true,
                        textStyle = katonStyle(KatonFonts.Ui, 13.sp, colors.ink, FontWeight.SemiBold),
                        cursorBrush = SolidColor(colors.orange),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (newItemText.isNotBlank()) {
                                    onAddLocal(newItemText)
                                    newItemText = ""
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(KatonRadius.Card))
                        .background(colors.orange)
                        .border(1.5.dp, colors.border, RoundedCornerShape(KatonRadius.Card))
                        .clickable {
                            if (newItemText.isNotBlank()) {
                                onAddLocal(newItemText)
                                newItemText = ""
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "ADD",
                        style = katonStyle(KatonFonts.Display, 12.sp, colors.onOrange),
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceToggleBar(
    source: String,
    colors: KatonColors,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(KatonRadius.Card))
            .background(colors.cardBg)
            .border(1.5.dp, colors.border, RoundedCornerShape(KatonRadius.Card))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("local" to "LOCAL", "notion" to "NOTION").forEach { (key, label) ->
            val active = source == key
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(KatonRadius.Control))
                    .background(if (active) colors.orange else colors.cardBg)
                    .clickable { onSelect(key) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = katonStyle(
                        KatonFonts.Display,
                        12.sp,
                        if (active) colors.onOrange else colors.muted,
                    ),
                )
            }
        }
    }
}

@Composable
private fun LocalChecklistRow(
    index: Int,
    total: Int,
    item: LocalChecklistItem,
    colors: KatonColors,
    showSubInput: Boolean,
    onToggleSubInput: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onAddSub: (String) -> Unit,
    onToggleSub: (String) -> Unit,
    onDeleteSub: (String) -> Unit,
) {
    var dragAccum by remember(item.id) { mutableFloatStateOf(0f) }
    var subText by remember(item.id, showSubInput) { mutableStateOf("") }
    val priorityLabel = (index + 1).toString().padStart(2, '0')
    val isHighPriority = index < 3

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Drag handle for swapping order (High -> Low priority)
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = "Reorder",
                tint = colors.subtle,
                modifier = Modifier
                    .size(18.dp)
                    .pointerInput(index, total) {
                        detectVerticalDragGestures(
                            onDragEnd = { dragAccum = 0f },
                            onDragCancel = { dragAccum = 0f },
                        ) { _, dragAmount ->
                            dragAccum += dragAmount
                            val threshold = 48f
                            if (dragAccum <= -threshold && index > 0) {
                                dragAccum = 0f
                                onMoveUp()
                            } else if (dragAccum >= threshold && index < total - 1) {
                                dragAccum = 0f
                                onMoveDown()
                            }
                        }
                    },
            )

            // Order-based priority badge (01 = highest)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (isHighPriority) colors.orange else colors.cardNestedBg)
                    .border(
                        1.dp,
                        if (isHighPriority) colors.border else colors.borderHairline,
                        RoundedCornerShape(5.dp),
                    )
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = priorityLabel,
                    style = katonStyle(
                        KatonFonts.Display,
                        10.sp,
                        if (isHighPriority) colors.onOrange else colors.muted,
                    ),
                )
            }

            // Checkbox
            SquareCheckBox(
                checked = item.done,
                colors = colors,
                sizeDp = 22,
                onClick = onToggle,
            )

            // Task label
            Text(
                text = item.text,
                style = katonStyle(
                    KatonFonts.Ui,
                    14.sp,
                    if (item.done) colors.subtle else colors.ink,
                    FontWeight.SemiBold,
                ).copy(
                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggle() },
            )

            // Quick Swap Up / Down + Add Sub + Delete
            if (index > 0) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Move higher priority",
                    tint = colors.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onMoveUp() },
                )
            }
            if (index < total - 1) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Move lower priority",
                    tint = colors.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onMoveDown() },
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add nested item",
                tint = if (showSubInput) colors.orange else colors.muted,
                modifier = Modifier
                    .size(19.dp)
                    .clickable { onToggleSubInput() },
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Delete",
                tint = colors.subtle,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onDelete() },
            )
        }

        // ── Nested Sub-Checklist Items ──
        if (item.subItems.isNotEmpty() || showSubInput) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.subItems.forEach { sub ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SubdirectoryArrowRight,
                            contentDescription = null,
                            tint = colors.subtle,
                            modifier = Modifier.size(14.dp),
                        )
                        SquareCheckBox(
                            checked = sub.done,
                            colors = colors,
                            sizeDp = 18,
                            onClick = { onToggleSub(sub.id) },
                        )
                        Text(
                            text = sub.text,
                            style = katonStyle(
                                KatonFonts.Ui,
                                12.sp,
                                if (sub.done) colors.subtle else colors.muted,
                                FontWeight.Medium,
                            ).copy(
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onToggleSub(sub.id) },
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove nested item",
                            tint = colors.subtle,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onDeleteSub(sub.id) },
                        )
                    }
                }

                if (showSubInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(KatonRadius.Control))
                                .background(colors.cardBg)
                                .border(1.dp, colors.border, RoundedCornerShape(KatonRadius.Control))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            if (subText.isEmpty()) {
                                Text(
                                    text = "Add nested step...",
                                    style = katonStyle(KatonFonts.Ui, 12.sp, colors.subtle),
                                )
                            }
                            BasicTextField(
                                value = subText,
                                onValueChange = { subText = it },
                                singleLine = true,
                                textStyle = katonStyle(KatonFonts.Ui, 12.sp, colors.ink),
                                cursorBrush = SolidColor(colors.orange),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (subText.isNotBlank()) {
                                            onAddSub(subText)
                                            subText = ""
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(KatonRadius.Control))
                                .background(colors.orange)
                                .clickable {
                                    if (subText.isNotBlank()) {
                                        onAddSub(subText)
                                        subText = ""
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "ADD",
                                style = katonStyle(KatonFonts.Display, 10.sp, colors.onOrange),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotionChecklistRow(
    index: Int,
    total: Int,
    task: NotionTask,
    colors: KatonColors,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    var dragAccum by remember(task.notionPageId) { mutableFloatStateOf(0f) }
    val priorityLabel = (index + 1).toString().padStart(2, '0')
    val isHighPriority = index < 3

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.DragIndicator,
            contentDescription = "Reorder",
            tint = colors.subtle,
            modifier = Modifier
                .size(18.dp)
                .pointerInput(index, total) {
                    detectVerticalDragGestures(
                        onDragEnd = { dragAccum = 0f },
                        onDragCancel = { dragAccum = 0f },
                    ) { _, dragAmount ->
                        dragAccum += dragAmount
                        val threshold = 48f
                        if (dragAccum <= -threshold && index > 0) {
                            dragAccum = 0f
                            onMoveUp()
                        } else if (dragAccum >= threshold && index < total - 1) {
                            dragAccum = 0f
                            onMoveDown()
                        }
                    }
                },
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(if (isHighPriority) colors.orange else colors.cardNestedBg)
                .border(
                    1.dp,
                    if (isHighPriority) colors.border else colors.borderHairline,
                    RoundedCornerShape(5.dp),
                )
                .padding(horizontal = 5.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = priorityLabel,
                style = katonStyle(
                    KatonFonts.Display,
                    10.sp,
                    if (isHighPriority) colors.onOrange else colors.muted,
                ),
            )
        }

        SquareCheckBox(
            checked = task.isChecked,
            colors = colors,
            sizeDp = 22,
            onClick = onToggle,
        )

        Text(
            text = task.title,
            style = katonStyle(
                KatonFonts.Ui,
                14.sp,
                if (task.isChecked) colors.subtle else colors.ink,
                FontWeight.SemiBold,
            ).copy(
                textDecoration = if (task.isChecked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .clickable { onToggle() },
        )

        if (index > 0) {
            Icon(
                imageVector = Icons.Rounded.ArrowUpward,
                contentDescription = "Move higher priority",
                tint = colors.muted,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onMoveUp() },
            )
        }
        if (index < total - 1) {
            Icon(
                imageVector = Icons.Rounded.ArrowDownward,
                contentDescription = "Move lower priority",
                tint = colors.muted,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onMoveDown() },
            )
        }
    }
}

@Composable
private fun SquareCheckBox(
    checked: Boolean,
    colors: KatonColors,
    sizeDp: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (checked) colors.orange else colors.cardBg)
            .border(1.5.dp, colors.border, RoundedCornerShape(6.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Checked",
                tint = colors.onOrange,
                modifier = Modifier.size((sizeDp - 6).dp),
            )
        }
    }
}
