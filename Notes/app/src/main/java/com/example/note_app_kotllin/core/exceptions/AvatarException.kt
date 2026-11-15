package com.example.note_app_kotllin.core.exceptions

sealed class AvatarException : Exception() {
    class TooLarge : AvatarException()
    class InvalidImage : AvatarException()
}
