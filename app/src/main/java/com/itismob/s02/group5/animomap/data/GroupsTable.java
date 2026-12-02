package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The campus_groups table: one row per private group (circle).
 * Named "campus_groups" because GROUP and GROUPS are SQL keywords.
 * Who is in each group is saved in GroupMembersTable.
 */
public final class GroupsTable {

    public static final String TABLE_NAME = "campus_groups";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_DESCRIPTION = "description";     // "" for none
    public static final String COLUMN_INVITE_CODE = "invite_code";     // 6 characters, e.g. "THS2BD"
    public static final String COLUMN_CREATOR_ID = "creator_id";       // the account that made the group
    public static final String COLUMN_CREATED_AT = "created_at";       // milliseconds since 1970

    // The same limits as GroupsDataSource (NAME_MIN_LENGTH, NAME_MAX_LENGTH, DESCRIPTION_MAX_LENGTH, CODE_LENGTH)
    // UNIQUE: no two groups share an invite code. If the creator's account is deleted, the group goes with it.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_NAME + " TEXT NOT NULL CHECK (length(trim(" + COLUMN_NAME + ")) BETWEEN 3 AND 40), "
            + COLUMN_DESCRIPTION + " TEXT NOT NULL DEFAULT '' CHECK (length(" + COLUMN_DESCRIPTION + ") <= 120), "
            + COLUMN_INVITE_CODE + " TEXT NOT NULL UNIQUE CHECK (length(" + COLUMN_INVITE_CODE + ") = 6), "
            + COLUMN_CREATOR_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL)";

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private GroupsTable() {
    }

    /*
     * DEMO GROUPS: the same groups and invite codes as GroupsDataSource, plus a one-member group.
     * Members are added in GroupMembersTable. Only added to a brand-new database.
     */
    static void insertDemoGroups(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertGroup(db, 1, "CCS Friends", "Lunch plans and study breaks for CCS blockmates.",
                "CCS4FR", 3, now - 30 * DAY_MILLIS);
        insertGroup(db, 2, "Between Classes", "Find each other during breaks.",
                "BTW8CL", 5, now - 14 * DAY_MILLIS);
        insertGroup(db, 3, "Study Squad", "",
                "STD3SQ", 2, now - 7 * DAY_MILLIS);
        insertGroup(db, 4, "Thesis Buddies", "Accountability group for thesis writing.",
                "THS2BD", 8, now - 3 * DAY_MILLIS);
        insertGroup(db, 5, "Archers Watch Party", "Meet up for UAAP games.",
                "GREEN5", 5, now - 2 * DAY_MILLIS);
        insertGroup(db, 6, "Psych Reading Group", "Weekly readings for Psych majors.",
                "PSY7RG", 6, now - DAY_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertGroup(SQLiteDatabase db, long id, String name, String description,
                                    String inviteCode, long creatorId, long createdAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_NAME, name);
        values.put(COLUMN_DESCRIPTION, description);
        values.put(COLUMN_INVITE_CODE, inviteCode);
        values.put(COLUMN_CREATOR_ID, creatorId);
        values.put(COLUMN_CREATED_AT, createdAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
