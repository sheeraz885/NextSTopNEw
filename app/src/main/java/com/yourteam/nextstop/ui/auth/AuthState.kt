package com.yourteam.nextstop.ui.auth

sealed class AuthState {
    data object Initializing : AuthState()
    data class Unauthenticated(
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null
    ) : AuthState()
    data class Success(val uid: String, val role: String) : AuthState()
}
