package com.example.note_app_kotllin.ui.screens.profile

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.note_app_kotllin.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val ProfileAccent = Color(0xFFFFC400)

@Composable
fun ProfileScreen(
    userName: String,
    userEmail: String,
    userAvatar: Uri?,
    onBackClick: () -> Unit,
    onEditAvatarClick: () -> Unit,
    onEditProfileClick: (() -> Unit)?,
    onAiAssistantClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onUserStyleClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarVersion: String? = null,
    isUploadingAvatar: Boolean = false,
    isLoggingOut: Boolean = false,
    errorMessage: String? = null
) {
    val backgroundColor = Color.White
    val textColor = Color(0xFF111111)
    val iconColor = Color(0xFF171717)
    val accentColor = ProfileAccent
    val logoutColor = Color(0xFFE53935)
    val avatarBackground = Color(0xFFE9E9E9)
    val avatarForeground = Color(0xFFB7B7B7)
    val editProfileLabel = stringResource(R.string.profile_edit)

    val context = LocalContext.current

    // Decode the locally cached, server-confirmed avatar.
    val avatarBitmap: ImageBitmap? by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = userAvatar,
        key2 = avatarVersion
    ) {
        value = if (userAvatar == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(userAvatar)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {

            // Прокручиваемая часть экрана.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {

                // ---------------------------------------------------------
                // HEADER
                // ---------------------------------------------------------
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Профиль",
                        color = textColor,
                        fontSize = 24.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Назад",
                                onClick = onBackClick
                            )
                            .semantics {
                                contentDescription = "Назад"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(24.dp)) {
                            val stroke = 2.dp.toPx()
                            drawLine(
                                color = iconColor,
                                start = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.68f,
                                    size.height * 0.16f
                                ),
                                end = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.34f,
                                    size.height * 0.50f
                                ),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = iconColor,
                                start = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.34f,
                                    size.height * 0.50f
                                ),
                                end = androidx.compose.ui.geometry.Offset(
                                    size.width * 0.68f,
                                    size.height * 0.84f
                                ),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // ---------------------------------------------------------
                // USER INFORMATION AND AVATAR
                // ---------------------------------------------------------
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(112.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(avatarBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap!!,
                                    contentDescription = "Фотография профиля",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Стандартная заглушка аватара.
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val centerX = size.width / 2f

                                    drawCircle(
                                        color = avatarForeground,
                                        radius = size.minDimension * 0.115f,
                                        center = androidx.compose.ui.geometry.Offset(
                                            centerX,
                                            size.height * 0.34f
                                        )
                                    )

                                    val bodyPath = Path().apply {
                                        moveTo(
                                            size.width * 0.20f,
                                            size.height * 0.78f
                                        )
                                        cubicTo(
                                            size.width * 0.23f,
                                            size.height * 0.61f,
                                            size.width * 0.39f,
                                            size.height * 0.55f,
                                            centerX,
                                            size.height * 0.55f
                                        )
                                        cubicTo(
                                            size.width * 0.61f,
                                            size.height * 0.55f,
                                            size.width * 0.77f,
                                            size.height * 0.61f,
                                            size.width * 0.80f,
                                            size.height * 0.78f
                                        )
                                        close()
                                    }

                                    drawPath(
                                        path = bodyPath,
                                        color = avatarForeground
                                    )
                                }
                            }
                        }

                        // Кнопка изменения аватара.
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-1).dp, y = (-1).dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                                .clickable(
                                    enabled = !isUploadingAvatar && !isLoggingOut,
                                    role = Role.Button,
                                    onClickLabel = "Изменить фотографию профиля",
                                    onClick = onEditAvatarClick
                                )
                                .semantics {
                                    contentDescription = "Изменить фотографию профиля"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val stroke = 2.dp.toPx()

                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.25f,
                                        size.height * 0.75f
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.72f,
                                        size.height * 0.28f
                                    ),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.19f,
                                        size.height * 0.81f
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.35f,
                                        size.height * 0.76f
                                    ),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = Color.White,
                                    start = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.65f,
                                        size.height * 0.23f
                                    ),
                                    end = androidx.compose.ui.geometry.Offset(
                                        size.width * 0.78f,
                                        size.height * 0.36f
                                    ),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    Text(
                        text = userName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, start = 20.dp, end = 20.dp),
                        color = textColor,
                        fontSize = 21.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = userEmail,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 3.dp, start = 20.dp, end = 20.dp),
                        color = textColor,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isUploadingAvatar) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(top = 8.dp).size(20.dp),
                            color = accentColor,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.profile_avatar_uploading),
                            color = textColor,
                            fontSize = 14.sp
                        )
                    }
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            modifier = Modifier.padding(top = 8.dp, start = 20.dp, end = 20.dp),
                            color = logoutColor,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // ---------------------------------------------------------
                // NAVIGATION ROWS
                // ---------------------------------------------------------
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 30.dp)
                ) {

                    ProfileMenuRow(editProfileLabel, textColor, iconColor, onEditProfileClick) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val stroke = 1.8.dp.toPx()

                        drawCircle(
                            color = iconColor,
                            radius = size.width * 0.16f,
                            center = androidx.compose.ui.geometry.Offset(
                                size.width * 0.50f,
                                size.height * 0.29f
                            ),
                            style = Stroke(width = stroke)
                        )

                        val personPath = Path().apply {
                            moveTo(size.width * 0.18f, size.height * 0.84f)
                            lineTo(size.width * 0.18f, size.height * 0.75f)
                            cubicTo(
                                size.width * 0.18f,
                                size.height * 0.58f,
                                size.width * 0.34f,
                                size.height * 0.52f,
                                size.width * 0.50f,
                                size.height * 0.52f
                            )
                            cubicTo(
                                size.width * 0.66f,
                                size.height * 0.52f,
                                size.width * 0.82f,
                                size.height * 0.58f,
                                size.width * 0.82f,
                                size.height * 0.75f
                            )
                            lineTo(size.width * 0.82f, size.height * 0.84f)
                        }

                        drawPath(
                            path = personPath,
                            color = iconColor,
                            style = Stroke(
                                width = stroke,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                    }

                    ProfileMenuRow("ИИ-ассистент", textColor, iconColor, onAiAssistantClick) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val stroke = 1.8.dp.toPx()
                        val center = androidx.compose.ui.geometry.Offset(
                            size.width / 2f,
                            size.height / 2f
                        )

                        drawCircle(
                            color = iconColor,
                            radius = size.width * 0.28f,
                            center = center,
                            style = Stroke(width = stroke)
                        )
                        drawCircle(
                            color = iconColor,
                            radius = size.width * 0.09f,
                            center = center,
                            style = Stroke(width = stroke)
                        )

                        for (index in 0 until 8) {
                            val angle = Math.toRadians(index * 45.0)
                            val startRadius = size.width * 0.34f
                            val endRadius = size.width * 0.43f

                            val start = androidx.compose.ui.geometry.Offset(
                                center.x + (kotlin.math.cos(angle) * startRadius).toFloat(),
                                center.y + (kotlin.math.sin(angle) * startRadius).toFloat()
                            )
                            val end = androidx.compose.ui.geometry.Offset(
                                center.x + (kotlin.math.cos(angle) * endRadius).toFloat(),
                                center.y + (kotlin.math.sin(angle) * endRadius).toFloat()
                            )

                            drawLine(
                                color = iconColor,
                                start = start,
                                end = end,
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    }

                    ProfileMenuRow(stringResource(R.string.user_style_title), textColor, iconColor, onUserStyleClick) {
                        Canvas(modifier = Modifier.size(24.dp)) {
                            val stroke = 1.8.dp.toPx()
                            val radius = size.width * 0.075f
                            listOf(0.32f, 0.66f, 0.44f).forEachIndexed { index, position ->
                                val y = size.height * (0.25f + index * 0.25f)
                                val x = size.width * position
                                drawLine(iconColor, Offset(size.width * 0.1f, y), Offset(x - radius, y), stroke, StrokeCap.Round)
                                drawLine(iconColor, Offset(x + radius, y), Offset(size.width * 0.9f, y), stroke, StrokeCap.Round)
                                drawCircle(iconColor, radius, Offset(x, y), style = Stroke(stroke))
                            }
                        }
                    }
                }
            }

            // -------------------------------------------------------------
            // LOGOUT — закреплён внизу и не прокручивается вместе с контентом.
            // -------------------------------------------------------------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clickable(
                        enabled = !isLoggingOut,
                        role = Role.Button,
                        onClickLabel = "Выйти из аккаунта",
                        onClick = onLogoutClick
                    )
                    .padding(
                        start = 28.dp,
                        end = 28.dp,
                        bottom = 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    val stroke = 1.9.dp.toPx()

                    // Контур двери.
                    val doorPath = Path().apply {
                        moveTo(size.width * 0.53f, size.height * 0.16f)
                        lineTo(size.width * 0.25f, size.height * 0.16f)
                        lineTo(size.width * 0.25f, size.height * 0.84f)
                        lineTo(size.width * 0.53f, size.height * 0.84f)
                    }
                    drawPath(
                        path = doorPath,
                        color = logoutColor,
                        style = Stroke(
                            width = stroke,
                            cap = StrokeCap.Round
                        )
                    )

                    // Стрелка выхода.
                    drawLine(
                        color = logoutColor,
                        start = androidx.compose.ui.geometry.Offset(
                            size.width * 0.42f,
                            size.height * 0.50f
                        ),
                        end = androidx.compose.ui.geometry.Offset(
                            size.width * 0.88f,
                            size.height * 0.50f
                        ),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = logoutColor,
                        start = androidx.compose.ui.geometry.Offset(
                            size.width * 0.70f,
                            size.height * 0.31f
                        ),
                        end = androidx.compose.ui.geometry.Offset(
                            size.width * 0.88f,
                            size.height * 0.50f
                        ),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = logoutColor,
                        start = androidx.compose.ui.geometry.Offset(
                            size.width * 0.70f,
                            size.height * 0.69f
                        ),
                        end = androidx.compose.ui.geometry.Offset(
                            size.width * 0.88f,
                            size.height * 0.50f
                        ),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }

                Text(
                    text = if (isLoggingOut) stringResource(R.string.profile_logging_out) else "Выйти из аккаунта",
                    modifier = Modifier.padding(start = 16.dp),
                    color = logoutColor,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    textColor: Color,
    iconColor: Color,
    onClick: (() -> Unit)?,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(
                enabled = onClick != null,
                role = Role.Button,
                onClickLabel = title,
                onClick = { onClick?.invoke() }
            )
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Text(
            text = title,
            modifier = Modifier.weight(1f).padding(start = 18.dp),
            color = textColor,
            fontSize = 16.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 1.8.dp.toPx()
            val center = Offset(size.width * 0.66f, size.height * 0.50f)
            drawLine(iconColor, Offset(size.width * 0.38f, size.height * 0.20f), center, stroke, StrokeCap.Round)
            drawLine(iconColor, center, Offset(size.width * 0.38f, size.height * 0.80f), stroke, StrokeCap.Round)
        }
    }
}
