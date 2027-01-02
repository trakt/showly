package com.michaldrabik.repository

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.common.errors.ShowlyError
import com.michaldrabik.data_local.database.dao.MyMoviesDao
import com.michaldrabik.data_local.database.dao.RatingsDao
import com.michaldrabik.data_remote.trakt.AuthorizedTraktRemoteDataSource
import com.michaldrabik.data_remote.trakt.model.Ids
import com.michaldrabik.data_remote.trakt.model.Movie
import com.michaldrabik.data_remote.trakt.model.RatingSyncItem
import com.michaldrabik.data_remote.trakt.model.RatingSyncItems
import com.michaldrabik.data_remote.trakt.model.RatingSyncResult
import com.michaldrabik.repository.common.BaseMockTest
import com.michaldrabik.repository.movies.ratings.MoviesRatingsRepository
import com.michaldrabik.repository.ratings.WatchedRatingSender
import com.michaldrabik.repository.settings.SettingsRepository
import com.michaldrabik.ui_model.IdTrakt
import com.michaldrabik.ui_model.Settings
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import com.michaldrabik.ui_model.Movie as MovieUi

class MoviesRatingsRepositoryTest : BaseMockTest() {

  @MockK lateinit var traktApi: AuthorizedTraktRemoteDataSource
  @MockK lateinit var ratingsDao: RatingsDao
  @MockK lateinit var myMoviesDao: MyMoviesDao
  @MockK lateinit var settingsRepository: SettingsRepository

  private lateinit var SUT: MoviesRatingsRepository

  private val movie = MovieUi.EMPTY.copy(ids = MovieUi.EMPTY.ids.copy(trakt = IdTrakt(1)))

  @Before
  override fun setUp() {
    super.setUp()
    every { database.ratings } returns ratingsDao
    every { database.myMovies } returns myMoviesDao
    coEvery { ratingsDao.replace(any()) } just Runs
    coEvery { myMoviesDao.checkExists(1) } returns false

    SUT = MoviesRatingsRepository(mockk(), traktApi, database, mappers, WatchedRatingSender(settingsRepository))
  }

  private fun givenResponse(notWatched: List<RatingSyncItem>) {
    coEvery { traktApi.postRating(any<Movie>(), any(), any()) } returns
      RatingSyncResult(RatingSyncItems(notWatched, emptyList(), emptyList(), emptyList()))
  }

  @Test
  fun `Should store the rating when Trakt saves it`() =
    runTest {
      givenResponse(notWatched = emptyList())

      SUT.addRating(movie, rating = 8, withSync = true)

      coVerify(exactly = 1) { ratingsDao.replace(any()) }
    }

  @Test
  fun `Should not store the rating when Trakt refuses it`() =
    runTest {
      givenResponse(notWatched = listOf(RatingSyncItem(Ids(1, null, null, null, null, null))))

      val error = runCatching { SUT.addRating(movie, rating = 8, withSync = true) }.exceptionOrNull()

      assertThat(error).isEqualTo(ShowlyError.NotWatchedError)
      coVerify(exactly = 0) { ratingsDao.replace(any()) }
    }

  @Test
  fun `Should store the rating when Trakt refuses it but the movie is watched locally`() =
    runTest {
      givenResponse(notWatched = listOf(RatingSyncItem(Ids(1, null, null, null, null, null))))
      coEvery { myMoviesDao.checkExists(1) } returns true
      coEvery { settingsRepository.load() } returns Settings.createInitial()

      SUT.addRating(movie, rating = 8, withSync = true)

      coVerify(exactly = 1) { ratingsDao.replace(any()) }
    }

  @Test
  fun `Should store the rating without Trakt when sync is off`() =
    runTest {
      SUT.addRating(movie, rating = 8, withSync = false)

      coVerify(exactly = 1) { ratingsDao.replace(any()) }
      coVerify(exactly = 0) { traktApi.postRating(any<Movie>(), any(), any()) }
    }
}
