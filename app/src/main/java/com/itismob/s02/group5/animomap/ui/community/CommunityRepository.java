package com.itismob.s02.group5.animomap.ui.community;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.CommentsTable;
import com.itismob.s02.group5.animomap.data.PlacesTable;
import com.itismob.s02.group5.animomap.data.PostPhotosTable;
import com.itismob.s02.group5.animomap.data.PostVotesTable;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.SavedPostsTable;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Runs on the shared database executor. Screens supply the current account from Session. */
final class CommunityRepository {
    enum Filter {
        RECOMMENDED(R.id.community_filter_recommended),
        RECENT(R.id.community_filter_newest),
        ALL_POSTS(R.id.community_filter_all_posts),
        POI_CANDIDATES(R.id.community_filter_poi_candidates),
        SAVED(R.id.community_filter_saved);

        final int menuItemId;

        Filter(int menuItemId) {
            this.menuItemId = menuItemId;
        }
    }

    // Detail and viewer use the same visibility rule as the feed, including for old links.
    private static final String SELECT_POSTS =
            "SELECT p._id, p.author_id, u.full_name, u.username, profile.photo_uri, profile.college, "
                    + "p.post_type, p.title, p.description, p.created_at, p.map_status, p.place_id, "
                    + "COALESCE(NULLIF(p.place_name, ''), place.name, ''), place.subtitle, "
                    + "COALESCE(p.latitude, place.latitude), COALESCE(p.longitude, place.longitude), "
                    + "(SELECT COUNT(*) FROM post_votes v WHERE v.post_id = p._id) AS votes, "
                    + "EXISTS (SELECT 1 FROM post_votes v WHERE v.post_id = p._id AND v.user_id = ?), "
                    + "(SELECT COUNT(*) FROM comments c WHERE c.post_id = p._id), photo.file_path, "
                    + "saved." + SavedPostsTable.COLUMN_CREATED_AT + " "
                    + "FROM posts p JOIN users u ON u._id = p.author_id "
                    + "LEFT JOIN profiles profile ON profile.user_id = u._id "
                    + "LEFT JOIN places place ON place._id = p.place_id "
                    + "LEFT JOIN post_photos photo ON photo.post_id = p._id "
                    + "LEFT JOIN " + SavedPostsTable.TABLE_NAME + " saved ON saved."
                    + SavedPostsTable.COLUMN_POST_ID + " = p._id AND saved."
                    + SavedPostsTable.COLUMN_USER_ID + " = ? "
                    + "WHERE p.publication_status = ?";

    private final Context context;
    private final AnimoMapDatabase database;
    private final File photoDirectory;

    CommunityRepository(Context context) {
        this.context = context.getApplicationContext();
        database = AnimoMapDatabase.getInstance(this.context);
        photoDirectory = new File(this.context.getFilesDir(), PostPhotosTable.PHOTO_FOLDER);
    }

    List<CommunityPost> loadFeed(long userId, Filter filter) {
        String clause = "";
        String account = String.valueOf(userId);
        String[] arguments = {account, account, PostsTable.PUBLICATION_PUBLISHED};
        String order = "";
        if (filter == Filter.POI_CANDIDATES) {
            clause = " AND p.post_type = ?";
            arguments = new String[]{account, account, PostsTable.PUBLICATION_PUBLISHED,
                    PostsTable.TYPE_PLACE_RECOMMENDATION};
        } else if (filter == Filter.SAVED) {
            clause = " AND saved." + SavedPostsTable.COLUMN_USER_ID + " IS NOT NULL";
            order = "saved." + SavedPostsTable.COLUMN_CREATED_AT + " DESC, ";
        } else if (filter == Filter.RECOMMENDED) {
            order = "votes DESC, ";
        }
        return queryPosts(clause, arguments, order);
    }

    CommunityPost loadPost(long postId, long userId) {
        List<CommunityPost> posts = queryPosts(" AND p._id = ?",
                new String[]{String.valueOf(userId), String.valueOf(userId), PostsTable.PUBLICATION_PUBLISHED,
                        String.valueOf(postId)}, "");
        return posts.isEmpty() ? null : posts.get(0);
    }

