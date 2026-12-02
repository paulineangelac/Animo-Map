package com.itismob.s02.group5.animomap.data;

/** One bookmark per account and post. Removing a bookmark deletes just that row. */
public final class SavedPostsTable {
    public static final String TABLE_NAME = "saved_posts";
    public static final String COLUMN_POST_ID = "post_id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_CREATED_AT = "created_at";

    static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_POST_ID + " INTEGER NOT NULL REFERENCES "
            + PostsTable.TABLE_NAME + "(" + PostsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_USER_ID + " INTEGER NOT NULL REFERENCES "
            + UsersTable.TABLE_NAME + "(" + UsersTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_CREATED_AT + " INTEGER NOT NULL, "
            + "PRIMARY KEY (" + COLUMN_USER_ID + ", " + COLUMN_POST_ID + "))";

    private SavedPostsTable() { }
}
