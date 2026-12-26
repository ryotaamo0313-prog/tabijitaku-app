package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.TravelDateUtils
import com.example.data.Trip

data class TripReminderPrefs(
    val threeDaysBefore: Boolean = false,
    val oneDayBefore: Boolean = false,
    val departureMorning: Boolean = false
)

object TravelReminderManager {
    private const val PREFS_NAME = "tabijitaku_reminders"

    fun loadPrefs(context: Context, tripId: String): TripReminderPrefs {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return TripReminderPrefs(
            threeDaysBefore = prefs.getBoolean("${tripId}_3d", false),
            oneDayBefore = prefs.getBoolean("${tripId}_1d", false),
            departureMorning = prefs.getBoolean("${tripId}_0d", false)
        )
    }

    fun updatePrefsAndSchedule(
        context: Context,
        trip: Trip,
        prefsState: TripReminderPrefs,
        unpackedCount: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("${trip.id}_3d", prefsState.threeDaysBefore)
            .putBoolean("${trip.id}_1d", prefsState.oneDayBefore)
            .putBoolean("${trip.id}_0d", prefsState.departureMorning)
            .apply()

        TravelReminderReceiver.ensureChannel(context)

        scheduleOrCancel(
            context = context,
            enabled = prefsState.threeDaysBefore,
            requestCode = requestCodeFor(trip.id, 3),
            targetIsoDate = TravelDateUtils.addDays(trip.startDate, -3),
            hour = 20,
            minute = 0,
            title = "【出発3日前】${trip.title}",
            body = "そろそろ荷造りを始めましょう！未準備の持ち物は現在${unpackedCount}件です。"
        )
        scheduleOrCancel(
            context = context,
            enabled = prefsState.oneDayBefore,
            requestCode = requestCodeFor(trip.id, 1),
            targetIsoDate = TravelDateUtils.addDays(trip.startDate, -1),
            hour = 20,
            minute = 0,
            title = "【明日は出発！】${trip.title}",
            body = "パスポート・充電器・予約番号など最終チェックを済ませましょう（未準備：${unpackedCount}件）。"
        )
        scheduleOrCancel(
            context = context,
            enabled = prefsState.departureMorning,
            requestCode = requestCodeFor(trip.id, 0),
            targetIsoDate = trip.startDate,
            hour = 7,
            minute = 30,
            title = "【本日出発】${trip.title} へいってらっしゃい！",
            body = "${trip.destination} への出発日です。忘れ物とタイムラインを確認しましょう。"
        )
    }

    fun sendTestNotification(context: Context, trip: Trip, unpackedCount: Int) {
        val body = if (unpackedCount > 0) {
            "「${trip.title}」の未準備アイテムはあと${unpackedCount}件です。出発前のチェックにリマインダーが動作します！"
        } else {
            "「${trip.title}」の持ち物は準備バッチリです！出発前リマインダーのテスト通知です。"
        }
        TravelReminderReceiver.showTravelNotification(
            context = context,
            notificationId = requestCodeFor(trip.id, 99),
            title = "旅じたく リマインダー確認",
            body = body
        )
    }

    private fun scheduleOrCancel(
        context: Context,
        enabled: Boolean,
        requestCode: Int,
        targetIsoDate: String,
        hour: Int,
        minute: Int,
        title: String,
        body: String
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TravelReminderReceiver::class.java).apply {
            putExtra(TravelReminderReceiver.EXTRA_TITLE, title)
            putExtra(TravelReminderReceiver.EXTRA_BODY, body)
            putExtra(TravelReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerAt = TravelDateUtils.toLocalTriggerMillis(targetIsoDate, hour, minute) ?: return
        if (triggerAt <= System.currentTimeMillis()) return

        // Use inexact setAndAllowWhileIdle so zero restricted exact-alarm permissions are needed.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun requestCodeFor(tripId: String, offsetDays: Int): Int =
        (tripId.hashCode() and 0x0FFFFFFF) xor (offsetDays * 7919)
}
