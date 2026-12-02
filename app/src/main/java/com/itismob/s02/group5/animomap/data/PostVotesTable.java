package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The post_votes table: one row per upvote. A post's vote count is the number of its rows.
 * Removing an upvote deletes the row.
 */
public final class PostVotesTable {

    public static final String TABLE_NAME = "post_votes";

    public static final String COLUMN_POST_ID = "post_id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_CREATED_AT = "created_at";    // milliseconds since 1970

    // The primary key is the post and the user together, so each student can upvote a post only once.
    // If the post or account is deleted, its votes go with it.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_POST_ID + " INTEGER NOT NULL REFERENCES "
            + PostsTable.TABLE_NAME + "(" + PostsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_USER_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
            + "PRIMARY KEY (" + COLUMN_POST_ID + ", " + COLUMN_USER_ID + "))";

    private static final long MINUTE_MILLIS = 60L * 1000;

    private PostVotesTable() {
    }

    /*
     * DEMO VOTES: different counts per post, so Most Popular sorting can be tested.
     * Only added to a brand-new database.
     */
    static void insertDemoVotes(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertVotes(db, 6, now, 2, 3, 5, 6, 7, 8);   // Bea's Velasco benches: 6 votes
        insertVotes(db, 5, now, 2, 4, 5, 6, 8);      // Mika's Learning Commons tip: 5 votes
        insertVotes(db, 7, now, 3, 4, 6);            // Luis's Gokongwei lounge: 3 votes
        insertVotes(db, 11, now, 2, 4, 5);           // Mika's approved Connon benches: 3 votes
        insertVotes(db, 2, now, 3, 4);               // Alex's library tip: 2 votes
        insertVotes(db, 8, now, 2, 3);               // Ana's Andrew study nook: 2 votes
        insertVotes(db, 9, now, 8);                  // Carlo's Yuchengco waiting area: 1 vote
        // Post 10 (Nina's water refill) has no votes yet
    }

    // ---------- Helpers ----------

    private static void insertVotes(SQLiteDatabase db, long postId, long now, long... userIds) {
        for (long userId : userIds) {
            ContentValues values = new ContentValues();
            values.put(COLUMN_POST_ID, postId);
            values.put(COLUMN_USER_ID, userId);
            values.put(COLUMN_CREATED_AT, now - 5 * MINUTE_MILLIS);
            db.insertOrThrow(TABLE_NAME, null, values);
        }
    }
}
