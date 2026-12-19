package com.example.data.local

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.MainActivity
import com.example.di.AppContainer
import com.example.domain.model.ReceiptStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class FiscalReviewWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val ownerHint = inputData.getString("owner")
    val receiptId = inputData.getString("receipt") ?: return Result.failure()
    val services = container(applicationContext)
    val dao = services.database.receiptDao()
    val receipt = (if (ownerHint == null) dao.pendingById(receiptId) else dao.findSubmission(ownerHint, receiptId))
      ?: return Result.success()
    val owner = receipt.accountId
    val text = when {
      inputData.getBoolean("repeat", false) -> "Nota negada. Esta nota já foi enviada."
      receipt.statusName == ReceiptStatus.VALIDATED.name -> "Nota creditada. Confira sua carteira."
      receipt.statusName == ReceiptStatus.REJECTED.name -> "Nota negada. Esta nota já foi utilizada."
      else -> {
        val repo = services.ecosystemRepository
        when (repo.processQueued(receipt)) {
          is FiscalScanOutcome.Accepted -> "Nota creditada. Confira sua carteira."
          is FiscalScanOutcome.Duplicate -> if (dao.findSubmission(owner, receiptId)?.statusName == ReceiptStatus.VALIDATED.name)
            "Nota creditada. Confira sua carteira." else "Nota negada. Esta nota já foi utilizada."
          is FiscalScanOutcome.Invalid -> return Result.retry()
          is FiscalScanOutcome.Pending -> return Result.retry()
        }
      }
    }
    val context = applicationContext
    if (services.localAuthStore.currentSession().activeAccountId != owner) return Result.success()
    val manager = context.getSystemService(NotificationManager::class.java) ?: return Result.success()
    if (Build.VERSION.SDK_INT >= 26)
      manager.createNotificationChannel(NotificationChannel("fiscal", "Análise de notas", NotificationManager.IMPORTANCE_DEFAULT))
    if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
      val open = Intent(context, MainActivity::class.java).setAction("com.example.OPEN_RECEIPTS")
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      val link = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      manager.notify(if (inputData.getBoolean("repeat", false)) id.toString() else receiptId, 1, NotificationCompat.Builder(context, "fiscal")
        .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Análise da nota fiscal")
        .setContentText(text).setContentIntent(link).setOnlyAlertOnce(true).setAutoCancel(true).build())
    }
    return Result.success()
  }

  companion object {
    private var services: AppContainer? = null
    @Synchronized private fun container(context: Context): AppContainer =
      services ?: AppContainer(context.applicationContext).also { services = it }

    suspend fun schedule(context: Context, row: LocalReceiptEntity, repeat: Boolean) = withContext(Dispatchers.IO) {
      val request = OneTimeWorkRequestBuilder<FiscalReviewWorker>()
        .setInitialDelay(Random.nextLong(60, 301), TimeUnit.SECONDS)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 60, TimeUnit.SECONDS)
        .setInputData(workDataOf("owner" to row.accountId, "receipt" to row.id, "repeat" to repeat)).build()
      val work = WorkManager.getInstance(context)
      if (repeat) work.enqueue(request).result.get()
      else work.enqueueUniqueWork("fiscal-" + row.id, ExistingWorkPolicy.KEEP, request).result.get()
      Unit
    }
  }
}
