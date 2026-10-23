package com.teckflame.netmeter.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TC-V096-006 (V0.96 UX-07, UX-08, OD-109 B, RISK-054): which one count a summary shows, and never an "all clear". */
class OneCountSummaryTest {
    @Test
    fun aCardShowsReviewRecommendedFirst() {
        assertEquals(SummaryCount(SummaryLabel.REVIEW_RECOMMENDED, 1), OneCountSummary.card(1, 2))
    }

    @Test
    fun aCardShowsForYourInformationWhenNothingIsToReview() {
        assertEquals(SummaryCount(SummaryLabel.FOR_YOUR_INFORMATION, 2), OneCountSummary.card(0, 2))
    }

    @Test
    fun theTopLineShowsNewSinceTheLastVisitFirst() {
        assertEquals(SummaryCount(SummaryLabel.NEW_SINCE_LAST_VISIT, 3), OneCountSummary.top(3, 1))
        assertEquals(SummaryCount(SummaryLabel.REVIEW_RECOMMENDED, 1), OneCountSummary.top(0, 1))
    }

    @Test
    fun nothingIsShownWithoutACountAboveZero() {
        assertNull(OneCountSummary.card(0, 0))
        assertNull(OneCountSummary.top(0, 0))
        assertNull(OneCountSummary.card(-1, 0))
    }
}
