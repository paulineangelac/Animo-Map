package com.itismob.s02.group5.animomap.ui.map;

import android.content.Context;
import android.database.Cursor;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PostsTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the Popular Hotspots and the Recently Added places from the database.
 * Both lists only contain rows of the places table, so a recommendation that is still pending
 * (or was rejected) never shows up here: it only becomes a place once a moderator approves it.
 *
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 *
 * POPULAR HOTSPOT RULES (all counted over the last 30 days):
 *  - Each rating of 4 stars or more gives 2 points (a review counts from when it was written or edited).
 *  - Each upvote on a published post about the place gives 1 point. A post is about the place it
 *    links to, or the place it was approved as. Posts removed by a moderator give nothing.
 *  - The top 3 places with at least 3 points are hotspots. Ties go to the higher average rating,
 *    then to the name.
 *
 * RECENTLY ADDED RULES: community places from approved, published recommendations whose
 * published_at is in the last 30 days, newest first, at most 5.
 */
public class PlacePopularityRepository {

    public static final int WINDOW_DAYS = 30;
    public static final int MAX_HOTSPOTS = 3;
    public static final int MIN_HOTSPOT_SCORE = 3;
    public static final int MAX_RECENTLY_ADDED = 5;
    public static final int GOOD_RATING = 4;            // this many stars or more is a "good" review
    public static final int POINTS_PER_GOOD_REVIEW = 2;
    public static final int POINTS_PER_UPVOTE = 1;

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    // The score of the place in the current row "p". The two cutoff times are filled in by the caller.
    private static final String SCORE_SQL =
            "(SELECT COUNT(*) FROM reviews r WHERE r.place_id = p._id AND r.rating >= " + GOOD_RATING
            + " AND COALESCE(r.updated_at, r.created_at) >= CAST(? AS INTEGER)) * " + POINTS_PER_GOOD_REVIEW
            + " + (SELECT COUNT(*) FROM post_votes v JOIN posts po ON po._id = v.post_id "
            + "WHERE COALESCE(po.approved_place_id, po.place_id) = p._id AND po.publication_status = '"
            + PostsTable.PUBLICATION_PUBLISHED + "' AND v.created_at >= CAST(? AS INTEGER)) * "
            + POINTS_PER_UPVOTE;

    private final AnimoMapDatabase database;

    public PlacePopularityRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * POPULAR HOTSPOTS: the IDs of the hotspot places, most popular first.
     */
    public List<String> loadHotspotIds() {
        String cutoff = String.valueOf(System.currentTimeMillis() - WINDOW_DAYS * DAY_MILLIS);
        String sql = "SELECT _id FROM (SELECT p._id AS _id, p.name AS name, " + SCORE_SQL + " AS score, "
                + "(SELECT AVG(rating) FROM reviews WHERE place_id = p._id) AS average "
                + "FROM places p WHERE p.has_marker = 1) "
                + "WHERE score >= " + MIN_HOTSPOT_SCORE
                + " ORDER BY score DESC, average DESC, name LIMIT " + MAX_HOTSPOTS;
        return loadIds(sql, new String[]{cutoff, cutoff});
    }

    /*
     * POPULARITY SCORE: the points of one place, using the same rules as the hotspot ranking.
     */
    public int loadScore(String placeId) {
        String cutoff = String.valueOf(System.currentTimeMillis() - WINDOW_DAYS * DAY_MILLIS);
        String sql = "SELECT " + SCORE_SQL + " FROM places p WHERE p._id = ?";
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql,
                new String[]{cutoff, cutoff, placeId})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    /*
     * RECENTLY ADDED: the IDs of newly approved community places, newest first.
     * The recommendation must still be approved and published (not removed by a moderator).
     */
    public List<String> loadRecentlyAddedIds() {
        String cutoff = String.valueOf(System.currentTimeMillis() - WINDOW_DAYS * DAY_MILLIS);
        String sql = "SELECT p._id FROM places p WHERE p.source = 'COMMUNITY' "
                + "AND p.published_at >= CAST(? AS INTEGER) "
                + "AND EXISTS (SELECT 1 FROM posts po WHERE po.approved_place_id = p._id "
                + "AND po.map_status = '" + PostsTable.STATUS_APPROVED + "' "
                + "AND po.publication_status = '" + PostsTable.PUBLICATION_PUBLISHED + "') "
                + "ORDER BY p.published_at DESC, p.rowid DESC LIMIT " + MAX_RECENTLY_ADDED;
        return loadIds(sql, new String[]{cutoff});
    }

    // ---------- Helpers ----------

    private List<String> loadIds(String sql, String[] args) {
        List<String> ids = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, args)) {
            while (cursor.moveToNext()) {
                ids.add(cursor.getString(0));
            }
        }
        return ids;
    }
}
