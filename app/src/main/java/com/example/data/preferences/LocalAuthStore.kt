package com.example.data.preferences

import com.example.BuildConfig
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.config.EconomyRulesConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.localAuthDataStore: DataStore<Preferences> by preferencesDataStore(
  name = if (BuildConfig.QR_FRIENDS_STAGING) "qr_cash_staging_auth_prefs" else "qr_cash_local_auth_prefs",
  corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class LocalAuthSession(
  val activeAccountId: String? = null,
  val isSessionUnlocked: Boolean = false,
  val lastActiveEpochMs: Long = 0L,
  val failedAttempts: Int = 0,
  val lockoutUntilEpochMs: Long = 0L,
  val autoLockMinutes: Int = 5,
  val biometricEnabled: Boolean = false,
) {
  val hasActiveAccount: Boolean
    get() = !activeAccountId.isNullOrBlank()

  val isReadyAndUnlocked: Boolean
    get() = hasActiveAccount && isSessionUnlocked

  fun remainingLockoutSeconds(nowMs: Long = System.currentTimeMillis()): Long {
    if (lockoutUntilEpochMs <= nowMs) return 0L
    return ((lockoutUntilEpochMs - nowMs + 999L) / 1000L).coerceAtLeast(0L)
  }
}

class LocalAuthStore(
  private val context: Context,
) {
  private object Keys {
    val ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_account_id")
    val IS_UNLOCKED = booleanPreferencesKey("is_session_unlocked")
    val LAST_ACTIVE_EPOCH_MS = longPreferencesKey("last_active_epoch_ms")
    val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
    val LOCKOUT_UNTIL_EPOCH_MS = longPreferencesKey("lockout_until_epoch_ms")
    val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
    val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
  }

  val sessionFlow: Flow<LocalAuthSession> = context.localAuthDataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      LocalAuthSession(
        activeAccountId = prefs[Keys.ACTIVE_ACCOUNT_ID],
        isSessionUnlocked = prefs[Keys.IS_UNLOCKED] ?: false,
        lastActiveEpochMs = prefs[Keys.LAST_ACTIVE_EPOCH_MS] ?: 0L,
        failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
        lockoutUntilEpochMs = prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] ?: 0L,
        autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
        biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
      )
    }

  suspend fun currentSession(): LocalAuthSession = sessionFlow.first()

  suspend fun setAuthenticatedSession(accountId: String, nowMs: Long = System.currentTimeMillis()) {
    context.localAuthDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_ACCOUNT_ID] = accountId
      prefs[Keys.IS_UNLOCKED] = true
      prefs[Keys.LAST_ACTIVE_EPOCH_MS] = nowMs
      prefs[Keys.FAILED_ATTEMPTS] = 0
      prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = 0L
    }
  }

  suspend fun unlockSession(nowMs: Long = System.currentTimeMillis()) {
    context.localAuthDataStore.edit { prefs ->
      prefs[Keys.IS_UNLOCKED] = true
      prefs[Keys.LAST_ACTIVE_EPOCH_MS] = nowMs
      prefs[Keys.FAILED_ATTEMPTS] = 0
      prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = 0L
    }
  }

  suspend fun lockSession() {
    context.localAuthDataStore.edit { prefs ->
      prefs[Keys.IS_UNLOCKED] = false
    }
  }

  suspend fun signOut() {
    context.localAuthDataStore.edit { prefs ->
      prefs.remove(Keys.ACTIVE_ACCOUNT_ID)
      prefs[Keys.IS_UNLOCKED] = false
      prefs[Keys.LAST_ACTIVE_EPOCH_MS] = 0L
      prefs[Keys.FAILED_ATTEMPTS] = 0
      prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = 0L
    }
  }

  suspend fun touchActivity(nowMs: Long = System.currentTimeMillis()) {
    context.localAuthDataStore.edit { prefs ->
      if (!prefs[Keys.ACTIVE_ACCOUNT_ID].isNullOrBlank() && (prefs[Keys.IS_UNLOCKED] == true)) {
        prefs[Keys.LAST_ACTIVE_EPOCH_MS] = nowMs
      }
    }
  }

  suspend fun checkAndApplyAutoLock(nowMs: Long = System.currentTimeMillis()): Boolean {
    var didLock = false
    context.localAuthDataStore.edit { prefs ->
      val hasAccount = !prefs[Keys.ACTIVE_ACCOUNT_ID].isNullOrBlank()
      val unlocked = prefs[Keys.IS_UNLOCKED] ?: false
      val timeoutMin = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5
      val lastActive = prefs[Keys.LAST_ACTIVE_EPOCH_MS] ?: 0L
      if (hasAccount && unlocked && timeoutMin > 0 && lastActive > 0L) {
        val elapsedMs = nowMs - lastActive
        if (elapsedMs >= timeoutMin * 60_000L) {
          prefs[Keys.IS_UNLOCKED] = false
          didLock = true
        }
      }
    }
    return didLock
  }

  suspend fun recordFailedAttempt(nowMs: Long = System.currentTimeMillis()): LocalAuthSession {
    var updated = LocalAuthSession()
    context.localAuthDataStore.edit { prefs ->
      val attempts = (prefs[Keys.FAILED_ATTEMPTS] ?: 0) + 1
      val lockoutUntil = if (attempts >= EconomyRulesConfig.AUTH_MAX_FAILED_ATTEMPTS) {
        nowMs + EconomyRulesConfig.AUTH_LOCKOUT_SECONDS * 1000L
      } else {
        0L
      }
      prefs[Keys.FAILED_ATTEMPTS] = attempts
      prefs[Keys.LOCKOUT_UNTIL_EPOCH_MS] = lockoutUntil
      updated = LocalAuthSession(
        activeAccountId = prefs[Keys.ACTIVE_ACCOUNT_ID],
        isSessionUnlocked = prefs[Keys.IS_UNLOCKED] ?: false,
        lastActiveEpochMs = prefs[Keys.LAST_ACTIVE_EPOCH_MS] ?: 0L,
        failedAttempts = attempts,
        lockoutUntilEpochMs = lockoutUntil,
        autoLockMinutes = prefs[Keys.AUTO_LOCK_MINUTES] ?: 5,
        biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
      )
    }
    return updated
  }

  suspend fun setAutoLockMinutes(minutes: Int) {
    val safeMinutes = if (minutes in EconomyRulesConfig.AUTO_LOCK_MINUTES_OPTIONS) minutes else 5
    context.localAuthDataStore.edit { prefs ->
      prefs[Keys.AUTO_LOCK_MINUTES] = safeMinutes
    }
  }

  suspend fun setBiometricEnabled(enabled: Boolean) {
    context.localAuthDataStore.edit { prefs ->
      prefs[Keys.BIOMETRIC_ENABLED] = enabled
    }
  }
}
