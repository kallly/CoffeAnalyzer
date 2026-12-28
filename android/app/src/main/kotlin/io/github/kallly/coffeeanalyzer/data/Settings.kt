package io.github.kallly.coffeeanalyzer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.store: DataStore<Preferences> by preferencesDataStore("settings")

@Serializable
enum class ThemeChoice { AUTO, CARNET, LABO, NUIT }

@Serializable
data class AppSettings(
    val theme: ThemeChoice = ThemeChoice.AUTO,
    val onboarded: Boolean = false,
    /** Termes renommés ; vide = termes du catalogue. */
    val grindTerms: List<String> = emptyList(),
    /** Tolérances modifiées, par critère. Même unité que dans le catalogue (absolu ou %). */
    val tolerances: Map<String, Double> = emptyMap(),
)

class SettingsStore(private val context: Context) {
    private val key = stringPreferencesKey("app")
    private val json = Json { ignoreUnknownKeys = true }

    private fun decode(p: Preferences): AppSettings =
        p[key]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() } ?: AppSettings()

    val flow: Flow<AppSettings> = context.store.data.map(::decode)

    suspend fun update(change: (AppSettings) -> AppSettings) {
        context.store.edit { it[key] = json.encodeToString(AppSettings.serializer(), change(decode(it))) }
    }
}
