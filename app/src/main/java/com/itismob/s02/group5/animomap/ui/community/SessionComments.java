package com.itismob.s02.group5.animomap.ui.community;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Preserves the existing in-memory comment composer. Accessed only on the UI thread. */
final class SessionComments {
    private static final Map<Long, List<CommunityComment>> commentsByPost = new HashMap<>();

    private SessionComments() { }

    static List<CommunityComment> get(long postId) {
        List<CommunityComment> comments = commentsByPost.get(postId);
        return comments == null ? Collections.emptyList() : comments;
    }

    static void add(long postId, CommunityComment comment) {
        commentsByPost.computeIfAbsent(postId, id -> new ArrayList<>()).add(0, comment);
    }
}
