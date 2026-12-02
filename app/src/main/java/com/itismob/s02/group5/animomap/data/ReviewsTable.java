package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The reviews table: one star rating (and optional written review) per student per place.
 */
public final class ReviewsTable {

    public static final String TABLE_NAME = "reviews";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_USER_ID = "user_id";          // the account that wrote it
    public static final String COLUMN_PLACE_ID = "place_id";        // the place (PlacesTable)
    public static final String COLUMN_RATING = "rating";            // 1 to 5 stars
    public static final String COLUMN_COMMENT = "comment";          // "" when the student only rated
    public static final String COLUMN_CREATED_AT = "created_at";    // milliseconds since 1970
    public static final String COLUMN_UPDATED_AT = "updated_at";    // last edit, null if never edited

    public static final String CREATE_TABLE = createTable(TABLE_NAME);

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private ReviewsTable() {
    }

    /*
     * CREATE TABLE with any table name (the version 4 upgrade uses a temporary name).
     *
     * user_id and place_id must be real. If the account or place is deleted, its reviews go with it.
     * UNIQUE: a student has only one review per place. Editing changes that same row.
     */
    static String createTable(String tableName) {
        return "CREATE TABLE " + tableName + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_USER_ID + " INTEGER NOT NULL REFERENCES "
                + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
                + COLUMN_PLACE_ID + " TEXT NOT NULL REFERENCES "
                + PlacesTable.TABLE_NAME + "(" + PlacesTable.COLUMN_ID + ") ON DELETE CASCADE, "
                + COLUMN_RATING + " INTEGER NOT NULL CHECK (" + COLUMN_RATING + " BETWEEN 1 AND 5), "
                + COLUMN_COMMENT + " TEXT NOT NULL DEFAULT '', "
                + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
                + COLUMN_UPDATED_AT + " INTEGER, "
                + "UNIQUE (" + COLUMN_USER_ID + ", " + COLUMN_PLACE_ID + "))";
    }

    /*
     * DEMO REVIEWS 1 to 3: Alex (2) and Mika (3) only, so they are safe to add when upgrading.
     */
    static void insertDemoReviews(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertReview(db, 1, 2, "henry_sy_library", 4, "Comfortable and quiet.", now - DAY_MILLIS);
        insertReview(db, 2, 2, "velasco_patio", 3, "Gets noisy at lunch.", now - 4 * DAY_MILLIS);
        insertReview(db, 3, 3, "henry_sy_library", 5, "My go-to place during finals week.", now - 2 * DAY_MILLIS);
    }

    /*
     * MORE DEMO REVIEWS 4 to 11: several students per place, a rating with no text,
     * and reviews of the two community places. Only added to a brand-new database.
     * Many places are left with no reviews on purpose.
     */
    static void insertMoreDemoReviews(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertReview(db, 4, 4, "agno_food_court", 4, "Big servings for the price. Long lines at lunch.", now - DAY_MILLIS);
        insertReview(db, 5, 5, "agno_food_court", 5, "Best place for a quick meal between classes.", now - 5 * DAY_MILLIS);
        insertReview(db, 6, 6, "agno_food_court", 3, "", now - 9 * DAY_MILLIS);   // rated only, no text
        insertReview(db, 7, 5, "gokongwei", 4, "Easy to find your room, rooms are cold though.", now - 3 * DAY_MILLIS);
        insertReview(db, 8, 7, "st_lasalle", 5, "Beautiful building and a good meeting spot.", now - 4 * DAY_MILLIS);
        insertReview(db, 9, 8, "gokongwei_restroom", 4, "Clean and rarely crowded.", now - 3 * DAY_MILLIS);
        insertReview(db, 10, 3, PlacesTable.DEMO_LUGAW_STALL, 5, "Cheap and filling. Go early.", now - 5 * DAY_MILLIS);
        insertReview(db, 11, 4, PlacesTable.DEMO_CONNON_BENCHES, 4, "Shaded most of the afternoon.", now - DAY_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertReview(SQLiteDatabase db, long id, long userId, String placeId, int rating,
                                     String comment, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_USER_ID, userId);
        values.put(COLUMN_PLACE_ID, placeId);
        values.put(COLUMN_RATING, rating);
        values.put(COLUMN_COMMENT, comment);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
