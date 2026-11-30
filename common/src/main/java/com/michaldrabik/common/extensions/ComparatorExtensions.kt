package com.michaldrabik.common.extensions

import java.util.IdentityHashMap
import kotlin.random.Random

/**
 * Random order that stays consistent within a single sort, as required by the Comparator contract.
 */
fun <T> randomOrderComparator(): Comparator<T> {
  val keys = IdentityHashMap<T, Int>()
  return compareBy { keys.getOrPut(it) { Random.nextInt() } }
}
