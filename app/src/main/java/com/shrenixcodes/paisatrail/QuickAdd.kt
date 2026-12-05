package com.shrenixcodes.paisatrail

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

private fun addIntent(context: Context, action: String) =
    Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun addPending(context: Context, action: String, code: Int) =
    PendingIntent.getActivity(context, code, addIntent(context, action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

/** Quick Settings tile: pull down the shade, tap, and the add sheet opens. */
class QuickAddTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::open) else open()
    }

    // The Intent overload is the only one before Android 14.
    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun open() {
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(addPending(this, MainActivity.ACTION_ADD, 10))
        else startActivityAndCollapse(addIntent(this, MainActivity.ACTION_ADD))
    }
}

private const val QUICK_CHANNEL = "quick_add"
private const val QUICK_ID = 1

/** A quiet, pinned notification with "+ Expense" and "+ Income". False if notifications aren't allowed. */
@SuppressLint("MissingPermission") // checked just below
fun showQuickAdd(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return false
    val manager = NotificationManagerCompat.from(context)
    manager.createNotificationChannel(
        NotificationChannelCompat.Builder(QUICK_CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW).setName("Quick add").build(),
    )
    val notification = NotificationCompat.Builder(context, QUICK_CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("Paisa Trail")
        .setContentText("Log a payment in two taps")
        .setContentIntent(addPending(context, MainActivity.ACTION_ADD, 11))
        .addAction(0, "+ Expense", addPending(context, MainActivity.ACTION_ADD, 12))
        .addAction(0, "+ Income", addPending(context, MainActivity.ACTION_ADD_INCOME, 13))
        .setOngoing(true)
        .setSilent(true)
        .setShowWhen(false)
        .build()
    return try { manager.notify(QUICK_ID, notification); true } catch (_: SecurityException) { false }
}

fun hideQuickAdd(context: Context) = NotificationManagerCompat.from(context).cancel(QUICK_ID)
