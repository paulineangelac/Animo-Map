package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The profiles table: each account's profile details, one row per user.
 * Name and username stay in the users table. Everything else on the Profile screen is here.
 */
public final class ProfilesTable {

    public static final String TABLE_NAME = "profiles";

    public static final String COLUMN_USER_ID = "user_id";        // the account this profile belongs to
    public static final String COLUMN_BIO = "bio";
    public static final String COLUMN_COLLEGE = "college";
    public static final String COLUMN_PROGRAM = "program";
    public static final String COLUMN_ID_NUMBER = "id_number";    // private: only the owner sees it
    public static final String COLUMN_PHOTO_URI = "photo_uri";    // photo file in the app's private storage, "" for none
    public static final String COLUMN_UPDATED_AT = "updated_at";

    // user_id must be a real account. If an account is ever deleted, its profile goes with it.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_USER_ID + " INTEGER PRIMARY KEY REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_BIO + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_COLLEGE + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_PROGRAM + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_ID_NUMBER + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_PHOTO_URI + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_UPDATED_AT + " INTEGER NOT NULL DEFAULT 0)";

    private ProfilesTable() {
    }

    /*
     * DEMO PROFILES: for the 3 demo accounts in UsersTable (IDs 1, 2, and 3).
     */
    static void insertDemoProfiles(SQLiteDatabase db) {
        insertProfile(db, 1, "Keeping Animo Map helpful and safe.", "", "", "");
        insertProfile(db, 2, "DLSU student sharing campus finds and tips.",
                "College of Computer Studies (CCS)", "BS Information Systems", "12312345");
        insertProfile(db, 3, "Always hunting for quiet study spots.",
                "College of Computer Studies (CCS)", "BS Computer Science", "12345678");
    }

    // ---------- Helpers ----------

    private static void insertProfile(SQLiteDatabase db, long userId, String bio,
                                      String college, String program, String idNumber) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_USER_ID, userId);
        values.put(COLUMN_BIO, bio);
        values.put(COLUMN_COLLEGE, college);
        values.put(COLUMN_PROGRAM, program);
        values.put(COLUMN_ID_NUMBER, idNumber);
        values.put(COLUMN_UPDATED_AT, System.currentTimeMillis());
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}