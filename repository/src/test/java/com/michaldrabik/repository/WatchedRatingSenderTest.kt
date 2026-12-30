package com.michaldrabik.repository

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.errors.ShowlyError
import com.michaldrabik.data_remote.trakt.model.Ids
import com.michaldrabik.data_remote.trakt.model.RatingSyncItem
import com.michaldrabik.data_remote.trakt.model.RatingSyncItems
import com.michaldrabik.data_remote.trakt.model.RatingSyncResult
import com.michaldrabik.repository.common.BaseMockTest
import com.michaldrabik.repository.ratings.WatchedRatingSender
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.Settings
import io.mockk.coEvery
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class WatchedRatingSenderTest : BaseMockTest() {

  @MockK lateinit var settingsRepository: SettingsRepository

  private lateinit var SUT: WatchedRatingSender

  private val saved = RatingSyncResult(not_watched = null)
  private val refused = RatingSyncResult(
    not_watched = RatingSyncItems(
      movies = emptyList(),
      shows = emptyList(),
      seasons = listOf(RatingSyncItem(Ids(1, null, null, null, null, null))),
      episodes = emptyList(),
    ),
  )
  private var posts = 0

  @Before
  override fun setUp() {
    super.setUp()
    SUT = WatchedRatingSender(settingsRepository)
  }

  private suspend fun send(
    isWatched: Boolean,
    vararg results: RatingSyncResult,
  ) = runCatching {
    SUT.send(
      isWatchedLocally = { isWatched },
      postRating = { results[minOf(posts++, results.lastIndex)] },
    )
  }.exceptionOrNull()

  private fun givenQuickSync(isEnabled: Boolean) {
    coEvery { settingsRepository.load() } returns
      Settings.createInitial().copy(traktQuickSyncEnabled = isEnabled)
  }

  @Test
  fun `Should send once when Trakt saves the rating`() =
    runTest {
      assertThat(send(isWatched = false, saved)).isNull()
      assertThat(posts).isEqualTo(1)
    }

  @Test
  fun `Should fail at once when the item is not watched in the app`() =
    runTest {
      assertThat(send(isWatched = false, refused)).isEqualTo(ShowlyError.NotWatchedError)
      assertThat(posts).isEqualTo(1)
    }

  @Test
  fun `Should retry until Quick Sync delivers the watch`() =
    runTest {
      givenQuickSync(isEnabled = true)
      assertThat(send(isWatched = true, refused, refused, saved)).isNull()
      assertThat(posts).isEqualTo(3)
    }

  @Test
  fun `Should ask for a sync when the watch never arrives`() =
    runTest {
      givenQuickSync(isEnabled = true)
      assertThat(send(isWatched = true, refused)).isEqualTo(ShowlyError.WatchNotSyncedError)
      assertThat(posts).isEqualTo(5)
    }

  @Test
  fun `Should not wait when Quick Sync is off`() =
    runTest {
      givenQuickSync(isEnabled = false)
      assertThat(send(isWatched = true, refused)).isEqualTo(ShowlyError.WatchNotSyncedError)
      assertThat(posts).isEqualTo(1)
    }
}
