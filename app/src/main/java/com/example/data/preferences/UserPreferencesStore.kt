package com.example.data.preferences

import com.example.BuildConfig
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.qrCashDataStore: DataStore<Preferences> by preferencesDataStore(
  name = if (BuildConfig.QR_FRIENDS_STAGING) "qr_cash_staging_game_prefs" else "qr_cash_game_prefs",
  corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val onboardingCompleted: Boolean = false,
  val reducedMotion: Boolean = false,
  val hapticsEnabled: Boolean = true,
  val soundEffectsEnabled: Boolean = true,
  val umpConsentObtained: Boolean = false,
)

class UserPreferencesStore(private val context: Context) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
    val UMP_CONSENT_OBTAINED = booleanPreferencesKey("ump_consent_obtained")
  }

  val preferencesFlow: Flow<UserPreferences> = context.qrCashDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
      val themeMode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.DARK)
      UserPreferences(
        themeMode = themeMode,
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
        umpConsentObtained = prefs[Keys.UMP_CONSENT_OBTAINED] ?: false,
      )
    }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.qrCashDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.qrCashDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setReducedMotion(enabled: Boolean) {
    context.qrCashDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.qrCashDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setSoundEffectsEnabled(enabled: Boolean) {
    context.qrCashDataStore.edit { it[Keys.SOUND_EFFECTS] = enabled }
  }

  suspend fun setUmpConsentObtained(obtained: Boolean) {
    context.qrCashDataStore.edit { it[Keys.UMP_CONSENT_OBTAINED] = obtained }
  }
}
