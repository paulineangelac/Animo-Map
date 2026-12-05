package com.itismob.s02.group5.animomap.ui.moderation;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.text.TextUtils;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PlacesTable;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.ReportsTable;
import com.itismob.s02.group5.animomap.data.UsersTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reports, the moderator queue, and New Place Recommendation approvals, all saved in the database.
 * Call these methods inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 */
public class ModerationRepository {

    // What happened when a student reported a post
    public enum ReportResult { SUBMITTED, ALREADY_REPORTED, POST_UNAVAILABLE }

    // What happened when a moderator made a decision
    public enum DecisionResult { DONE, NOT_A_MODERATOR, ALREADY_DECIDED, NO_LOCATION }

    private final AnimoMapDatabase database;

    public ModerationRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    // ==================== Reports ====================

    /*
     * SUBMIT REPORT: saves a student's report with the post, the reporter, the reason, and the time.
     * Pauline's "Report post" button calls this. A student can report the same post only once.
     */
    public ReportResult submitReport(long postId, long reporterId, String reason) {
        if (!isPostPublished(postId)) {
            return ReportResult.POST_UNAVAILABLE;
        }
        ContentValues values = new ContentValues();
        values.put(ReportsTable.COLUMN_POST_ID, postId);
        values.put(ReportsTable.COLUMN_REPORTER_ID, reporterId);
        values.put(ReportsTable.COLUMN_REASON, reason.trim());
        values.put(ReportsTable.COLUMN_CREATED_AT, System.currentTimeMillis());
        try {
            database.getWritableDatabase().insertOrThrow(ReportsTable.TABLE_NAME, null, values);
            return ReportResult.SUBMITTED;
        } catch (SQLiteConstraintException e) {
            // UNIQUE (post_id, reporter_id): this student already reported it
            return ReportResult.ALREADY_REPORTED;
        }
    }

    /*
     * IS POST PUBLISHED: false if the post was removed by a moderator or doesn't exist.
     * Post details should check this, so old links to a removed post don't open it.
     */
    public boolean isPostPublished(long postId) {
        return DatabaseUtils.queryNumEntries(database.getReadableDatabase(), PostsTable.TABLE_NAME,
                PostsTable.COLUMN_ID + " = ? AND " + PostsTable.COLUMN_PUBLICATION_STATUS + " = ?",
                new String[]{String.valueOf(postId), PostsTable.PUBLICATION_PUBLISHED}) > 0;
    }

