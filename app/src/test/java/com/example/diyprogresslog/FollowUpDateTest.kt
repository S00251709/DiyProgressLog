package com.example.diyprogresslog

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpDateTest {
    @Test
    fun acceptsBlankDateBecauseFollowUpIsOptional() {
        assertTrue(isValidFollowUpDate(""))
    }

    @Test
    fun acceptsFebruary29InALeapYear() {
        assertTrue(isValidFollowUpDate("2028-02-29"))
    }

    @Test
    fun rejectsFebruary29InANonLeapYear() {
        assertFalse(isValidFollowUpDate("2026-02-29"))
    }

    @Test
    fun rejectsDateWithoutTwoDigitMonthAndDay() {
        assertFalse(isValidFollowUpDate("2026-2-3"))
    }
}