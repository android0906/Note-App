package com.example.note_app_kotllin.core.extensions

private val emailPattern =
    Regex("""(?!\.)(?!.*\.\.)[A-Za-z0-9_'+\-.]*[A-Za-z0-9_+\-]@(?:[A-Za-z0-9][A-Za-z0-9\-]*\.)+[A-Za-z]{2,}""")

fun String.isValidEmail(): Boolean = length <= 254 && emailPattern.matches(this)

fun String.isValidPassword(): Boolean =
    length in 8..128 &&
        any { it in 'a'..'z' } &&
        any { it in 'A'..'Z' } &&
        any { it in '0'..'9' } &&
        any { it in "@#$%^&+=!" } &&
        none { it.isWhitespace() || it == '\uFEFF' }

fun String.isValidUserName(): Boolean = trim().length in 1..80
