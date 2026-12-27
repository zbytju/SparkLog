package com.sparklog.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.sparklog.app.MainActivity
import com.sparklog.app.R
import com.sparklog.app.data.local.SparkDatabase
import com.sparklog.app.data.model.ExplorationStatus
import com.sparklog.app.domain.MasteryCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SparkWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = SparkDatabase.getInstance(context.applicationContext).sparkDao()
                val all = dao.getAllWithDetails()
                val activeList = all
                    .filter { it.item.statusEnum == ExplorationStatus.ACTIVE }
                    .sortedByDescending { it.item.updatedAt }
                val sparkCount = all.count { it.item.statusEnum == ExplorationStatus.SPARK }
                val masteredCount = all.count { it.item.statusEnum == ExplorationStatus.MASTERED }

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_sparklog)
                    views.setTextViewText(
                        R.id.widget_subtitle,
                        "行动中 ${activeList.size} · 灵感池 $sparkCount · 已掌握 $masteredCount"
                    )

                    // Open app root on header tap
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPi = PendingIntent.getActivity(
                        context,
                        widgetId * 10 + 1,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, openAppPi)

                    // Quick capture button
                    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                        action = MainActivity.ACTION_QUICK_CAPTURE
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val quickAddPi = PendingIntent.getActivity(
                        context,
                        widgetId * 10 + 2,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_add_btn, quickAddPi)

                    val rowIds = listOf(
                        Triple(R.id.widget_row_1, R.id.widget_row_1_title, Pair(R.id.widget_row_1_meta, R.id.widget_row_1_progress)),
                        Triple(R.id.widget_row_2, R.id.widget_row_2_title, Pair(R.id.widget_row_2_meta, R.id.widget_row_2_progress)),
                        Triple(R.id.widget_row_3, R.id.widget_row_3_title, Pair(R.id.widget_row_3_meta, R.id.widget_row_3_progress))
                    )

                    if (activeList.isEmpty()) {
                        views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                        rowIds.forEach { (containerId, _, _) ->
                            views.setViewVisibility(containerId, View.GONE)
                        }
                    } else {
                        views.setViewVisibility(R.id.widget_empty, View.GONE)
                        rowIds.forEachIndexed { idx, (containerId, titleId, metaAndProgress) ->
                            val detail = activeList.getOrNull(idx)
                            if (detail == null) {
                                views.setViewVisibility(containerId, View.GONE)
                            } else {
                                val pct = MasteryCalculator.effectiveMasteryPercent(detail)
                                val lvl = MasteryCalculator.masteryLevelFor(pct)
                                views.setViewVisibility(containerId, View.VISIBLE)
                                views.setTextViewText(titleId, detail.item.title)
                                views.setTextViewText(metaAndProgress.first, "${lvl.label} · $pct%")
                                views.setProgressBar(metaAndProgress.second, 100, pct, false)

                                val detailIntent = Intent(context, MainActivity::class.java).apply {
                                    action = MainActivity.ACTION_OPEN_ITEM
                                    putExtra(MainActivity.EXTRA_ITEM_ID, detail.item.id)
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                                val rowPi = PendingIntent.getActivity(
                                    context,
                                    widgetId * 10 + 3 + idx,
                                    detailIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                views.setOnClickPendingIntent(containerId, rowPi)
                            }
                        }
                    }

                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, SparkWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appContext, SparkWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }
        }
    }
}
