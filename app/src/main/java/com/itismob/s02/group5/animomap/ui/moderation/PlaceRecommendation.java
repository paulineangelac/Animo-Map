package com.itismob.s02.group5.animomap.ui.moderation;

import com.itismob.s02.group5.animomap.data.PostsTable;

/**
 * One New Place Recommendation in the moderator's review list, loaded from the posts table.
 * Uses the same PENDING / APPROVED / REJECTED names as My Contributions on Profile.
 */
public class PlaceRecommendation {

    private final long postId;
    private final String title;          // the suggested place name
    private final String authorName;
    private final String description;
    private final String placeName;      // location as written on the post, "" for none
    private final String placeId;        // an existing map place it mentions, null for none
    private final String existingPlaceName;  // that place's name, "" for none
    private final Double latitude;       // pin the student dropped, null for none
    private final Double longitude;
    private final long createdAt;
    private final String status;
    private final String reviewedByName; // the moderator, "" while pending
    private final long reviewedAt;       // 0 while pending

    public PlaceRecommendation(long postId, String title, String authorName, String description,
                               String placeName, String placeId, String existingPlaceName,
                               Double latitude, Double longitude, long createdAt,
                               String status, String reviewedByName, long reviewedAt) {
        this.postId = postId;
        this.title = title;
        this.authorName = authorName;
        this.description = description;
        this.placeName = placeName;
        this.placeId = placeId;
        this.existingPlaceName = existingPlaceName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
        this.status = status;
        this.reviewedByName = reviewedByName;
        this.reviewedAt = reviewedAt;
    }

    public long getPostId() {
        return postId;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getDescription() {
        return description;
    }

    public String getPlaceName() {
        return placeName;
    }

    public String getPlaceId() {
        return placeId;
    }

    public String getExistingPlaceName() {
        return existingPlaceName;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public String getStatus() {
        return status;
    }

    public String getReviewedByName() {
        return reviewedByName;
    }

    public long getReviewedAt() {
        return reviewedAt;
    }

    public boolean isPending() {
        return PostsTable.STATUS_PENDING.equals(status);
    }

    // True if the student dropped a pin on the map
    public boolean hasPin() {
        return latitude != null && longitude != null;
    }

    // True if the post mentions a place that's already on the map
    public boolean mentionsExistingPlace() {
        return placeId != null;
    }
}