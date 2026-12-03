package com.itismob.s02.group5.animomap.ui.map;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.ReviewsTable;
import com.itismob.s02.group5.animomap.data.UsersTable;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository.Reviews;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository.SaveResult;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository.SortOrder;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks that ratings and written reviews are saved to and loaded from SQLite.
 * It adds its own temporary students and removes them afterwards (their reviews go with them),
 * so the app's demo data on the emulator is left as it was.
 */
@RunWith(AndroidJUnit4.class)
public class PlaceReviewRepositoryTest {

    // A built-in place that has no demo reviews
    private static final String PLACE = "henry_sy";

    private SQLiteDatabase db;
    private PlaceReviewRepository repository;
    private final List<Long> testUserIds = new ArrayList<>();
    private long userA;
    private long userB;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = AnimoMapDatabase.getInstance(context).getWritableDatabase();
        repository = new PlaceReviewRepository(context);
        long stamp = System.currentTimeMillis();
        userA = addTestUser("review_test_a_" + stamp, "Test Reviewer A");
        userB = addTestUser("review_test_b_" + stamp, "Test Reviewer B");
    }

    @After
    public void tearDown() {
        for (long id : testUserIds) {
            db.delete(UsersTable.TABLE_NAME, "_id = ?", new String[]{String.valueOf(id)});
        }
    }

    @Test
    public void placeWithNoReviewsHasNoRatingAndNoText() {
        Reviews reviews = repository.loadReviews(PLACE, userA, SortOrder.MOST_RECENT);
        assertEquals(0, reviews.count);
        assertEquals(0.0, reviews.average, 0.0001);
        assertEquals(0, reviews.myRating);
        assertEquals("", reviews.myComment);
        assertTrue(reviews.written.isEmpty());
    }

    @Test
    public void ratingsOutsideOneToFiveAreRejected() {
        assertEquals(SaveResult.INVALID_RATING, repository.saveRating(userA, PLACE, 0));
        assertEquals(SaveResult.INVALID_RATING, repository.saveRating(userA, PLACE, 6));
        assertEquals(0, repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME).count);
        for (int stars = 1; stars <= 5; stars++) {
            assertEquals(SaveResult.SAVED, repository.saveRating(userA, PLACE, stars));
        }
    }

    @Test
    public void editingTheRatingChangesTheSameReview() {
        repository.saveRating(userA, PLACE, 2);
        repository.saveReview(userA, PLACE, "Too noisy for me.");
        repository.saveRating(userA, PLACE, 5);

        Reviews reviews = repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME);
        assertEquals(1, reviews.count);                     // still one review, not two
        assertEquals(5.0, reviews.average, 0.0001);
        assertEquals(5, reviews.myRating);
        assertEquals("Too noisy for me.", reviews.myComment);   // the text was kept
    }

    @Test
    public void writtenReviewNeedsARatingAndValidText() {
        assertEquals(SaveResult.NEED_RATING, repository.saveReview(userA, PLACE, "Nice place"));

        repository.saveRating(userA, PLACE, 4);
        assertEquals(SaveResult.EMPTY_REVIEW, repository.saveReview(userA, PLACE, "   "));
        assertEquals(SaveResult.EMPTY_REVIEW, repository.saveReview(userA, PLACE, "!!!"));
        assertEquals(SaveResult.REVIEW_TOO_LONG, repository.saveReview(userA, PLACE,
                new String(new char[PlaceReviewRepository.MAX_REVIEW_LENGTH + 1]).replace('\0', 'a')));
        assertEquals("", repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME).myComment);

        assertEquals(SaveResult.SAVED, repository.saveReview(userA, PLACE, "  Great study spot  "));
        assertEquals("Great study spot", repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME).myComment);
        // Writing again edits the review instead of adding a second one
        assertEquals(SaveResult.SAVED, repository.saveReview(userA, PLACE, "Great, and quiet too"));
        Reviews reviews = repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME);
        assertEquals(1, reviews.count);
        assertEquals(1, reviews.written.size());
        assertEquals("Great, and quiet too", reviews.written.get(0).getComment());
        assertTrue(reviews.written.get(0).isMine());
    }

    @Test
    public void reviewsFromSeveralUsersAreCountedAndAveraged() {
        repository.saveRating(userA, PLACE, 5);
        repository.saveReview(userA, PLACE, "Short one");
        repository.saveRating(userB, PLACE, 2);   // rated only: counts, but has no text

        Reviews forA = repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME);
        assertEquals(2, forA.count);
        assertEquals(3.5, forA.average, 0.0001);
        assertEquals(1, forA.written.size());   // only A wrote text

        Reviews forB = repository.loadReviews(PLACE, userB, SortOrder.ALL_TIME);
        assertEquals(2, forB.myRating);
        assertEquals(1, forB.written.size());
        assertEquals(false, forB.written.get(0).isMine());
        assertEquals("Test Reviewer A", forB.written.get(0).getAuthor());
    }

    @Test
    public void deletingRemovesOnlyTheStudentsOwnReview() {
        repository.saveRating(userA, PLACE, 5);
        repository.saveReview(userA, PLACE, "Will delete this");
        repository.saveRating(userB, PLACE, 3);

        assertTrue(repository.deleteReview(userA, PLACE));
        assertFalse("nothing left to delete", repository.deleteReview(userA, PLACE));

        Reviews reviews = repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME);
        assertEquals(1, reviews.count);                  // B's rating is still there
        assertEquals(3.0, reviews.average, 0.0001);
        assertEquals(0, reviews.myRating);
        assertEquals("", reviews.myComment);
        assertTrue(reviews.written.isEmpty());

        // After deleting, the student can rate and review the same place again
        assertEquals(SaveResult.SAVED, repository.saveRating(userA, PLACE, 4));
        assertEquals(2, repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME).count);
    }

    @Test
    public void sortOptionsOrderTheWrittenReviews() {
        long userC = addTestUser("review_test_c_" + System.currentTimeMillis(), "Test Reviewer C");
        repository.saveRating(userA, PLACE, 4);
        repository.saveReview(userA, PLACE, "A longer review that explains the place in more detail.");
        repository.saveRating(userB, PLACE, 3);
        repository.saveReview(userB, PLACE, "Okay.");
        repository.saveRating(userC, PLACE, 5);
        repository.saveReview(userC, PLACE, "Old but useful review from last semester.");
        long fortyDaysAgo = System.currentTimeMillis() - 40L * 24 * 60 * 60 * 1000;
        ContentValues old = new ContentValues();
        old.put(ReviewsTable.COLUMN_CREATED_AT, fortyDaysAgo);
        old.put(ReviewsTable.COLUMN_UPDATED_AT, fortyDaysAgo);
        db.update(ReviewsTable.TABLE_NAME, old, "user_id = ?", new String[]{String.valueOf(userC)});

        // Most Recent: last 30 days only, newest first (B wrote after A)
        List<PlaceReview> recent = repository.loadReviews(PLACE, userA, SortOrder.MOST_RECENT).written;
        assertEquals(2, recent.size());
        assertEquals("Okay.", recent.get(0).getComment());

        // Most Relevant: longest text first, so the 40-day-old review does not have to be recent
        List<PlaceReview> relevant = repository.loadReviews(PLACE, userA, SortOrder.MOST_RELEVANT).written;
        assertEquals(3, relevant.size());
        assertTrue(relevant.get(0).getComment().startsWith("A longer review"));
        assertEquals("Okay.", relevant.get(2).getComment());

        // All Time: everything, oldest first
        List<PlaceReview> allTime = repository.loadReviews(PLACE, userA, SortOrder.ALL_TIME).written;
        assertEquals(3, allTime.size());
        assertTrue(allTime.get(0).getComment().startsWith("Old but useful"));
        assertEquals("Okay.", allTime.get(2).getComment());
    }

    // ---------- Helpers ----------

    private long addTestUser(String username, String fullName) {
        ContentValues values = new ContentValues();
        values.put(UsersTable.COLUMN_EMAIL, username + "@example.com");
        values.put(UsersTable.COLUMN_USERNAME, username);
        values.put(UsersTable.COLUMN_FULL_NAME, fullName);
        values.put(UsersTable.COLUMN_BIRTHDAY, "2000-01-01");
        values.put(UsersTable.COLUMN_PASSWORD_HASH, "test");
        values.put(UsersTable.COLUMN_PASSWORD_SALT, "test");
        values.put(UsersTable.COLUMN_ROLE, "STUDENT");
        values.put(UsersTable.COLUMN_CREATED_AT, System.currentTimeMillis());
        long id = db.insertOrThrow(UsersTable.TABLE_NAME, null, values);
        testUserIds.add(id);
        return id;
    }
}