    private List<CommunityPost> queryPosts(String clause, String[] arguments, String order) {
        List<CommunityPost> posts = new ArrayList<>();
        String sql = SELECT_POSTS + clause + " ORDER BY " + order
                + "p.created_at DESC, p._id DESC, photo.position";
        try (Cursor row = database.getReadableDatabase().rawQuery(sql, arguments)) {
            CommunityPost post = null;
            while (row.moveToNext()) {
                long postId = row.getLong(0);
                // The photo join has one row per attachment. Read the post once.
                if (post == null || post.getId() != postId) {
                    PostLocation location = PostLocation.fromStored(context, row.getString(11),
                            row.getString(12), row.getString(13),
                            row.isNull(14) ? null : row.getDouble(14),
                            row.isNull(15) ? null : row.getDouble(15));
                    post = new CommunityPost(postId, row.getLong(1), row.getString(2),
                            row.getString(3), row.getString(4), row.getString(5),
                            CommunityPostType.valueOf(row.getString(6)), row.getString(7),
                            row.getString(8), location, row.getLong(9), row.getString(10),
                            row.getInt(16), row.getInt(17) != 0, row.getInt(18), !row.isNull(20));
                    posts.add(post);
                }
                String photoName = row.getString(19);
                if (photoName != null && new File(photoName).getName().equals(photoName)) {
                    post.addPhoto(new File(photoDirectory, photoName));
                }
            }
        }
        return posts;
    }

    List<MapPlace> loadPlaces() {
        String sql = "SELECT p._id, p.name, p.short_label, p.subtitle, p.category, p.latitude, "
                + "p.longitude, p.has_marker, parent.name, p.floor, p.room, p.description "
                + "FROM " + PlacesTable.TABLE_NAME + " p "
                + "LEFT JOIN places parent ON parent._id = p.parent_place_id ORDER BY p.rowid";
        List<MapPlace> places = new ArrayList<>();
        try (Cursor row = database.getReadableDatabase().rawQuery(sql, null)) {
            while (row.moveToNext()) {
                places.add(new MapPlace(row.getString(0), row.getString(1), row.getString(2),
                        row.getString(3), MapPlace.Category.valueOf(row.getString(4)),
                        row.getDouble(5), row.getDouble(6), row.getInt(7) != 0,
                        row.getString(8), row.getInt(9), row.getString(10), row.getString(11)));
            }
        }
        return places;
    }

