package com.itismob.s02.group5.animomap.ui.moderation;

import com.itismob.s02.group5.animomap.data.ReportsTable;

/**
 * One reported post in the moderator queue. All reports about the same post are grouped here.
 */
public class ReportedPost {

    public static final String STATUS_OPEN = ReportsTable.STATUS_OPEN;        // waiting for a moderator
    public static final String STATUS_KEPT = ReportsTable.STATUS_KEPT;        // the post stays up
    public static final String STATUS_REMOVED = ReportsTable.STATUS_REMOVED;  // the post was taken down

    private final long postId;
    private final String postTitle;
    private final String authorName;
    private final String reasons;        // every different reason given, e.g. "Spam or selling, Wrong location"
    private final int reportCount;
    private final String status;
    private final String decidedByName;  // the moderator, "" while open
    private final long decidedAt;        // 0 while open

    public ReportedPost(long postId, String postTitle, String authorName, String reasons,
                        int reportCount, String status, String decidedByName, long decidedAt) {
        this.postId = postId;
        this.postTitle = postTitle;
        this.authorName = authorName;
        this.reasons = reasons;
        this.reportCount = reportCount;
        this.status = status;
        this.decidedByName = decidedByName;
        this.decidedAt = decidedAt;
    }

    public long getPostId() {
        return postId;
    }

    public String getPostTitle() {
        return postTitle;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getReasons() {
        return reasons;
    }

    public int getReportCount() {
        return reportCount;
    }

    public String getStatus() {
        return status;
    }

    public String getDecidedByName() {
        return decidedByName;
    }

    public long getDecidedAt() {
        return decidedAt;
    }

    public boolean isOpen() {
        return STATUS_OPEN.equals(status);
    }
}