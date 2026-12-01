package com.itismob.s02.group5.animomap.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Remembers who is logged in, even after the app closes, until they log out.
 * Any feature can call Session.getCurrentUserId(context) to know whose post, review, or group it is.
 * It also keeps a quick copy of their name, username, and photo, so screens can show them instantly.
 */
public final class Session {

    public static final long NO_USER = -1;

    private static final String PREFS_NAME = "login_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_FULL_NAME = "full_name";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_PHOTO_URI = "photo_uri";
    private static final String KEY_ROLE = "role";

    private Session() {
    }

    /*
     * LOG IN: saves the account that just logged in.
     */
    public static void logIn(Context context, UserAccount account) {
        prefs(context).edit()
                .clear()   // nothing from a previous account is kept
                .putLong(KEY_USER_ID, account.getId())
                .putString(KEY_FULL_NAME, account.getFullName())
                .putString(KEY_USERNAME, account.getUsername())
                .putString(KEY_ROLE, account.getRole())
                .apply();
    }

    /*
     * UPDATE PROFILE: keeps the quick copy in sync after the profile is loaded or edited.
     */
    public static void updateProfile(Context context, String fullName, String username, String photoUri) {
        prefs(context).edit()
                .putString(KEY_FULL_NAME, fullName)
                .putString(KEY_USERNAME, username)
                .putString(KEY_PHOTO_URI, photoUri)
                .apply();
    }

    /*
     * LOG OUT: forgets who was logged in. Their account stays saved in the database.
     */
    public static void logOut(Context context) {
        prefs(context).edit().clear().apply();
    }

    public static boolean isLoggedIn(Context context) {
        return getCurrentUserId(context) != NO_USER;
    }

    // The logged-in user's ID, or NO_USER (-1) if nobody is logged in
    public static long getCurrentUserId(Context context) {
        return prefs(context).getLong(KEY_USER_ID, NO_USER);
    }

    public static String getFullName(Context context) {
        return prefs(context).getString(KEY_FULL_NAME, "");
    }

    public static String getUsername(Context context) {
        return prefs(context).getString(KEY_USERNAME, "");
    }

    public static String getPhotoUri(Context context) {
        return prefs(context).getString(KEY_PHOTO_URI, "");
    }

    // True only if the logged-in account has the Moderator role in the database
    public static boolean isModerator(Context context) {
        return UsersTable.ROLE_MODERATOR.equals(prefs(context).getString(KEY_ROLE, ""));
    }

    // ---------- Helpers ----------

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}