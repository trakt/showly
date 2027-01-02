package com.michaldrabik.ui_widgets.calendar_movies

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.RemoteViews
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.core.os.bundleOf
import com.michaldrabik.common.Mode
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.utilities.extensions.capitalizeWords
import com.michaldrabik.ui_base.utilities.extensions.replace
import com.michaldrabik.ui_model.CalendarMode
import com.michaldrabik.ui_progress_movies.calendar.cases.items.CalendarMoviesFutureCase
import com.michaldrabik.ui_progress_movies.calendar.cases.items.CalendarMoviesRecentsCase
import com.michaldrabik.ui_progress_movies.calendar.recycler.CalendarMovieListItem
import com.michaldrabik.ui_widgets.BaseWidgetProvider
import com.michaldrabik.ui_widgets.BaseWidgetProvider.Companion.EXTRA_MOVIE_ID
import com.michaldrabik.ui_widgets.BaseWidgetViewsFactory
import com.michaldrabik.ui_widgets.R
import com.michaldrabik.ui_widgets.WidgetPostersService
import kotlinx.coroutines.runBlocking

class CalendarMoviesWidgetViewsFactory(
  private val widgetId: Int,
  context: Context,
  private val futureItemsCase: CalendarMoviesFutureCase,
  private val recentItemsCase: CalendarMoviesRecentsCase,
  private val settingsRepository: SettingsRepository,
) : BaseWidgetViewsFactory(context) {

  private var mode = CalendarMode.PRESENT_FUTURE

  private val adapterItems = mutableListOf<CalendarMovieListItem>()

  override fun loadItems() {
    runBlocking {
      val newMode = settingsRepository.widgets.getWidgetCalendarMode(Mode.MOVIES, widgetId)
      val items = when (newMode) {
        CalendarMode.PRESENT_FUTURE -> futureItemsCase.loadItems(withFilters = false)
        CalendarMode.RECENTS -> recentItemsCase.loadItems(withFilters = false)
      }
      mode = newMode
      adapterItems.replace(items)
    }
  }

  override fun loadMissingPosters() {
    WidgetPostersService.initialize(
      context = context,
      mode = Mode.MOVIES,
      ids = adapterItems.filterIsInstance<CalendarMovieListItem.MovieItem>().map { it.movie.ids },
    )
  }

  override fun getViewAt(position: Int) =
    when (val item = adapterItems.getOrNull(position)) {
      null -> getLoadingView()
      is CalendarMovieListItem.MovieItem -> createItemRemoteView(item)
      is CalendarMovieListItem.Header -> createHeaderRemoteView(item, showIcon = position == 0)
      is CalendarMovieListItem.Filters -> throw IllegalStateException("Filters should not be in the widget")
    }

  private fun createHeaderRemoteView(
    item: CalendarMovieListItem.Header,
    showIcon: Boolean,
  ) = RemoteViews(context.packageName, getHeaderLayout()).apply {
    setTextViewText(R.id.progressWidgetHeaderTitle, context.getString(item.textResId))
    setViewVisibility(R.id.progressWidgetHeaderTitleIcon, if (mode == CalendarMode.RECENTS) VISIBLE else GONE)

    if (showIcon) {
      when (mode) {
        CalendarMode.PRESENT_FUTURE -> setImageViewResource(R.id.progressWidgetHeaderIcon, R.drawable.ic_history)
        CalendarMode.RECENTS -> setImageViewResource(R.id.progressWidgetHeaderIcon, R.drawable.ic_calendar)
      }
      setViewVisibility(R.id.progressWidgetHeaderIcon, VISIBLE)
      val fillIntent = Intent().apply {
        putExtras(bundleOf(BaseWidgetProvider.EXTRA_MODE_CLICK to true))
        putExtras(bundleOf(AppWidgetManager.EXTRA_APPWIDGET_ID to widgetId))
      }
      setOnClickFillInIntent(R.id.progressWidgetHeaderIcon, fillIntent)
    } else {
      setViewVisibility(R.id.progressWidgetHeaderIcon, GONE)
    }
  }

  private fun createItemRemoteView(item: CalendarMovieListItem.MovieItem): RemoteViews {
    val translatedTitle = item.translation?.title
    val title =
      if (translatedTitle?.isBlank() == false) {
        translatedTitle
      } else {
        item.movie.title
      }

    val translatedDescription = item.translation?.overview
    val overview =
      if (translatedDescription?.isBlank() == false) {
        translatedDescription
      } else {
        item.movie.overview
      }

    val date = if (item.movie.released != null) {
      item.dateFormat?.format(item.movie.released)?.capitalizeWords()
    } else {
      context.getString(R.string.textTba)
    }

    val remoteView = RemoteViews(context.packageName, getItemLayout()).apply {
      setTextViewText(R.id.calendarMoviesWidgetItemTitle, title)
      setTextViewText(R.id.calendarMoviesWidgetItemOverview, overview)
      setViewVisibility(R.id.calendarMoviesWidgetItemOverview, if (overview.isBlank()) GONE else VISIBLE)
      setTextViewText(R.id.calendarMoviesWidgetItemDate, date)

      val fillIntent = Intent().apply {
        putExtras(bundleOf(EXTRA_MOVIE_ID to item.movie.traktId))
      }
      setOnClickFillInIntent(R.id.calendarMoviesWidgetItem, fillIntent)
    }

    remoteView.setPoster(
      image = item.image,
      imageViewId = R.id.calendarMoviesWidgetItemImage,
      placeholderViewId = R.id.calendarMoviesWidgetItemPlaceholder,
    )

    return remoteView
  }

  private fun getItemLayout(): Int {
    val isLight = settingsRepository.widgets.widgetsTheme == MODE_NIGHT_NO
    return when {
      isLight -> R.layout.widget_movies_calendar_item_day
      else -> R.layout.widget_movies_calendar_item_night
    }
  }

  private fun getHeaderLayout(): Int {
    val isLight = settingsRepository.widgets.widgetsTheme == MODE_NIGHT_NO
    return when {
      isLight -> R.layout.widget_header_day
      else -> R.layout.widget_header_night
    }
  }

  override fun getItemId(position: Int) = adapterItems.getOrNull(position)?.movie?.traktId ?: position.toLong()

  override fun getCount() = adapterItems.size

  override fun getViewTypeCount() = 4
}
