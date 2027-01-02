package cz.darken.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object WidgetProviderRefresh {

    /**
     * Re-registers the widget provider with the system. Needed after some app updates when
     * launchers keep a stale widget list until reinstall.
     *
     * Safe when no widgets are on the home screen (toggle trick). When widgets exist, only
     * refreshes their metadata and views — does not remove them.
     */
    fun afterAppUpdate(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val packageManager = appContext.packageManager
        for (provider in DarkenAppWidgetProvider.providers.keys) {
            val component = ComponentName(appContext, provider)
            // Reload picker metadata even when an existing widget prevents component toggling.
            manager.updateAppWidgetProviderInfo(component, AppWidgetManager.META_DATA_APPWIDGET_PROVIDER)
            if (manager.getAppWidgetIds(component).isNotEmpty()) continue

            packageManager.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            packageManager.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        DarkenAppWidgetProvider.refreshAll(appContext)
    }
}
