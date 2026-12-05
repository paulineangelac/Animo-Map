package com.itismob.s02.group5.animomap.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The app's one SQLite database (animomap.db), shared by every feature.
 * Each table's columns, rules, and demo rows are in its own class (UsersTable, PostsTable, ...).
 * See DATABASE.md for how to use it and how to change it.
 *
 *   AnimoMapDatabase db = AnimoMapDatabase.getInstance(context);
 *   AnimoMapDatabase.runInBackground(() -> {
 *       ... read or write with db.getReadableDatabase() / db.getWritableDatabase() ...
 *       runOnUiThread(() -> ... update the screen ...);
 *   });
 */
public class AnimoMapDatabase extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "animomap.db";

    // Version history is in DATABASE.md. Tell the team before raising this.
    private static final int DATABASE_VERSION = 5;

    private static AnimoMapDatabase instance;

    // One background thread for every read and write, so they run in the order they were asked for
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    /*
     * GET INSTANCE: the whole app shares one database. Never make a second one.
     */
    public static synchronized AnimoMapDatabase getInstance(Context context) {
        if (instance == null) {
            instance = new AnimoMapDatabase(context.getApplicationContext(), DATABASE_NAME);
        }
        return instance;
    }

    /*
     * RUN IN BACKGROUND: database work must never run on the main thread, or the screen freezes.
     * Update views afterwards with runOnUiThread(...).
     */
    public static void runInBackground(Runnable task) {
        EXECUTOR.execute(task);
    }

    // Package-private so AnimoMapDatabaseTest can open its own test file
    AnimoMapDatabase(Context context, String name) {
        super(context, name, null, DATABASE_VERSION);
    }

    // Turns on foreign keys, so a row can only point to rows that exist
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    /*
     * NEW INSTALL: makes every table and adds all the demo data.
     * Tables are made in an order where every table it points to already exists.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(UsersTable.CREATE_TABLE);
        UsersTable.insertDemoAccounts(db);
        UsersTable.insertMoreDemoAccounts(db);

        db.execSQL(ProfilesTable.CREATE_TABLE);
        ProfilesTable.insertDemoProfiles(db);
        ProfilesTable.insertMoreDemoProfiles(db);

        db.execSQL(PlacesTable.CREATE_TABLE);
        PlacesTable.insertDemoPlaces(db);

        db.execSQL(PostsTable.CREATE_TABLE);
        PostsTable.insertDemoPosts(db);
        PostsTable.insertMoreDemoPosts(db);
        db.execSQL(PostPhotosTable.CREATE_TABLE);

        db.execSQL(ReviewsTable.CREATE_TABLE);
        ReviewsTable.insertDemoReviews(db);
        ReviewsTable.insertMoreDemoReviews(db);

        db.execSQL(CommentsTable.CREATE_TABLE);
        CommentsTable.insertDemoComments(db);

        db.execSQL(PostVotesTable.CREATE_TABLE);
        PostVotesTable.insertDemoVotes(db);

        db.execSQL(ReportsTable.CREATE_TABLE);
        ReportsTable.insertDemoReports(db);

        db.execSQL(GroupsTable.CREATE_TABLE);
        GroupsTable.insertDemoGroups(db);
        db.execSQL(GroupMembersTable.CREATE_TABLE);
        GroupMembersTable.insertDemoMembers(db);

        db.execSQL(SavedPostsTable.CREATE_TABLE);
    }

    /*
     * UPGRADE: for phones that already have an older database. Each step only adds what that
     * version was missing, and accounts, posts, and reviews made by students are always kept.
     * Demo rows added here are only the ones whose IDs an older database can't already be using.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 2: profiles
        if (oldVersion < 2) {
            db.execSQL(ProfilesTable.CREATE_TABLE);
            ProfilesTable.insertDemoProfiles(db);
        }

        // Version 4 needs places first, because posts and reviews now point to them
        if (oldVersion < 4) {
            db.execSQL(PlacesTable.CREATE_TABLE);
            PlacesTable.insertDemoPlaces(db);
        }

        // Version 3: posts and reviews. Older phones get the version 4 tables straight away.
        if (oldVersion < 3) {
            db.execSQL(PostsTable.CREATE_TABLE);
            PostsTable.insertDemoPosts(db);
            db.execSQL(ReviewsTable.CREATE_TABLE);
            ReviewsTable.insertDemoReviews(db);
        } else if (oldVersion < 4) {
            upgradePostsAndReviewsToVersion4(db);
        }

        // Version 4: the rest of the Community, Moderation, and Groups tables (empty on upgrade)
        if (oldVersion < 4) {
            db.execSQL(PostPhotosTable.CREATE_TABLE);
            db.execSQL(CommentsTable.CREATE_TABLE);
            db.execSQL(PostVotesTable.CREATE_TABLE);
            db.execSQL(ReportsTable.CREATE_TABLE);
            db.execSQL(GroupsTable.CREATE_TABLE);
            db.execSQL(GroupMembersTable.CREATE_TABLE);
        }

        // Version 5: private bookmarks (saved posts)
        if (oldVersion < 5) {
            db.execSQL(SavedPostsTable.CREATE_TABLE);
        }
    }

    /*
     * VERSION 3 -> 4: posts and reviews now point to places, and posts got publication and map
     * review columns. SQLite can't add a foreign key to an existing table, so each table is built
     * again under a temporary name, every row is copied over, and it takes the old name.
     * A place ID that isn't a real place becomes null on a post ("" meant "no place" before).
     */
    private static void upgradePostsAndReviewsToVersion4(SQLiteDatabase db) {
        String validPlace = " IN (SELECT " + PlacesTable.COLUMN_ID + " FROM " + PlacesTable.TABLE_NAME + ")";

        db.execSQL(PostsTable.createTable("posts_v4"));
        db.execSQL("INSERT INTO posts_v4 ("
                + PostsTable.COLUMN_ID + ", " + PostsTable.COLUMN_AUTHOR_ID + ", "
                + PostsTable.COLUMN_POST_TYPE + ", " + PostsTable.COLUMN_TITLE + ", "
                + PostsTable.COLUMN_DESCRIPTION + ", " + PostsTable.COLUMN_PLACE_ID + ", "
                + PostsTable.COLUMN_PLACE_NAME + ", " + PostsTable.COLUMN_LATITUDE + ", "
                + PostsTable.COLUMN_LONGITUDE + ", " + PostsTable.COLUMN_MAP_STATUS + ", "
                + PostsTable.COLUMN_CREATED_AT + ") "
                + "SELECT _id, author_id, post_type, title, description, "
                + "CASE WHEN place_id" + validPlace + " THEN place_id ELSE NULL END, "
                + "place_name, latitude, longitude, map_status, created_at FROM " + PostsTable.TABLE_NAME);
        db.execSQL("DROP TABLE " + PostsTable.TABLE_NAME);
        db.execSQL("ALTER TABLE posts_v4 RENAME TO " + PostsTable.TABLE_NAME);
        PostsTable.addDemoReviewDetails(db);

        db.execSQL(ReviewsTable.createTable("reviews_v4"));
        db.execSQL("INSERT INTO reviews_v4 ("
                + ReviewsTable.COLUMN_ID + ", " + ReviewsTable.COLUMN_USER_ID + ", "
                + ReviewsTable.COLUMN_PLACE_ID + ", " + ReviewsTable.COLUMN_RATING + ", "
                + ReviewsTable.COLUMN_COMMENT + ", " + ReviewsTable.COLUMN_CREATED_AT + ") "
                + "SELECT _id, user_id, place_id, rating, comment, created_at FROM "
                + ReviewsTable.TABLE_NAME + " WHERE place_id" + validPlace);
        db.execSQL("DROP TABLE " + ReviewsTable.TABLE_NAME);
        db.execSQL("ALTER TABLE reviews_v4 RENAME TO " + ReviewsTable.TABLE_NAME);
    }
}
