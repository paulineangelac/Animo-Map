package com.itismob.s02.group5.animomap.ui.community;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A Community post and the account-specific values needed to display it. */
public final class CommunityPost {
    private final long id;
    private final long authorId;
    private final String authorName;
    private final String username;
    private final String authorPhotoUri;
    private final String studentAffiliation;
    private final CommunityPostType postType;
    private final String title;
    private final String description;
    private final PostLocation location;
    private final long createdAtMillis;
    private final String mapStatus;
    private final int upvoteCount;
    private final boolean upvoted;
    private final int commentCount;
    private final boolean saved;
    private final List<File> photos = new ArrayList<>();

    CommunityPost(long id, long authorId, String authorName, String username,
                  String authorPhotoUri, String studentAffiliation, CommunityPostType postType,
                  String title, String description, PostLocation location, long createdAtMillis,
                  String mapStatus, int upvoteCount, boolean upvoted, int commentCount, boolean saved) {
        this.id = id;
        this.authorId = authorId;
        this.authorName = authorName;
        this.username = username;
        this.authorPhotoUri = authorPhotoUri;
        this.studentAffiliation = studentAffiliation;
        this.postType = postType;
        this.title = title;
        this.description = description;
        this.location = location;
        this.createdAtMillis = createdAtMillis;
        this.mapStatus = mapStatus;
        this.upvoteCount = upvoteCount;
        this.upvoted = upvoted;
        this.commentCount = commentCount;
        this.saved = saved;
    }

    public long getId() { return id; }
    public long getAuthorId() { return authorId; }
    public String getAuthorName() { return authorName; }
    String getUsername() { return username; }
    String getAuthorInitials() { return CommunityPostViews.initials(authorName); }
    String getAuthorPhotoUri() { return authorPhotoUri; }
    String getStudentAffiliation() { return studentAffiliation; }
    CommunityPostType getPostType() { return postType; }
    String getTitle() { return title; }
    String getDescription() { return description; }
    PostLocation getLocation() { return location; }
    long getCreatedAtMillis() { return createdAtMillis; }
    String getMapStatus() { return mapStatus; }
    int getUpvoteCount() { return upvoteCount; }
    boolean isUpvoted() { return upvoted; }
    int getCommentCount() { return commentCount; }
    boolean isSaved() { return saved; }
    List<File> getPhotos() { return Collections.unmodifiableList(photos); }
    void addPhoto(File photo) { photos.add(photo); }
}
