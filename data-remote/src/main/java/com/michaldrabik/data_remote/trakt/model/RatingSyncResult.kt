package com.michaldrabik.data_remote.trakt.model

data class RatingSyncResult(
  val not_watched: RatingSyncItems?,
) {

  fun hasNotWatched(): Boolean =
    not_watched?.let {
      listOf(it.movies, it.shows, it.seasons, it.episodes).any { items -> !items.isNullOrEmpty() }
    } ?: false
}

data class RatingSyncItems(
  val movies: List<RatingSyncItem>?,
  val shows: List<RatingSyncItem>?,
  val seasons: List<RatingSyncItem>?,
  val episodes: List<RatingSyncItem>?,
)

data class RatingSyncItem(
  val ids: Ids,
)
