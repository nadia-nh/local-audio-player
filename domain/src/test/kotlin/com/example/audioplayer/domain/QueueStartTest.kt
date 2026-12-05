package com.example.audioplayer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueStartTest {

    @Test
    fun aCompleteQueueKeepsItsStart() {
        assertEquals(2, startIndexWithoutNulls(listOf("a", "b", "c"), startIndex = 2))
    }

    @Test
    fun entriesMissingBeforeTheStartDoNotShiftIt() {
        // "c" moves from index 2 to 1.
        assertEquals(1, startIndexWithoutNulls(listOf(null, "b", "c"), startIndex = 2))
    }

    @Test
    fun aMissingStartGivesTheNextEntry() {
        assertEquals(1, startIndexWithoutNulls(listOf("a", null, "c"), startIndex = 1))
    }

    @Test
    fun aMissingLastEntryGivesTheOneBefore() {
        assertEquals(1, startIndexWithoutNulls(listOf("a", "b", null), startIndex = 2))
    }

    @Test
    fun anEmptyResultStartsAtZero() {
        assertEquals(0, startIndexWithoutNulls(listOf(null, null), startIndex = 1))
    }
}
