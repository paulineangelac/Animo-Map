package com.itismob.s02.group5.animomap.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public class AnimoMapDatabase extends SQLiteOpenHelper {

    static final String DATABASE_NAME = "animomap.db";
    // 1: users. 2: profiles. 3: posts and reviews.
    // 4: places, post photos, comments, votes, reports, groups, and group members.
    // 5: bookmarks for each account.
    static final int DATABASE_VERSION = 5;

    private static AnimoMapDatabase instance;

    // One background thread for database work, so the screen never freezes
    private static final ExecutorService BACKGROUND = Executors.newSingleThreadExecutor();

    /*
     * GET INSTANCE: every screen shares this one copy of the database.
     */
    public static synchronized AnimoMapDatabase getInstance(Context context) {
        if (instance == null) {
            instance = new AnimoMapDatabase(context.getApplicationContext(), DATABASE_NAME);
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

    // The database file name can be changed only by tests, so they never touch the real demo data
    AnimoMapDatabase(Context context, String databaseName) {
        super(context, databaseName, null, DATABASE_VERSION);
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
     * Tables are made in order, so every table only points to tables (and demo rows) made before it.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        // Accounts (Registration, login, and account switching)
        db.execSQL(UsersTable.CREATE_TABLE);
        UsersTable.insertDemoAccounts(db);
        UsersTable.insertMoreDemoAccounts(db);

        // Profiles (Own profile and public profiles)
        db.execSQL(ProfilesTable.CREATE_TABLE);
        ProfilesTable.insertDemoProfiles(db);
        ProfilesTable.insertMoreDemoProfiles(db);

        // Places (Map, search, and filters). Posts and reviews point to these.
        db.execSQL(PlacesTable.CREATE_TABLE);
        PlacesTable.insertDemoPlaces(db);

        // Posts and reviews (Community feed, place reviews, and My Contributions on Profile)
        db.execSQL(PostsTable.CREATE_TABLE);
        PostsTable.insertDemoPosts(db);
        PostsTable.insertMoreDemoPosts(db);
        db.execSQL(ReviewsTable.CREATE_TABLE);
        ReviewsTable.insertDemoReviews(db);
        ReviewsTable.insertMoreDemoReviews(db);

        // Post photos, comments, and votes (Community post details)
        db.execSQL(PostPhotosTable.CREATE_TABLE);
        db.execSQL(CommentsTable.CREATE_TABLE);
        CommentsTable.insertDemoComments(db);
        db.execSQL(PostVotesTable.CREATE_TABLE);
        PostVotesTable.insertDemoVotes(db);
        db.execSQL(SavedPostsTable.CREATE_TABLE);

        // Reports (Moderation queue)
        db.execSQL(ReportsTable.CREATE_TABLE);
        ReportsTable.insertDemoReports(db);

        // Groups and memberships (Groups)
        db.execSQL(GroupsTable.CREATE_TABLE);
        GroupsTable.insertDemoGroups(db);
        db.execSQL(GroupMembersTable.CREATE_TABLE);
        GroupMembersTable.insertDemoMembers(db);
    }

    /*
     * Runs when DATABASE_VERSION goes up on a phone that already has the database.
     * Existing accounts, profiles, posts, and reviews are always kept.
     *
     * To change the database later: raise DATABASE_VERSION by 1 and add one more step at the
     * bottom, for example: if (oldVersion < 5) { ... }. Tell the team first, so two branches
     * don't both use the same version number.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 2 adds profiles
        if (oldVersion < 2) {
            db.execSQL(ProfilesTable.CREATE_TABLE);
            ProfilesTable.insertDemoProfiles(db);
        }

        // Version 4 adds places and links posts and reviews to them
        if (oldVersion < 4) {
            db.execSQL(PlacesTable.CREATE_TABLE);
            PlacesTable.insertDemoPlaces(db);

            if (oldVersion == 3) {
                // Posts and reviews already exist: rebuild them with the new columns, keeping every row
                rebuildPostsForVersion4(db);
                rebuildReviewsForVersion4(db);
                PostsTable.addDemoReviewDetails(db);
            } else {
                // Versions 1 and 2 never had posts or reviews
                db.execSQL(PostsTable.CREATE_TABLE);
                PostsTable.insertDemoPosts(db);
                db.execSQL(ReviewsTable.CREATE_TABLE);
                ReviewsTable.insertDemoReviews(db);
            }

            // New tables start empty here. Their demo rows point to demo accounts 4 to 9, which an
            // older database may not have. Clear the app's storage to get the full demo data.
            db.execSQL(PostPhotosTable.CREATE_TABLE);
            db.execSQL(CommentsTable.CREATE_TABLE);
            db.execSQL(PostVotesTable.CREATE_TABLE);
            db.execSQL(ReportsTable.CREATE_TABLE);
            db.execSQL(GroupsTable.CREATE_TABLE);
            db.execSQL(GroupMembersTable.CREATE_TABLE);
        }

        if (oldVersion < 5) {
            db.execSQL(SavedPostsTable.CREATE_TABLE);
        }
    }

    // ---------- Version 4 upgrade helpers ----------

    /*
     * SQLite can't add a link to another table to an existing column, so the posts table is
     * made again: create the new table, copy every row, delete the old table, rename the new one.
     * place_id becomes null when it was "" or doesn't match a place.
     */
    private static void rebuildPostsForVersion4(SQLiteDatabase db) {
        String newTable = PostsTable.TABLE_NAME + "_v4";
        db.execSQL(PostsTable.createTable(newTable));
        db.execSQL("INSERT INTO " + newTable + " (_id, author_id, post_type, title, description, "
                + "place_id, place_name, latitude, longitude, map_status, created_at) "
                + "SELECT _id, author_id, post_type, title, description, "
                + "(SELECT p._id FROM places p WHERE p._id = posts.place_id), "
                + "place_name, latitude, longitude, map_status, created_at FROM posts");
        db.execSQL("DROP TABLE " + PostsTable.TABLE_NAME);
        db.execSQL("ALTER TABLE " + newTable + " RENAME TO " + PostsTable.TABLE_NAME);
    }

    /*
     * The same for reviews. A review can only be kept if its place exists,
     * since every review must belong to a place.
     */
    private static void rebuildReviewsForVersion4(SQLiteDatabase db) {
        String newTable = ReviewsTable.TABLE_NAME + "_v4";
        db.execSQL(ReviewsTable.createTable(newTable));
        db.execSQL("INSERT INTO " + newTable + " (_id, user_id, place_id, rating, comment, created_at) "
                + "SELECT _id, user_id, place_id, rating, comment, created_at FROM reviews "
                + "WHERE place_id IN (SELECT _id FROM places)");
        db.execSQL("DROP TABLE " + ReviewsTable.TABLE_NAME);
        db.execSQL("ALTER TABLE " + newTable + " RENAME TO " + ReviewsTable.TABLE_NAME);
    }
}
