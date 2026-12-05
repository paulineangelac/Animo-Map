package com.itismob.s02.group5.animomap.ui.profile;

/** A comment and its parent post as displayed in My Contributions. */
final class MyComment {
    final long id;
    final long postId;
    final String body;
    final String postTitle;
    final String postedAgo;

    MyComment(long id, long postId, String body, String postTitle, String postedAgo) {
        this.id = id;
        this.postId = postId;
        this.body = body;
        this.postTitle = postTitle;
        this.postedAgo = postedAgo;
    }
}
