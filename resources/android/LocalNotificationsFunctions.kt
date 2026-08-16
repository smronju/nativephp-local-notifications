package com.smronju.plugins.nativephp_local_notifications

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import com.nativephp.mobile.bridge.BridgeError
import com.nativephp.mobile.bridge.BridgeFunction
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val CHANNEL_ID = "local_notifications"
private const val EXTRA_ID = "id"
private const val EXTRA_TITLE = "title"
private const val EXTRA_BODY = "body"
private const val EXTRA_REPEAT_DAILY = "repeat_daily"
private const val EXTRA_HOUR = "hour"
private const val EXTRA_MINUTE = "minute"

/**
 * Creates the notification channel notifications are posted under.
 *
 * Called once at app startup (declared as this plugin's `android.init_function`) —
 * `createNotificationChannel` is idempotent, so re-running it on every launch is safe
 * and is how Android expects channel setup to happen, rather than lazily the first
 * time a notification fires.
 */
fun initializeNotificationChannel(context: Context) {
    val channel = NotificationChannel(
        CHANNEL_ID,
        "Reminders",
        NotificationManager.IMPORTANCE_HIGH
    )

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)
}

private fun parseLocalDateTime(value: String): Long? {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    formatter.isLenient = false

    return try {
        formatter.parse(value)?.time
    } catch (e: ParseException) {
        null
    }
}

/**
 * The next wall-clock moment `hour:minute` occurs — today if that hasn't passed yet,
 * tomorrow otherwise. Advancing by a calendar day (not +24h in millis) keeps this
 * correct across a DST transition, where a day is 23 or 25 real hours.
 */
private fun nextDailyOccurrence(hour: Int, minute: Int): Long {
    val calendar = Calendar.getInstance()
    calendar.set(Calendar.HOUR_OF_DAY, hour)
    calendar.set(Calendar.MINUTE, minute)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)

    if (calendar.timeInMillis <= System.currentTimeMillis()) {
        calendar.add(Calendar.DAY_OF_MONTH, 1)
    }

    return calendar.timeInMillis
}

/**
 * Schedules the alarm that fires [LocalNotificationReceiver]. Shared by [Schedule]
 * and daily reminders — both a one-off `Schedule` call and a `ScheduleDaily` call (or
 * the receiver rescheduling itself after firing) end up here.
 */
private fun scheduleAlarm(
    context: Context,
    id: String,
    title: String,
    body: String,
    triggerAtMillis: Long,
    repeatDaily: Boolean,
    hour: Int = 0,
    minute: Int = 0
) {
    val intent = Intent(context, LocalNotificationReceiver::class.java).apply {
        putExtra(EXTRA_ID, id)
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_BODY, body)
        putExtra(EXTRA_REPEAT_DAILY, repeatDaily)
        if (repeatDaily) {
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
    }
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        id.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // SCHEDULE_EXACT_ALARM is declared, but on API 33+ the user must still
    // grant it via the "Alarms & reminders" system setting — there is no
    // runtime dialog for it. Fall back to an inexact alarm rather than crash
    // with a SecurityException when it hasn't been granted; a reminder that
    // fires within a short window of the target time is still useful.
    val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        alarmManager.canScheduleExactAlarms()

    if (canScheduleExact) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    } else {
        alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
}

/**
 * Namespace: "LocalNotifications.*"
 */
object LocalNotificationsFunctions {

    /**
     * Request permission to show notifications, if not already determined.
     *
     * Only meaningful on API 33+ (POST_NOTIFICATIONS is a runtime permission there;
     * below it, notifications need no runtime grant). Fire-and-forget — there is no
     * result to act on, since the OS handles showing (or silently suppressing)
     * notifications either way.
     */
    class RequestPermission(private val activity: FragmentActivity) : BridgeFunction {
        override fun execute(parameters: Map<String, Any>): Map<String, Any> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Fragment transactions and ActivityResultLauncher.launch() both
                // assert they're on the fragment host's main thread — bridge
                // functions run off it. See the contacts-picker plugin's identical
                // fix for the "Must be called from main thread of fragment host"
                // crash this throws without the hop.
                activity.runOnUiThread {
                    NotificationPermissionCoordinator.install(activity).request()
                }
            }

