package com.example.data.local

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ReceiptPushService : FirebaseMessagingService() {
  override fun onMessageReceived(message: RemoteMessage) {
    val claim = message.data["claim_id"] ?: return
    if (!Regex("rcp-[a-f0-9-]{36}").matches(claim)) return
    // Only wake the authenticated reconciliation. The message cannot set a result or amount.
    val work = OneTimeWorkRequestBuilder<FiscalReviewWorker>().setInputData(workDataOf("receipt" to claim)).build()
    WorkManager.getInstance(this).enqueueUniqueWork("push-$claim", ExistingWorkPolicy.KEEP, work)
  }
}
