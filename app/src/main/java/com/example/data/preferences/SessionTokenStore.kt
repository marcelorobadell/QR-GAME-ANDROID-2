package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "qr_cash_session_prefs",
)

data class SessionSnapshot(
  val isAuthenticated: Boolean = false,
  val userUuid: String? = null,
  val bearerToken: String? = null,
  val userEmail: String? = null,
  val displayName: String? = null,
  val handle: String? = null,
  val accountDeletionRequested: Boolean = false,
)

class SessionTokenStore(private val context: Context) {

  private object Keys {
    val USER_UUID = stringPreferencesKey("user_uuid")
    val BEARER_TOKEN = stringPreferencesKey("bearer_token")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val DISPLAY_NAME = stringPreferencesKey("display_name")
    val HANDLE = stringPreferencesKey("handle")
    val ACCOUNT_DELETION_REQUESTED = booleanPreferencesKey("account_deletion_requested")
  }

  val sessionFlow: Flow<SessionSnapshot> = context.sessionDataStore.data.map { prefs ->
    val token = prefs[Keys.BEARER_TOKEN]
    SessionSnapshot(
      isAuthenticated = !token.isNullOrBlank(),
      userUuid = prefs[Keys.USER_UUID],
      bearerToken = token,
      userEmail = prefs[Keys.USER_EMAIL],
      displayName = prefs[Keys.DISPLAY_NAME],
      handle = prefs[Keys.HANDLE],
      accountDeletionRequested = prefs[Keys.ACCOUNT_DELETION_REQUESTED] ?: false,
    )
  }

  suspend fun currentBearerToken(): String? {
    return context.sessionDataStore.data.first()[Keys.BEARER_TOKEN]
  }

  suspend fun saveSession(
    userUuid: String,
    bearerToken: String,
    email: String? = null,
    displayName: String? = null,
  ) {
    context.sessionDataStore.edit {
      it[Keys.USER_UUID] = userUuid
      it[Keys.BEARER_TOKEN] = bearerToken
      if (!email.isNullOrBlank()) it[Keys.USER_EMAIL] = email.trim()
      if (!displayName.isNullOrBlank()) it[Keys.DISPLAY_NAME] = displayName.trim()
      it[Keys.ACCOUNT_DELETION_REQUESTED] = false
    }
  }

  suspend fun updateProfileIdentity(displayName: String, handle: String) {
    context.sessionDataStore.edit {
      it[Keys.DISPLAY_NAME] = displayName.trim()
      it[Keys.HANDLE] = handle.trim()
    }
  }

  suspend fun markAccountDeletionRequested() {
    context.sessionDataStore.edit {
      it[Keys.ACCOUNT_DELETION_REQUESTED] = true
    }
  }

  suspend fun clearSession() {
    context.sessionDataStore.edit {
      it.remove(Keys.USER_UUID)
      it.remove(Keys.BEARER_TOKEN)
      it.remove(Keys.USER_EMAIL)
    }
  }
}
