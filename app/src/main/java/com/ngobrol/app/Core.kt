package com.ngobrol.app

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID

fun todayKey(): String = LocalDate.now().toString()

fun streakOf(days: Set<String>): Int {
    var d = LocalDate.now()
    if (!days.contains(d.toString())) d = d.minusDays(1)
    var n = 0
    while (days.contains(d.toString())) {
        n++
        d = d.minusDays(1)
    }
    return n
}

/** Everything the app remembers, saved on the phone. */
class Prefs(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("ngobrol", Context.MODE_PRIVATE)
    private fun strSet(key: String): Set<String> = p.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    var lang: Lang
        get() = if (p.getString("lang", "en") == "it") Lang.IT else Lang.EN
        set(v) = p.edit().putString("lang", if (v == Lang.IT) "it" else "en").apply()
    var slow: Boolean
        get() = p.getBoolean("slow", false)
        set(v) = p.edit().putBoolean("slow", v).apply()
    var xp: Int
        get() = p.getInt("xp", 0)
        set(v) = p.edit().putInt("xp", v).apply()
    var days: Set<String>
        get() = strSet("days")
        set(v) = p.edit().putStringSet("days", v).apply()
    var done: Set<String>
        get() = strSet("done")
        set(v) = p.edit().putStringSet("done", v).apply()
    var learned: Set<String>
        get() = strSet("learned")
        set(v) = p.edit().putStringSet("learned", v).apply()
    var reminderOn: Boolean
        get() = p.getBoolean("remOn", true)
        set(v) = p.edit().putBoolean("remOn", v).apply()
    var reminderHour: Int
        get() = p.getInt("remH", 19)
        set(v) = p.edit().putInt("remH", v).apply()
    var askedNotif: Boolean
        get() = p.getBoolean("askedNotif", false)
        set(v) = p.edit().putBoolean("askedNotif", v).apply()
}

/** Observable app state for Compose, written through to Prefs. */
class AppState(ctx: Context) {
    private val appCtx = ctx.applicationContext
    val prefs = Prefs(appCtx)
    var lang by mutableStateOf(prefs.lang)
        private set
    var slow by mutableStateOf(prefs.slow)
        private set
    var days by mutableStateOf(prefs.days)
        private set
    var done by mutableStateOf(prefs.done)
        private set
    var learned by mutableStateOf(prefs.learned)
        private set
    var xp by mutableIntStateOf(prefs.xp)
        private set
    var reminderOn by mutableStateOf(prefs.reminderOn)
        private set
    var reminderHour by mutableIntStateOf(prefs.reminderHour)
        private set

    var bgVersion by mutableIntStateOf(0)
        private set
    fun backgroundChanged() { bgVersion++ }

    val s: Strings get() = Strings(lang)
    val streak: Int get() = streakOf(days)
    val doneToday: Boolean get() = days.contains(todayKey())
    val nextLesson: Lesson get() = LESSONS.firstOrNull { it.id !in done } ?: LESSONS.first()

    fun setLanguage(l: Lang) { lang = l; prefs.lang = l }
    fun toggleSlow() { slow = !slow; prefs.slow = slow }
    fun setLearned(id: String, on: Boolean) {
        learned = if (on) learned + id else learned - id
        prefs.learned = learned
    }
    fun finishLesson(id: String, correct: Int) {
        if (!doneToday) { days = days + todayKey(); prefs.days = days }
        done = done + id; prefs.done = done
        xp += 10 + correct; prefs.xp = xp
    }
    fun setReminder(on: Boolean, hour: Int) {
        reminderOn = on; reminderHour = hour
        prefs.reminderOn = on; prefs.reminderHour = hour
        Reminder.schedule(appCtx)
    }
}

/** Indonesian voice, using the phone's text-to-speech engine. */
class Speaker(ctx: Context) : TextToSpeech.OnInitListener {
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(ctx.applicationContext, this)
    var ready = false
        private set
    var hasIndonesian = true
        private set

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { hasIndonesian = false; return }
        val r = tts.setLanguage(Locale.forLanguageTag("id-ID"))
        hasIndonesian = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
        ready = true
    }

    fun say(text: String, slow: Boolean, onDone: (() -> Unit)? = null) {
        if (!ready) { onDone?.invoke(); return }
        tts.setSpeechRate(if (slow) 0.6f else 0.95f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { if (onDone != null) main.post { onDone() } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { if (onDone != null) main.post { onDone() } }
        })
        tts.speak(text.replace("…", ","), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() { if (ready) tts.stop() }
    fun shutdown() { tts.shutdown() }
}

/** The daily reminder: an alarm each evening that only notifies if today's lesson isn't done. */
object Reminder {
    const val CHANNEL = "daily_lesson"

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(ctx: Context) {
        val prefs = Prefs(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(ctx)
        am.cancel(pi)
        if (!prefs.reminderOn) return
        val now = ZonedDateTime.now()
        var t = now.withHour(prefs.reminderHour).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusDays(1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, pi)
    }

    fun createChannel(ctx: Context, s: Strings) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, s["notifCh"], NotificationManager.IMPORTANCE_DEFAULT))
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val prefs = Prefs(ctx)
        val days = prefs.days
        if (days.contains(todayKey()) || !prefs.reminderOn) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val s = Strings(prefs.lang)
        Reminder.createChannel(ctx, s)
        val phrase = ALL_PHRASES[LocalDate.now().dayOfYear % ALL_PHRASES.size]
        val streak = streakOf(days)
        val body = if (streak > 0) s["notifB"].format(streak, phrase.id, phrase.tr(prefs.lang))
        else s["notifB0"].format(phrase.id, phrase.tr(prefs.lang))
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, Reminder.CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(s["notifT"])
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(1, n)
    }
}

/** Alarms are cleared when the phone restarts: set the reminder again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminder.schedule(ctx)
    }
}
