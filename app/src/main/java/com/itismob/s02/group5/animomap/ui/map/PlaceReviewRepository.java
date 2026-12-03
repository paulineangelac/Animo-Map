package com.itismob.s02.group5.animomap.ui.map;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.format.DateUtils;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.ReviewsTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Saves and loads the star ratings and written reviews of places (the reviews table).
 * Each student has one row per place. Rating again or editing the text changes that same row.
 *
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 */
public class PlaceReviewRepository {

    /** The review sorting options on the place card. */
    public enum SortOrder {
        /** Written reviews from the last 30 days, newest first. */
        MOST_RECENT,
        /** Written reviews with the longest text first, then the newest. */
        MOST_RELEVANT,
        /** Every written review, oldest first. */
        ALL_TIME
    }

    /** What happened when a rating or review was saved. */
    public enum SaveResult { SAVED, NOT_LOGGED_IN, INVALID_RATING, NEED_RATING, EMPTY_REVIEW, REVIEW_TOO_LONG }

    /** Everything the place card needs about one place's reviews, loaded together. */
    public static class Reviews {
        public int count;                 // every rating, with or without text
        public double average;            // 1 to 5, or 0 when there are no ratings
        public int myRating;              // the logged-in student's rating, or 0 if none
        public String myComment = "";     // the logged-in student's written review, "" if none
        public List<PlaceReview> written = new ArrayList<>();   // only reviews with text, in sort order
    }

    public static final int MAX_REVIEW_LENGTH = 300;
    /** "Most Recent" only lists reviews written or edited within this many days. */
    public static final int RECENT_DAYS = 30;

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    // When a review last changed: the edit time, or the time it was written if it was never edited
    private static final String LAST_CHANGE = "COALESCE(r.updated_at, r.created_at)";

    private final AnimoMapDatabase database;

    public PlaceReviewRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * LOAD REVIEWS: the review count, average rating, the student's own review, and the written
     * reviews of one place, sorted by the chosen option.
     */
    public Reviews loadReviews(String placeId, long userId, SortOrder sortOrder) {
        SQLiteDatabase db = database.getReadableDatabase();
        Reviews data = new Reviews();

        // Count and average include ratings that have no text. AVG is null when there are none.
        try (Cursor cursor = db.rawQuery(
                "SELECT COUNT(*), AVG(rating) FROM reviews WHERE place_id = ?", new String[]{placeId})) {
            if (cursor.moveToFirst()) {
                data.count = cursor.getInt(0);
                data.average = cursor.getDouble(1);
            }
        }

        try (Cursor cursor = db.rawQuery("SELECT rating, comment FROM reviews WHERE place_id = ? AND user_id = ?",
                new String[]{placeId, String.valueOf(userId)})) {
            if (cursor.moveToFirst()) {
                data.myRating = cursor.getInt(0);
                data.myComment = cursor.getString(1);
            }
        }

        data.written = loadWrittenReviews(db, placeId, userId, sortOrder);
        return data;
    }

    /*
     * SAVE RATING: saves 1 to 5 stars for this place. The first rating adds a row (with no text).
     * Rating again changes the stars of the same row and keeps the written review.
     */
    public SaveResult saveRating(long userId, String placeId, int stars) {
        if (userId <= 0) {
            return SaveResult.NOT_LOGGED_IN;
        }
        if (!isValidRating(stars)) {
            return SaveResult.INVALID_RATING;
        }
        SQLiteDatabase db = database.getWritableDatabase();
        long now = System.currentTimeMillis();

        ContentValues values = new ContentValues();
        values.put(ReviewsTable.COLUMN_RATING, stars);

        try (Cursor cursor = db.rawQuery("SELECT _id, rating FROM reviews WHERE user_id = ? AND place_id = ?",
                new String[]{String.valueOf(userId), placeId})) {
            if (!cursor.moveToFirst()) {
                values.put(ReviewsTable.COLUMN_USER_ID, userId);
                values.put(ReviewsTable.COLUMN_PLACE_ID, placeId);
                values.put(ReviewsTable.COLUMN_COMMENT, "");
                values.put(ReviewsTable.COLUMN_CREATED_AT, now);
                db.insertOrThrow(ReviewsTable.TABLE_NAME, null, values);
            } else if (cursor.getInt(1) != stars) {
                values.put(ReviewsTable.COLUMN_UPDATED_AT, now);
                db.update(ReviewsTable.TABLE_NAME, values, "_id = ?",
                        new String[]{String.valueOf(cursor.getLong(0))});
            }
        }
        return SaveResult.SAVED;
    }

