package com.example.note_app_kotllin.ui.screens.notes.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.domain.models.Note
import com.example.note_app_kotllin.domain.models.NoteHashtags
import com.example.note_app_kotllin.ui.components.NoteHashtagHighlight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.example.note_app_kotllin.R

private val NOTE_CARD_HEIGHT = 112.dp
private val DELETE_BUTTON_WIDTH = 72.dp

@Composable
fun NoteCard(
    note: Note,
    isDeleteRevealed: Boolean,
    onClick: () -> Unit,
    onRevealDelete: () -> Unit,
    onCloseDelete: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val deleteButtonWidthPx = with(density) {
        DELETE_BUTTON_WIDTH.toPx()
    }

    val offsetX = remember(note.id) {
        Animatable(0f)
    }

    LaunchedEffect(isDeleteRevealed) {
        offsetX.animateTo(
            targetValue = if (isDeleteRevealed) {
                -deleteButtonWidthPx
            } else {
                0f
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(NOTE_CARD_HEIGHT)
            .clipToBounds()
            .pointerInput(note.id, isDeleteRevealed) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        coroutineScope.launch {
                            offsetX.snapTo(
                                (offsetX.value + dragAmount)
                                    .coerceIn(-deleteButtonWidthPx, 0f)
                            )
                        }
                    },
                    onDragEnd = {
                        if (offsetX.value < -deleteButtonWidthPx / 2f) {
                            onRevealDelete()
                        } else {
                            onCloseDelete()
                        }
                    },
                    onDragCancel = {
                        if (!isDeleteRevealed) {
                            onCloseDelete()
                        }
                    }
                )
            }
    ) {
        // Кнопка удаления расположена по центру высоты карточки.
        // Ширина открываемой области равна 72 dp, поэтому круглая
        // кнопка 42 dp целиком помещается в ней.
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterEnd
        ) {
            IconButton(
                onClick = onRequestDelete,
                enabled = isDeleteRevealed,
                modifier = Modifier
                    .padding(end = 15.dp)
                    .size(42.dp)
                    .background(
                        color = Color(0xFFE53935),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Карточка заметки всегда имеет одинаковую высоту.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset {
                    IntOffset(
                        x = offsetX.value.roundToInt(),
                        y = 0
                    )
                }
                .background(Color.White)
                .clickable {
                    if (isDeleteRevealed) {
                        onCloseDelete()
                    } else {
                        onClick()
                    }
                }
                .padding(
                    horizontal = 18.dp,
                    vertical = 13.dp
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = noteDisplayTitle(note.title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = formatNoteDate(note.updatedAt),
                    fontSize = 13.sp,
                    color = Color(0xFF444444),
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            if (note.content.isNotBlank()) {
                val content = note.content
                var preview by remember(content) { mutableStateOf(AnnotatedString(content)) }
                LaunchedEffect(content) {
                    preview = withContext(Dispatchers.Default) {
                        val highlights = NoteHashtags.ranges(content).map {
                            AnnotatedString.Range(NoteHashtagHighlight, it.first, it.last + 1)
                        }.toList()
                        AnnotatedString(content, spanStyles = highlights)
                    }
                }
                Text(
                    text = preview,
                    fontSize = 14.sp,
                    color = Color(0xFF333333),
                    modifier = Modifier.padding(top = 6.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            HorizontalDivider(
                thickness = 0.7.dp,
                color = Color(0xFFE5E5E5)
            )
        }
    }
}

private fun formatNoteDate(timestamp: Long): String {
    val noteDate = Calendar.getInstance().apply {
        timeInMillis = timestamp
    }

    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }

    fun isSameDay(first: Calendar, second: Calendar): Boolean {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
            first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
    }

    return when {
        isSameDay(noteDate, today) -> {
            SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(Date(timestamp))
        }

        isSameDay(noteDate, yesterday) -> "Вчера"

        else -> {
            SimpleDateFormat("d MMM", Locale("ru"))
                .format(Date(timestamp))
        }
    }
}
