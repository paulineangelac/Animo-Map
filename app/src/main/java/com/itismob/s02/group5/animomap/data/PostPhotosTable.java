package com.itismob.s02.group5.animomap.data;

/**
 * The post_photos table: the photos attached to a Community post, in order.
 * Only the file's location is saved here. The photo itself is a file in the app's private
 * storage, in the "post_photos" folder (profile photos use the "profile_photos" folder).
 */
public final class PostPhotosTable {

    public static final String TABLE_NAME = "post_photos";

    // The folder (inside getFilesDir()) where post photo files are saved
    public static final String PHOTO_FOLDER = "post_photos";

    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_POST_ID = "post_id";
    public static final String COLUMN_FILE_PATH = "file_path";    // the photo file's location
    public static final String COLUMN_POSITION = "position";      // 0 for the first photo, 1 for the next, ...

    // post_id must be a real post. If the post is deleted, its photo rows go with it
    // (delete the photo files too). UNIQUE: no two photos share a position on the same post.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + COLUMN_POST_ID + " INTEGER NOT NULL REFERENCES "
            + PostsTable.TABLE_NAME + "(" + PostsTable.COLUMN_ID + ") ON DELETE CASCADE, "
            + COLUMN_FILE_PATH + " TEXT NOT NULL, "
            + COLUMN_POSITION + " INTEGER NOT NULL DEFAULT 0, "
            + "UNIQUE (" + COLUMN_POST_ID + ", " + COLUMN_POSITION + "))";

    // No demo photos: they would point to files that don't exist on a new phone.

    private PostPhotosTable() {
    }
}
