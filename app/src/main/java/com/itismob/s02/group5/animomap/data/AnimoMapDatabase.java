package com.itismob.s02.group5.animomap.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public class AnimoMapDatabase extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "animomap.db";
    // 1: users. 2: profiles. 3: posts and reviews.
    private static final int DATABASE_VERSION = 3;

    private static AnimoMapDatabase instance;

    // One background thread for database work, so the screen never freezes
    private static final ExecutorService BACKGROUND = Executors.newSingleThreadExecutor();

    /*
     * GET INSTANCE: every screen shares this one copy of the database.
     */
    public static synchronized AnimoMapDatabase getInstance(Context context) {
        if (instance == null) {
            instance = new AnimoMapDatabase(context.getApplicationContext());
        }
        return instance;
    }

    /*
     * RUN IN BACKGROUND: use this for every read or write.
     * To update the screen afterwards, call runOnUiThread(...) inside the task.
     */
    public static void runInBackground(Runnable task) {
        BACKGROUND.execute(task);
    }

    private AnimoMapDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        // Lets tables point to each other (for example, a post's author_id must be a real user)
        db.setForeignKeyConstraintsEnabled(true);
    }

    /*
     * Runs once, the first time the app opens the database. Android saves all of it together:
     * if any step fails, nothing is saved, so the database is never half-made.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        // Accounts (Registration, login, and account switching)
        db.execSQL(UsersTable.CREATE_TABLE);
        UsersTable.insertDemoAccounts(db);

        // Profiles (Own profile and public profiles)
        db.execSQL(ProfilesTable.CREATE_TABLE);
        ProfilesTable.insertDemoProfiles(db);

        // Posts and reviews (My Contributions on Profile)
        db.execSQL(PostsTable.CREATE_TABLE);
        PostsTable.insertDemoPosts(db);
        db.execSQL(ReviewsTable.CREATE_TABLE);
        ReviewsTable.insertDemoReviews(db);

        // Other features add their tables here
    }

    /*
     * Runs when DATABASE_VERSION goes up on a phone that already has the database.
     * Add one step per version, for example: if (oldVersion < 2) { db.execSQL(PostsTable.CREATE_TABLE); }
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 2 adds profiles. Existing accounts are kept.
        if (oldVersion < 2) {
            db.execSQL(ProfilesTable.CREATE_TABLE);
            ProfilesTable.insertDemoProfiles(db);
        }
        // Version 3 adds posts and reviews. Existing accounts and profiles are kept.
        if (oldVersion < 3) {
            db.execSQL(PostsTable.CREATE_TABLE);
            PostsTable.insertDemoPosts(db);
            db.execSQL(ReviewsTable.CREATE_TABLE);
            ReviewsTable.insertDemoReviews(db);
        }
    }
}