            return mapOf("success" to true)
        }
    }

    /**
     * Schedule a one-off notification for an exact local date and time.
     *
     * Parameters:
     *   - id: string — stable identifier; scheduling again with the same id replaces it
     *   - title: string
     *   - body: string
     *   - at: string — "yyyy-MM-dd HH:mm:ss", local wall-clock time (no timezone)
     */
    class Schedule(private val context: Context) : BridgeFunction {
        override fun execute(parameters: Map<String, Any>): Map<String, Any> {
            val id = parameters["id"] as? String
                ?: throw BridgeError.InvalidParameters("id is required")
            val title = parameters["title"] as? String
                ?: throw BridgeError.InvalidParameters("title is required")
            val body = parameters["body"] as? String
                ?: throw BridgeError.InvalidParameters("body is required")
            val at = parameters["at"] as? String
                ?: throw BridgeError.InvalidParameters("at is required")

            val triggerAtMillis = parseLocalDateTime(at)
                ?: throw BridgeError.InvalidParameters("at must be a valid \"yyyy-MM-dd HH:mm:ss\" date")

            scheduleAlarm(context, id, title, body, triggerAtMillis, repeatDaily = false)

            return mapOf("success" to true)
        }
    }

    /**
     * Schedule a notification that repeats every day at the same local time,
     * forever, until [Cancel]led — the notification fires even if the app has
     * never been reopened since scheduling.
     *
     * Parameters:
     *   - id: string — stable identifier; scheduling again with the same id replaces it
     *   - title: string
     *   - body: string — necessarily static: nothing re-evaluates it at fire time,
     *     since the app process is not involved in a daily repeat firing
     *   - hour: int (0-23), minute: int (0-59) — local wall-clock time
     */
    class ScheduleDaily(private val context: Context) : BridgeFunction {
        override fun execute(parameters: Map<String, Any>): Map<String, Any> {
            val id = parameters["id"] as? String
                ?: throw BridgeError.InvalidParameters("id is required")
            val title = parameters["title"] as? String
                ?: throw BridgeError.InvalidParameters("title is required")
            val body = parameters["body"] as? String
                ?: throw BridgeError.InvalidParameters("body is required")
            val hour = (parameters["hour"] as? Number)?.toInt()
                ?: throw BridgeError.InvalidParameters("hour is required")
            val minute = (parameters["minute"] as? Number)?.toInt()
                ?: throw BridgeError.InvalidParameters("minute is required")

            if (hour !in 0..23 || minute !in 0..59) {
                throw BridgeError.InvalidParameters("hour must be 0-23 and minute must be 0-59")
            }

            scheduleAlarm(context, id, title, body, nextDailyOccurrence(hour, minute), repeatDaily = true, hour, minute)

            return mapOf("success" to true)
        }
    }

    /**
     * Cancel a previously scheduled notification — one-off or daily. A no-op if
     * `id` has nothing scheduled.
     */
    class Cancel(private val context: Context) : BridgeFunction {
        override fun execute(parameters: Map<String, Any>): Map<String, Any> {
            val id = parameters["id"] as? String
                ?: throw BridgeError.InvalidParameters("id is required")

            val intent = Intent(context, LocalNotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )

            if (pendingIntent != null) {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(id.hashCode())

            return mapOf("success" to true)
        }
    }
}

/**
 * Headless Fragment hosting the notification-permission launcher.
 *
 * `registerForActivityResult` must run before its owner reaches STARTED, which rules
 * out registering inside [LocalNotificationsFunctions.RequestPermission.execute] —
 * that runs long after the app has started. Installing a dedicated Fragment that
 * registers the launcher in its own initializer, the same way NativePHP's core
 * `NativeActionCoordinator` hosts its file picker, sidesteps that.
 */
class NotificationPermissionCoordinator : Fragment() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* fire-and-forget */ }

    fun request() {
        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    companion object {
        private const val TAG = "NotificationPermissionCoordinator"

        fun install(activity: FragmentActivity): NotificationPermissionCoordinator =
            activity.supportFragmentManager.findFragmentByTag(TAG) as? NotificationPermissionCoordinator
                ?: NotificationPermissionCoordinator().also {
                    activity.supportFragmentManager.beginTransaction()
                        .add(it, TAG)
                        .commitNowAllowingStateLoss()
                }
    }
}

/**
 * Fires when a scheduled alarm goes off — including after the app process has been
 * killed, since `AlarmManager` wakes the app via this receiver rather than requiring
 * it to already be running. Builds and shows the notification directly; no PHP
 * involvement needed for a plain reminder.
 *
 * When the firing alarm was a daily reminder, this is also what keeps it repeating:
 * Android has no built-in daily-repeating exact alarm, so the receiver reschedules
 * tomorrow's occurrence itself every time it fires.
 */
class LocalNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                id.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .apply { contentIntent?.let { setContentIntent(it) } }
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(id.hashCode(), notification)

        if (intent.getBooleanExtra(EXTRA_REPEAT_DAILY, false)) {
            val hour = intent.getIntExtra(EXTRA_HOUR, 9)
            val minute = intent.getIntExtra(EXTRA_MINUTE, 0)
            scheduleAlarm(context, id, title, body, nextDailyOccurrence(hour, minute), repeatDaily = true, hour, minute)
        }
    }
}
