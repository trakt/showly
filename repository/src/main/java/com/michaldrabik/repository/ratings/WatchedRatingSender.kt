package com.michaldrabik.repository.ratings

import com.michaldrabik.common.errors.ShowlyError
import com.michaldrabik.data_remote.trakt.model.RatingSyncResult
import com.michaldrabik.repository.settings.SettingsRepository
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends a rating that Trakt accepts only for a watched item.
 * A watch marked in the app reaches Trakt with a delay, so a refused rating is retried while Quick Sync delivers it.
 * If the watch still is not there, the rating is kept locally and the full sync exports it after the watch history.
 */
@Singleton
class WatchedRatingSender @Inject constructor(
  private val settingsRepository: SettingsRepository,
) {

  companion object {
    private const val RETRY_COUNT = 4
    private const val RETRY_DELAY_MS = 2500L
  }

  suspend fun send(
    isWatchedLocally: suspend () -> Boolean,
    postRating: suspend () -> RatingSyncResult,
  ) {
    if (!postRating().hasNotWatched()) return
    if (!isWatchedLocally()) throw ShowlyError.NotWatchedError

    if (settingsRepository.load().traktQuickSyncEnabled) {
      repeat(RETRY_COUNT) {
        delay(RETRY_DELAY_MS)
        if (!postRating().hasNotWatched()) return
      }
    }
  }
}
