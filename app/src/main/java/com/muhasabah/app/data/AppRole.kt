package com.muhasabah.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the logged-in person reviews others' amalnama (Ustadhji, or a member given admin power).
 * Drives the "সদস্যরা" bottom tab; remembered on the phone so the tab is right from the first frame.
 */
object AppRole {
    private const val FILE = "settings"
    private const val KEY = "reviewer"

    /** Ustadhji has every tool; an admin only the reviewer ones. */
    var reviewer by mutableStateOf(false)
        private set
    var ustadh by mutableStateOf(false)
        private set

    fun load(context: Context) {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        reviewer = p.getBoolean(KEY, false)
        ustadh = p.getBoolean("ustadh", false)
    }

    fun set(context: Context, ustadh: Boolean, admin: Boolean) {
        this.ustadh = ustadh
        reviewer = ustadh || admin
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, reviewer).putBoolean("ustadh", ustadh).apply()
    }

    fun clear(context: Context) = set(context, ustadh = false, admin = false)
}
