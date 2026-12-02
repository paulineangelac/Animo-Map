package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Checks that the database is created and upgraded correctly.
 * Uses its own database file, so the app's real demo data on the emulator is never touched.
 */
@RunWith(AndroidJUnit4.class)
public class AnimoMapDatabaseTest {

    private static final String TEST_DATABASE = "animomap_test.db";

    private Context context;
    private AnimoMapDatabase database;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(TEST_DATABASE);
    }

    @After
    public void tearDown() {
        if (database != null) {
            database.close();
        }
        context.deleteDatabase(TEST_DATABASE);
    }

    // ---------- New install ----------

    @Test
    public void newDatabase_hasAllDemoData() {
        SQLiteDatabase db = openTestDatabase();

        assertEquals(9, count(db, UsersTable.TABLE_NAME));
        assertEquals(9, count(db, ProfilesTable.TABLE_NAME));
        assertEquals(13, count(db, PostsTable.TABLE_NAME));
        assertEquals(11, count(db, ReviewsTable.TABLE_NAME));
        assertEquals(11, count(db, CommentsTable.TABLE_NAME));
        assertEquals(22, count(db, PostVotesTable.TABLE_NAME));
        assertEquals(9, count(db, ReportsTable.TABLE_NAME));
        assertEquals(6, count(db, GroupsTable.TABLE_NAME));
        assertEquals(19, count(db, GroupMembersTable.TABLE_NAME));
        assertEquals(0, count(db, PostPhotosTable.TABLE_NAME));
        assertEquals(0, count(db, SavedPostsTable.TABLE_NAME));
        assertEquals(1, DatabaseUtils.queryNumEntries(db, UsersTable.TABLE_NAME,
                UsersTable.COLUMN_ROLE + " = ?", new String[]{UsersTable.ROLE_MODERATOR}));
        assertEquals(2, DatabaseUtils.queryNumEntries(db, PlacesTable.TABLE_NAME,
                PlacesTable.COLUMN_SOURCE + " = ?", new String[]{PlacesTable.SOURCE_COMMUNITY}));
        assertNoBrokenLinks(db);
    }

    @Test
    public void newDatabase_rejectsDuplicatesAndInvalidValues() {
        SQLiteDatabase db = openTestDatabase();
        long now = System.currentTimeMillis();

        // Alex (2) already upvoted post 6
        assertRejected(db, PostVotesTable.TABLE_NAME, values(
                PostVotesTable.COLUMN_POST_ID, 6, PostVotesTable.COLUMN_USER_ID, 2,
                PostVotesTable.COLUMN_CREATED_AT, now));
        // Alex (2) already reported post 12
        assertRejected(db, ReportsTable.TABLE_NAME, values(
                ReportsTable.COLUMN_POST_ID, 12, ReportsTable.COLUMN_REPORTER_ID, 2,
                ReportsTable.COLUMN_REASON, "Spam", ReportsTable.COLUMN_CREATED_AT, now));
        // Alex (2) is already in CCS Friends (1)
        assertRejected(db, GroupMembersTable.TABLE_NAME, values(
                GroupMembersTable.COLUMN_GROUP_ID, 1, GroupMembersTable.COLUMN_USER_ID, 2,
                GroupMembersTable.COLUMN_JOINED_AT, now));
        // Alex (2) already reviewed the Henry Sy library
        assertRejected(db, ReviewsTable.TABLE_NAME, values(
                ReviewsTable.COLUMN_USER_ID, 2, ReviewsTable.COLUMN_PLACE_ID, "henry_sy_library",
                ReviewsTable.COLUMN_RATING, 5, ReviewsTable.COLUMN_CREATED_AT, now));
        // A rating must be 1 to 5
        assertRejected(db, ReviewsTable.TABLE_NAME, values(
                ReviewsTable.COLUMN_USER_ID, 9, ReviewsTable.COLUMN_PLACE_ID, "henry_sy",
                ReviewsTable.COLUMN_RATING, 6, ReviewsTable.COLUMN_CREATED_AT, now));
        // A comment can't be blank
        assertRejected(db, CommentsTable.TABLE_NAME, values(
                CommentsTable.COLUMN_POST_ID, 5, CommentsTable.COLUMN_AUTHOR_ID, 2,
                CommentsTable.COLUMN_CONTENT, "   ", CommentsTable.COLUMN_CREATED_AT, now));
        // Invite codes are unique
        assertRejected(db, GroupsTable.TABLE_NAME, values(
                GroupsTable.COLUMN_NAME, "Another group", GroupsTable.COLUMN_INVITE_CODE, "THS2BD",
                GroupsTable.COLUMN_CREATOR_ID, 2, GroupsTable.COLUMN_CREATED_AT, now));
        // A post must point to a real place
        assertRejected(db, PostsTable.TABLE_NAME, values(
                PostsTable.COLUMN_AUTHOR_ID, 2, PostsTable.COLUMN_POST_TYPE, PostsTable.TYPE_CAMPUS_TIPS,
                PostsTable.COLUMN_DESCRIPTION, "Tip", PostsTable.COLUMN_PLACE_ID, "no_such_place",
                PostsTable.COLUMN_CREATED_AT, now));
    }

    // ---------- Upgrades ----------

    @Test
    public void upgradeFromVersion1_keepsAccountsAndAddsNewTables() {
        createOldDatabase(1);
        insertUserMadeAccount();

        SQLiteDatabase db = openTestDatabase();

        assertEquals(4, count(db, UsersTable.TABLE_NAME));          // 3 demo + 1 registered
        assertEquals(3, count(db, ProfilesTable.TABLE_NAME));
        assertEquals(5, count(db, PostsTable.TABLE_NAME));
        assertEquals(3, count(db, ReviewsTable.TABLE_NAME));
        assertEquals(0, count(db, CommentsTable.TABLE_NAME));
        assertTrue(count(db, PlacesTable.TABLE_NAME) > 0);
        assertNoBrokenLinks(db);
    }

    @Test
    public void upgradeFromVersion3_keepsEveryPostAndReview() {
        createOldDatabase(3);
        insertUserMadeAccount();

        // A post made on version 3, with "" for no place
        SQLiteDatabase old = SQLiteDatabase.openDatabase(
                context.getDatabasePath(TEST_DATABASE).getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        old.execSQL("INSERT INTO posts (_id, author_id, post_type, title, description, place_id, "
                + "place_name, map_status, created_at) VALUES (6, 4, 'GENERAL_DISCUSSION', '', "
                + "'Made on version 3', '', '', 'NONE', 1)");
        old.close();

        SQLiteDatabase db = openTestDatabase();

        assertEquals(4, count(db, UsersTable.TABLE_NAME));
        assertEquals(6, count(db, PostsTable.TABLE_NAME));
        assertEquals(3, count(db, ReviewsTable.TABLE_NAME));
        assertEquals(0, count(db, GroupsTable.TABLE_NAME));

        try (Cursor cursor = db.rawQuery("SELECT place_id, description, publication_status "
                + "FROM posts WHERE _id = 6", null)) {
            assertTrue(cursor.moveToFirst());
            assertNull(cursor.getString(0));                       // "" became null
            assertEquals("Made on version 3", cursor.getString(1));
            assertEquals(PostsTable.PUBLICATION_PUBLISHED, cursor.getString(2));
        }
        // The approved demo recommendation is now linked to its map place
        try (Cursor cursor = db.rawQuery("SELECT approved_place_id, map_reviewed_by FROM posts WHERE _id = 3", null)) {
            assertTrue(cursor.moveToFirst());
            assertEquals(PlacesTable.DEMO_LUGAW_STALL, cursor.getString(0));
            assertEquals(1, cursor.getInt(1));
        }
        assertNoBrokenLinks(db);
    }

    @Test
    public void upgradeFromVersion4_addsPrivateBookmarksAndPreservesData() {
        // Version 4 has exactly the current tables except for bookmarks.
        SQLiteDatabase old = openTestDatabase();
        long postCount = count(old, PostsTable.TABLE_NAME);
        long commentCount = count(old, CommentsTable.TABLE_NAME);
        long voteCount = count(old, PostVotesTable.TABLE_NAME);
        long reportCount = count(old, ReportsTable.TABLE_NAME);
        old.execSQL("DROP TABLE " + SavedPostsTable.TABLE_NAME);
        old.setVersion(4);
        database.close();

        SQLiteDatabase db = openTestDatabase();
        assertEquals(5, db.getVersion());
        assertEquals(postCount, count(db, PostsTable.TABLE_NAME));
        assertEquals(commentCount, count(db, CommentsTable.TABLE_NAME));
        assertEquals(voteCount, count(db, PostVotesTable.TABLE_NAME));
        assertEquals(reportCount, count(db, ReportsTable.TABLE_NAME));
        assertEquals(0, count(db, SavedPostsTable.TABLE_NAME));
        String insert = "INSERT INTO saved_posts (post_id, user_id, created_at) VALUES (5, ?, 1)";
        db.execSQL(insert, new Object[]{2});
        db.execSQL(insert, new Object[]{3});
        assertEquals(2, count(db, SavedPostsTable.TABLE_NAME));
        assertRejected(db, SavedPostsTable.TABLE_NAME, values(SavedPostsTable.COLUMN_POST_ID, 5,
                SavedPostsTable.COLUMN_USER_ID, 2, SavedPostsTable.COLUMN_CREATED_AT, 99L));
        assertNoBrokenLinks(db);
    }

    // ---------- Helpers ----------

    private SQLiteDatabase openTestDatabase() {
        database = new AnimoMapDatabase(context, TEST_DATABASE);
        return database.getWritableDatabase();
    }

    private static long count(SQLiteDatabase db, String table) {
        return DatabaseUtils.queryNumEntries(db, table);
    }

    // PRAGMA foreign_key_check lists every row that points to a row that doesn't exist
    private static void assertNoBrokenLinks(SQLiteDatabase db) {
        try (Cursor cursor = db.rawQuery("PRAGMA foreign_key_check", null)) {
            assertEquals("Rows pointing to missing rows", 0, cursor.getCount());
        }
    }

    private static void assertRejected(SQLiteDatabase db, String table, ContentValues values) {
        try {
            db.insertOrThrow(table, null, values);
            fail("Expected " + table + " to reject " + values);
        } catch (SQLiteConstraintException expected) {
            // The database blocked it
        }
    }

    // Builds ContentValues from pairs: column, value, column, value, ...
    private static ContentValues values(Object... pairs) {
        ContentValues values = new ContentValues();
        for (int i = 0; i < pairs.length; i += 2) {
            String column = (String) pairs[i];
            Object value = pairs[i + 1];
            if (value instanceof Integer) {
                values.put(column, (Integer) value);
            } else if (value instanceof Long) {
                values.put(column, (Long) value);
            } else {
                values.put(column, (String) value);
            }
        }
        return values;
    }

    // A student who registered on the old version (ID 4, which a new database uses for Bea)
    private void insertUserMadeAccount() {
        SQLiteDatabase old = SQLiteDatabase.openDatabase(
                context.getDatabasePath(TEST_DATABASE).getPath(), null, SQLiteDatabase.OPEN_READWRITE);
        String salt = PasswordHasher.newSalt();
        old.execSQL("INSERT INTO users (_id, email, username, full_name, password_hash, password_salt, "
                + "role, created_at) VALUES (4, 'new_student@dlsu.edu.ph', 'new_student', 'New Student', ?, ?, "
                + "'STUDENT', 1)", new Object[]{PasswordHasher.hash("secret123", salt), salt});
        old.close();
    }

    /*
     * Makes a database exactly as an older version of the app made it.
     * The version 3 posts and reviews tables are copied here, because the app's own classes
     * now make the version 4 tables.
     */
    private void createOldDatabase(int version) {
        SQLiteOpenHelper oldHelper = new SQLiteOpenHelper(context, TEST_DATABASE, null, version) {
            @Override
            public void onCreate(SQLiteDatabase db) {
                db.execSQL(UsersTable.CREATE_TABLE);
                UsersTable.insertDemoAccounts(db);
                if (version >= 2) {
                    db.execSQL(ProfilesTable.CREATE_TABLE);
                    ProfilesTable.insertDemoProfiles(db);
                }
                if (version >= 3) {
                    db.execSQL(VERSION_3_POSTS);
                    db.execSQL(VERSION_3_REVIEWS);
                    db.execSQL("INSERT INTO posts (author_id, post_type, title, description, place_id, "
                            + "place_name, map_status, created_at) VALUES "
                            + "(2, 'POI_RECOMMENDATION', 'Quiet study nook, Henry Sy 7F', 'Tables', 'henry_sy', 'Henry Sy Sr. Hall', 'PENDING', 1), "
                            + "(2, 'CAMPUS_TIPS', 'A quiet place to study', 'Library', 'henry_sy_library', 'Henry Sy Sr. Hall Library', 'NONE', 2), "
                            + "(2, 'POI_RECOMMENDATION', 'Lugaw stall on Agno St.', 'Lugaw', '', 'Agno St.', 'APPROVED', 3), "
                            + "(2, 'POI_RECOMMENDATION', 'Andrew Hall rooftop', 'View', 'andrew', 'Br. Andrew Gonzalez Hall', 'REJECTED', 4), "
                            + "(3, 'CAMPUS_TIPS', 'Quiet seats near the Learning Commons', 'Seats', 'henry_sy', 'Henry Sy Sr. Hall', 'NONE', 5)");
                    db.execSQL("INSERT INTO reviews (user_id, place_id, rating, comment, created_at) VALUES "
                            + "(2, 'henry_sy_library', 4, 'Comfortable and quiet.', 1), "
                            + "(2, 'velasco_patio', 3, 'Gets noisy at lunch.', 2), "
                            + "(3, 'henry_sy_library', 5, 'My go-to place during finals week.', 3)");
                }
            }

            @Override
            public void onConfigure(SQLiteDatabase db) {
                db.setForeignKeyConstraintsEnabled(true);
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            }
        };
        oldHelper.getWritableDatabase();
        oldHelper.close();
    }

    private static final String VERSION_3_POSTS = "CREATE TABLE posts ("
            + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
            + "author_id INTEGER NOT NULL REFERENCES users(_id) ON DELETE CASCADE, "
            + "post_type TEXT NOT NULL CHECK (post_type IN ('POI_RECOMMENDATION', 'CAMPUS_UPDATES', "
            + "'CAMPUS_TIPS', 'GENERAL_DISCUSSION')), "
            + "title TEXT NOT NULL DEFAULT '', "
            + "description TEXT NOT NULL, "
            + "place_id TEXT NOT NULL DEFAULT '', "
            + "place_name TEXT NOT NULL DEFAULT '', "
            + "latitude REAL, "
            + "longitude REAL, "
            + "map_status TEXT NOT NULL DEFAULT 'NONE' CHECK (map_status IN ('NONE', 'PENDING', "
            + "'APPROVED', 'REJECTED')), "
            + "created_at INTEGER NOT NULL)";

    private static final String VERSION_3_REVIEWS = "CREATE TABLE reviews ("
            + "_id INTEGER PRIMARY KEY AUTOINCREMENT, "
            + "user_id INTEGER NOT NULL REFERENCES users(_id) ON DELETE CASCADE, "
            + "place_id TEXT NOT NULL, "
            + "rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5), "
            + "comment TEXT NOT NULL DEFAULT '', "
            + "created_at INTEGER NOT NULL, "
            + "UNIQUE (user_id, place_id))";
}
