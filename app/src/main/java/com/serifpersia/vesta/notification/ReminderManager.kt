package com.serifpersia.vesta.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.serifpersia.vesta.MainActivity
import com.serifpersia.vesta.data.local.AppDatabase
import com.serifpersia.vesta.data.local.entity.DoseStatus
import com.serifpersia.vesta.data.local.entity.Medication
import com.serifpersia.vesta.data.repository.MedicationsRepository
import kotlinx.coroutines.runBlocking
import java.util.Calendar

private const val MAX_RETRIES = 30
private const val RETRY_INTERVAL_MS = 10_000L

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val medicationId = intent.getLongExtra("medication_id", 0)
        val medicationName = intent.getStringExtra("medication_name") ?: "Medication"
        val dosage = intent.getStringExtra("dosage") ?: ""
        val scheduledTime = intent.getStringExtra("scheduled_time") ?: ""
        val action = intent.getStringExtra("action") ?: ""
        val retry = intent.getIntExtra("retry", -1)

        if (action == "TAKE" || action == "SKIP") {
            recordDoseAndDismiss(context, medicationId, action, scheduledTime)
            return
        }

        val doseTaken = runBlocking {
            try {
                val db = AppDatabase.getInstance(context)
                val cal = Calendar.getInstance()
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                val end = cal.timeInMillis
                val records = db.doseRecordDao().getRecordsForMedicationDay(medicationId, start, end)
                records.any { it.status == DoseStatus.TAKEN && it.scheduledTime == scheduledTime }
            } catch (_: Exception) { false }
        }

        if (doseTaken) return

        if (retry >= MAX_RETRIES) {
            recordDoseAndDismiss(context, medicationId, "MISSED", scheduledTime)
            return
        }

        showNotification(context, medicationId, medicationName, dosage, scheduledTime)

        val nextRetry = if (retry < 0) 1 else retry + 1
        scheduleFollowUp(context, medicationId, medicationName, dosage, scheduledTime, nextRetry)
    }

    private fun scheduleFollowUp(
        context: Context,
        medicationId: Long,
        medicationName: String,
        dosage: String,
        scheduledTime: String,
        retry: Int,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (medicationId * 1000 + 50000 + retry).toInt().let { if (it < 0) -it else it }

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("medication_id", medicationId)
            putExtra("medication_name", medicationName)
            putExtra("dosage", dosage)
            putExtra("scheduled_time", scheduledTime)
            putExtra("retry", retry)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val triggerAt = Calendar.getInstance().timeInMillis + RETRY_INTERVAL_MS

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun recordDoseAndDismiss(
        context: Context,
        medicationId: Long,
        action: String,
        scheduledTime: String,
    ) {
        runBlocking {
            try {
                val db = AppDatabase.getInstance(context)
                val repository = MedicationsRepository(db.medicationDao(), db.doseRecordDao())
                val status = when (action) {
                    "TAKE" -> DoseStatus.TAKEN
                    "SKIP" -> DoseStatus.SKIPPED
                    else -> DoseStatus.MISSED
                }
                repository.recordDose(medicationId, status, scheduledTime)
            } catch (_: Exception) { }
        }
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(medicationId.toInt())
    }

    private fun showNotification(
        context: Context,
        medicationId: Long,
        medicationName: String,
        dosage: String,
        scheduledTime: String,
    ) {
        val channelId = "vesta_reminders_v2"
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Medication Reminders", NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Reminders to take your medications"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("medication_id", medicationId)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context, medicationId.toInt(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val takeIntent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("medication_id", medicationId)
            putExtra("action", "TAKE")
            putExtra("scheduled_time", scheduledTime)
        }
        val takePendingIntent = PendingIntent.getBroadcast(
            context, medicationId.toInt() + 10000, takeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val skipIntent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("medication_id", medicationId)
            putExtra("action", "SKIP")
            putExtra("scheduled_time", scheduledTime)
        }
        val skipPendingIntent = PendingIntent.getBroadcast(
            context, medicationId.toInt() + 20000, skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Time to take $medicationName")
            .setContentText(if (dosage.isNotBlank()) dosage else "Tap to log your dose")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_input_add, "Take", takePendingIntent)
            .addAction(android.R.drawable.ic_delete, "Skip", skipPendingIntent)
            .setAutoCancel(false)
            .setOngoing(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            builder.setFullScreenIntent(openPendingIntent, true)
        }

        notificationManager.notify(medicationId.toInt(), builder.build())
    }
}

