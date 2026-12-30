package io.github.scooper4711.fieldguide

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import io.github.scooper4711.fieldguide.browser.RunProgress
import io.github.scooper4711.fieldguide.browser.Sourcebooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the app alive while it reads books, and says so in a notification. It reads nothing itself: the reading has a
 * thread of its own, so a service that Android refuses or stops takes no book along.
 */
class ReadingService : Service(), CoroutineScope by MainScope() {
    private val books: Sourcebooks by lazy { (application as FieldGuideApplication).sourcebooks }
    private val notifications by lazy { ReadingNotification(this) }
    private var watching: Job? = null

    /** Keeps the processor going with the screen off, which the service alone doesn't. */
    private val awake by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FieldGuide:books").apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always, and before anything else: Android ends an app whose service starts without it. The books may be
        // done by now, when there was nothing to read.
        if (!comeForward(notifications.of(books.state.value.progress))) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action == CANCEL) books.cancel()
        watching?.cancel()
        watching = launch { watch(startId) }
        // One that Android brought back later would have nothing to show.
        return START_NOT_STICKY
    }

    /** Android's time for a service that reads files is up. It gives a few seconds, so nothing is waited for. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        books.cancel()
        stopSelf()
    }

    override fun onDestroy() {
        if (awake.isHeld) awake.release()
        cancel()
    }

    private fun comeForward(notification: Notification): Boolean = try {
        ServiceCompat.startForeground(
            this, ReadingNotification.ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        true
    } catch (_: IllegalStateException) {
        // Android 12 and later say so when the app isn't on screen.
        false
    }

    /** Shows how far the reading is until nothing is read. A start that came since keeps the service. */
    private suspend fun watch(startId: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        books.state.map { it.progress }.distinctUntilChanged().conflate().collect { progress ->
            if (progress == null) {
                stopSelf(startId)
            } else {
                // The time starts anew: a reading that hangs doesn't empty the battery.
                awake.acquire(AWAKE_MILLIS)
                manager.notify(ReadingNotification.ID, notifications.of(progress))
            }
            delay(BETWEEN_NOTES)
        }
    }

    companion object {
        /** Stops the reading: the notification's button. */
        const val CANCEL = "io.github.scooper4711.fieldguide.CANCEL_READING"

        /** Android drops notifications that come faster than a few a second. */
        private const val BETWEEN_NOTES = 500L

        /** Longer than the rules may take for one book, which tell nothing on their way. */
        private const val AWAKE_MILLIS = 15 * 60_000L

        /** Whether Android lets the service start. Android 12 and later refuse while the app isn't on screen. */
        fun start(context: Context): Boolean = try {
            context.startForegroundService(Intent(context, ReadingService::class.java))
            true
        } catch (_: IllegalStateException) {
            false
        }
    }
}
