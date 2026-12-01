package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The posts table: one row per Community post.
 * New Place Recommendations also keep their map approval status here.
 */
public final class PostsTable {

    public static final String TABLE_NAME = "posts";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_AUTHOR_ID = "author_id";        // the account that posted it
    public static final String COLUMN_POST_TYPE = "post_type";        // one of the TYPE_ values below
    public static final String COLUMN_TITLE = "title";                // place name for recommendations, "" otherwise
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_PLACE_ID = "place_id";          // map place ID (CampusMapData), "" for none
    public static final String COLUMN_PLACE_NAME = "place_name";      // place name as shown on the post, "" for none
    public static final String COLUMN_LATITUDE = "latitude";          // pinned location, null for none
    public static final String COLUMN_LONGITUDE = "longitude";
    public static final String COLUMN_MAP_STATUS = "map_status";      // one of the STATUS_ values below
    public static final String COLUMN_CREATED_AT = "created_at";      // milliseconds since 1970

    // Post types: the same names as CommunityPostType in the Community screens
    public static final String TYPE_PLACE_RECOMMENDATION = "POI_RECOMMENDATION";
    public static final String TYPE_CAMPUS_UPDATES = "CAMPUS_UPDATES";
    public static final String TYPE_CAMPUS_TIPS = "CAMPUS_TIPS";
    public static final String TYPE_GENERAL_DISCUSSION = "GENERAL_DISCUSSION";

    // Map approval status: the same names as MyPost on the Profile screen.
    // Only New Place Recommendations go through map approval. Other posts stay NONE.
    public static final String STATUS_NONE = "NONE";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    // author_id must be a real account. If an account is ever deleted, its posts go with it.
    // CHECK only allows the post types and statuses listed above.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_AUTHOR_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_POST_TYPE + " TEXT NOT NULL CHECK (" + COLUMN_POST_TYPE + " IN ('"
            + TYPE_PLACE_RECOMMENDATION + "', '" + TYPE_CAMPUS_UPDATES + "', '"
            + TYPE_CAMPUS_TIPS + "', '" + TYPE_GENERAL_DISCUSSION + "')), "
            + COLUMN_TITLE + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_DESCRIPTION + " TEXT NOT NULL, "
            + COLUMN_PLACE_ID + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_PLACE_NAME + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_LATITUDE + " REAL, "
            + COLUMN_LONGITUDE + " REAL, "
            + COLUMN_MAP_STATUS + " TEXT NOT NULL DEFAULT '" + STATUS_NONE + "' CHECK ("
            + COLUMN_MAP_STATUS + " IN ('" + STATUS_NONE + "', '" + STATUS_PENDING + "', '"
            + STATUS_APPROVED + "', '" + STATUS_REJECTED + "')), "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL)";

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private PostsTable() {
    }

    /*
     * DEMO POSTS: for the demo accounts in UsersTable (Alex is 2, Mika is 3).
     * Alex has one recommendation in each map status, so every badge can be seen on Profile.
     */
    static void insertDemoPosts(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertPost(db, 2, TYPE_PLACE_RECOMMENDATION, "Quiet study nook, Henry Sy 7F",
                "A few tables by the windows on the 7th floor. Usually empty in the morning.",
                "henry_sy", "Henry Sy Sr. Hall", STATUS_PENDING, now - 2 * DAY_MILLIS);
        insertPost(db, 2, TYPE_CAMPUS_TIPS, "A quiet place to study",
                "The library is quietest before 10 AM.",
                "henry_sy_library", "Henry Sy Sr. Hall Library", STATUS_NONE, now - 3 * DAY_MILLIS);
        insertPost(db, 2, TYPE_PLACE_RECOMMENDATION, "Lugaw stall on Agno St.",
                "Cheap, filling lugaw near the Agno gate.",
                "", "Agno St.", STATUS_APPROVED, now - 7 * DAY_MILLIS);
        insertPost(db, 2, TYPE_PLACE_RECOMMENDATION, "Andrew Hall rooftop",
                "Great view of the campus.",
                "andrew", "Br. Andrew Gonzalez Hall", STATUS_REJECTED, now - 14 * DAY_MILLIS);

        insertPost(db, 3, TYPE_CAMPUS_TIPS, "Quiet seats near the Learning Commons",
                "The tables beside the windows are cool, quiet, and usually open before 10 AM.",
                "henry_sy", "Henry Sy Sr. Hall", STATUS_NONE, now - DAY_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertPost(SQLiteDatabase db, long authorId, String postType, String title,
                                   String description, String placeId, String placeName,
                                   String mapStatus, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_AUTHOR_ID, authorId);
        values.put(COLUMN_POST_TYPE, postType);
        values.put(COLUMN_TITLE, title);
        values.put(COLUMN_DESCRIPTION, description);
        values.put(COLUMN_PLACE_ID, placeId);
        values.put(COLUMN_PLACE_NAME, placeName);
        values.put(COLUMN_MAP_STATUS, mapStatus);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
