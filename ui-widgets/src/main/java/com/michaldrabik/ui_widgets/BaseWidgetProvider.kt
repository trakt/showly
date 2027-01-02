package com.michaldrabik.ui_widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.Logger
import com.michaldrabik.ui_model.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

abstract class BaseWidgetProvider : AppWidgetProvider() {

  companion object {
    const val ACTION_CLICK = "ACTION_CLICK"
    const val EXTRA_MODE_CLICK = "EXTRA_MODE_CLICK"
    const val EXTRA_SHOW_ID = "EXTRA_SHOW_ID"
    const val EXTRA_MOVIE_ID = "EXTRA_MOVIE_ID"

    private val updateMutex = Mutex()
  }

  @Inject lateinit var settingsRepository: SettingsRepository
  protected lateinit var settings: Settings

  abstract fun getLayoutResId(): Int

  protected abstract fun updateWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    widgetId: Int,
  )

  protected fun getBackgroundResId(): Int =
    when (settingsRepository.widgets.widgetsTransparency) {
      75 -> R.drawable.bg_widget_75
      50 -> R.drawable.bg_widget_50
      25 -> R.drawable.bg_widget_25
      0 -> R.drawable.bg_widget_0
      else -> R.drawable.bg_widget
    }

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray?,
  ) {
    requireSettings()
    super.onUpdate(context, appWidgetManager, appWidgetIds)
    if (appWidgetIds == null || appWidgetIds.isEmpty()) return
    launchAsync {
      updateMutex.withLock {
        appWidgetIds.forEach { updateWidget(context, appWidgetManager, it) }
      }
    }
  }

  protected fun updateWidgetList(
    appWidgetManager: AppWidgetManager,
    widgetId: Int,
    remoteViews: RemoteViews,
    listViewId: Int,
    serviceIntent: Intent,
    viewsFactory: BaseWidgetViewsFactory,
  ) {
    // Since Android 15 the system converts service based lists on its own and mixes up their bitmaps
    // after notifyAppWidgetViewDataChanged(). Passing the items directly avoids that conversion.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      remoteViews.setRemoteAdapter(listViewId, viewsFactory.createCollectionItems())
      appWidgetManager.updateAppWidget(widgetId, remoteViews)
    } else {
      remoteViews.setRemoteAdapter(listViewId, serviceIntent)
      appWidgetManager.updateAppWidget(widgetId, remoteViews)
      appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, listViewId)
    }
  }

  protected fun launchAsync(action: suspend () -> Unit) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        action()
      } catch (error: Throwable) {
        Logger.record(error, "${this@BaseWidgetProvider.javaClass.simpleName}::launchAsync()")
      } finally {
        pendingResult.finish()
      }
    }
  }

  private fun requireSettings() {
    if (!this::settings.isInitialized) {
      settings = runBlocking { settingsRepository.load() }
    }
  }
}
