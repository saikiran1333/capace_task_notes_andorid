package com.capace.notepad.util

import android.text.format.DateUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

fun formatTime(millis: Long): String {
    val now = System.currentTimeMillis()
    if (now - millis < DateUtils.MINUTE_IN_MILLIS) return "Just now"
    return DateUtils.getRelativeTimeSpanString(
        millis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
}

fun noteCountLabel(count: Int) = if (count == 1) "1 note" else "$count notes"

// paints a background behind every match of the search text
fun highlight(text: String, query: String, color: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    val search = query.trim()
    if (search.isEmpty()) return@buildAnnotatedString

    var start = text.indexOf(search, ignoreCase = true)
    while (start >= 0) {
        addStyle(SpanStyle(background = color), start, start + search.length)
        start = text.indexOf(search, start + search.length, ignoreCase = true)
    }
}
