package com.av.movie.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ImagePrefetchWindowTest {

    @Test
    fun computePrefetchIndices_returnsAheadThenBehindWithinBounds() {
        val result = computePrefetchIndices(
            visibleRange = 4..6,
            totalCount = 20,
            aheadCount = 4,
            behindCount = 2
        )
        assertEquals(listOf(7, 8, 9, 10, 3, 2), result)
    }

    @Test
    fun computePrefetchIndices_clampsAtStartAndEndBoundaries() {
        assertEquals(
            listOf(3, 4, 5),
            computePrefetchIndices(visibleRange = 0..2, totalCount = 6, aheadCount = 8, behindCount = 2)
        )
        assertEquals(
            listOf(3, 2),
            computePrefetchIndices(visibleRange = 4..5, totalCount = 6, aheadCount = 8, behindCount = 2)
        )
    }

    @Test
    fun computePrefetchIndices_handlesNullRangeAndEmptyList() {
        assertEquals(
            listOf(0, 1, 2, 3),
            computePrefetchIndices(visibleRange = null, totalCount = 10, aheadCount = 4, behindCount = 2)
        )
        assertEquals(
            emptyList<Int>(),
            computePrefetchIndices(visibleRange = 0..2, totalCount = 0)
        )
    }

    @Test
    fun computeCircularPrefetchIndices_wrapsAroundAndDeduplicates() {
        assertEquals(
            listOf(0, 1, 2, 4),
            computeCircularPrefetchIndices(currentIndex = 5, totalCount = 6, aheadCount = 3, behindCount = 1)
        )
        assertEquals(
            listOf(1, 2),
            computeCircularPrefetchIndices(currentIndex = 0, totalCount = 3, aheadCount = 3, behindCount = 2)
        )
        assertEquals(
            emptyList<Int>(),
            computeCircularPrefetchIndices(currentIndex = 0, totalCount = 1)
        )
    }
}