    List<CommunityComment> loadComments(long postId) {
        String sql = "SELECT u._id, u.full_name, u.username, profile.photo_uri, c.content, c.created_at, c._id "
                + "FROM comments c JOIN users u ON u._id = c.author_id "
                + "LEFT JOIN profiles profile ON profile.user_id = u._id "
                + "WHERE c.post_id = ? ORDER BY c.created_at DESC, c._id DESC";
        List<CommunityComment> comments = new ArrayList<>();
        try (Cursor row = database.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(postId)})) {
            while (row.moveToNext()) {
                String name = row.getString(1);
                comments.add(new CommunityComment(row.getLong(6), row.getLong(0), name, row.getString(2),
                        row.getString(3), row.getString(4), row.getLong(5)));
            }
        }
        return comments;
    }

    static boolean isBlankComment(String body) {
        return body.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c));
    }

    /** Save the comment only while its post is still published. */
    boolean addComment(long postId, long authorId, String body) {
        String content = CommunityDraft.trim(body);
        if (authorId <= 0 || isBlankComment(content)) return false;
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!isPublished(db, postId)) return false;
            ContentValues comment = new ContentValues();
            comment.put(CommentsTable.COLUMN_POST_ID, postId);
            comment.put(CommentsTable.COLUMN_AUTHOR_ID, authorId);
            comment.put(CommentsTable.COLUMN_CONTENT, content);
            comment.put(CommentsTable.COLUMN_CREATED_AT, System.currentTimeMillis());
            db.insertOrThrow(CommentsTable.TABLE_NAME, null, comment);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /** Writes the images first. If any write or insert fails, the draft can be retried. */
    long createPost(long authorId, CommunityPostType type, String name, String body,
                    PostLocation location, List<byte[]> photos) throws IOException {
        if (authorId <= 0 || CommunityDraft.validate(type, body, name, location) != 0
                || photos.size() > DraftPhotoViewModel.MAX_PHOTOS) {
            throw new IllegalArgumentException("Invalid post");
        }
        boolean recommendation = type == CommunityPostType.POI_RECOMMENDATION;
        String locationName = location == null ? ""
                : location.isPin() ? CommunityDraft.trim(name) : location.name;
        ContentValues values = new ContentValues();
        values.put(PostsTable.COLUMN_AUTHOR_ID, authorId);
        values.put(PostsTable.COLUMN_POST_TYPE, type.name());
        values.put(PostsTable.COLUMN_TITLE, recommendation ? CommunityDraft.trim(name) : "");
        values.put(PostsTable.COLUMN_DESCRIPTION, CommunityDraft.trim(body));
        values.put(PostsTable.COLUMN_PLACE_NAME, locationName);
        values.put(PostsTable.COLUMN_CREATED_AT, System.currentTimeMillis());
        values.put(PostsTable.COLUMN_PUBLICATION_STATUS, PostsTable.PUBLICATION_PUBLISHED);
        values.put(PostsTable.COLUMN_MAP_STATUS,
                recommendation ? PostsTable.STATUS_PENDING : PostsTable.STATUS_NONE);
        if (location != null) {
            if (location.isPin()) {
                values.put(PostsTable.COLUMN_LATITUDE, location.latitude);
                values.put(PostsTable.COLUMN_LONGITUDE, location.longitude);
            } else {
                values.put(PostsTable.COLUMN_PLACE_ID, location.placeId);
            }
        }

        List<File> savedFiles = new ArrayList<>();
        boolean saved = false;
        try {
            if (!photos.isEmpty() && !photoDirectory.mkdirs() && !photoDirectory.isDirectory()) {
                throw new IOException("Cannot create the post photo directory");
            }
            for (byte[] photo : photos) {
                if (photo == null || photo.length == 0) throw new IOException("Photo is empty");
                File file = File.createTempFile("post_", ".webp", photoDirectory);
                savedFiles.add(file);
                try (FileOutputStream output = new FileOutputStream(file)) {
                    output.write(photo);
                }
            }
            long postId = insertPost(values, savedFiles);
            saved = true;
            return postId;
        } finally {
            if (!saved) {
                for (File file : savedFiles) {
                    if (!file.delete()) Log.w("CommunityRepository", "Could not delete a failed attachment");
                }
            }
        }
    }

    /** The post and all its photo references are committed together. */
    private long insertPost(ContentValues post, List<File> files) {
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            long postId = db.insertOrThrow(PostsTable.TABLE_NAME, null, post);
            for (int i = 0; i < files.size(); i++) {
                ContentValues photo = new ContentValues();
                photo.put(PostPhotosTable.COLUMN_POST_ID, postId);
                photo.put(PostPhotosTable.COLUMN_FILE_PATH, files.get(i).getName());
                photo.put(PostPhotosTable.COLUMN_POSITION, i);
                db.insertOrThrow(PostPhotosTable.TABLE_NAME, null, photo);
            }
            db.setTransactionSuccessful();
            return postId;
        } finally {
            db.endTransaction();
        }
    }

    /** One row represents an active vote. Remove it if the same account taps again. */
    boolean toggleVote(long postId, long userId) {
        if (userId <= 0) return false;
        String post = String.valueOf(postId);
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!isPublished(db, postId)) return false;

            int removed = db.delete(PostVotesTable.TABLE_NAME, PostVotesTable.COLUMN_POST_ID + " = ? AND "
                            + PostVotesTable.COLUMN_USER_ID + " = ?",
                    new String[]{post, String.valueOf(userId)});
            if (removed == 0) {
                ContentValues vote = new ContentValues();
                vote.put(PostVotesTable.COLUMN_POST_ID, postId);
                vote.put(PostVotesTable.COLUMN_USER_ID, userId);
                vote.put(PostVotesTable.COLUMN_CREATED_AT, System.currentTimeMillis());
                db.insertOrThrow(PostVotesTable.TABLE_NAME, null, vote);
            }
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    private boolean isPublished(SQLiteDatabase db, long postId) {
        return DatabaseUtils.queryNumEntries(db, PostsTable.TABLE_NAME,
                PostsTable.COLUMN_ID + " = ? AND " + PostsTable.COLUMN_PUBLICATION_STATUS + " = ?",
                new String[]{String.valueOf(postId), PostsTable.PUBLICATION_PUBLISHED}) > 0;
    }

    /** Save or unsave the post for this account only. */
    boolean toggleBookmark(long postId, long userId) {
        if (userId <= 0) return false;
        SQLiteDatabase db = database.getWritableDatabase();
        db.beginTransaction();
        try {
            if (!isPublished(db, postId)) return false;
            int removed = db.delete(SavedPostsTable.TABLE_NAME, SavedPostsTable.COLUMN_USER_ID
                            + " = ? AND " + SavedPostsTable.COLUMN_POST_ID + " = ?",
                    new String[]{String.valueOf(userId), String.valueOf(postId)});
            if (removed == 0) {
                ContentValues bookmark = new ContentValues();
                bookmark.put(SavedPostsTable.COLUMN_POST_ID, postId);
                bookmark.put(SavedPostsTable.COLUMN_USER_ID, userId);
                bookmark.put(SavedPostsTable.COLUMN_CREATED_AT, System.currentTimeMillis());
                db.insertOrThrow(SavedPostsTable.TABLE_NAME, null, bookmark);
            }
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }
}
