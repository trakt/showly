package com.michaldrabik.ui_widgets.progress_movies

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
import androidx.core.os.bundleOf
import com.michaldrabik.common.Mode
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_base.utilities.extensions.replace
import com.michaldrabik.ui_progress_movies.progress.cases.ProgressMoviesItemsCase
import com.michaldrabik.ui_progress_movies.progress.recycler.ProgressMovieListItem
import com.michaldrabik.ui_widgets.BaseWidgetProvider.Companion.EXTRA_MOVIE_ID
import com.michaldrabik.ui_widgets.BaseWidgetViewsFactory
import com.michaldrabik.ui_widgets.R
import com.michaldrabik.ui_widgets.WidgetPostersService
import com.michaldrabik.ui_widgets.progress_movies.ProgressMoviesWidgetProvider.Companion.EXTRA_CHECK_MOVIE_ID
import kotlinx.coroutines.runBlocking

class ProgressMoviesWidgetViewsFactory(
  context: Context,
  private val loadItemsCase: ProgressMoviesItemsCase,
  private val settingsRepository: SettingsRepository,
) : BaseWidgetViewsFactory(context) {

  private val adapterItems by lazy { mutableListOf<ProgressMovieListItem>() }

  override fun loadItems() {
    runBlocking {
      val items = loadItemsCase
        .loadItems("")
        .filterIsInstance<ProgressMovieListItem.MovieItem>()
      adapterItems.replace(items)
    }
  }

  override fun loadMissingPosters() {
    WidgetPostersService.initialize(
      context = context,
      mode = Mode.MOVIES,
      ids = adapterItems.filterIsInstance<ProgressMovieListItem.MovieItem>().map { it.movie.ids },
    )
  }

  override fun getViewAt(position: Int): RemoteViews {
    val item = adapterItems.getOrNull(position) as? ProgressMovieListItem.MovieItem ?: return getLoadingView()
    return createItemRemoteView(item)
  }

  private fun createItemRemoteView(item: ProgressMovieListItem.MovieItem): RemoteViews {
    val translatedTitle = item.translation?.title
    val title =
      if (translatedTitle?.isBlank() == false) {
        translatedTitle
      } else {
        item.movie.title
      }

    val translatedDescription = item.translation?.overview
    val description =
      if (translatedDescription?.isBlank() == false) {
        translatedDescription
      } else {
        item.movie.overview
      }

    val remoteView = RemoteViews(context.packageName, getItemLayout()).apply {
      setTextViewText(R.id.progressMoviesWidgetItemTitle, title)
      setTextViewText(R.id.progressMoviesWidgetItemSubtitle2, description)

      val fillIntent = Intent().apply {
        putExtras(bundleOf(EXTRA_MOVIE_ID to item.movie.traktId))
      }
      setOnClickFillInIntent(R.id.progressMoviesWidgetItem, fillIntent)

      val checkFillIntent = Intent().apply {
        putExtras(bundleOf(EXTRA_CHECK_MOVIE_ID to item.movie.traktId))
      }
      setOnClickFillInIntent(R.id.progressMoviesWidgetItemCheckButton, checkFillIntent)
    }

    remoteView.setPoster(
      image = item.image,
      imageViewId = R.id.progressMoviesWidgetItemImage,
      placeholderViewId = R.id.progressMoviesWidgetItemPlaceholder,
    )

    return remoteView
  }

  private fun getItemLayout(): Int {
    val isLight = settingsRepository.widgets.widgetsTheme == MODE_NIGHT_NO
    return when {
      isLight -> R.layout.widget_movies_progress_item_day
      else -> R.layout.widget_movies_progress_item_night
    }
  }

  override fun getItemId(position: Int) = adapterItems.getOrNull(position)?.movie?.traktId ?: position.toLong()

  override fun getCount() = adapterItems.size

  override fun getViewTypeCount() = 2
}
