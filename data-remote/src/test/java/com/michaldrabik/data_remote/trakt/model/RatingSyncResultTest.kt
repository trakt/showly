package com.michaldrabik.data_remote.trakt.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingSyncResultTest {

  private val adapter = Moshi
    .Builder()
    .add(KotlinJsonAdapterFactory())
    .build()
    .adapter(RatingSyncResult::class.java)

  private fun parse(json: String) = requireNotNull(adapter.fromJson(json))

  @Test
  fun `Should read a refused rating`() {
    val result = parse(
      """{"added":{"seasons":0},"not_watched":{"movies":[],"shows":[],"seasons":[{"ids":{"trakt":4204}}],"episodes":[]}}""",
    )
    assertTrue(result.hasNotWatched())
  }

  @Test
  fun `Should read a saved rating`() {
    val result = parse(
      """{"added":{"seasons":1},"not_watched":{"movies":[],"shows":[],"seasons":[],"episodes":[]}}""",
    )
    assertFalse(result.hasNotWatched())
  }

  @Test
  fun `Should treat a response without not_watched as saved`() {
    val result = parse("""{"added":{"seasons":1},"not_found":{"movies":[]}}""")
    assertFalse(result.hasNotWatched())
  }
}
