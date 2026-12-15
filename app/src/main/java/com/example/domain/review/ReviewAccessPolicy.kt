package com.example.domain.review

/**
 * Credentials for a local, explicitly isolated demonstration session.
 * These values are intentionally public and must never authorize access
 * to a real user's data or act as a server-side credential.
 */
object ReviewAccessPolicy {
  const val USERNAME = "play.review"
  const val PASSWORD = "ReviewDemo2026!"
  const val ACCOUNT_ID_PREFIX = "review-"

  fun matches(username: String, password: String): Boolean =
    username.trim().equals(USERNAME, ignoreCase = true) && password == PASSWORD

  fun isReviewAccount(accountId: String): Boolean =
    accountId.startsWith(ACCOUNT_ID_PREFIX)
}
