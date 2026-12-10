package com.yuchoi.sleeptime.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.yuchoi.sleeptime.MainActivity
import com.yuchoi.sleeptime.R
import com.yuchoi.sleeptime.data.Store
import com.yuchoi.sleeptime.logic.Planner
import com.yuchoi.sleeptime.logic.hm
import java.time.LocalDateTime

/** 홈 화면 위젯: "지금 자면 몇 시 버스를 탈 수 있는지" */
class SleepWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, buildViews(context)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH ||
            intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.yuchoi.sleeptime.REFRESH_WIDGET"

        fun planner(context: Context): Planner {
            val s = Store(context)
            return Planner(s.buses(), s.weekdayDefaults(), s.overrides(), s.records(), s.settings())
        }

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SleepWidget::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val now = LocalDateTime.now()
            val p = planner(context)
            val sn = p.sleepNowPlan(now)
            val views = RemoteViews(context.packageName, R.layout.widget_sleep)
            views.setTextViewText(R.id.widget_headline, "🐨 지금 누우면 (${sn.asleepAt.hm()} 잠듦)")
            views.setTextViewText(R.id.widget_detail, p.sleepNowSummary(sn))
            views.setTextViewText(R.id.widget_updated, "${now.hm()} 기준 · 탭하여 새로고침")

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)

            val refresh = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, SleepWidget::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_updated, refresh)
            return views
        }
    }
}
