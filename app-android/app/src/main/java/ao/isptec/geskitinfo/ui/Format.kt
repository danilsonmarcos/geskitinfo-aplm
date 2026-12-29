package ao.isptec.geskitinfo.ui

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object Format {
    /** "2026-12-28T19:37:00Z" (UTC, com ou sem fracções) para "28/12/2026 20:37" na hora do telemóvel. */
    fun dateTime(iso: String, zone: TimeZone = TimeZone.getDefault()): String {
        val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val output = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply { timeZone = zone }
        return try {
            output.format(input.parse(iso.take(19))!!)
        } catch (e: ParseException) {
            iso
        }
    }
}
