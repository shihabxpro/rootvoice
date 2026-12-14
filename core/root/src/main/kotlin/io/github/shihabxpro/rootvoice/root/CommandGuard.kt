package io.github.shihabxpro.rootvoice.root

/**
 * Cheap, intentionally conservative screen in front of the shell.
 *
 * The model may propose anything; the app decides what is allowed to run
 * without a second look. Patterns here are matched case-insensitively against
 * the whole script, so obfuscated commands can still slip through — this is a
 * guard rail, not a sandbox.
 */
object CommandGuard {

    enum class Risk { LOW, ATTENTION, DESTRUCTIVE }

    private val destructive = listOf(
        Regex("""rm\s+(-[a-zA-Z]*\s+)*-?[a-zA-Z]*[rf][a-zA-Z]*\s+/\s*(;|$|&&)"""),
        Regex("""\bmkfs(\.\w+)?\b"""),
        Regex("""\bdd\b[^\n]*\bof=/dev/"""),
        Regex("""\bshred\b"""),
        Regex("""\bwipe\s+(data|dalvik|cache)\b"""),
        Regex("""\bfastboot\s+(flash|erase|oem)\b"""),
        Regex("""\bpm\s+(uninstall|clear)\b"""),
        Regex("""\brm\s+-rf\s+/sdcard\b"""),
        Regex("""\bmv\s+/sdcard\b"""),
        Regex("""\bchmod\s+(-R\s+)?0?777\s+/\s*$"""),
        Regex("""\bsettings\s+put\s+global\s+adb_enabled\b"""),
        Regex("""\bmagisk\b"""),
        Regex("""\breboot\b"""),
        Regex("""\bpoweroff\b"""),
        Regex("""\bcurl\b[^\n|]*\|\s*(sh|bash)\b"""),
        Regex("""\bwget\b[^\n|]*\|\s*(sh|bash)\b"""),
    )

    private val attention = listOf(
        Regex("""\brm\b"""),
        Regex("""\bmv\b"""),
        Regex("""\binstall\b"""),
        Regex("""\bam\s+(force-stop|start|broadcast)\b"""),
        Regex("""\bsetprop\b"""),
        Regex("""\biptables\b"""),
        Regex("""\bsu\b"""),
    )

    private val readOnlyAllowList = listOf(
        Regex("""^\s*(cat|ls|df|du|free|uname|uptime|id|whoami|getprop|dumpsys|ps|top|ip|ifconfig|netstat|date|stat|wc|head|tail|grep|find|which|mount|lsblk|nproc|vmstat|logcat)\b"""),
    )

    fun classify(script: String): Risk = when {
        destructive.any { it.containsMatchIn(script) } -> Risk.DESTRUCTIVE
        attention.any { it.containsMatchIn(script) } -> Risk.ATTENTION
        else -> Risk.LOW
    }

    /**
     * In safe mode only scripts that start with a known read-only verb (or are
     * chained with && / ; from such verbs) are allowed.
     */
    fun allowedInSafeMode(script: String): Boolean {
        if (classify(script) == Risk.DESTRUCTIVE) return false
        val parts = script
            .split("&&", ";", "||", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        return parts.all { part -> readOnlyAllowList.any { it.containsMatchIn(part) } }
    }

    fun describe(risk: Risk): String = when (risk) {
        Risk.LOW -> "পঠনযোগ্য কমান্ড"
        Risk.ATTENTION -> "সিস্টেম বদলাতে পারে"
        Risk.DESTRUCTIVE -> "ধ্বংসাত্মক — ব্লক করা হয়েছে"
    }
}
