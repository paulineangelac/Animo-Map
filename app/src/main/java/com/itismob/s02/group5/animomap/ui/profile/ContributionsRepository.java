package com.itismob.s02.group5.animomap.ui.profile;

import android.content.Context;
import android.database.Cursor;
import android.text.format.DateUtils;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.SavedPostsTable;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;

import java.util.ArrayList;
import java.util.List;

/**
 * Loads a student's posts and reviews from the database for Profile and other students' profiles.
 * Posts removed by a moderator are never loaded.
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 */
public class ContributionsRepository {
    private static final String POSTS_BY_DATE = "p.created_at DESC, p._id DESC";

    private final AnimoMapDatabase database;
    private final Context context;   // for labels like "Campus Tips & Discoveries"

    public ContributionsRepository(Context context) {
        this.context = context.getApplicationContext();
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * MY POSTS: the logged-in student's posts, newest first.
     * New Place Recommendations show their real map status: Pending, Approved, or Rejected.
     */
    public List<MyPost> loadMyPosts(long userId) {
        return loadPosts("p.author_id = ?", String.valueOf(userId), true);
    }

    /** Private bookmarks use the current account, newest save first. */
    public List<MyPost> loadSavedPosts(long userId) {
        String join = " JOIN " + SavedPostsTable.TABLE_NAME + " b ON b."
                + SavedPostsTable.COLUMN_POST_ID + " = p._id";
        return queryPosts(join, "b." + SavedPostsTable.COLUMN_USER_ID + " = ?",
                String.valueOf(userId), "b." + SavedPostsTable.COLUMN_CREATED_AT + " DESC, "
                        + POSTS_BY_DATE, false);
    }

    /*
     * PUBLIC POSTS: what other students see on a profile. No status badges.
     */
    public List<MyPost> loadPublicPosts(long userId) {
        return loadPosts("p.author_id = ?", String.valueOf(userId), false);
    }

    // The same, found by username (used while Community posts open profiles by name)
    public List<MyPost> loadPublicPostsByUsername(String username) {
        return loadPosts("u.username = ?", username, false);
    }

    /*
     * MY REVIEWS: the logged-in student's place reviews, most recently written or edited first.
     */
    public List<MyReview> loadMyReviews(long userId) {
        String sql = "SELECT place.name, place.category, r.rating, r.comment "
                + "FROM reviews r JOIN places place ON place._id = r.place_id "
                + "WHERE r.user_id = ? ORDER BY COALESCE(r.updated_at, r.created_at) DESC, r._id DESC";

        List<MyReview> reviews = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (cursor.moveToNext()) {
                MapPlace.Category category = MapPlace.Category.valueOf(cursor.getString(1));
                reviews.add(new MyReview(
                        cursor.getString(0),
                        context.getString(MapPlace.categoryLabelRes(category)),   // e.g. "Study area"
                        cursor.getInt(2),
                        cursor.getString(3)));
            }
        }
        return reviews;
    }

    // ---------- Helpers ----------

    /*
     * Published posts matching the condition, newest first.
     * withStatus: true on your own Profile (shows the map status), false on someone else's.
     */
    private List<MyPost> loadPosts(String where, String value, boolean withStatus) {
        return queryPosts("", where, value, POSTS_BY_DATE, withStatus);
    }

    private List<MyPost> queryPosts(String join, String where, String value, String order,
                                    boolean withStatus) {
        String sql = "SELECT CASE WHEN p.title = '' THEN p.description ELSE p.title END, "   // posts without a title show their text
                + "p.post_type, p.created_at, p.map_status, p._id "
                + "FROM posts p JOIN users u ON u._id = p.author_id" + join
                + " WHERE " + where + " AND p.publication_status = ? ORDER BY " + order;

        List<MyPost> posts = new ArrayList<>();
        long now = System.currentTimeMillis();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql,
                new String[]{value, PostsTable.PUBLICATION_PUBLISHED})) {
            while (cursor.moveToNext()) {
                // Example: "2 days ago"
                String postedAgo = DateUtils.getRelativeTimeSpanString(
                        cursor.getLong(2), now, DateUtils.MINUTE_IN_MILLIS).toString();
                String status = withStatus ? cursor.getString(3) : MyPost.STATUS_NONE;
                posts.add(new MyPost(cursor.getLong(4), cursor.getString(0),
                        typeLabel(cursor.getString(1)), postedAgo, status));
            }
        }
        return posts;
    }

    // The same label the Community feed uses, e.g. "Campus Tips & Discoveries"
    private String typeLabel(String postType) {
        switch (postType) {
            case PostsTable.TYPE_PLACE_RECOMMENDATION:
                return context.getString(R.string.community_type_poi);
            case PostsTable.TYPE_CAMPUS_UPDATES:
                return context.getString(R.string.community_type_updates);
            case PostsTable.TYPE_CAMPUS_TIPS:
                return context.getString(R.string.community_type_tips);
            default:
                return context.getString(R.string.community_type_discussion);
        }
    }
}
