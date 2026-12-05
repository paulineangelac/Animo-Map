package com.itismob.s02.group5.animomap.ui.groups;

/**
 * One member of a group, read from the users table.
 */
public class GroupMember {

    private final long userId;
    private final String name;       // display name, e.g. "Mika S."
    private final String username;   // saved without the "@"
    private final String photoUri;   // "" when they have no photo
    private final boolean me;        // true for the logged-in student

    public GroupMember(long userId, String name, String username, String photoUri, boolean me) {
        this.userId = userId;
        this.name = name;
        this.username = username;
        this.photoUri = photoUri == null ? "" : photoUri;
        this.me = me;
    }

    public long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getUsername() {
        return username;
    }

    public String getPhotoUri() {
        return photoUri;
    }

    public boolean isMe() {
        return me;
    }
}
