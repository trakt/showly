package com.michaldrabik.ui_widgets

import android.content.Context
import android.content.Intent
import androidx.core.app.JobIntentService
import com.bumptech.glide.Glide
import com.michaldrabik.common.Mode
import com.michaldrabik.repository.images.MovieImagesProvider
import com.michaldrabik.repository.images.ShowImagesProvider
import com.michaldrabik.ui_base.common.WidgetsProvider
import com.michaldrabik.ui_model.IdTmdb
import com.michaldrabik.ui_model.IdTrakt
import com.michaldrabik.ui_model.IdTvdb
import com.michaldrabik.ui_model.Ids
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageStatus.AVAILABLE
import com.michaldrabik.ui_model.ImageStatus.UNKNOWN
import com.michaldrabik.ui_model.ImageType.POSTER
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.Show
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class WidgetPostersService : JobIntentService() {

  companion object {
    private const val JOB_ID = 1002
    private const val EXTRA_MODE = "EXTRA_MODE"
    private const val EXTRA_TRAKT_IDS = "EXTRA_TRAKT_IDS"
    private const val EXTRA_TMDB_IDS = "EXTRA_TMDB_IDS"
    private const val EXTRA_TVDB_IDS = "EXTRA_TVDB_IDS"

    fun initialize(
      context: Context,
      mode: Mode,
      ids: List<Ids>,
    ) {
      val uniqueIds = ids.distinctBy { it.trakt }
      val intent = Intent().apply {
        putExtra(EXTRA_MODE, mode.name)
        putExtra(EXTRA_TRAKT_IDS, uniqueIds.map { it.trakt.id }.toLongArray())
        putExtra(EXTRA_TMDB_IDS, uniqueIds.map { it.tmdb.id }.toLongArray())
        putExtra(EXTRA_TVDB_IDS, uniqueIds.map { it.tvdb.id }.toLongArray())
      }
      enqueueWork(
        context,
        WidgetPostersService::class.java,
        JOB_ID,
        intent,
      )
    }
  }

  @Inject lateinit var showImagesProvider: ShowImagesProvider
  @Inject lateinit var movieImagesProvider: MovieImagesProvider

  override fun onHandleWork(intent: Intent) {
    val mode = Mode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: return)
    val loadedCount = runBlocking {
      readIds(intent).count { loadMissingPoster(mode, it) }
    }
    // Refreshing only after progress was made keeps permanently failing posters from looping updates.
    if (loadedCount > 0) {
      val widgetsProvider = applicationContext as WidgetsProvider
      when (mode) {
        Mode.SHOWS -> widgetsProvider.requestShowsWidgetsUpdate()
        Mode.MOVIES -> widgetsProvider.requestMoviesWidgetsUpdate()
      }
    }
  }

  private fun readIds(intent: Intent): List<Ids> {
    val traktIds = intent.getLongArrayExtra(EXTRA_TRAKT_IDS) ?: return emptyList()
    val tmdbIds = intent.getLongArrayExtra(EXTRA_TMDB_IDS) ?: return emptyList()
    val tvdbIds = intent.getLongArrayExtra(EXTRA_TVDB_IDS) ?: return emptyList()
    return traktIds.indices.map {
      Ids.EMPTY.copy(
        trakt = IdTrakt(traktIds[it]),
        tmdb = IdTmdb(tmdbIds[it]),
        tvdb = IdTvdb(tvdbIds[it]),
      )
    }
  }

  private suspend fun loadMissingPoster(
    mode: Mode,
    ids: Ids,
  ): Boolean =
    try {
      val cachedImage = findCachedImage(mode, ids)
      val image = if (cachedImage.status == UNKNOWN) loadRemoteImage(mode, ids) else cachedImage
      when {
        image.status != AVAILABLE -> {
          false
        }
        isFileCached(image.fullFileUrl) -> {
          cachedImage.status == UNKNOWN
        }
        else -> {
          downloadFile(image.fullFileUrl)
          true
        }
      }
    } catch (error: Exception) {
      Timber.w(error, "Failed to load widget poster.")
      false
    }

  private suspend fun findCachedImage(
    mode: Mode,
    ids: Ids,
  ): Image =
    when (mode) {
      Mode.SHOWS -> showImagesProvider.findCachedImage(Show.EMPTY.copy(ids = ids), POSTER)
      Mode.MOVIES -> movieImagesProvider.findCachedImage(Movie.EMPTY.copy(ids = ids), POSTER)
    }

  private suspend fun loadRemoteImage(
    mode: Mode,
    ids: Ids,
  ): Image =
    when (mode) {
      Mode.SHOWS -> showImagesProvider.loadRemoteImage(Show.EMPTY.copy(ids = ids), POSTER)
      Mode.MOVIES -> movieImagesProvider.loadRemoteImage(Movie.EMPTY.copy(ids = ids), POSTER)
    }

  private fun isFileCached(url: String): Boolean =
    runCatching {
      Glide
        .with(applicationContext)
        .downloadOnly()
        .onlyRetrieveFromCache(true)
        .load(url)
        .submit()
        .get()
    }.isSuccess

  private fun downloadFile(url: String) {
    Glide
      .with(applicationContext)
      .downloadOnly()
      .load(url)
      .submit()
      .get()
  }
}
