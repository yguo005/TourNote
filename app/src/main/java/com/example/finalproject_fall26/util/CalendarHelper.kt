package com.example.finalproject_fall26.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.finalproject_fall26.data.firebase.KeyDate
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** What happened when we tried to open the calendar. */
enum class CalendarResult { Opened, InvalidDate, NoCalendarApp }

// object: a singleton, call CalendarHelper.addToCalendar(...) without creating it (like Java static methods)
object CalendarHelper {

    private const val ONE_DAY_MS = 24L * 60 * 60 * 1000

    /**
     * Opens the phone's calendar app with a pre-filled all-day event.
     * The user reviews it and taps Save in the calendar app.
     * No calendar permission needed: the calendar app does the actual writing.
     * Docs: https://developer.android.com/identity/providers/calendar-provider#intent-insert
     */
    fun addToCalendar(context: Context, keyDate: KeyDate, propertyName: String): CalendarResult {
        val startMillis = parseDateUtc(keyDate.date) ?: return CalendarResult.InvalidDate

        // Intent: a request to another app ("please insert a calendar event")
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "$propertyName: ${keyDate.description}")
            putExtra(CalendarContract.Events.DESCRIPTION, "Added from TourNote")
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + ONE_DAY_MS)
        }

        return try {
            context.startActivity(intent)
            CalendarResult.Opened
        } catch (e: ActivityNotFoundException) {
            CalendarResult.NoCalendarApp      // no calendar app installed
        }
    }

    /**
     * "2027-01-15" -> milliseconds at midnight UTC, or null if invalid.
     * Calendar apps store all-day events at midnight UTC; using local time could shift the day.
     */
    private fun parseDateUtc(date: String): Long? = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false              // reject things like "2027-13-45"
        }.parse(date)?.time
    } catch (e: ParseException) {
        null
    }
}
