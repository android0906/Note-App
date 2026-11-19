package com.example.note_app_kotllin.core.navigation

import kotlinx.serialization.Serializable

@Serializable
object Home

@Serializable
object Profile

@Serializable
object UserStyle

@Serializable
object Splash

@Serializable
object Register

@Serializable
object Login

@Serializable
data class NoteDetail(
    val id: String? = null
)
