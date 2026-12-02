package com.itismob.s02.group5.animomap.ui.community;

final class CommunityComment {
    final long authorId;
    final String authorName;
    final String username;
    final String avatarUri;
    final String text;
    final long createdAtMillis;

    CommunityComment(long authorId, String authorName, String username, String avatarUri,
                     String text, long createdAtMillis) {
        this.authorId = authorId;
        this.authorName = authorName;
        this.username = username;
        this.avatarUri = avatarUri;
        this.text = text;
        this.createdAtMillis = createdAtMillis;
    }
}
