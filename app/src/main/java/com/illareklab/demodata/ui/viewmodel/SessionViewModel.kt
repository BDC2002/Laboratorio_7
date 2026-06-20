package com.illareklab.demodata.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.illareklab.demodata.data.session.SessionManager
import com.illareklab.demodata.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SessionViewModel(
    private val sessionManager: SessionManager
) : ViewModel() {

    // EJERCICIO 5: credenciales válidas, ahora guardadas como hash PBKDF2 en vez de texto plano.
    // El salt es fijo y compartido — solo es válido para este laboratorio académico,
    // en producción cada usuario debería tener su propio salt aleatorio guardado junto al hash.
    private companion object {
        val SALT_FIJO = "lab5_demodata_salt".toByteArray()
        const val USUARIO_VALIDO = "jkn"

        // Hash de la contraseña "jkn" calculado una sola vez con el salt fijo de arriba.
        // Se obtiene llamando PasswordHasher.hash("jkn", SALT_FIJO) y se deja precomputado aquí
        // para no recalcularlo en cada intento de login.
        val HASH_VALIDO = PasswordHasher.hash("jkn", SALT_FIJO)
    }

    val isLoggedIn = sessionManager.isLoggedIn.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )
    val username = sessionManager.currentUsername.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = null
    )
    val isDarkMode = sessionManager.isDarkMode.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = null
    )

    fun login(username: String, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            // EJERCICIO 5: el hasheo es una operación de CPU relativamente costosa
            // (120,000 iteraciones), por eso se ejecuta en Dispatchers.Default
            // y no bloquea el hilo principal mientras el usuario espera.
            val esValido = withContext(Dispatchers.Default) {
                val hashIngresado = PasswordHasher.hash(password, SALT_FIJO)
                username == USUARIO_VALIDO &&
                        PasswordHasher.constantTimeEquals(hashIngresado, HASH_VALIDO)
            }

            if (esValido) {
                sessionManager.login(username)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { sessionManager.setDarkMode(enabled) }
    }

    fun logout() {
        viewModelScope.launch { sessionManager.logout() }
    }

    class Factory(private val sessionManager: SessionManager) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SessionViewModel(sessionManager) as T
    }
}