object ReminderManager {
    fun scheduleReminder(
        context: Context,
        medication: Medication,
        dosage: String,
        timeString: String,
    ) {
        val parts = timeString.split(":")
        if (parts.size != 2) return
        val hour = parts[0].toIntOrNull() ?: return
        val minute = parts[1].toIntOrNull() ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (medication.id * 100 + hour * 100 + minute).toInt().let { if (it < 0) -it else it }

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("medication_id", medication.id)
            putExtra("medication_name", medication.name)
            putExtra("dosage", dosage)
            putExtra("scheduled_time", timeString)
            putExtra("schedule_type", medication.scheduleType)
            putExtra("interval_days", medication.intervalDays)
            putExtra("days_of_week", medication.daysOfWeek)
            putExtra("created_at", medication.createdAt)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val nextDate = findNextDueDate(medication, hour, minute)
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nextDate
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
        }
    }

    private fun findNextDueDate(medication: Medication, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = Calendar.getInstance()

        when (medication.scheduleType) {
            "daily" -> return cal.timeInMillis

            "weekly" -> {
                val selectedDays = medication.daysOfWeek.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .sorted()
                if (selectedDays.isEmpty()) return cal.timeInMillis

                for (offset in 0..7) {
                    val checkCal = Calendar.getInstance().apply {
                        timeInMillis = now.timeInMillis
                        add(Calendar.DAY_OF_YEAR, offset)
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (offset == 0 && checkCal.before(now)) continue
                    val dayOfWeek = checkCal.get(Calendar.DAY_OF_WEEK)
                    if (selectedDays.contains(dayOfWeek)) {
                        return checkCal.timeInMillis
                    }
                }
                return cal.timeInMillis
            }

            "interval" -> {
                if (medication.intervalDays <= 1) return cal.timeInMillis

                val startCal = Calendar.getInstance().apply {
                    timeInMillis = medication.createdAt
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val todayCal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val daysSince = ((todayCal.timeInMillis - startCal.timeInMillis) / (1000L * 60 * 60 * 24)).toInt()
                if (daysSince < 0) return cal.timeInMillis

                val remainder = daysSince % medication.intervalDays
                if (remainder == 0 && !cal.before(now)) return cal.timeInMillis

                val daysToAdd = medication.intervalDays - remainder
                todayCal.add(Calendar.DAY_OF_YEAR, daysToAdd)
                todayCal.set(Calendar.HOUR_OF_DAY, hour)
                todayCal.set(Calendar.MINUTE, minute)
                todayCal.set(Calendar.SECOND, 0)
                todayCal.set(Calendar.MILLISECOND, 0)
                return todayCal.timeInMillis
            }

            else -> return cal.timeInMillis
        }
    }

    fun cancelReminder(context: Context, medicationId: Long, timeString: String) {
        val parts = timeString.split(":")
        if (parts.size != 2) return
        val hour = parts[0].toIntOrNull() ?: return
        val minute = parts[1].toIntOrNull() ?: return

        val requestCode = (medicationId * 100 + hour * 100 + minute).toInt().let { if (it < 0) -it else it }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
    }

    fun cancelFollowUps(context: Context, medicationId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (retry in 1..MAX_RETRIES) {
            val requestCode = (medicationId * 1000 + 50000 + retry).toInt().let { if (it < 0) -it else it }
            val intent = Intent(context, ReminderReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.cancel(pendingIntent)
        }
    }
}
