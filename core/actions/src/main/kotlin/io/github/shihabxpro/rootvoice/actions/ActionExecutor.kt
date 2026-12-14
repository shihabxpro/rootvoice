package io.github.shihabxpro.rootvoice.actions

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import io.github.shihabxpro.rootvoice.root.RootShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * Runs the actions the model asks for. Every branch returns a receipt the UI
 * shows verbatim; undo is offered only where the old state can be restored.
 */
class ActionExecutor(
    private val context: Context,
    private val root: RootShell,
    private val globalActions: () -> GlobalActions? = { null },
) {

    @Volatile
    private var torchOn = false

    @Volatile
    private var torchCameraId: String? = null

    suspend fun execute(action: AssistantAction): ActionResult = try {
        when (action.name) {
            "open_app" -> openApp(action.string("query").orEmpty())
            "back" -> global(GlobalTarget.BACK)
            "home" -> global(GlobalTarget.HOME)
            "recents" -> global(GlobalTarget.RECENTS)
            "notifications" -> global(GlobalTarget.NOTIFICATIONS)
            "quick_settings" -> global(GlobalTarget.QUICK_SETTINGS)
            "alarm" -> alarm(action)
            "timer" -> timer(action)
            "torch" -> torch(action.bool("on") ?: true)
            "volume" -> volume(action)
            "media" -> media(action.string("command").orEmpty())
            "call" -> call(action.string("number").orEmpty())
            "open_url" -> openUrl(action.string("url").orEmpty())
            "settings_page" -> settingsPage(action.string("page").orEmpty())
            "type_text" -> typeText(action.string("text").orEmpty())
            "shell" -> runShell(action.string("command").orEmpty())
            else -> ActionResult(false, "“${action.name}” কাজটা এখনো পারি না")
        }
    } catch (t: Throwable) {
        ActionResult(false, "কাজটা করা গেল না", detail = t.message ?: t.javaClass.simpleName)
    }

    suspend fun runShell(command: String): ActionResult {
        if (command.isBlank()) return ActionResult(false, "কমান্ডটা খালি")
        val result = withContext(Dispatchers.IO) { root.exec(command) }
        return ActionResult(
            ok = result.isSuccess,
            receipt = if (result.isSuccess) "কমান্ড চলেছে" else "কমান্ড চলেনি (${result.exitCode})",
            detail = result.displayOutput().take(1_500),
            mono = true,
        )
    }

    // ---------------------------------------------------------------- apps

    private fun openApp(query: String): ActionResult {
        if (query.isBlank()) return ActionResult(false, "কোন অ্যাপ খুলব, নামটা বলো")

        val pm = context.packageManager
        val cleaned = query.lowercase().trim()
        if ("সেটিংস" in cleaned || cleaned == "settings") {
            return launchIntent(
                Intent(Settings.ACTION_SETTINGS),
                receipt = "সেটিংস খুলেছি",
            )
        }

        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
        val wanted = normalize(query)
        val english = englishName(query)?.let(::normalize)

        fun label(info: android.content.pm.ResolveInfo): String =
            normalize(info.loadLabel(pm).toString())

        fun packageName(info: android.content.pm.ResolveInfo): String =
            normalize(info.activityInfo.packageName)

        val resolved = apps.firstOrNull { label(it) == wanted || (english != null && label(it) == english) }
            ?: apps.firstOrNull {
                val l = label(it)
                l.contains(wanted) || (english != null && l.contains(english))
            }
            ?: apps.firstOrNull {
                val p = packageName(it)
                p.contains(wanted) || (english != null && p.contains(english))
            }

        if (resolved == null) {
            return ActionResult(
                false,
                "“$query” নামে কোনো অ্যাপ পাইনি",
                detail = "নামটা একটু অন্যভাবে বলো, যেমন “ইউটিউব” বা “ক্যামেরা”।",
            )
        }

        val info = resolved.activityInfo
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(info.packageName, info.name))
        val display = resolved.loadLabel(pm).toString()
        return launchIntent(
            intent,
            receipt = "খুলেছি: $display",
            undoLabel = "হোমে ফিরাও",
            undo = { global(GlobalTarget.HOME) },
        )
    }

    private fun launchIntent(
        intent: Intent,
        receipt: String,
        undoLabel: String? = null,
        undo: (suspend () -> Unit)? = null,
    ): ActionResult {
        val ok = try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (t: ActivityNotFoundException) {
            false
        } catch (t: SecurityException) {
            false
        }
        return if (ok) {
            ActionResult(true, receipt, undoLabel = undoLabel, undo = undo)
        } else {
            ActionResult(
                false,
                "অ্যাপটা খুলতে পারলাম না",
                detail = "লক্ষ্য অ্যাপটি ইনস্টল আছে কি না দেখো, অথবা সেটিংসে “অন্য অ্যাপের উপরে দেখাও” অনুমতি দাও।",
            )
        }
    }

    // ------------------------------------------------------------- system

    private suspend fun global(target: GlobalTarget): ActionResult {
        val bridge = globalActions()
        if (bridge != null && bridge.perform(target)) {
            return ActionResult(true, receiptFor(target))
        }

        val command = when (target) {
            GlobalTarget.BACK -> "input keyevent 4"
            GlobalTarget.HOME -> "input keyevent 3"
            GlobalTarget.RECENTS -> "input keyevent 187"
            GlobalTarget.NOTIFICATIONS -> "cmd statusbar expand-notifications"
            GlobalTarget.QUICK_SETTINGS -> "cmd statusbar expand-settings"
        }
        val result = withContext(Dispatchers.IO) { root.exec(command) }
        return if (result.isSuccess) {
            ActionResult(true, receiptFor(target))
        } else {
            ActionResult(
                false,
                "এই কাজটার জন্য অ্যাক্সেসিবিলিটি অনুমতি দরকার",
                detail = "সেটিংস → অনুমতি → অ্যাক্সেসিবিলিটি চালু করো, অথবা রুট দাও।",
            )
        }
    }

    private fun receiptFor(target: GlobalTarget): String = when (target) {
        GlobalTarget.BACK -> "ব্যাক চাপলাম"
        GlobalTarget.HOME -> "হোমে ফিরলাম"
        GlobalTarget.RECENTS -> "সাম্প্রতিক অ্যাপ খুললাম"
        GlobalTarget.NOTIFICATIONS -> "নোটিফিকেশন খুললাম"
        GlobalTarget.QUICK_SETTINGS -> "কুইক সেটিংস খুললাম"
    }

    private fun typeText(text: String): ActionResult {
        if (text.isBlank()) return ActionResult(false, "কী লিখব, সেটা বলো")
        val bridge = globalActions()
        val ok = bridge?.typeText(text) == true
        return if (ok) {
            ActionResult(true, "লিখে দিয়েছি", detail = text.take(200))
        } else {
            ActionResult(
                false,
                "লেখার ঘরটা পেলাম না",
                detail = "আগে যেখানে লিখতে হবে সেখানে ট্যাপ করো, তারপর আবার বলো।",
            )
        }
    }

    // -------------------------------------------------------------- clock

    private fun alarm(action: AssistantAction): ActionResult {
        val inMinutes = action.int("in_minutes")
        val (hour, minute) = if (inMinutes != null && inMinutes > 0) {
            val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, inMinutes) }
            cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
        } else {
            val h = action.int("hour") ?: return ActionResult(false, "কখন অ্যালার্ম দেব, সময়টা বলো")
            val m = (action.int("minute") ?: 0).coerceIn(0, 59)
            h.coerceIn(0, 23) to m
        }
        val label = action.string("label")
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            if (label != null) putExtra(AlarmClock.EXTRA_MESSAGE, label)
        }
        val time = "%02d:%02d".format(hour, minute)
        // No undo: deleting an alarm needs its id, which this intent never
        // returns, so offering "ফিরিয়ে দাও" here would be a lie.
        return launchIntent(
            intent,
            receipt = "অ্যালার্ম ${time}-এ দিয়েছি",
        )
    }

    private fun timer(action: AssistantAction): ActionResult {
        val seconds = action.int("minutes")?.let { it * 60 }
            ?: action.int("seconds")
            ?: return ActionResult(false, "কতক্ষণের টাইমার, বলো")
        if (seconds <= 0) return ActionResult(false, "টাইমারের সময় শূন্য হতে পারে না")
        val minutes = seconds / 60
        val receipt = if (seconds % 60 == 0) "টাইমার ${minutes} মিনিট" else "টাইমার ${seconds} সেকেন্ড"
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return launchIntent(intent, receipt = "$receipt দিয়েছি")
    }

    // ------------------------------------------------------------ hardware

    private fun torch(on: Boolean): ActionResult {
        val manager = context.getSystemService(CameraManager::class.java)
            ?: return ActionResult(false, "এই ফোনে ক্যামেরা সার্ভিস নেই")
        val id = torchCameraId ?: manager.cameraIdList.firstOrNull { camera ->
            manager.getCameraCharacteristics(camera)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ActionResult(false, "এই ফোনে ফ্ল্যাশ নেই")
        torchCameraId = id

        return try {
            manager.setTorchMode(id, on)
            torchOn = on
            ActionResult(
                ok = true,
                receipt = if (on) "টর্চ জ্বালিয়েছি" else "টর্চ নিভিয়েছি",
                undoLabel = if (on) "নিভাও" else "জ্বালাও",
                undo = { torch(!on) },
            )
        } catch (t: Throwable) {
            ActionResult(false, "টর্চ চালু করতে পারলাম না", detail = t.message)
        }
    }

    private fun volume(action: AssistantAction): ActionResult {
        val manager = context.getSystemService(AudioManager::class.java)
            ?: return ActionResult(false, "আওয়াজ নিয়ন্ত্রণ পাওয়া যাচ্ছে না")
        val stream = AudioManager.STREAM_MUSIC
        val before = manager.getStreamVolume(stream)
        val max = manager.getStreamMaxVolume(stream).coerceAtLeast(1)

        when {
            action.int("level") != null -> {
                val level = action.int("level")!!.coerceIn(0, 100)
                manager.setStreamVolume(stream, (level / 100f * max).roundToInt(), AudioManager.FLAG_SHOW_UI)
            }

            action.string("direction") != null -> {
                when (action.string("direction")) {
                    "up" -> manager.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    "down" -> manager.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    "mute" -> manager.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    "unmute" -> manager.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    else -> return ActionResult(false, "আওয়াজ বাড়াব, কমাব, নাকি বন্ধ করব?")
                }
            }

            else -> return ActionResult(false, "আওয়াজ কত করতে হবে, বলো")
        }

        val after = manager.getStreamVolume(stream)
        val percent = (after * 100f / max).roundToInt()
        return ActionResult(
            ok = true,
            receipt = "আওয়াজ এখন ${percent}%",
            undoLabel = "আগের আওয়াজ",
            undo = { manager.setStreamVolume(stream, before, 0) },
        )
    }

    private fun media(command: String): ActionResult {
        val manager = context.getSystemService(AudioManager::class.java)
            ?: return ActionResult(false, "মিডিয়া নিয়ন্ত্রণ পাওয়া যাচ্ছে না")
        val key = when (command.lowercase()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> return ActionResult(false, "গান চালাব, থামাব, নাকি পরেরটা?")
        }
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        manager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        val label = when (key) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> "গান চালালাম"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "গান থামালাম"
            KeyEvent.KEYCODE_MEDIA_NEXT -> "পরের গান"
            else -> "আগের গান"
        }
        return ActionResult(
            ok = true,
            receipt = label,
            undoLabel = when (key) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> "থামাও"
                KeyEvent.KEYCODE_MEDIA_PAUSE -> "চালাও"
                else -> null
            },
            undo = when (key) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    { media("pause") }
                }

                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    { media("play") }
                }

                else -> null
            },
        )
    }

    // ---------------------------------------------------------- intents

    private fun call(raw: String): ActionResult {
        val number = asciiDigits(raw).filter { it.isDigit() || it == '+' }
        if (number.length < 3) {
            return ActionResult(
                false,
                "নম্বরটা পাইনি",
                detail = "নাম ধরে কল করতে পারি না, নম্বরটা বলো — যেমন “০১৭…-এ কল দাও”।",
            )
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        return launchIntent(intent, receipt = "ডায়ালার খুলেছি: $number")
    }

    private fun openUrl(raw: String): ActionResult {
        if (raw.isBlank()) return ActionResult(false, "কোন লিংক খুলব, বলো")
        val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        return launchIntent(intent, receipt = "ব্রাউজারে খুলেছি")
    }

    private fun settingsPage(page: String): ActionResult {
        val action = when (page.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "screen" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "data", "mobile" -> Settings.ACTION_DATA_ROAMING_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "nfc" -> Settings.ACTION_NFC_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "tts", "voice" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return launchIntent(Intent(action), receipt = "সেটিংস খুলেছি")
    }

    // ------------------------------------------------------------ helpers

    private fun normalize(raw: String): String = raw.lowercase()
        .replace(Regex("[\\s\\-_.,!?।'\"()]+"), "")
        .removeSuffix("অ্যাপ")
        .removeSuffix("app")
        .removeSuffix("খোলো")
        .removeSuffix("চালাও")

    /** Bengali app names people actually say, mapped to their English labels. */
    private fun englishName(query: String): String? {
        val q = query.lowercase()
        return aliases.entries.firstOrNull { q.contains(it.key) }?.value
    }

    private fun asciiDigits(raw: String): String = buildString {
        raw.forEach { ch ->
            append(if (ch in '০'..'৯') '0' + (ch - '০') else ch)
        }
    }

    private companion object {
        val aliases: Map<String, String> = linkedMapOf(
            "ইউটিউব মিউজিক" to "youtube music",
            "প্লে স্টোর" to "play store",
            "হোয়াটসঅ্যাপ" to "whatsapp",
            "ইনস্টাগ্রাম" to "instagram",
            "টেলিগ্রাম" to "telegram",
            "মেসেঞ্জার" to "messenger",
            "ইমো" to "imo",
            "ইমু" to "imo",
            "টিকটক" to "tiktok",
            "ভাইবার" to "viber",
            "ফেসবুক" to "facebook",
            "ইউটিউব" to "youtube",
            "জিমেইল" to "gmail",
            "ক্যালকুলেটর" to "calculator",
            "ক্যালেন্ডার" to "calendar",
            "কন্টাক্ট" to "contacts",
            "ক্যামেরা" to "camera",
            "গ্যালারি" to "gallery",
            "ফটো" to "photos",
            "স্পটিফাই" to "spotify",
            "নেটফ্লিক্স" to "netflix",
            "ক্রোম" to "chrome",
            "ম্যাপস" to "maps",
            "ম্যাপ" to "maps",
            "ক্লক" to "clock",
            "ঘড়ি" to "clock",
            "মেসেজ" to "messages",
            "ডায়ালার" to "dialer",
            "ফাইল" to "files",
            "নোট" to "notes",
            "সেটিংস" to "settings",
        )
    }
}
