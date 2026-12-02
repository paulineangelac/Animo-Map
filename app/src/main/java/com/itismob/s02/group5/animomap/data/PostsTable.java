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
    public static final String COLUMN_TITLE = "title";                // the place name for recommendations
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_PLACE_ID = "place_id";          // an existing place (PlacesTable), null for none
    public static final String COLUMN_PLACE_NAME = "place_name";      // location as shown on the post, "" for none
    public static final String COLUMN_LATITUDE = "latitude";          // a pin the student dropped, null for none
    public static final String COLUMN_LONGITUDE = "longitude";
    public static final String COLUMN_PUBLICATION_STATUS = "publication_status";  // one of the PUBLICATION_ values below
    public static final String COLUMN_MAP_STATUS = "map_status";      // one of the STATUS_ values below
    public static final String COLUMN_APPROVED_PLACE_ID = "approved_place_id";    // the map place an approved recommendation became
    public static final String COLUMN_MAP_REVIEWED_BY = "map_reviewed_by";        // the moderator who approved or rejected it
    public static final String COLUMN_MAP_REVIEWED_AT = "map_reviewed_at";
    public static final String COLUMN_CREATED_AT = "created_at";      // milliseconds since 1970
    public static final String COLUMN_UPDATED_AT = "updated_at";      // last edit, null if never edited

    // Post types: the same names as CommunityPostType in the Community screens
    public static final String TYPE_PLACE_RECOMMENDATION = "POI_RECOMMENDATION";
    public static final String TYPE_CAMPUS_UPDATES = "CAMPUS_UPDATES";
    public static final String TYPE_CAMPUS_TIPS = "CAMPUS_TIPS";
    public static final String TYPE_GENERAL_DISCUSSION = "GENERAL_DISCUSSION";

    // Publication: whether the post shows in the feed. New posts are PUBLISHED right away.
    // Moderators only decide two things: removing reported posts (REMOVED), and whether a
    // New Place Recommendation goes on the map (map_status below).
    // REMOVED posts are kept (so reports still point to them) but never shown.
    public static final String PUBLICATION_PUBLISHED = "PUBLISHED";
    public static final String PUBLICATION_REMOVED = "REMOVED";

    // Map approval status: the same names as MyPost on the Profile screen.
    // Only New Place Recommendations go through map approval. Other posts stay NONE.
    public static final String STATUS_NONE = "NONE";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    public static final String CREATE_TABLE = createTable(TABLE_NAME);

    private static final long MINUTE_MILLIS = 60L * 1000;
    private static final long DAY_MILLIS = 24L * 60 * MINUTE_MILLIS;

    private PostsTable() {
    }

    /*
     * CREATE TABLE with any table name. The version 4 upgrade builds the new table under a
     * temporary name, copies the old rows over, then renames it to "posts".
     *
     * author_id must be a real account. If an account is ever deleted, its posts go with it.
     * place_id and approved_place_id must be real places. CHECK only allows the values listed above.
     */
    static String createTable(String tableName) {
        return "CREATE TABLE " + tableName + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_AUTHOR_ID + " INTEGER NOT NULL REFERENCES "
                + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
                + COLUMN_POST_TYPE + " TEXT NOT NULL CHECK (" + COLUMN_POST_TYPE + " IN ('"
                + TYPE_PLACE_RECOMMENDATION + "', '" + TYPE_CAMPUS_UPDATES + "', '"
                + TYPE_CAMPUS_TIPS + "', '" + TYPE_GENERAL_DISCUSSION + "')), "
                + COLUMN_TITLE + " TEXT NOT NULL DEFAULT '', "
                + COLUMN_DESCRIPTION + " TEXT NOT NULL, "
                + COLUMN_PLACE_ID + " TEXT REFERENCES "
                + PlacesTable.TABLE_NAME + "(" + PlacesTable.COLUMN_ID + ") ON DELETE SET NULL, "
                + COLUMN_PLACE_NAME + " TEXT NOT NULL DEFAULT '', "
                + COLUMN_LATITUDE + " REAL, "
                + COLUMN_LONGITUDE + " REAL, "
                + COLUMN_PUBLICATION_STATUS + " TEXT NOT NULL DEFAULT '" + PUBLICATION_PUBLISHED + "' CHECK ("
                + COLUMN_PUBLICATION_STATUS + " IN ('" + PUBLICATION_PUBLISHED + "', '"
                + PUBLICATION_REMOVED + "')), "
                + COLUMN_MAP_STATUS + " TEXT NOT NULL DEFAULT '" + STATUS_NONE + "' CHECK ("
                + COLUMN_MAP_STATUS + " IN ('" + STATUS_NONE + "', '" + STATUS_PENDING + "', '"
                + STATUS_APPROVED + "', '" + STATUS_REJECTED + "')), "
                + COLUMN_APPROVED_PLACE_ID + " TEXT REFERENCES "
                + PlacesTable.TABLE_NAME + "(" + PlacesTable.COLUMN_ID + ") ON DELETE SET NULL, "
                + COLUMN_MAP_REVIEWED_BY + " INTEGER REFERENCES "
                + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE SET NULL, "
                + COLUMN_MAP_REVIEWED_AT + " INTEGER, "
                + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
                + COLUMN_UPDATED_AT + " INTEGER)";
    }

    /*
     * DEMO POSTS 1 to 5: Alex (2) and Mika (3) only, so they are safe to add when upgrading an
     * older database. Alex has one recommendation in each map status, so every badge can be seen.
     */
    static void insertDemoPosts(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertPost(db, 1, 2, TYPE_PLACE_RECOMMENDATION, "Quiet study nook, Henry Sy 7F",
                "A few tables by the windows on the 7th floor. Usually empty in the morning.",
                "henry_sy", "Henry Sy Sr. Hall", STATUS_PENDING, now - 2 * DAY_MILLIS);
        insertPost(db, 2, 2, TYPE_CAMPUS_TIPS, "A quiet place to study",
                "The library is quietest before 10 AM.",
                "henry_sy_library", "Henry Sy Sr. Hall Library", STATUS_NONE, now - 3 * DAY_MILLIS);
        insertPost(db, 3, 2, TYPE_PLACE_RECOMMENDATION, "Lugaw stall on Agno St.",
                "Cheap, filling lugaw near the Agno gate.",
                null, "Agno St.", STATUS_APPROVED, now - 7 * DAY_MILLIS);
        insertPost(db, 4, 2, TYPE_PLACE_RECOMMENDATION, "Andrew Hall rooftop",
                "Great view of the campus.",
                "andrew", "Br. Andrew Gonzalez Hall", STATUS_REJECTED, now - 14 * DAY_MILLIS);

        insertPost(db, 5, 3, TYPE_CAMPUS_TIPS, "Quiet seats near the Learning Commons",
                "The tables beside the windows are cool, quiet, and usually open before 10 AM.",
                "henry_sy", "Henry Sy Sr. Hall · Level 6", STATUS_NONE, now - 12 * MINUTE_MILLIS);

        addDemoReviewDetails(db);
    }

    /*
     * DEMO REVIEW DETAILS for posts 1 to 5: the moderator's decisions and the dropped pin.
     * Also used by the version 4 upgrade, since older databases already have posts 1 to 5.
     */
    static void addDemoReviewDetails(SQLiteDatabase db) {
        // Post 3 (approved): Alex dropped a pin on Agno St. It became the lugaw stall on the map.
        db.execSQL("UPDATE " + TABLE_NAME + " SET "
                + COLUMN_LATITUDE + " = 14.56585, " + COLUMN_LONGITUDE + " = 120.99220, "
                + COLUMN_APPROVED_PLACE_ID + " = '" + PlacesTable.DEMO_LUGAW_STALL + "', "
                + COLUMN_MAP_REVIEWED_BY + " = 1, "
                + COLUMN_MAP_REVIEWED_AT + " = " + COLUMN_CREATED_AT + " + " + DAY_MILLIS
                + " WHERE " + COLUMN_ID + " = 3 AND " + COLUMN_MAP_STATUS + " = '" + STATUS_APPROVED + "'");

        // Post 4 (rejected): reviewed by the moderator, so it never became a map place
        db.execSQL("UPDATE " + TABLE_NAME + " SET "
                + COLUMN_MAP_REVIEWED_BY + " = 1, "
                + COLUMN_MAP_REVIEWED_AT + " = " + COLUMN_CREATED_AT + " + " + DAY_MILLIS
                + " WHERE " + COLUMN_ID + " = 4 AND " + COLUMN_MAP_STATUS + " = '" + STATUS_REJECTED + "'");
    }

    /*
     * MORE DEMO POSTS 6 to 13: the Community feed's sample authors (accounts 4 to 9).
     * Only added to a brand-new database (see AnimoMapDatabase.onCreate).
     */
    static void insertMoreDemoPosts(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertPost(db, 6, 4, TYPE_PLACE_RECOMMENDATION, "Covered benches with charging nearby",
                "Good for short waits between classes. Moderate noise at lunchtime.",
                "velasco", "Velasco Hall · South side", STATUS_PENDING, now - 38 * MINUTE_MILLIS);
        insertPost(db, 7, 5, TYPE_PLACE_RECOMMENDATION, "A calm spot between afternoon classes",
                "The lounge has a few open seats after lunch and is close to the elevators.",
                "gokongwei", "Gokongwei Hall · Level 3 lounge", STATUS_PENDING, now - 54 * MINUTE_MILLIS);
        insertPost(db, 8, 6, TYPE_CAMPUS_TIPS, "Small study nook away from the elevators",
                "There are two tables at the end of the hallway. It is usually quieter after 3 PM.",
                "andrew", "Br. Andrew Gonzalez Hall · Level 7", STATUS_NONE, now - 75 * MINUTE_MILLIS);
        insertPost(db, 9, 7, TYPE_CAMPUS_TIPS, "Shaded waiting area near the side entrance",
                "A handy place to wait for friends when it rains. Please keep the walkway clear.",
                "yuchengco", "Yuchengco Hall · Ground floor", STATUS_NONE, now - 145 * MINUTE_MILLIS);
        insertPost(db, 10, 8, TYPE_CAMPUS_UPDATES, "Water refill station near the lobby",
                "The refill station is beside the lobby seating area and was working this morning.",
                "miguel", "Miguel Hall · Ground floor", STATUS_NONE, now - 240 * MINUTE_MILLIS);

        // Mika's approved recommendation: it became the Connon benches place on the map
        insertPost(db, 11, 3, TYPE_PLACE_RECOMMENDATION, "Garden benches by Br. Connon Hall",
                "Shaded benches beside the garden. A good place to wait for friends.",
                "connon", "Br. Connon Hall", STATUS_APPROVED, now - 4 * DAY_MILLIS);
        db.execSQL("UPDATE " + TABLE_NAME + " SET "
                + COLUMN_APPROVED_PLACE_ID + " = '" + PlacesTable.DEMO_CONNON_BENCHES + "', "
                + COLUMN_MAP_REVIEWED_BY + " = 1, "
                + COLUMN_MAP_REVIEWED_AT + " = " + (now - 2 * DAY_MILLIS)
                + " WHERE " + COLUMN_ID + " = 11");

        // Jay's spam post: still in the feed, with open reports (ReportsTable)
        insertPost(db, 12, 9, TYPE_GENERAL_DISCUSSION, "Selling reviewers, DM me!",
                "Complete reviewers for every major subject. Message me for prices.",
                null, "", STATUS_NONE, now - DAY_MILLIS);

        // Jay's removed post: a moderator removed it, so it must not show anywhere
        insertPost(db, 13, 9, TYPE_GENERAL_DISCUSSION, "Free load, click the link in my bio",
                "Limited slots only.",
                null, "", STATUS_NONE, now - 2 * DAY_MILLIS);
        db.execSQL("UPDATE " + TABLE_NAME + " SET "
                + COLUMN_PUBLICATION_STATUS + " = '" + PUBLICATION_REMOVED + "'"
                + " WHERE " + COLUMN_ID + " = 13");
    }

    // ---------- Helpers ----------

    private static void insertPost(SQLiteDatabase db, long id, long authorId, String postType, String title,
                                   String description, String placeId, String placeName,
                                   String mapStatus, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_AUTHOR_ID, authorId);
        values.put(COLUMN_POST_TYPE, postType);
        values.put(COLUMN_TITLE, title);
        values.put(COLUMN_DESCRIPTION, description);
        values.put(COLUMN_PLACE_ID, placeId);   // null means no place
        values.put(COLUMN_PLACE_NAME, placeName);
        values.put(COLUMN_MAP_STATUS, mapStatus);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
