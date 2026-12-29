package com.lifeos.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.lifeos.app.MainActivity
import com.lifeos.app.R
import com.lifeos.app.data.LifeOsDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

class LifeOsWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val all = LifeOsDatabase.getInstance(context)
                    .dao().observeAll().first()
                    .filter { !it.isDone }

                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val todayStart = cal.timeInMillis
                val tomorrowStart = todayStart + 24L * 60 * 60 * 1000

                val overdue = all.filter { it.dueAt < todayStart }
                val dueToday = all.filter { it.dueAt in todayStart until tomorrowStart }
                val next = all.filter { it.dueAt >= tomorrowStart }
                    .minByOrNull { it.dueAt }

                val main: String
                val sub: String
                val mainColor: Int
                when {
                    overdue.isNotEmpty() -> {
                        main = "⚠ ${overdue.size} متأخر"
                        sub = overdue.joinToString("، ") { it.title }
                        mainColor = Color.parseColor("#FF8A80")
                    }
                    dueToday.isNotEmpty() -> {
                        main = "اليوم: ${dueToday.size} التزام"
                        sub = dueToday.joinToString("، ") { it
