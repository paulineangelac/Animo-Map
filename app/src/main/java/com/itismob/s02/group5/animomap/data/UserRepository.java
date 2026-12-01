package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import java.util.Locale;

/**
 * Saves and checks accounts in the users table.
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 */
public class UserRepository {

    public enum RegisterResult { SUCCESS, EMAIL_TAKEN, USERNAME_TAKEN }

    private final AnimoMapDatabase database;

    public UserRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * REGISTER: saves a new Student account, unless the email or username is already used.
     */
    public RegisterResult register(String fullName, String username, String birthday,
                                   String email, String password) {
        email = normalize(email);
        username = normalize(username);

        if (isTaken(UsersTable.COLUMN_EMAIL, email)) {
            return RegisterResult.EMAIL_TAKEN;
        }
        if (isTaken(UsersTable.COLUMN_USERNAME, username)) {
            return RegisterResult.USERNAME_TAKEN;
        }

        String salt = PasswordHasher.newSalt();
        ContentValues values = new ContentValues();
        values.put(UsersTable.COLUMN_EMAIL, email);
        values.put(UsersTable.COLUMN_USERNAME, username);
        values.put(UsersTable.COLUMN_FULL_NAME, fullName);
        values.put(UsersTable.COLUMN_BIRTHDAY, birthday);
        values.put(UsersTable.COLUMN_PASSWORD_HASH, PasswordHasher.hash(password, salt));
        values.put(UsersTable.COLUMN_PASSWORD_SALT, salt);
        values.put(UsersTable.COLUMN_ROLE, UsersTable.ROLE_STUDENT);   // new accounts are always students
        values.put(UsersTable.COLUMN_CREATED_AT, System.currentTimeMillis());

        try {
            database.getWritableDatabase().insertOrThrow(UsersTable.TABLE_NAME, null, values);
            return RegisterResult.SUCCESS;
        } catch (SQLiteConstraintException e) {
            // Someone took the email or username a moment ago. The UNIQUE rule blocked the duplicate.
            return isTaken(UsersTable.COLUMN_EMAIL, email)
                    ? RegisterResult.EMAIL_TAKEN : RegisterResult.USERNAME_TAKEN;
        }
    }

    /*
     * CHECK LOGIN: returns the account if the email exists and the password is right, otherwise null.
     */
    public UserAccount checkLogin(String email, String password) {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.query(UsersTable.TABLE_NAME, null,
                UsersTable.COLUMN_EMAIL + " = ?", new String[]{normalize(email)},
                null, null, null)) {
            if (!cursor.moveToFirst()) {
                return null;   // no account with this email
            }
            String salt = cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_PASSWORD_SALT));
            String hash = cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_PASSWORD_HASH));
            if (!PasswordHasher.matches(password, salt, hash)) {
                return null;   // wrong password
            }
            return readAccount(cursor);
        }
    }

    /*
     * FIND BY ID: the account with this ID, or null. Other features can use this to show a user's name.
     */
    public UserAccount findById(long userId) {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.query(UsersTable.TABLE_NAME, null,
                UsersTable.COLUMN_ID + " = ?", new String[]{String.valueOf(userId)},
                null, null, null)) {
            return cursor.moveToFirst() ? readAccount(cursor) : null;
        }
    }

    // ---------- Helpers ----------

    // True if any account already uses this value in the column
    private boolean isTaken(String column, String value) {
        return DatabaseUtils.queryNumEntries(database.getReadableDatabase(),
                UsersTable.TABLE_NAME, column + " = ?", new String[]{value}) > 0;
    }

    // Emails and usernames are saved in lowercase without extra spaces
    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT);
    }

    // Reads the account on the cursor's current row (without the password columns)
    private static UserAccount readAccount(Cursor cursor) {
        return new UserAccount(
                cursor.getLong(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_EMAIL)),
                cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_USERNAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_FULL_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(UsersTable.COLUMN_ROLE)));
    }
}