    /*
     * REPORT QUEUE: reports grouped by post. Open ones (waiting for a moderator) come first,
     * then posts that were already kept or removed, newest first.
     */
    public List<ReportedPost> loadReportQueue() {
        String sql = "SELECT r.post_id, "
                + "CASE WHEN p.title = '' THEN p.description ELSE p.title END, "   // posts without a title show their text
                + "author.full_name, "
                + "GROUP_CONCAT(DISTINCT r.reason), "
                + "COUNT(*), "
                + "r.status, "
                + "moderator.full_name, "
                + "MAX(r.decided_at) "
                + "FROM reports r "
                + "JOIN posts p ON p._id = r.post_id "
                + "JOIN users author ON author._id = p.author_id "
                + "LEFT JOIN users moderator ON moderator._id = r.decided_by "
                + "GROUP BY r.post_id, r.status "
                + "ORDER BY (r.status = '" + ReportsTable.STATUS_OPEN + "') DESC, MAX(r.created_at) DESC";

        List<ReportedPost> queue = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                queue.add(new ReportedPost(
                        cursor.getLong(0),
                        text(cursor, 1),
                        text(cursor, 2),
                        text(cursor, 3).replace(",", ", "),
                        cursor.getInt(4),
                        text(cursor, 5),
                        text(cursor, 6),
                        cursor.isNull(7) ? 0 : cursor.getLong(7)));
            }
        }
        return queue;
    }

    /*
     * KEEP POST: closes every open report on the post. The post stays in the feed.
     */
    public DecisionResult keepPost(long postId, long moderatorId) {
        return decideReports(postId, moderatorId, ReportsTable.STATUS_KEPT);
    }

    /*
     * REMOVE POST: closes every open report and marks the post REMOVED,
     * so it disappears from the feed, profiles, and old links.
     */
    public DecisionResult removePost(long postId, long moderatorId) {
        return decideReports(postId, moderatorId, ReportsTable.STATUS_REMOVED);
    }

    // ==================== New Place Recommendations ====================

    /*
     * RECOMMENDATIONS: every New Place Recommendation still in the feed.
     * Pending ones come first, then ones already approved or rejected, newest first.
     */
    public List<PlaceRecommendation> loadRecommendations() {
        String sql = "SELECT p._id, p.title, author.full_name, p.description, p.place_name, "
                + "p.place_id, place.name, p.latitude, p.longitude, p.created_at, "
                + "p.map_status, moderator.full_name, p.map_reviewed_at "
                + "FROM posts p "
                + "JOIN users author ON author._id = p.author_id "
                + "LEFT JOIN places place ON place._id = p.place_id "
                + "LEFT JOIN users moderator ON moderator._id = p.map_reviewed_by "
                + "WHERE p.post_type = ? AND p.publication_status = ? "
                + "ORDER BY (p.map_status = '" + PostsTable.STATUS_PENDING + "') DESC, p.created_at DESC";

        List<PlaceRecommendation> recommendations = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(sql, new String[]{
                PostsTable.TYPE_PLACE_RECOMMENDATION, PostsTable.PUBLICATION_PUBLISHED})) {
            while (cursor.moveToNext()) {
                recommendations.add(new PlaceRecommendation(
                        cursor.getLong(0),
                        text(cursor, 1),
                        text(cursor, 2),
                        text(cursor, 3),
                        text(cursor, 4),
                        cursor.isNull(5) ? null : cursor.getString(5),
                        text(cursor, 6),
                        cursor.isNull(7) ? null : cursor.getDouble(7),
                        cursor.isNull(8) ? null : cursor.getDouble(8),
                        cursor.getLong(9),
                        text(cursor, 10),
                        text(cursor, 11),
                        cursor.isNull(12) ? 0 : cursor.getLong(12)));
            }
        }
        return recommendations;
    }

    /*
     * APPROVE AS NEW PLACE: adds a new community place to the map and links the recommendation to it.
     * The place goes at the student's pin, or at the place the post mentions.
     * The moderator checks the name and category first. Approving twice never adds a second marker.
     */
    public DecisionResult approveAsNewPlace(long postId, long moderatorId, String name, String category) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!isModerator(db, moderatorId)) {
            return DecisionResult.NOT_A_MODERATOR;
        }

        db.beginTransaction();
        try {
            // Read the recommendation, only while it's still pending
            String postSql = "SELECT p.description, p.place_name, p.latitude, p.longitude, p.place_id, "
                    + "place.latitude, place.longitude FROM posts p "
                    + "LEFT JOIN places place ON place._id = p.place_id "
                    + "WHERE p._id = ? AND p.post_type = ? AND p.map_status = ?";
            String description, placeName, parentPlaceId;
            double latitude, longitude;
            try (Cursor cursor = db.rawQuery(postSql, new String[]{String.valueOf(postId),
                    PostsTable.TYPE_PLACE_RECOMMENDATION, PostsTable.STATUS_PENDING})) {
                if (!cursor.moveToFirst()) {
                    return DecisionResult.ALREADY_DECIDED;
                }
                description = text(cursor, 0);
                placeName = text(cursor, 1);
                parentPlaceId = cursor.isNull(4) ? null : cursor.getString(4);
                if (!cursor.isNull(2) && !cursor.isNull(3)) {
                    latitude = cursor.getDouble(2);      // the student's pin
                    longitude = cursor.getDouble(3);
                } else if (!cursor.isNull(5) && !cursor.isNull(6)) {
                    latitude = cursor.getDouble(5);      // the place the post mentions
                    longitude = cursor.getDouble(6);
                } else {
                    return DecisionResult.NO_LOCATION;   // nowhere to put the marker
                }
            }

            // One place per recommendation: the ID is built from the post ID, so it can't be added twice
            String newPlaceId = "community_post_" + postId;
            ContentValues place = new ContentValues();
            place.put(PlacesTable.COLUMN_ID, newPlaceId);
            place.put(PlacesTable.COLUMN_NAME, name.trim());
            place.put(PlacesTable.COLUMN_SUBTITLE, placeName);
            place.put(PlacesTable.COLUMN_CATEGORY, category);
            place.put(PlacesTable.COLUMN_LATITUDE, latitude);
            place.put(PlacesTable.COLUMN_LONGITUDE, longitude);
            place.put(PlacesTable.COLUMN_HAS_MARKER, 1);
            place.put(PlacesTable.COLUMN_PARENT_PLACE_ID, parentPlaceId);
            place.put(PlacesTable.COLUMN_DESCRIPTION, description);
            place.put(PlacesTable.COLUMN_SOURCE, PlacesTable.SOURCE_COMMUNITY);
            place.put(PlacesTable.COLUMN_PUBLISHED_AT, System.currentTimeMillis());
            db.insertOrThrow(PlacesTable.TABLE_NAME, null, place);

            if (!markReviewed(db, postId, moderatorId, PostsTable.STATUS_APPROVED, newPlaceId)) {
                return DecisionResult.ALREADY_DECIDED;
            }
            db.setTransactionSuccessful();
            return DecisionResult.DONE;
        } catch (SQLiteConstraintException e) {
            return DecisionResult.ALREADY_DECIDED;   // the place was already added
        } finally {
            db.endTransaction();   // without setTransactionSuccessful(), nothing above is saved
        }
    }

    /*
     * APPROVE AS EXISTING PLACE: the recommended place is already on the map (the place the post
     * mentions), so no new marker is added. The recommendation is just linked to it.
     */
    public DecisionResult approveAsExistingPlace(long postId, long moderatorId) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!isModerator(db, moderatorId)) {
            return DecisionResult.NOT_A_MODERATOR;
        }

        db.beginTransaction();
        try {
            String existingPlaceId = null;
            try (Cursor cursor = db.rawQuery("SELECT place_id FROM posts WHERE _id = ? AND post_type = ? AND map_status = ?",
                    new String[]{String.valueOf(postId), PostsTable.TYPE_PLACE_RECOMMENDATION, PostsTable.STATUS_PENDING})) {
                if (!cursor.moveToFirst()) {
                    return DecisionResult.ALREADY_DECIDED;
                }
                if (!cursor.isNull(0)) {
                    existingPlaceId = cursor.getString(0);
                }
            }
            if (existingPlaceId == null) {
                return DecisionResult.NO_LOCATION;
            }
            if (!markReviewed(db, postId, moderatorId, PostsTable.STATUS_APPROVED, existingPlaceId)) {
                return DecisionResult.ALREADY_DECIDED;
            }
            db.setTransactionSuccessful();
            return DecisionResult.DONE;
        } finally {
            db.endTransaction();
        }
    }

    /*
     * REJECT: the recommendation stays a normal post but never goes on the map.
     */
    public DecisionResult rejectRecommendation(long postId, long moderatorId) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!isModerator(db, moderatorId)) {
            return DecisionResult.NOT_A_MODERATOR;
        }
        return markReviewed(db, postId, moderatorId, PostsTable.STATUS_REJECTED, null)
                ? DecisionResult.DONE : DecisionResult.ALREADY_DECIDED;
    }

    // ==================== Counts for the Profile card ====================

    public int countPendingRecommendations() {
        return (int) DatabaseUtils.queryNumEntries(database.getReadableDatabase(), PostsTable.TABLE_NAME,
                "post_type = ? AND map_status = ? AND publication_status = ?",
                new String[]{PostsTable.TYPE_PLACE_RECOMMENDATION, PostsTable.STATUS_PENDING,
                        PostsTable.PUBLICATION_PUBLISHED});
    }

    // Reported posts still waiting for a moderator (several reports on one post count once)
    public int countOpenReportedPosts() {
        return (int) DatabaseUtils.longForQuery(database.getReadableDatabase(),
                "SELECT COUNT(DISTINCT post_id) FROM reports WHERE status = ?",
                new String[]{ReportsTable.STATUS_OPEN});
    }

    // ---------- Helpers ----------

    /*
     * Closes every open report on the post with the moderator's decision, and removes the post
     * if the decision is REMOVED. Saved together in one transaction.
     */
    private DecisionResult decideReports(long postId, long moderatorId, String decision) {
        SQLiteDatabase db = database.getWritableDatabase();
        if (!isModerator(db, moderatorId)) {
            return DecisionResult.NOT_A_MODERATOR;
        }
        long now = System.currentTimeMillis();
        String id = String.valueOf(postId);

        db.beginTransaction();
        try {
            ContentValues report = new ContentValues();
            report.put(ReportsTable.COLUMN_STATUS, decision);
            report.put(ReportsTable.COLUMN_DECIDED_BY, moderatorId);
            report.put(ReportsTable.COLUMN_DECIDED_AT, now);
            int closed = db.update(ReportsTable.TABLE_NAME, report,
                    ReportsTable.COLUMN_POST_ID + " = ? AND " + ReportsTable.COLUMN_STATUS + " = ?",
                    new String[]{id, ReportsTable.STATUS_OPEN});
            if (closed == 0) {
                return DecisionResult.ALREADY_DECIDED;   // another moderator got there first
            }

            if (ReportsTable.STATUS_REMOVED.equals(decision)) {
                ContentValues post = new ContentValues();
                post.put(PostsTable.COLUMN_PUBLICATION_STATUS, PostsTable.PUBLICATION_REMOVED);
                db.update(PostsTable.TABLE_NAME, post, PostsTable.COLUMN_ID + " = ?", new String[]{id});
            }
            db.setTransactionSuccessful();
            return DecisionResult.DONE;
        } finally {
            db.endTransaction();
        }
    }

    /*
     * Saves the decision only while the recommendation is published and pending.
     */
    private boolean markReviewed(SQLiteDatabase db, long postId, long moderatorId,
                                 String status, String approvedPlaceId) {
        ContentValues post = new ContentValues();
        post.put(PostsTable.COLUMN_MAP_STATUS, status);
        post.put(PostsTable.COLUMN_APPROVED_PLACE_ID, approvedPlaceId);
        post.put(PostsTable.COLUMN_MAP_REVIEWED_BY, moderatorId);
        post.put(PostsTable.COLUMN_MAP_REVIEWED_AT, System.currentTimeMillis());
        return db.update(PostsTable.TABLE_NAME, post,
                PostsTable.COLUMN_ID + " = ? AND " + PostsTable.COLUMN_POST_TYPE + " = ? AND "
                        + PostsTable.COLUMN_MAP_STATUS + " = ? AND "
                        + PostsTable.COLUMN_PUBLICATION_STATUS + " = ?",
                new String[]{String.valueOf(postId), PostsTable.TYPE_PLACE_RECOMMENDATION,
                        PostsTable.STATUS_PENDING, PostsTable.PUBLICATION_PUBLISHED}) == 1;
    }

    // Checks the account's role in the database, not just the screen, before any decision
    private boolean isModerator(SQLiteDatabase db, long userId) {
        return DatabaseUtils.queryNumEntries(db, UsersTable.TABLE_NAME,
                UsersTable.COLUMN_ID + " = ? AND " + UsersTable.COLUMN_ROLE + " = ?",
                new String[]{String.valueOf(userId), UsersTable.ROLE_MODERATOR}) > 0;
    }

    // Reads a text column, using "" for empty values
    private static String text(Cursor cursor, int column) {
        String value = cursor.getString(column);
        return TextUtils.isEmpty(value) ? "" : value;
    }
}
