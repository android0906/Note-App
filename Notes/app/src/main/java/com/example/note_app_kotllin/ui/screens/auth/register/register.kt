
package com.example.note_app_kotllin.ui.screens.auth.register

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
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.note_app_kotllin.R

private val BackgroundColor = Color.White
private val PrimaryColor = Color(0xFFFFD21F)
private val TextColor = Color(0xFF111111)
private val SecondaryTextColor = Color(0xFF777777)
private val BorderColor = Color(0xFFEAEAEA)
private val ErrorColor = Color(0xFFD94A4A)

@Composable
fun RegistrationScreen(
    onLogin: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val canSubmit = !state.isLoading && !state.isSuccess
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.isLoading) { }
    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            Toast.makeText(context, R.string.auth_registered, Toast.LENGTH_LONG).show()
            onLogin()
        }
    }

    // =========================================
    // MAIN CONTAINER
    // =========================================

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {

        // REGISTRATION CONTENT

        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // =====================================
            // 1. BACK BUTTON CONTAINER
            // =====================================

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                contentAlignment = Alignment.CenterStart
            ) {

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(enabled = canSubmit, onClick = onLogin),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BackIcon()
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // =====================================
            // 2. TITLE CONTAINER
            // =====================================

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                Text(
                    text = "Создание аккаунта",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextColor
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // =====================================
            // 3. INPUT FIELDS CONTAINER
            // =====================================

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                // NAME FIELD

                RegistrationInputField(
                    value = state.userName,
                    onValueChange = viewModel::updateUserName,
                    placeholder = "Имя",
                    keyboardType = KeyboardType.Text,
                    leadingIcon = RegistrationIcon.NAME
                )

                // EMAIL FIELD

                RegistrationInputField(
                    value = state.email,
                    onValueChange = viewModel::updateEmail,
                    placeholder = "Email",
                    keyboardType = KeyboardType.Email,
                    leadingIcon = RegistrationIcon.EMAIL
                )

                // PASSWORD FIELD

                RegistrationInputField(
                    value = state.password,
                    onValueChange = viewModel::updatePassword,
                    placeholder = "Пароль",
                    keyboardType = KeyboardType.Password,
                    leadingIcon = RegistrationIcon.LOCK,
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onPasswordVisibilityChange = {
                        passwordVisible = !passwordVisible
                    }
                )

                // CONFIRM PASSWORD FIELD

                RegistrationInputField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::updateConfirmPassword,
                    placeholder = "Подтвердите пароль",
                    keyboardType = KeyboardType.Password,
                    leadingIcon = RegistrationIcon.LOCK,
                    isPassword = true,
                    passwordVisible = confirmPasswordVisible,
                    onPasswordVisibilityChange = {
                        confirmPasswordVisible = !confirmPasswordVisible
                    }
                )
            }

            // =====================================
            // 4. PASSWORD VALIDATION CONTAINER
            // =====================================

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 4.dp,
                        top = 7.dp
                    ),
                contentAlignment = Alignment.CenterStart
            ) {

                val fieldError = state.userNameError ?: state.emailError ?: state.passwordError
                    ?: state.confirmPasswordError ?: state.errorMessage
                val mismatch = state.confirmPassword.isNotEmpty() && state.password != state.confirmPassword
                Column {
                    if (mismatch) {
                        Text("Пароли не совпадают", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ErrorColor)
                    }
                    if (fieldError != null && !(mismatch && fieldError === state.confirmPasswordError)) {
                        Text(fieldError.asString(), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ErrorColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // =====================================
            // 5. CREATE ACCOUNT BUTTON CONTAINER
            // =====================================

            Box(
                modifier = Modifier.fillMaxWidth()
            ) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(PrimaryColor)
                        .clickable(enabled = canSubmit, onClick = viewModel::register),
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        text = if (state.isLoading) stringResource(R.string.auth_registering) else "Создать аккаунт",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // =====================================
            // 6. LOGIN NAVIGATION CONTAINER
            // =====================================

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        text = "Уже есть аккаунт?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextColor
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = "Войти",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryColor,
                        modifier = Modifier.clickable(enabled = canSubmit, onClick = onLogin)
                    )
                }
            }
        }
    }
}

// =====================================================
// REGISTRATION INPUT FIELD
// =====================================================

private enum class RegistrationIcon {
    NAME,
    EMAIL,
    LOCK
}

@Composable
private fun RegistrationInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    leadingIcon: RegistrationIcon,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityChange: () -> Unit = {}
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(Color.White)
            .border(
                width = 1.dp,
                color = BorderColor,
                shape = RoundedCornerShape(19.dp)
            )
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        // LEADING ICON

        when (leadingIcon) {

            RegistrationIcon.NAME -> {
                UserIcon()
            }

            RegistrationIcon.EMAIL -> {
                EmailIcon()
            }

            RegistrationIcon.LOCK -> {
                LockIcon()
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // BASIC TEXT FIELD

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
                visualTransformation =
                    if (isPassword && !passwordVisible) {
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
// BACK ICON
// =====================================================

@Composable
private fun BackIcon() {

    Canvas(
        modifier = Modifier.size(24.dp)
    ) {

        val path = Path().apply {
            moveTo(size.width * 0.68f, size.height * 0.15f)
            lineTo(size.width * 0.32f, size.height * 0.5f)
            lineTo(size.width * 0.68f, size.height * 0.85f)
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(
                width = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}

// =====================================================
// USER ICON
// =====================================================

@Composable
private fun UserIcon() {

    Canvas(
        modifier = Modifier.size(23.dp)
    ) {

        val stroke = 2.dp.toPx()

        // HEAD

        drawCircle(
            color = TextColor,
            radius = size.width * 0.17f,
            center = androidx.compose.ui.geometry.Offset(
                size.width * 0.5f,
                size.height * 0.28f
            ),
            style = Stroke(width = stroke)
        )

        // BODY

        val path = Path().apply {
            moveTo(size.width * 0.15f, size.height * 0.88f)
            lineTo(size.width * 0.15f, size.height * 0.78f)

            quadraticTo(
                size.width * 0.15f,
                size.height * 0.55f,
                size.width * 0.5f,
                size.height * 0.55f
            )

            quadraticTo(
                size.width * 0.85f,
                size.height * 0.55f,
                size.width * 0.85f,
                size.height * 0.78f
            )

            lineTo(size.width * 0.85f, size.height * 0.88f)
        }

        drawPath(
            path = path,
            color = TextColor,
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round
            )
        )
    }
}

// =====================================================
// EMAIL ICON
// =====================================================

@Composable
private fun EmailIcon() {

    Canvas(
        modifier = Modifier.size(23.dp)
    ) {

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
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round
            )
        )
    }
}

// =====================================================
// LOCK ICON
// =====================================================

@Composable
private fun LockIcon() {

    Canvas(
        modifier = Modifier.size(23.dp)
    ) {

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
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round
            )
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

    Canvas(
        modifier = Modifier.size(23.dp)
    ) {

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

    Canvas(
        modifier = Modifier.size(23.dp)
    ) {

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
