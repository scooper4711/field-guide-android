package io.github.scooper4711.fieldguide

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.scooper4711.fieldguide.browser.RunProgress
import io.github.scooper4711.fieldguide.ui.placeText
import io.github.scooper4711.fieldguide.ui.titleText

/** The notification while books are read: which book, how far, and a button that stops it. It makes no sound. */
class ReadingNotification(private val context: Context) {
    init {
        val channel = NotificationChannel(
            CHANNEL, context.getString(R.string.reading_channel), NotificationManager.IMPORTANCE_LOW,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun of(progress: RunProgress?): Notification {
        val shown = progress ?: RunProgress()
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(shown.titleText(context.resources))
            .setContentText(shown.placeText(context.resources))
            .setProgress(shown.pages, shown.page, shown.pages == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(opening())
            .addAction(0, context.getString(R.string.cancel), canceling())
            .build()
    }

    private fun opening() = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun canceling() = PendingIntent.getService(
        context, 0, Intent(context, ReadingService::class.java).setAction(ReadingService.CANCEL),
        PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ID = 1
        private const val CHANNEL = "books"
    }
}
