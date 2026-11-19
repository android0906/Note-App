package com.example.note_app_kotllin.ui.screens.auth.login

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.note_app_kotllin.R

private val PrimaryColor = Color(0xFFFFD21F)
private val TextColor = Color(0xFF111111)
private val SecondaryTextColor = Color(0xFF777777)
private val BorderColor = Color(0xFFEAEAEA)

@Composable
fun LoginScreen(
    onRegister: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val canSubmit = !state.isLoading && !state.isSuccess

    // MAIN CONTAINER
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {

        // AUTH CONTENT
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 64.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // 1. LOGO CONTAINER
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    NotesLogo()

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Notes",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextColor
                    )

                    Text(
                        text = "Умные заметки",
                        fontSize = 16.sp,
                        color = SecondaryTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(38.dp))

            // 2. INPUT FIELDS CONTAINER
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                // EMAIL FIELD
                InputField(
                    value = state.email,
                    onValueChange = viewModel::updateEmail,
                    placeholder = "Email",
                    keyboardType = KeyboardType.Email,
                    leadingIcon = InputIcon.EMAIL
                )

                // PASSWORD FIELD
                InputField(
                    value = state.password,
                    onValueChange = viewModel::updatePassword,
                    placeholder = "Пароль",
                    keyboardType = KeyboardType.Password,
                    leadingIcon = InputIcon.LOCK,
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onPasswordVisibilityChange = {
                        passwordVisible = !passwordVisible
                    }
                )
            }

            val error = state.emailError ?: state.passwordError ?: state.errorMessage
            if (error != null) {
                Text(error.asString(), color = Color(0xFFD94A4A), fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. LOGIN BUTTON CONTAINER
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(PrimaryColor)
                        .clickable(enabled = canSubmit, onClick = viewModel::login),
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        text = if (state.isLoading) stringResource(R.string.auth_signing_in) else "Войти",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 4. CREATE ACCOUNT CONTAINER
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        text = "Нет аккаунта?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextColor
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = "Создать аккаунт",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryColor,
                        modifier = Modifier.clickable(enabled = canSubmit, onClick = onRegister)
                    )
                }
            }
        }
    }
}

// =====================================================
// NOTES LOGO
// =====================================================

@Composable
private fun NotesLogo() {

    // ВРЕМЕННАЯ ИКОНКА.
    // Позже здесь можно использовать:
    // Image(
    //     painter = painterResource(R.drawable.notes_logo),
    //     contentDescription = "Notes logo"
    // )

    Canvas(
        modifier = Modifier.size(96.dp)
    ) {

        val w = size.width
        val h = size.height

        // YELLOW BACKGROUND
        drawRoundRect(
            color = PrimaryColor,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.1f),
            size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.8f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.23f)
        )

        // WHITE NOTE
        drawRoundRect(
            color = Color.White,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.29f, h * 0.25f),
            size = androidx.compose.ui.geometry.Size(w * 0.42f, h * 0.5f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f)
        )

        // NOTE LINES
        for (i in 0..2) {
            val y = h * (0.39f + i * 0.11f)

            drawLine(
                color = PrimaryColor,
                start = androidx.compose.ui.geometry.Offset(w * 0.37f, y),
                end = androidx.compose.ui.geometry.Offset(w * 0.63f, y),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

// =====================================================
// INPUT FIELD
// =====================================================

private enum class InputIcon {
    EMAIL,
    LOCK
}

@Composable
private fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    leadingIcon: InputIcon,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityChange: () -> Unit = {}
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(
                width = 1.dp,
                color = BorderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // LEADING ICON
        when (leadingIcon) {

            InputIcon.EMAIL -> {
                EmailIcon()
            }

            InputIcon.LOCK -> {
                LockIcon()
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // TEXT FIELD
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {

            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.sp,
                    color = SecondaryTextColor
                )
            }

            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = TextColor
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType
                ),
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                }
            )
        }

        // PASSWORD VISIBILITY BUTTON
        if (isPassword) {

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable {
                        onPasswordVisibilityChange()
                    },
                contentAlignment = Alignment.Center
            ) {

                if (passwordVisible) {
                    EyeIcon()
                } else {
                    EyeOffIcon()
                }
            }
        }
    }
}

// =====================================================
// EMAIL ICON
// =====================================================

@Composable
private fun EmailIcon() {

    Canvas(modifier = Modifier.size(23.dp)) {

        val stroke = 1.9.dp.toPx()

        drawRoundRect(
            color = TextColor,
            topLeft = androidx.compose.ui.geometry.Offset(
                size.width * 0.12f,
                size.height * 0.23f
            ),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.76f,
                size.height * 0.58f
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            style = Stroke(width = stroke)
        )

        val path = Path().apply {
            moveTo(size.width * 0.14f, size.height * 0.28f)
            lineTo(size.width * 0.5f, size.height * 0.55f)
            lineTo(size.width * 0.86f, size.height * 0.28f)
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

// =====================================================
// LOCK ICON
// =====================================================

@Composable
private fun LockIcon() {

    Canvas(modifier = Modifier.size(23.dp)) {

        val stroke = 2.dp.toPx()

        // LOCK BODY
        drawRoundRect(
            color = TextColor,
            topLeft = androidx.compose.ui.geometry.Offset(
                size.width * 0.2f,
                size.height * 0.43f
            ),
            size = androidx.compose.ui.geometry.Size(
                size.width * 0.6f,
                size.height * 0.47f
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            style = Stroke(width = stroke)
        )

        // LOCK SHACKLE
        val path = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.43f)
            lineTo(size.width * 0.34f, size.height * 0.29f)
            quadraticTo(
                size.width * 0.5f,
                size.height * 0.02f,
                size.width * 0.66f,
                size.height * 0.29f
            )
            lineTo(size.width * 0.66f, size.height * 0.43f)
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )

        drawCircle(
            color = TextColor,
            radius = 1.5.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(
                size.width * 0.5f,
                size.height * 0.62f
            )
        )
    }
}

// =====================================================
// EYE ICON
// =====================================================

@Composable
private fun EyeIcon() {

    Canvas(modifier = Modifier.size(23.dp)) {

        val path = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            quadraticTo(
                size.width * 0.5f,
                size.height * 0.05f,
                size.width * 0.92f,
                size.height * 0.5f
            )
            quadraticTo(
                size.width * 0.5f,
                size.height * 0.95f,
                size.width * 0.08f,
                size.height * 0.5f
            )
            close()
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(width = 2.dp.toPx())
        )

        drawCircle(
            color = TextColor,
            radius = 3.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(
                size.width * 0.5f,
                size.height * 0.5f
            )
        )
    }
}

// =====================================================
// EYE OFF ICON
// =====================================================

@Composable
private fun EyeOffIcon() {

    Canvas(modifier = Modifier.size(23.dp)) {

        val path = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            quadraticTo(
                size.width * 0.5f,
                size.height * 0.05f,
                size.width * 0.92f,
                size.height * 0.5f
            )
            quadraticTo(
                size.width * 0.5f,
                size.height * 0.95f,
                size.width * 0.08f,
                size.height * 0.5f
            )
            close()
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(width = 2.dp.toPx())
        )

        drawCircle(
            color = TextColor,
            radius = 3.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(
                size.width * 0.5f,
                size.height * 0.5f
            )
        )

        // DIAGONAL LINE
        drawLine(
            color = TextColor,
            start = androidx.compose.ui.geometry.Offset(
                size.width * 0.12f,
                size.height * 0.12f
            ),
            end = androidx.compose.ui.geometry.Offset(
                size.width * 0.88f,
                size.height * 0.88f
            ),
            strokeWidth = 2.3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
