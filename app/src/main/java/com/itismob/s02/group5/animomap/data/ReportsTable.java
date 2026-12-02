package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The reports table: one row per student report of a Community post.
 * Reports about the same post are grouped in the moderator queue by post_id.
 */
public final class ReportsTable {

    public static final String TABLE_NAME = "reports";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_POST_ID = "post_id";          // the reported post
    public static final String COLUMN_REPORTER_ID = "reporter_id";  // the student who reported it
    public static final String COLUMN_REASON = "reason";
    public static final String COLUMN_STATUS = "status";            // one of the STATUS_ values below
    public static final String COLUMN_DECIDED_BY = "decided_by";    // the moderator, null while OPEN
    public static final String COLUMN_DECIDED_AT = "decided_at";    // null while OPEN
    public static final String COLUMN_CREATED_AT = "created_at";    // milliseconds since 1970

    // OPEN: waiting for a moderator. KEPT: the post stays. REMOVED: the post was removed.
    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_KEPT = "KEPT";
    public static final String STATUS_REMOVED = "REMOVED";

    // post_id and reporter_id must be real. If the post or account is deleted, its reports go with it.
    // UNIQUE: a student can report the same post only once.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_POST_ID + " INTEGER NOT NULL REFERENCES "
            + PostsTable.TABLE_NAME + "(" + PostsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_REPORTER_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_REASON + " TEXT NOT NULL CHECK (length(trim(" + COLUMN_REASON + ")) > 0), "
            + COLUMN_STATUS + " TEXT NOT NULL DEFAULT '" + STATUS_OPEN + "' CHECK ("
            + COLUMN_STATUS + " IN ('" + STATUS_OPEN + "', '" + STATUS_KEPT + "', '" + STATUS_REMOVED + "')), "
            + COLUMN_DECIDED_BY + " INTEGER REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE SET NULL, "
            + COLUMN_DECIDED_AT + " INTEGER, "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
            + "UNIQUE (" + COLUMN_POST_ID + ", " + COLUMN_REPORTER_ID + "))";

    private static final long HOUR_MILLIS = 60L * 60 * 1000;

    private ReportsTable() {
    }

    /*
     * DEMO REPORTS: open reports for the queue, plus one KEPT and one REMOVED decision.
     * Every report points to a real demo post. Only added to a brand-new database.
     */
    static void insertDemoReports(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        // Post 12 (Jay's spam): 4 open reports
        insertReport(db, 1, 12, 2, "Spam or selling", now - 20 * HOUR_MILLIS);
        insertReport(db, 2, 12, 4, "Spam or selling", now - 18 * HOUR_MILLIS);
        insertReport(db, 3, 12, 5, "Spam or selling", now - 10 * HOUR_MILLIS);
        insertReport(db, 4, 12, 6, "Spam or selling", now - 3 * HOUR_MILLIS);

        // Post 9 (Carlo's waiting area): 2 open reports
        insertReport(db, 5, 9, 3, "Wrong location", now - 2 * HOUR_MILLIS);
        insertReport(db, 6, 9, 8, "Wrong location", now - HOUR_MILLIS);

        // Post 10 (Nina's water refill): 1 open report
        insertReport(db, 7, 10, 5, "Out of date: the station isn't working", now - HOUR_MILLIS);

        // Post 8 (Ana's study nook): reported, but the moderator kept it
        insertReport(db, 8, 8, 9, "Spam or selling", now - 5 * HOUR_MILLIS);
        decide(db, 8, STATUS_KEPT, now - 4 * HOUR_MILLIS);

        // Post 13 (Jay's removed post): the moderator removed it
        insertReport(db, 9, 13, 8, "Scam or misleading link", now - 40 * HOUR_MILLIS);
        decide(db, 9, STATUS_REMOVED, now - 36 * HOUR_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertReport(SQLiteDatabase db, long id, long postId, long reporterId,
                                     String reason, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_POST_ID, postId);
        values.put(COLUMN_REPORTER_ID, reporterId);
        values.put(COLUMN_REASON, reason);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }

    // Records the demo moderator's (account 1) decision on a report
    private static void decide(SQLiteDatabase db, long reportId, String status, long decidedAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_STATUS, status);
        values.put(COLUMN_DECIDED_BY, 1);
        values.put(COLUMN_DECIDED_AT, decidedAt);
        db.update(TABLE_NAME, values, COLUMN_ID + " = ?", new String[]{String.valueOf(reportId)});
    }
}
