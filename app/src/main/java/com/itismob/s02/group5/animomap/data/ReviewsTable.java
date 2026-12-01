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
    public static final String COLUMN_PLACE_ID = "place_id";        // map place ID (CampusMapData)
    public static final String COLUMN_RATING = "rating";            // 1 to 5 stars
    public static final String COLUMN_COMMENT = "comment";          // "" when the student only rated
    public static final String COLUMN_CREATED_AT = "created_at";    // milliseconds since 1970

    // user_id must be a real account. If an account is ever deleted, its reviews go with it.
    // UNIQUE: a student has only one review per place. Rating again replaces it.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_USER_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_PLACE_ID + " TEXT NOT NULL, "
            + COLUMN_RATING + " INTEGER NOT NULL CHECK (" + COLUMN_RATING + " BETWEEN 1 AND 5), "
            + COLUMN_COMMENT + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
            + "UNIQUE (" + COLUMN_USER_ID + ", " + COLUMN_PLACE_ID + "))";

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private ReviewsTable() {
    }

    /*
     * DEMO REVIEWS: for the demo accounts in UsersTable (Alex is 2, Mika is 3).
     */
    static void insertDemoReviews(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertReview(db, 2, "henry_sy_library", 4, "Comfortable and quiet.", now - DAY_MILLIS);
        insertReview(db, 2, "velasco_patio", 3, "Gets noisy at lunch.", now - 4 * DAY_MILLIS);

        insertReview(db, 3, "henry_sy_library", 5, "My go-to place during finals week.", now - 2 * DAY_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertReview(SQLiteDatabase db, long userId, String placeId, int rating,
                                     String comment, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_USER_ID, userId);
        values.put(COLUMN_PLACE_ID, placeId);
        values.put(COLUMN_RATING, rating);
        values.put(COLUMN_COMMENT, comment);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
