package com.michaldrabik.ui_progress_movies.helpers

import com.google.common.truth.Truth.assertThat
import com.michaldrabik.ui_model.Image
import com.michaldrabik.ui_model.ImageType
import com.michaldrabik.ui_model.Movie
import com.michaldrabik.ui_model.SortOrder.RANDOM
import com.michaldrabik.ui_model.SortType
import com.michaldrabik.ui_model.SpoilersSettings
import com.michaldrabik.ui_progress_movies.progress.recycler.ProgressMovieListItem
import org.junit.Test

class ProgressMoviesItemsSorterTest {

  private val sorter = ProgressMoviesItemsSorter()

  @Test
  fun `random sort keeps all items and does not violate comparator contract`() {
    val items = List(500) {
      ProgressMovieListItem.MovieItem(
        movie = Movie.EMPTY,
        image = Image.createUnknown(ImageType.POSTER),
        isPinned = false,
        userRating = it,
        spoilers = SpoilersSettings.INITIAL,
      )
    }

    SortType.entries.forEach { sortType ->
      repeat(20) {
        val sorted = items.sortedWith(sorter.sort(RANDOM, sortType))
        assertThat(sorted).containsExactlyElementsIn(items)
      }
    }
  }
}
