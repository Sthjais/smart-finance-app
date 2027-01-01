package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Keeps ISO YYYY-MM-DD internally in Room, sorting, and accounting engines,
 * while consistently displaying and picking dates in DD-MM-YYYY format across the UI.
 */
object DateDisplayFormat {
    private val ISO_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val DISPLAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    /**
     * Converts ISO "YYYY-MM-DD" → "DD-MM-YYYY". Leaves already-formatted or non-date strings intact.
     */
    fun toDisplay(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return ""
        return runCatching { LocalDate.parse(s, ISO_FMT).format(DISPLAY_FMT) }
            .getOrElse {
                // Already dd-MM-yyyy? Keep normalized.
                runCatching { LocalDate.parse(s, DISPLAY_FMT).format(DISPLAY_FMT) }.getOrDefault(s)
            }
    }

    /**
     * Converts either "DD-MM-YYYY" or "YYYY-MM-DD" → ISO "YYYY-MM-DD" (falls back to today on blank).
     */
    fun toIso(raw: String?, fallbackToday: Boolean = true): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return if (fallbackToday) LocalDate.now().format(ISO_FMT) else ""
        return runCatching { LocalDate.parse(s, ISO_FMT).format(ISO_FMT) }
            .getOrElse {
                runCatching { LocalDate.parse(s, DISPLAY_FMT).format(ISO_FMT) }
                    .getOrDefault(if (fallbackToday) LocalDate.now().format(ISO_FMT) else s)
            }
    }

    /**
     * Converts ISO "YYYY-MM-DD" to UTC midnight epoch millis for Material 3 DatePickerState.
     */
    fun isoToUtcMillis(iso: String?): Long {
        val date = runCatching { LocalDate.parse(toIso(iso), ISO_FMT) }.getOrDefault(LocalDate.now())
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    /**
     * Converts UTC midnight epoch millis from Material 3 DatePickerState back to ISO "YYYY-MM-DD".
     */
    fun utcMillisToIso(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().format(ISO_FMT)
}
