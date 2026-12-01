package com.itismob.s02.group5.animomap.ui.profile;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.ProfilesTable;
import com.itismob.s02.group5.animomap.data.UsersTable;

/**
 * Loads and saves profiles in the database.
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 */
public class ProfileRepository {

    public enum SaveResult { SUCCESS, USERNAME_TAKEN }

    // Columns every public profile needs. Email, birthday, ID number, and password are left out on purpose.
    private static final String PUBLIC_COLUMNS =
            "u.full_name, u.username, p.bio, p.college, p.program, p.photo_uri";

    // Each account joined with its profile. LEFT JOIN still finds accounts that haven't saved a profile yet.
    private static final String FROM_USERS_AND_PROFILES =
            " FROM users u LEFT JOIN profiles p ON p.user_id = u._id";

    private final AnimoMapDatabase database;

    public ProfileRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * MY PROFILE: everything the owner sees on Profile and Edit Profile, including their ID number.
     * Returns null if the account doesn't exist.
     */
    public UserProfile loadProfile(long userId) {
        String sql = "SELECT " + PUBLIC_COLUMNS + ", p.id_number"
                + FROM_USERS_AND_PROFILES + " WHERE u._id = ?";
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(userId)})) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            UserProfile profile = new UserProfile(userId);
            profile.setFullName(text(cursor, 0));
            profile.setUsername(text(cursor, 1));
            profile.setBio(text(cursor, 2));
            profile.setCollege(text(cursor, 3));
            profile.setMajor(text(cursor, 4));
            profile.setPhotoUri(text(cursor, 5));
            profile.setIdNumber(text(cursor, 6));
            return profile;
        }
    }

    /*
     * PUBLIC PROFILE: what other students see. Returns null if the account doesn't exist.
     */
    public OtherUser loadPublicProfile(long userId) {
        return loadPublic("u._id = ?", String.valueOf(userId));
    }

    /*
     * PUBLIC PROFILE BY USERNAME: used while community posts are still sample data,
     * so tapping "Mika S." opens the real mika_s account. Returns null if no account has it.
     */
    public OtherUser loadPublicProfileByUsername(String username) {
        return loadPublic("u.username = ?", username);
    }

    /*
     * SAVE MY PROFILE: name and username go in users, everything else in profiles.
     * Both are saved together in one transaction: if anything fails, nothing is saved.
     */
    public SaveResult saveProfile(UserProfile profile) {
        SQLiteDatabase db = database.getWritableDatabase();
        String userId = String.valueOf(profile.getUserId());

        // Someone else already uses this username (keeping your own is fine)
        if (DatabaseUtils.queryNumEntries(db, UsersTable.TABLE_NAME,
                UsersTable.COLUMN_USERNAME + " = ? AND " + UsersTable.COLUMN_ID + " != ?",
                new String[]{profile.getUsername(), userId}) > 0) {
            return SaveResult.USERNAME_TAKEN;
        }

        ContentValues account = new ContentValues();
        account.put(UsersTable.COLUMN_FULL_NAME, profile.getFullName());
        account.put(UsersTable.COLUMN_USERNAME, profile.getUsername());

        ContentValues details = new ContentValues();
        details.put(ProfilesTable.COLUMN_USER_ID, profile.getUserId());
        details.put(ProfilesTable.COLUMN_BIO, profile.getBio());
        details.put(ProfilesTable.COLUMN_COLLEGE, profile.getCollege());
        details.put(ProfilesTable.COLUMN_PROGRAM, profile.getMajor());
        details.put(ProfilesTable.COLUMN_ID_NUMBER, profile.getIdNumber());
        details.put(ProfilesTable.COLUMN_PHOTO_URI, profile.getPhotoUri());
        details.put(ProfilesTable.COLUMN_UPDATED_AT, System.currentTimeMillis());

        db.beginTransaction();
        try {
            db.update(UsersTable.TABLE_NAME, account, UsersTable.COLUMN_ID + " = ?", new String[]{userId});
            // Adds the profile row the first time, then replaces it on later saves
            db.insertWithOnConflict(ProfilesTable.TABLE_NAME, null, details, SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
            return SaveResult.SUCCESS;
        } catch (SQLiteConstraintException e) {
            // The UNIQUE rule blocked a username someone took a moment ago
            return SaveResult.USERNAME_TAKEN;
        } finally {
            db.endTransaction();   // without setTransactionSuccessful(), every change above is undone
        }
    }

    // ---------- Helpers ----------

    private OtherUser loadPublic(String where, String value) {
        String sql = "SELECT " + PUBLIC_COLUMNS + FROM_USERS_AND_PROFILES + " WHERE " + where;
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, new String[]{value})) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return new OtherUser(text(cursor, 0), text(cursor, 1), text(cursor, 2),
                    text(cursor, 3), text(cursor, 4), 0, text(cursor, 5));
        }
    }

    // Reads a text column, using "" when it's empty (for accounts with no profile row yet)
    private static String text(Cursor cursor, int column) {
        String value = cursor.getString(column);
        return value == null ? "" : value;
    }
}