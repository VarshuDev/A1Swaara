package com.varshudev.a1swaara.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

/** Shared AppWidgetProvider base for all A1 Swaara home-screen widgets. */
abstract class SwaaraBaseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        SwaaraWidgetManager.refreshWidgetsFromState(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action.startsWith(SwaaraWidgetManager.WIDGET_ACTION_PREFIX)) {
            SwaaraWidgetManager.handleWidgetAction(context, action)
        }
    }
}
