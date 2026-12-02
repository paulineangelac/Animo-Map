package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The group_members table: one row per student in a group. Leaving a group deletes the row.
 */
public final class GroupMembersTable {

    public static final String TABLE_NAME = "group_members";

    public static final String COLUMN_GROUP_ID = "group_id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_ROLE = "role";              // one of the ROLE_ values below
    public static final String COLUMN_JOINED_AT = "joined_at";    // milliseconds since 1970

    // The student who created the group is its OWNER. Everyone who joins with the code is a MEMBER.
    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_MEMBER = "MEMBER";

    // The primary key is the group and the user together, so a student can't join the same group twice.
    // If the group or account is deleted, the membership goes with it.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_GROUP_ID + " INTEGER NOT NULL REFERENCES "
            + GroupsTable.TABLE_NAME + "(" + GroupsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_USER_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_ROLE + " TEXT NOT NULL DEFAULT '" + ROLE_MEMBER + "' CHECK ("
            + COLUMN_ROLE + " IN ('" + ROLE_OWNER + "', '" + ROLE_MEMBER + "')), "
            + COLUMN_JOINED_AT + " INTEGER NOT NULL, "
            + "PRIMARY KEY (" + COLUMN_GROUP_ID + ", " + COLUMN_USER_ID + "))";

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private GroupMembersTable() {
    }

    /*
     * DEMO MEMBERSHIPS: the first user ID in each list is the group's owner.
     * Alex (2) is in CCS Friends, Between Classes, and Study Squad, like "me" in GroupsDataSource.
     * Jay (9) and the moderator (1) are in no groups. Psych Reading Group has only its owner.
     */
    static void insertDemoMembers(SQLiteDatabase db) {
        long now = System.currentTimeMillis();

        insertMembers(db, 1, now - 30 * DAY_MILLIS, 3, 8, 7, 2);      // CCS Friends
        insertMembers(db, 2, now - 14 * DAY_MILLIS, 5, 6, 4, 3, 2);   // Between Classes
        insertMembers(db, 3, now - 7 * DAY_MILLIS, 2, 6, 5);          // Study Squad
        insertMembers(db, 4, now - 3 * DAY_MILLIS, 8, 4);             // Thesis Buddies
        insertMembers(db, 5, now - 2 * DAY_MILLIS, 5, 7, 6, 3);       // Archers Watch Party
        insertMembers(db, 6, now - DAY_MILLIS, 6);                    // Psych Reading Group
    }

    // ---------- Helpers ----------

    // The first user is the owner. Later members joined one hour apart, after the group was made.
    private static void insertMembers(SQLiteDatabase db, long groupId, long createdAt, long... userIds) {
        for (int i = 0; i < userIds.length; i++) {
            ContentValues values = new ContentValues();
            values.put(COLUMN_GROUP_ID, groupId);
            values.put(COLUMN_USER_ID, userIds[i]);
            values.put(COLUMN_ROLE, i == 0 ? ROLE_OWNER : ROLE_MEMBER);
            values.put(COLUMN_JOINED_AT, createdAt + i * 60L * 60 * 1000);
            db.insertOrThrow(TABLE_NAME, null, values);
        }
    }
}
