package com.example.aforocam.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.aforocam.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aforo_session_prefs")

class SessionManager(private val context: Context) {

    companion object {
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        val KEY_USER_ROLE = stringPreferencesKey("user_role")
        val KEY_SERVER_IP = stringPreferencesKey("server_ip")
        const val DEFAULT_SERVER_IP = "10.0.2.2:8000"
        private const val PREFIJO_LIMITE = "limite_"
    }

    val serverIpFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_SERVER_IP] ?: DEFAULT_SERVER_IP
    }

    val userFlow: Flow<User> = context.dataStore.data.map { prefs ->
        User(
            id = prefs[KEY_USER_ID] ?: "",
            name = prefs[KEY_USER_NAME] ?: "Usuario",
            email = prefs[KEY_USER_EMAIL] ?: "usuario@empresa.com",
            role = prefs[KEY_USER_ROLE] ?: "Operador de Aforo"
        )
    }

    // Límites guardados por el usuario: id del sensor -> límite
    val limitesFlow: Flow<Map<String, Int>> = context.dataStore.data.map { prefs ->
        prefs.asMap().entries
            .filter { it.key.name.startsWith(PREFIJO_LIMITE) }
            .associate { it.key.name.removePrefix(PREFIJO_LIMITE) to it.value as Int }
    }

    suspend fun saveSession(user: User) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_ID] = user.id
            prefs[KEY_USER_NAME] = user.name
            prefs[KEY_USER_EMAIL] = user.email
            prefs[KEY_USER_ROLE] = user.role
        }
    }

    suspend fun saveServerIp(serverIp: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SERVER_IP] = serverIp.trim().removePrefix("http://").removePrefix("https://").removePrefix("ws://")
        }
    }

    suspend fun saveLimite(sensorId: String, limite: Int) {
        context.dataStore.edit { prefs ->
            prefs[intPreferencesKey(PREFIJO_LIMITE + sensorId)] = limite
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_USER_EMAIL)
            prefs.remove(KEY_USER_ROLE)
        }
    }
}
