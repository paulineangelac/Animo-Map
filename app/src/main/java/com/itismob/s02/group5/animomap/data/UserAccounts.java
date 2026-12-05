package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.Locale;

import static com.itismob.s02.group5.animomap.data.AnimoMapDatabase.*;

/**
 * Accounts and the logged-in session.
 *
 * Prototype: an account is a DLSU email saved in the users table. Passwords aren't checked yet,
 * so logging in with an email that has no account creates one (named from the email).
 * The id of the logged-in user is kept in SharedPreferences, so it survives closing the app.
 * Switching accounts = log out, then log in with another email.
 */
public final class UserAccounts {

    private static final String PREFS_NAME = "session";
    private static final String KEY_USER_ID = "current_user_id";
    public static final long NO_USER = -1;

    private UserAccounts() {
    }

    // =====================================================================
    // Session
    // =====================================================================

    /*
     * LOG IN: finds the account for this email (or creates it) and remembers it as logged in.
     * Returns the user's id.
     */
    public static long logIn(Context context, String email) {
        String cleanEmail = normalizeEmail(email);
        UserAccount account = findByEmail(context, cleanEmail);
        long userId = account != null
                ? account.getId()
                : insertUser(context, cleanEmail, nameFromEmail(cleanEmail));

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putLong(KEY_USER_ID, userId).apply();
        return userId;
    }

    /** LOG OUT: forgets who is logged in. Their groups and memberships stay in the database. */
    public static void logOut(Context context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().remove(KEY_USER_ID).apply();
    }

    /** The logged-in user's id, or NO_USER. */
    public static long getCurrentUserId(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_USER_ID, NO_USER);
    }

    /** The logged-in user's account, or null if no one is logged in. */
    public static UserAccount getCurrentUser(Context context) {
        long userId = getCurrentUserId(context);
        return userId == NO_USER ? null : findById(context, userId);
    }

    // =====================================================================
    // Accounts
    // =====================================================================

    /*
     * REGISTER: saves a new account with the name the student typed.
     * Returns false if this email already has an account.
     */
    public static boolean register(Context context, String fullName, String email) {
        String cleanEmail = normalizeEmail(email);
        if (findByEmail(context, cleanEmail) != null) {
            return false;
        }
        insertUser(context, cleanEmail, fullName.trim());
        return true;
    }

    /*
     * Copies the student's edited profile into the users table,
     * so group members see their current name, username, and photo.
     */
    public static void updateProfile(Context context, long userId, String fullName, String username, String photoUri) {
        ContentValues values = new ContentValues();
        values.put(USER_FULL_NAME, fullName);
        values.put(USER_USERNAME, username);
        values.put(USER_PHOTO_URI, photoUri == null ? "" : photoUri);
        db(context).update(TABLE_USERS, values, USER_ID + " = ?", new String[]{String.valueOf(userId)});
    }

    public static UserAccount findById(Context context, long userId) {
        return findOne(context, USER_ID + " = ?", String.valueOf(userId));
    }

    public static UserAccount findByEmail(Context context, String email) {
        return findOne(context, USER_EMAIL + " = ?", normalizeEmail(email));
    }

    // =====================================================================
    // Helpers (the static ones without Context are unit tested)
    // =====================================================================

    /** Emails are saved trimmed and in lowercase, so "Juan@DLSU.edu.ph" and "juan@dlsu.edu.ph" match. */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** A starting name from the email. Example: "juan_delacruz@dlsu.edu.ph" becomes "Juan Delacruz". */
    public static String nameFromEmail(String email) {
        String localPart = normalizeEmail(email);
        int at = localPart.indexOf('@');
        if (at >= 0) {
            localPart = localPart.substring(0, at);
        }
        StringBuilder name = new StringBuilder();
        for (String word : localPart.split("[._\\-]+")) {
            if (!word.isEmpty()) {
                if (name.length() > 0) {
                    name.append(' ');
                }
                name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return name.length() == 0 ? "Animo Student" : name.toString();
    }

    /** A starting username from the email. Example: "juan.dela-cruz@dlsu.edu.ph" becomes "juan_dela_cruz". */
    public static String usernameFromEmail(String email) {
        String localPart = normalizeEmail(email);
        int at = localPart.indexOf('@');
        if (at >= 0) {
            localPart = localPart.substring(0, at);
        }
        String username = localPart.replaceAll("[^a-z0-9_]", "_").replaceAll("_+", "_");
        username = username.replaceAll("^_|_$", "");
        return username.isEmpty() ? "student" : username;
    }

    private static long insertUser(Context context, String email, String fullName) {
        ContentValues values = new ContentValues();
        values.put(USER_EMAIL, email);
        values.put(USER_FULL_NAME, fullName.isEmpty() ? nameFromEmail(email) : fullName);
        values.put(USER_USERNAME, usernameFromEmail(email));
        values.put(USER_PHOTO_URI, "");
        return db(context).insert(TABLE_USERS, null, values);
    }

    private static UserAccount findOne(Context context, String where, String arg) {
        try (Cursor cursor = db(context).query(TABLE_USERS,
                new String[]{USER_ID, USER_EMAIL, USER_FULL_NAME, USER_USERNAME, USER_PHOTO_URI},
                where, new String[]{arg}, null, null, null)) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return new UserAccount(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getString(4));
        }
    }

    private static SQLiteDatabase db(Context context) {
        return AnimoMapDatabase.getInstance(context).getWritableDatabase();
    }
}
