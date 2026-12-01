package com.itismob.s02.group5.animomap.ui.profile;

import android.text.TextUtils;

/**
 * Another student's public profile: only what other students may see.
 * It has no email, birthday, ID number, or password, so those can never be shown by mistake.
 * There are no setters, so nothing here can be changed from their profile screen.
 */
public class OtherUser {

    private final String name;
    private final String username;
    private final String bio;
    private final String college;
    private final String program;
    private final int avatarResId;   // sample photo from res/drawable, or 0 for none
    private final String photoUri;   // photo saved in the app's storage, or "" for none

    // Sample students (OtherUsersDataSource)
    public OtherUser(String name, String username, String bio,
                     String college, String program, int avatarResId) {
        this(name, username, bio, college, program, avatarResId, "");
    }

    // Real accounts loaded from the database (ProfileRepository)
    public OtherUser(String name, String username, String bio,
                     String college, String program, int avatarResId, String photoUri) {
        this.name = name;
        this.username = username;
        this.bio = bio;
        this.college = college;
        this.program = program;
        this.avatarResId = avatarResId;
        this.photoUri = photoUri;
    }

    public String getName() {
        return name;
    }

    public String getPhotoUri() {
        return photoUri;
    }

    public String getUsername() {
        return username;
    }

    public String getBio() {
        return bio;
    }

    public int getAvatarResId() {
        return avatarResId;
    }

    /*
     * INITIALS: first letters of the first two words. Example: "Mika S." becomes "MS".
     */
    public String getInitials() {
        StringBuilder initials = new StringBuilder();
        for (String word : name.trim().split("\\s+")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials.append(Character.toUpperCase(word.charAt(0)));
            }
        }
        return initials.toString();
    }

    /*
     * SCHOOL DETAILS: college on one line and program below, skipping anything left empty.
     */
    public String getSchoolDetails() {
        if (TextUtils.isEmpty(college)) {
            return program;
        }
        if (TextUtils.isEmpty(program)) {
            return college;
        }
        return college + "\n" + program;
    }
}