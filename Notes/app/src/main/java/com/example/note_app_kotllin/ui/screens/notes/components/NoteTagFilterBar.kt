package com.example.note_app_kotllin.ui.screens.notes.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R
import com.example.note_app_kotllin.domain.models.NoteHashtag
import com.example.note_app_kotllin.ui.components.NoteHashtagYellow

@Composable
internal fun NoteTagFilterBar(
    tags: List<NoteHashtag>,
    onAdd: () -> Unit,
    onRemove: (NoteHashtag) -> Unit,
    onReset: () -> Unit,
    onHide: () -> Unit
) {
    val scroll = rememberLazyListState()
    var previousCount by remember { mutableIntStateOf(tags.size) }
    LaunchedEffect(tags) {
        val added = tags.size > previousCount
        previousCount = tags.size
        if (added) scroll.animateScrollToItem(tags.size)
    }

    val hide by rememberUpdatedState(onHide)
    val hideLabel = stringResource(R.string.note_tags_hide_filters)
    val hideModifier = if (tags.isEmpty()) {
        Modifier
            .pointerInput(Unit) {
                var dragDistance = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragDistance = 0f },
                    onDragEnd = { if (dragDistance <= -28.dp.toPx()) hide() },
                    onVerticalDrag = { _, amount -> dragDistance += amount }
                )
            }
            .semantics {
                customActions = listOf(CustomAccessibilityAction(hideLabel) {
                    hide()
                    true
                })
            }
    } else Modifier

    Row(
        modifier = Modifier.fillMaxWidth().then(hideModifier).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.note_tags_filter_label), fontSize = 14.sp, color = Color(0xFF606060))
        LazyRow(
            modifier = Modifier.weight(1f),
            state = scroll,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(tags, key = { it.key }) { tag ->
                NoteTagFilterChip(tag, onRemove = { onRemove(tag) })
            }
            item {
                IconButton(onClick = onAdd, modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier.size(36.dp).border(1.dp, Color(0xFFE2E2E2), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            stringResource(R.string.note_tags_add_title),
                            modifier = Modifier.size(20.dp),
                            tint = Color(0xFF222222)
                        )
                    }
                }
            }
        }
        TextButton(
            onClick = onReset,
            enabled = tags.isNotEmpty(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            colors = ButtonDefaults.textButtonColors(
                contentColor = Color(0xFF333333),
                disabledContentColor = Color(0xFF777777)
            )
        ) {
            Text(
                stringResource(R.string.note_tags_reset),
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NoteTagFilterChip(tag: NoteHashtag, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .background(NoteHashtagYellow, CircleShape)
            .padding(start = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tag.label,
            modifier = Modifier.widthIn(max = 136.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 14.sp,
            color = Color(0xFF171717)
        )
        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Default.Close,
                stringResource(R.string.note_tags_remove, tag.label),
                modifier = Modifier.size(17.dp),
                tint = Color(0xFF222222)
            )
        }
    }
}
