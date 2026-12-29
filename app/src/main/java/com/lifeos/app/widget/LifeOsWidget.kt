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
                val all = LifeOsDatabase.get(context)
    .commitmentDao().observeAll().first()
                    .filter { !it.isDone }

                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val todayStart = cal.timeInMillis
                val tomorrowStart = todayStart + 24L * 60 * 60 * 1000

                val overdue = all.filter { (it.dueAt ?: Long.MAX_VALUE) < todayStart }
val dueToday = all.filter { (it.dueAt ?: Long.MAX_VALUE) in todayStart until tomorrowStart }
val next: com.lifeos.app.data.Commitment? = all.filter { (it.dueAt ?: Long.MAX_VALUE) >= tomorrowStart }
    .minByOrNull { it.dueAt ?: Long.MAX_VALUE }

                val main: String
                val sub: String
                val mainColor: Int
                            when {
                overdue.isNotEmpty() -> {
                    main = "⚠ متأخر ${overdue.size}"
                    sub = overdue.map { it.title }.joinToString(", ")
                    mainColor = Color.parseColor("#FF8A80")
                }
                dueToday.isNotEmpty() -> {
                    main = "اليوم: ${dueToday.size} التزام"
                    sub = dueToday.map { it.title }.joinToString(", ")
                    mainColor = Color.parseColor("#FFD180")
                }
                next != null -> {
                    main = "التالي: " + (next?.title ?: "")
                    sub = "ما في التزامات اليوم ✓"
                    mainColor = Color.parseColor("#A5D6A7")
                }
                else -> {
                    main = "كل شي تمام ✓"
                    sub = "ما في التزامات"
                    mainColor = Color.parseColor("#A5D6A7")
                }
            }

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_lifeos)
                views.setTextViewText(R.id.widgetMain, main)
                views.setTextViewText(R.id.widgetSub, sub)
                views.setTextColor(R.id.widgetMain, mainColor)
                val intent = Intent(context, MainActivity::class.java)
                val pi = PendingIntent.getActivity(
                    context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widgetMain, pi)
                manager.updateAppWidget(id, views)
            }
        } catch (e: Exception) {
        } finally {
            pending.finish()
        }
    }
}
}
