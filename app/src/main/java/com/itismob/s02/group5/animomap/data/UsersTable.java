package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

/**
 * The users table: one row per account.
 * Passwords are never saved. Only a salted hash of each password is saved.
 */
public final class UsersTable {

    public static final String TABLE_NAME = "users";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_EMAIL = "email";
    public static final String COLUMN_USERNAME = "username";
    public static final String COLUMN_FULL_NAME = "full_name";
    public static final String COLUMN_BIRTHDAY = "birthday";          // "yyyy-MM-dd", private
    public static final String COLUMN_PASSWORD_HASH = "password_hash";
    public static final String COLUMN_PASSWORD_SALT = "password_salt";
    public static final String COLUMN_ROLE = "role";
    public static final String COLUMN_CREATED_AT = "created_at";      // milliseconds since 1970

    public static final String ROLE_STUDENT = "STUDENT";
    public static final String ROLE_MODERATOR = "MODERATOR";

    // UNIQUE stops two accounts from using the same email or username.
    // COLLATE NOCASE treats "Mika@dlsu.edu.ph" and "mika@dlsu.edu.ph" as the same.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_EMAIL + " TEXT NOT NULL UNIQUE COLLATE NOCASE, "
            + COLUMN_USERNAME + " TEXT NOT NULL UNIQUE COLLATE NOCASE, "
            + COLUMN_FULL_NAME + " TEXT NOT NULL, "
            + COLUMN_BIRTHDAY + " TEXT, "
            + COLUMN_PASSWORD_HASH + " TEXT NOT NULL, "
            + COLUMN_PASSWORD_SALT + " TEXT NOT NULL, "
            + COLUMN_ROLE + " TEXT NOT NULL DEFAULT '" + ROLE_STUDENT + "' CHECK ("
            + COLUMN_ROLE + " IN ('" + ROLE_STUDENT + "', '" + ROLE_MODERATOR + "')), "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL)";

    private UsersTable() {
    }

    /*
     * DEMO ACCOUNTS: added once, when the database is first created.
     * The IDs are fixed, so other tables' demo data can point to these users.
     */
    static void insertDemoAccounts(SQLiteDatabase db) {
        insertAccount(db, 1, "moderator@dlsu.edu.ph", "moderator", "Animo Map Moderator",
                null, "moderator123", ROLE_MODERATOR);
        insertAccount(db, 2, "alex_santos@dlsu.edu.ph", "alexsantos", "Alex Santos",
                "2005-03-14", "student123", ROLE_STUDENT);
        insertAccount(db, 3, "mika_santiago@dlsu.edu.ph", "mika_s", "Mika Santiago",
                "2005-08-02", "student123", ROLE_STUDENT);
    }

    /*
     * MORE DEMO ACCOUNTS 4 to 9: the Community feed's sample authors.
     * Only added to a brand-new database, because an older one may already use these IDs.
     */
    static void insertMoreDemoAccounts(SQLiteDatabase db) {
        insertAccount(db, 4, "bea_reyes@dlsu.edu.ph", "bea_r", "Bea Reyes",
                "2004-11-21", "student123", ROLE_STUDENT);
        insertAccount(db, 5, "luis_dizon@dlsu.edu.ph", "luis_d", "Luis Dizon",
                "2005-01-09", "student123", ROLE_STUDENT);
        insertAccount(db, 6, "ana_mendoza@dlsu.edu.ph", "ana_m", "Ana Mendoza",
                "2005-06-30", "student123", ROLE_STUDENT);
        insertAccount(db, 7, "carlo_perez@dlsu.edu.ph", "carlo_p", "Carlo Perez",
                "2004-09-17", "student123", ROLE_STUDENT);
        insertAccount(db, 8, "nina_torres@dlsu.edu.ph", "nina_t", "Nina Torres",
                "2005-04-05", "student123", ROLE_STUDENT);
        insertAccount(db, 9, "jay_kho@dlsu.edu.ph", "jay_k", "Jay Kho",
                "2004-12-12", "student123", ROLE_STUDENT);
    }

    // ---------- Helpers ----------

    private static void insertAccount(SQLiteDatabase db, long id, String email, String username,
                                      String fullName, String birthday, String password, String role) {
        String salt = PasswordHasher.newSalt();

        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_EMAIL, email);
        values.put(COLUMN_USERNAME, username);
        values.put(COLUMN_FULL_NAME, fullName);
        values.put(COLUMN_BIRTHDAY, birthday);
        values.put(COLUMN_PASSWORD_HASH, PasswordHasher.hash(password, salt));
        values.put(COLUMN_PASSWORD_SALT, salt);
        values.put(COLUMN_ROLE, role);
        values.put(COLUMN_CREATED_AT, System.currentTimeMillis());
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}