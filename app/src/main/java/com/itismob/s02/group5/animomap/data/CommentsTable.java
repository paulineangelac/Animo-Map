package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The comments table: one row per comment on a Community post.
 */
public final class CommentsTable {

    public static final String TABLE_NAME = "comments";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_POST_ID = "post_id";
    public static final String COLUMN_AUTHOR_ID = "author_id";
    public static final String COLUMN_CONTENT = "content";
    public static final String COLUMN_CREATED_AT = "created_at";    // milliseconds since 1970
    public static final String COLUMN_UPDATED_AT = "updated_at";    // last edit, null if never edited

    // post_id and author_id must be real. If the post or account is deleted, its comments go with it.
    // CHECK blocks blank comments (only spaces), both when adding and when editing.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_POST_ID + " INTEGER NOT NULL REFERENCES "
            + PostsTable.TABLE_NAME + "(" + PostsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_AUTHOR_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_CONTENT + " TEXT NOT NULL CHECK (length(trim(" + COLUMN_CONTENT + ")) > 0), "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
            + COLUMN_UPDATED_AT + " INTEGER)";

    private static final long MINUTE_MILLIS = 60L * 1000;

    private CommentsTable() {
    }

    /*
     * DEMO COMMENTS: short conversations on the demo posts. Comment 3 was edited.
     * Only added to a brand-new database.
     */
    static void insertDemoComments(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        // Post 5: Mika's Learning Commons tip (posted 12 minutes ago)
        insertComment(db, 1, 5, 4, "The window side is my favorite too.", now - 10 * MINUTE_MILLIS);
        insertComment(db, 2, 5, 2, "Is there an outlet near the corner?", now - 8 * MINUTE_MILLIS);
        insertComment(db, 3, 5, 3, "There are a couple along the wall, near the end tables.", now - 6 * MINUTE_MILLIS);
        insertComment(db, 4, 5, 5, "Saved this for finals week.", now - 2 * MINUTE_MILLIS);

        // Post 6: Bea's Velasco benches (posted 38 minutes ago)
        insertComment(db, 5, 6, 8, "Useful when it starts raining between classes.", now - 30 * MINUTE_MILLIS);
        insertComment(db, 6, 6, 6, "Are the outlets beside the benches?", now - 25 * MINUTE_MILLIS);
        insertComment(db, 7, 6, 4, "Look near the wall on the south side.", now - 20 * MINUTE_MILLIS);

        // Post 7: Luis's Gokongwei lounge (posted 54 minutes ago)
        insertComment(db, 8, 7, 6, "How close is it to the elevators?", now - 50 * MINUTE_MILLIS);
        insertComment(db, 9, 7, 5, "It's just off the elevator landing.", now - 45 * MINUTE_MILLIS);

        // Post 10: Nina's water refill station (posted 4 hours ago)
        insertComment(db, 10, 10, 7, "I found it next to the lobby seats. Thanks!", now - 200 * MINUTE_MILLIS);

        // Post 11: Mika's approved Connon benches
        insertComment(db, 11, 11, 2, "Glad this made it onto the map!", now - 2 * 24 * 60 * MINUTE_MILLIS);

        // Comment 3 was edited a minute after it was posted
        db.execSQL("UPDATE " + TABLE_NAME + " SET " + COLUMN_UPDATED_AT + " = "
                + (now - 5 * MINUTE_MILLIS) + " WHERE " + COLUMN_ID + " = 3");
    }

    // ---------- Helpers ----------

    private static void insertComment(SQLiteDatabase db, long id, long postId, long authorId,
                                      String content, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_POST_ID, postId);
        values.put(COLUMN_AUTHOR_ID, authorId);
        values.put(COLUMN_CONTENT, content);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
