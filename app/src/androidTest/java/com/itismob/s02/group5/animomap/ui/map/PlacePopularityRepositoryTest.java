package com.itismob.s02.group5.animomap.ui.map;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PlacesTable;
import com.itismob.s02.group5.animomap.data.PostVotesTable;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.ReviewsTable;
import com.itismob.s02.group5.animomap.data.UsersTable;
import com.itismob.s02.group5.animomap.ui.moderation.ModerationRepository;
import com.itismob.s02.group5.animomap.ui.moderation.ModerationRepository.DecisionResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Checks the Popular Hotspots and Recently Added lists against the database.
 * It adds its own temporary students, places, and posts and removes them afterwards,
 * so the app's demo data on the emulator is left as it was.
 */
@RunWith(AndroidJUnit4.class)
public class PlacePopularityRepositoryTest {

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;
    private static final long MODERATOR_ID = 1;   // the demo moderator account

    private SQLiteDatabase db;
    private Context context;
    private PlacePopularityRepository popularity;
    private final List<Long> userIds = new ArrayList<>();
    private final List<String> placeIds = new ArrayList<>();
    private final List<Long> postIds = new ArrayList<>();

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = AnimoMapDatabase.getInstance(context).getWritableDatabase();
        popularity = new PlacePopularityRepository(context);
        long stamp = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            userIds.add(addUser("popularity_test_" + i + "_" + stamp));
        }
    }

    @After
    public void tearDown() {
        // Deleting a post removes its votes, deleting a place removes its reviews, a user removes the rest
        for (long id : postIds) {
            db.delete(PostsTable.TABLE_NAME, "_id = ?", new String[]{String.valueOf(id)});
        }
        for (String id : placeIds) {
            db.delete(PlacesTable.TABLE_NAME, "_id = ?", new String[]{id});
        }
        for (long id : userIds) {
            db.delete(UsersTable.TABLE_NAME, "_id = ?", new String[]{String.valueOf(id)});
        }
    }

    @Test
    public void onlyGoodReviewsFromTheLastThirtyDaysScore() {
        String place = addPlace("test_score_reviews");
        addReview(userIds.get(0), place, 5, 0);
        addReview(userIds.get(1), place, 4, 0);
        addReview(userIds.get(2), place, 3, 0);           // under 4 stars: no points
        addReview(userIds.get(3), place, 5, 40 * DAY_MILLIS);   // too old: no points

        assertEquals(2 * PlacePopularityRepository.POINTS_PER_GOOD_REVIEW, popularity.loadScore(place));
    }

    @Test
    public void upvotesOnPublishedPostsScoreOnePointEach() {
        String place = addPlace("test_score_votes");
        long published = addPost(PostsTable.TYPE_CAMPUS_TIPS, place, PostsTable.STATUS_NONE,
                PostsTable.PUBLICATION_PUBLISHED, null);
        addVote(published, userIds.get(0), 0);
        addVote(published, userIds.get(1), 0);
        addVote(published, userIds.get(2), 0);
        addVote(published, userIds.get(3), 40 * DAY_MILLIS);   // too old: no point
        long removed = addPost(PostsTable.TYPE_CAMPUS_TIPS, place, PostsTable.STATUS_NONE,
                PostsTable.PUBLICATION_REMOVED, null);          // removed by a moderator: no points
        addVote(removed, userIds.get(0), 0);
        addVote(removed, userIds.get(1), 0);

        assertEquals(3 * PlacePopularityRepository.POINTS_PER_UPVOTE, popularity.loadScore(place));
    }

    @Test
    public void hotspotsNeedEnoughPointsAndAreRankedByScore() {
        String top = addPlace("test_hotspot_top");
        for (long userId : userIds) {
            addReview(userId, top, 5, 0);               // 5 good reviews = 10 points
        }
        String low = addPlace("test_hotspot_low");
        addReview(userIds.get(0), low, 4, 0);          // 2 points: under the minimum of 3

        List<String> hotspots = popularity.loadHotspotIds();
        assertTrue(hotspots.size() <= PlacePopularityRepository.MAX_HOTSPOTS);
        assertEquals(top, hotspots.get(0));
        assertFalse(hotspots.contains(low));
        for (String id : hotspots) {
            assertTrue(id, popularity.loadScore(id) >= PlacePopularityRepository.MIN_HOTSPOT_SCORE);
        }
    }

    @Test
    public void pendingAndRejectedRecommendationsAreNotOnTheMap() {
        long pending = addPost(PostsTable.TYPE_PLACE_RECOMMENDATION, null, PostsTable.STATUS_PENDING,
                PostsTable.PUBLICATION_PUBLISHED, "Pending Test Spot");
        long rejected = addPost(PostsTable.TYPE_PLACE_RECOMMENDATION, null, PostsTable.STATUS_REJECTED,
                PostsTable.PUBLICATION_PUBLISHED, "Rejected Test Spot");

        for (MapPlace place : new PlaceRepository(context).loadPlaces()) {
            assertFalse(place.getName(), place.getName().contains("Test Spot"));
        }
        assertFalse(popularity.loadRecentlyAddedIds().contains("community_post_" + pending));
        assertFalse(popularity.loadRecentlyAddedIds().contains("community_post_" + rejected));
    }

    @Test
    public void approvedRecommendationAppearsOnceAndFirstInRecentlyAdded() {
        long post = addPost(PostsTable.TYPE_PLACE_RECOMMENDATION, null, PostsTable.STATUS_PENDING,
                PostsTable.PUBLICATION_PUBLISHED, "Approved Test Spot");
        String placeId = "community_post_" + post;
        placeIds.add(placeId);
        assertNull(findPlaceInDatabase(placeId));

        ModerationRepository moderation = new ModerationRepository(context);
        assertEquals(DecisionResult.DONE, moderation.approveAsNewPlace(post, MODERATOR_ID, "Approved Test Spot", "FOOD"));
        // Approving again must not add a second marker
        assertEquals(DecisionResult.ALREADY_DECIDED,
                moderation.approveAsNewPlace(post, MODERATOR_ID, "Approved Test Spot", "FOOD"));

        PlaceRepository repository = new PlaceRepository(context);
        repository.loadPlaces();
        MapPlace added = PlaceRepository.findPlace(placeId);
        assertNotNull(added);
        assertEquals("Approved Test Spot", added.getName());
        assertEquals(placeId, popularity.loadRecentlyAddedIds().get(0));    // newest first
        assertEquals(placeId, PlaceRepository.getRecentlyAdded().get(0).getId());

        // If a moderator later removes the recommendation, it is no longer "recently added"
        ContentValues removed = new ContentValues();
        removed.put(PostsTable.COLUMN_PUBLICATION_STATUS, PostsTable.PUBLICATION_REMOVED);
        db.update(PostsTable.TABLE_NAME, removed, "_id = ?", new String[]{String.valueOf(post)});
        assertFalse(popularity.loadRecentlyAddedIds().contains(placeId));
    }

    @Test
    public void demoCommunityPlacesAreRecentlyAddedNewestFirst() {
        List<String> recent = popularity.loadRecentlyAddedIds();
        assertTrue(recent.size() <= PlacePopularityRepository.MAX_RECENTLY_ADDED);
        // Connon benches were published 2 days ago and the lugaw stall 6 days ago
        assertTrue(recent.contains(PlacesTable.DEMO_CONNON_BENCHES));
        assertTrue(recent.contains(PlacesTable.DEMO_LUGAW_STALL));
        assertTrue(recent.indexOf(PlacesTable.DEMO_CONNON_BENCHES) < recent.indexOf(PlacesTable.DEMO_LUGAW_STALL));
    }

    // ---------- Helpers ----------

    private long addUser(String username) {
        ContentValues values = new ContentValues();
        values.put(UsersTable.COLUMN_EMAIL, username + "@example.com");
        values.put(UsersTable.COLUMN_USERNAME, username);
        values.put(UsersTable.COLUMN_FULL_NAME, "Test " + username);
        values.put(UsersTable.COLUMN_BIRTHDAY, "2000-01-01");
        values.put(UsersTable.COLUMN_PASSWORD_HASH, "test");
        values.put(UsersTable.COLUMN_PASSWORD_SALT, "test");
        values.put(UsersTable.COLUMN_ROLE, "STUDENT");
        values.put(UsersTable.COLUMN_CREATED_AT, System.currentTimeMillis());
        return db.insertOrThrow(UsersTable.TABLE_NAME, null, values);
    }

    private String addPlace(String id) {
        ContentValues values = new ContentValues();
        values.put(PlacesTable.COLUMN_ID, id);
        values.put(PlacesTable.COLUMN_NAME, "Test place " + id);
        values.put(PlacesTable.COLUMN_CATEGORY, "HANGOUT");
        values.put(PlacesTable.COLUMN_LATITUDE, 14.5647);
        values.put(PlacesTable.COLUMN_LONGITUDE, 120.9933);
        db.delete(PlacesTable.TABLE_NAME, "_id = ?", new String[]{id});   // clears a leftover from a failed run
        db.insertOrThrow(PlacesTable.TABLE_NAME, null, values);
        placeIds.add(id);
        return id;
    }

    /** A review written ageMillis ago. */
    private void addReview(long userId, String placeId, int rating, long ageMillis) {
        ContentValues values = new ContentValues();
        values.put(ReviewsTable.COLUMN_USER_ID, userId);
        values.put(ReviewsTable.COLUMN_PLACE_ID, placeId);
        values.put(ReviewsTable.COLUMN_RATING, rating);
        values.put(ReviewsTable.COLUMN_COMMENT, "");
        values.put(ReviewsTable.COLUMN_CREATED_AT, System.currentTimeMillis() - ageMillis);
        db.insertOrThrow(ReviewsTable.TABLE_NAME, null, values);
    }

    /** A post by the first test student. A recommendation gets a pin on campus so it can be approved. */
    private long addPost(String type, String placeId, String mapStatus, String publication, String title) {
        ContentValues values = new ContentValues();
        values.put(PostsTable.COLUMN_AUTHOR_ID, userIds.get(0));
        values.put(PostsTable.COLUMN_POST_TYPE, type);
        values.put(PostsTable.COLUMN_TITLE, title == null ? "" : title);
        values.put(PostsTable.COLUMN_DESCRIPTION, "Test post");
        values.put(PostsTable.COLUMN_PLACE_ID, placeId);
        values.put(PostsTable.COLUMN_PLACE_NAME, title == null ? "" : title);
        if (title != null) {
            values.put(PostsTable.COLUMN_LATITUDE, 14.5647);
            values.put(PostsTable.COLUMN_LONGITUDE, 120.9933);
        }
        values.put(PostsTable.COLUMN_MAP_STATUS, mapStatus);
        values.put(PostsTable.COLUMN_PUBLICATION_STATUS, publication);
        values.put(PostsTable.COLUMN_CREATED_AT, System.currentTimeMillis());
        long id = db.insertOrThrow(PostsTable.TABLE_NAME, null, values);
        postIds.add(id);
        return id;
    }

    /** An upvote cast ageMillis ago. */
    private void addVote(long postId, long userId, long ageMillis) {
        ContentValues values = new ContentValues();
        values.put(PostVotesTable.COLUMN_POST_ID, postId);
        values.put(PostVotesTable.COLUMN_USER_ID, userId);
        values.put(PostVotesTable.COLUMN_CREATED_AT, System.currentTimeMillis() - ageMillis);
        db.insertOrThrow(PostVotesTable.TABLE_NAME, null, values);
    }

    private String findPlaceInDatabase(String id) {
        try (android.database.Cursor cursor = db.rawQuery("SELECT _id FROM places WHERE _id = ?", new String[]{id})) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }
}