    /*
     * SAVE REVIEW: saves the written review of a place the student has already rated.
     * Writing again replaces the earlier text, so a student never has two reviews for one place.
     */
    public SaveResult saveReview(long userId, String placeId, String comment) {
        if (userId <= 0) {
            return SaveResult.NOT_LOGGED_IN;
        }
        String text = comment == null ? "" : comment.trim();
        if (!hasReviewContent(text)) {
            return SaveResult.EMPTY_REVIEW;
        }
        if (text.length() > MAX_REVIEW_LENGTH) {
            return SaveResult.REVIEW_TOO_LONG;
        }
        SQLiteDatabase db = database.getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(ReviewsTable.COLUMN_COMMENT, text);
        values.put(ReviewsTable.COLUMN_UPDATED_AT, System.currentTimeMillis());
        int rowsChanged = db.update(ReviewsTable.TABLE_NAME, values, "user_id = ? AND place_id = ?",
                new String[]{String.valueOf(userId), placeId});
        // No row means the student has not given this place any stars yet
        return rowsChanged == 0 ? SaveResult.NEED_RATING : SaveResult.SAVED;
    }

    /*
     * DELETE REVIEW: removes the student's whole review of a place (the stars and the text).
     * Only their own row is deleted. Returns false if they had no review there.
     */
    public boolean deleteReview(long userId, String placeId) {
        SQLiteDatabase db = database.getWritableDatabase();
        int rowsDeleted = db.delete(ReviewsTable.TABLE_NAME, "user_id = ? AND place_id = ?",
                new String[]{String.valueOf(userId), placeId});
        return rowsDeleted > 0;
    }

    // ---------- Validation (no database needed) ----------

    /** A rating must be a whole number of stars from 1 to 5. */
    public static boolean isValidRating(int stars) {
        return stars >= 1 && stars <= 5;
    }

    /** Review text must contain at least one letter or number, so "   " or "!!!" are rejected. */
    public static boolean hasReviewContent(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    // ---------- Helpers ----------

    /*
     * The reviews that have text, joined with their author. The sort option decides the order:
     *  - Most Recent: last 30 days only, newest first
     *  - Most Relevant: longest text first (more detail helps readers), ties go to the newest
     *  - All Time: everything, oldest first
     */
    private List<PlaceReview> loadWrittenReviews(SQLiteDatabase db, String placeId, long userId,
                                                 SortOrder sortOrder) {
        long now = System.currentTimeMillis();
        String sql = "SELECT u.full_name, r.user_id, r.rating, r.comment, " + LAST_CHANGE + " "
                + "FROM reviews r JOIN users u ON u._id = r.user_id "
                + "WHERE r.place_id = ? AND r.comment <> ''";
        List<String> args = new ArrayList<>();
        args.add(placeId);

        switch (sortOrder) {
            case MOST_RECENT:
                // The cutoff is passed as text, so CAST turns it back into a number before comparing
                sql += " AND " + LAST_CHANGE + " >= CAST(? AS INTEGER) ORDER BY " + LAST_CHANGE + " DESC, r._id DESC";
                args.add(String.valueOf(now - RECENT_DAYS * DAY_MILLIS));
                break;
            case MOST_RELEVANT:
                sql += " ORDER BY LENGTH(r.comment) DESC, " + LAST_CHANGE + " DESC, r._id DESC";
                break;
            default:   // ALL_TIME
                sql += " ORDER BY " + LAST_CHANGE + " ASC, r._id ASC";
                break;
        }

        List<PlaceReview> reviews = new ArrayList<>();
        try (Cursor cursor = db.rawQuery(sql, args.toArray(new String[0]))) {
            while (cursor.moveToNext()) {
                // Example: "2 days ago"
                String timeAgo = DateUtils.getRelativeTimeSpanString(
                        cursor.getLong(4), now, DateUtils.MINUTE_IN_MILLIS).toString();
                reviews.add(new PlaceReview(cursor.getString(0), cursor.getInt(2), cursor.getString(3),
                        timeAgo, cursor.getLong(1) == userId));
            }
        }
        return reviews;
    }
}
