package com.adil.almanac.ui

import kotlin.time.Instant

private val MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/** "2026-12-25" becomes "25 December". Anything unexpected is shown as it came. */
fun dayAndMonth(date: String): String {
    val parts = date.split("-")
    val month = parts.getOrNull(1)?.toIntOrNull()?.let { MONTHS.getOrNull(it - 1) }
    val day = parts.getOrNull(2)?.toIntOrNull()
    return if (month != null && day != null) "$day $month" else date
}

/** "2h ago", or an empty text if the time can't be read. */
fun timeAgo(published: String, now: Instant): String {
    val then = Instant.parseOrNull(published) ?: return ""
    val age = now - then
    return when {
        age.inWholeMinutes < 1 -> "now"
        age.inWholeHours < 1 -> "${age.inWholeMinutes}m ago"
        age.inWholeDays < 1 -> "${age.inWholeHours}h ago"
        else -> "${age.inWholeDays}d ago"
    }
}
