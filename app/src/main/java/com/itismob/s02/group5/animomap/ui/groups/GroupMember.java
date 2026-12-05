package com.itismob.s02.group5.animomap.ui.groups;

/**
 * One member of a group: their account (users), photo (profiles), and role (group_members).
 */
public class GroupMember {

    private final long userId;
    private final String name;       // display name, e.g. "Mika S."
    private final String username;   // saved without the "@"
    private final String photoUri;   // "" when they have no photo
    private final boolean owner;     // true for the student who created the group
    private final boolean me;        // true for the logged-in student

    public GroupMember(long userId, String name, String username, String photoUri, boolean owner, boolean me) {
        this.userId = userId;
        this.name = name;
        this.username = username;
        this.photoUri = photoUri == null ? "" : photoUri;
        this.owner = owner;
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

    public boolean isOwner() {
        return owner;
    }

    public boolean isMe() {
        return me;
    }
}
