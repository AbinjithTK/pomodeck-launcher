package com.ajstudio.pomodecklauncher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small on-phone memory. Nothing here leaves the device. */
object Memory {
    private fun prefs(c: Context) = c.getSharedPreferences("pomo_memory", Context.MODE_PRIVATE)

    fun goal(c: Context): String = prefs(c).getString("goal", "").orEmpty()
    fun setGoal(c: Context, goal: String) = prefs(c).edit().putString("goal", goal).apply()

    fun addNote(c: Context, text: String) {
        val arr = JSONArray(prefs(c).getString("notes", "[]"))
        arr.put(JSONObject().put("t", text).put("at", System.currentTimeMillis()))
        prefs(c).edit().putString("notes", arr.toString()).apply()
    }

    fun noteCount(c: Context): Int = JSONArray(prefs(c).getString("notes", "[]")).length()
}
