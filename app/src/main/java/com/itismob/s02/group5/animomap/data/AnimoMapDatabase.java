package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * The app's SQLite database. It has three tables:
 *
 *   users          one row per account (an account is a DLSU email)
 *   campus_groups  every group, with the id of the user who created it and its unique invite code
 *   group_members  who is in which group; (group_id, user_id) is the primary key,
 *                  so the same user can't be in the same group twice
 *
 * The first time the app runs, onCreate makes the tables and adds the sample students and
 * sample groups, so there is something to join with an invite code.
 */
public class AnimoMapDatabase extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "animo_map.db";
    private static final int DATABASE_VERSION = 1;

    // ---------- Table and column names ----------

    public static final String TABLE_USERS = "users";
    public static final String USER_ID = "id";
    public static final String USER_EMAIL = "email";
    public static final String USER_FULL_NAME = "full_name";
    public static final String USER_USERNAME = "username";
    public static final String USER_PHOTO_URI = "photo_uri";

    public static final String TABLE_GROUPS = "campus_groups";
    public static final String GROUP_ID = "id";
    public static final String GROUP_NAME = "name";
    public static final String GROUP_DESCRIPTION = "description";
    public static final String GROUP_INVITE_CODE = "invite_code";
    public static final String GROUP_CREATED_BY = "created_by";
    public static final String GROUP_CREATED_AT = "created_at";

    public static final String TABLE_MEMBERS = "group_members";
    public static final String MEMBER_GROUP_ID = "group_id";
    public static final String MEMBER_USER_ID = "user_id";
    public static final String MEMBER_JOINED_AT = "joined_at";

    // ---------- CREATE TABLE statements ----------

    static final String SQL_CREATE_USERS =
            "CREATE TABLE users ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "email TEXT NOT NULL UNIQUE, "
                    + "full_name TEXT NOT NULL, "
                    + "username TEXT NOT NULL, "
                    + "photo_uri TEXT NOT NULL DEFAULT '')";

    static final String SQL_CREATE_GROUPS =
            "CREATE TABLE campus_groups ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, "
                    + "description TEXT NOT NULL DEFAULT '', "
                    + "invite_code TEXT NOT NULL UNIQUE, "
                    + "created_by INTEGER NOT NULL REFERENCES users(id), "
                    + "created_at INTEGER NOT NULL)";

    static final String SQL_CREATE_MEMBERS =
            "CREATE TABLE group_members ("
                    + "group_id INTEGER NOT NULL REFERENCES campus_groups(id) ON DELETE CASCADE, "
                    + "user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE, "
                    + "joined_at INTEGER NOT NULL, "
                    + "PRIMARY KEY (group_id, user_id))";

    private static AnimoMapDatabase instance;

    private final Context appContext;

    /*
     * Use this everywhere, so the whole app shares one database connection.
     * Example: SQLiteDatabase db = AnimoMapDatabase.getInstance(context).getWritableDatabase();
     */
    public static synchronized AnimoMapDatabase getInstance(Context context) {
        if (instance == null) {
            instance = new AnimoMapDatabase(context.getApplicationContext(), DATABASE_NAME);
        }
        return instance;
    }

    /*
     * TESTS ONLY: makes the app use another database file (so tests don't touch real data).
     * Pass null to go back to the normal database.
     */
    public static synchronized void useDatabaseForTests(Context context, String name) {
        if (instance != null) {
            instance.close();
        }
        instance = name == null ? null : new AnimoMapDatabase(context.getApplicationContext(), name);
    }

    private AnimoMapDatabase(Context context, String name) {
        super(context, name, null, DATABASE_VERSION);
        this.appContext = context;
    }

    // Lets the REFERENCES and ON DELETE CASCADE rules above actually work
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USERS);
        db.execSQL(SQL_CREATE_GROUPS);
        db.execSQL(SQL_CREATE_MEMBERS);
        addSampleData(db);
    }

    // Prototype: there is only version 1. A later version would change the tables here.
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS group_members");
        db.execSQL("DROP TABLE IF EXISTS campus_groups");
        db.execSQL("DROP TABLE IF EXISTS users");
        onCreate(db);
    }

    // =====================================================================
    // Sample data
    // =====================================================================

    /*
     * Sample students (the same people as in Community, so their profiles open) and sample groups.
     * A new account starts with no groups. Join one with these codes:
     *   CCS4FR  CCS Friends          BTW8CL  Between Classes      STD3SQ  Study Squad
     *   THS2BD  Thesis Buddies       GREEN5  Archers Watch Party
     * You can also log in as a sample student, e.g. mika_s@dlsu.edu.ph.
     */
    private void addSampleData(SQLiteDatabase db) {
        String mikaPhoto = "android.resource://" + appContext.getPackageName() + "/drawable/community_avatar_placeholder";
        long mika = addSampleUser(db, "Mika S.", "mika_s", mikaPhoto);
        long nina = addSampleUser(db, "Nina T.", "nina_t", "");
        long carlo = addSampleUser(db, "Carlo P.", "carlo_p", "");
        long luis = addSampleUser(db, "Luis D.", "luis_d", "");
        long ana = addSampleUser(db, "Ana M.", "ana_m", "");
        long bea = addSampleUser(db, "Bea R.", "bea_r", "");

        long now = System.currentTimeMillis();
        long day = 24L * 60 * 60 * 1000;

        addSampleGroup(db, "CCS Friends", "Lunch plans and study breaks for CCS blockmates.",
                "CCS4FR", now - 30 * day, mika, nina, carlo);
        addSampleGroup(db, "Between Classes", "Find each other during breaks.",
                "BTW8CL", now - 14 * day, luis, ana, bea, mika);
        addSampleGroup(db, "Study Squad", "",
                "STD3SQ", now - 7 * day, ana, luis);
        addSampleGroup(db, "Thesis Buddies", "Accountability group for thesis writing.",
                "THS2BD", now - 3 * day, nina, bea);
        addSampleGroup(db, "Archers Watch Party", "Meet up for UAAP games.",
                "GREEN5", now - 2 * day, luis, carlo, ana, mika);
    }

    private static long addSampleUser(SQLiteDatabase db, String name, String username, String photoUri) {
        ContentValues values = new ContentValues();
        values.put(USER_EMAIL, username + "@dlsu.edu.ph");
        values.put(USER_FULL_NAME, name);
        values.put(USER_USERNAME, username);
        values.put(USER_PHOTO_URI, photoUri);
        return db.insert(TABLE_USERS, null, values);
    }

    // The first user listed is the creator. Members join one minute apart, in the order listed.
    private static void addSampleGroup(SQLiteDatabase db, String name, String description, String code,
                                       long createdAt, long... memberIds) {
        ContentValues group = new ContentValues();
        group.put(GROUP_NAME, name);
        group.put(GROUP_DESCRIPTION, description);
        group.put(GROUP_INVITE_CODE, code);
        group.put(GROUP_CREATED_BY, memberIds[0]);
        group.put(GROUP_CREATED_AT, createdAt);
        long groupId = db.insert(TABLE_GROUPS, null, group);

        for (int i = 0; i < memberIds.length; i++) {
            ContentValues member = new ContentValues();
            member.put(MEMBER_GROUP_ID, groupId);
            member.put(MEMBER_USER_ID, memberIds[i]);
            member.put(MEMBER_JOINED_AT, createdAt + i * 60_000L);
            db.insert(TABLE_MEMBERS, null, member);
        }
    }
}
