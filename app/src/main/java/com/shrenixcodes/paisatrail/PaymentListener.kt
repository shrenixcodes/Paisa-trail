package com.shrenixcodes.paisatrail

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Opt-in (the user grants notification access): watches payment notifications from UPI apps and
 * bank SMS, and offers each one as a tap-to-add notification. Nothing is saved without the user,
 * and the text never leaves the phone.
 */
class PaymentListener : NotificationListenerService() {
    private val recent = ArrayDeque<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = n.extras
        val text = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT),
        ).joinToString(" ")
        if (!looksLikeTransaction(text)) return
        val paise = findAmount(text) ?: return
        // Apps often re-post the same notification; offer each payment once.
        val key = "${sbn.packageName}|$paise|${text.hashCode()}"
        if (key in recent) return
        recent.addLast(key)
        if (recent.size > 20) recent.removeFirst()
        offerToAdd(this, text, paise, looksLikeIncome(text))
    }
}

private const val CHANNEL = "detected_payments"

@SuppressLint("MissingPermission") // checked just below
private fun offerToAdd(context: Context, text: String, paise: Long, income: Boolean) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = NotificationManagerCompat.from(context)
    manager.createNotificationChannel(
        NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName("Detected payments")
            .setDescription("Payments found in other apps' notifications, ready to add")
            .build(),
    )
    val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
    val open = Intent(context, MainActivity::class.java)
        .setAction(MainActivity.ACTION_CAPTURE)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val tap = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val notification = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("${formatPaise(paise)} ${if (income) "received" else "spent"} — add it?")
        .setContentText("Tap to save it in Paisa Trail")
        .setContentIntent(tap)
        .setAutoCancel(true)
        .build()
    try { manager.notify(id, notification) } catch (_: SecurityException) {} // access revoked in between
}
