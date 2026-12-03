package com.itismob.s02.group5.animomap.ui.map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Checks the review rules that need no database: valid star ratings and valid review text. */
public class PlaceReviewRulesTest {

    @Test
    public void onlyOneToFiveStarsAreValid() {
        assertFalse(PlaceReviewRepository.isValidRating(0));
        assertFalse(PlaceReviewRepository.isValidRating(6));
        assertFalse(PlaceReviewRepository.isValidRating(-1));
        for (int stars = 1; stars <= 5; stars++) {
            assertTrue(PlaceReviewRepository.isValidRating(stars));
        }
    }

    @Test
    public void reviewTextNeedsALetterOrNumber() {
        assertFalse(PlaceReviewRepository.hasReviewContent(null));
        assertFalse(PlaceReviewRepository.hasReviewContent(""));
        assertFalse(PlaceReviewRepository.hasReviewContent("   "));
        assertFalse(PlaceReviewRepository.hasReviewContent("!!! ..."));
        assertTrue(PlaceReviewRepository.hasReviewContent("Quiet"));
        assertTrue(PlaceReviewRepository.hasReviewContent("5/5"));
    }
}
