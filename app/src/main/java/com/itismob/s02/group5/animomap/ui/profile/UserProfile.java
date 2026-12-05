package com.itismob.s02.group5.animomap.ui.profile;

import android.content.Context;
import android.text.TextUtils;

import com.itismob.s02.group5.animomap.data.Session;

/**
 * A student's own profile: name and username (users table) plus bio, school, and photo (profiles table).
 * ProfileRepository loads and saves the full profile in the background.
 * UserProfile.load(context) gives a quick copy of the logged-in student from the Session,
 * for screens that only need their ID, name, username, or photo right away.
 */
public class UserProfile {

    private final long userId;
    private String fullName = "";
    private String username = "";   // saved without the "@"
    private String bio = "";
    private String college = "";    // "" when no college is chosen
    private String major = "";      // saved in the profiles table's "program" column
    private String idNumber = "";   // private: only the owner sees it
    private String photoUri = "";   // file URI of the saved photo, or "" for no photo

    public UserProfile(long userId) {
        this.userId = userId;
    }

    /*
     * QUICK COPY: the logged-in student's ID, name, username, and photo from the Session (no database read).
     * The user ID is Session.NO_USER when nobody is logged in.
     */
    public static UserProfile load(Context context) {
        UserProfile profile = new UserProfile(Session.getCurrentUserId(context));
        profile.fullName = Session.getFullName(context);
        profile.username = Session.getUsername(context);
        profile.photoUri = Session.getPhotoUri(context);
        return profile;
    }

    // ---------- Helpers for the Profile screen ----------

    /*
     * Initials for the avatar when there's no photo, e.g. "Alex Santos" becomes "AS".
     */
    public String getInitials() {
        StringBuilder initials = new StringBuilder();
        for (String word : fullName.trim().split("\\s+")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials.append(Character.toUpperCase(word.charAt(0)));
            }
        }
        return initials.toString();
    }

    /*
     * School details for the Profile card, skipping anything left empty.
     * Example: "College of Computer Studies (CCS)" on one line, "BS Information Systems · ID 12345678" below.
     */
    public String getSchoolDetails() {
        String secondLine = major;
        if (!TextUtils.isEmpty(idNumber)) {
            secondLine = TextUtils.isEmpty(secondLine) ? "ID " + idNumber : secondLine + " · ID " + idNumber;
        }

        if (TextUtils.isEmpty(college)) {
            return secondLine;
        }
        if (TextUtils.isEmpty(secondLine)) {
            return college;
        }
        return college + "\n" + secondLine;
    }

    // ---------- Getters and setters ----------

    public long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName == null ? "" : fullName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username == null ? "" : username;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio == null ? "" : bio;
    }

    public String getCollege() {
        return college;
    }

    public void setCollege(String college) {
        this.college = college == null ? "" : college;
    }

    public String getMajor() {
        return major;
    }

    public void setMajor(String major) {
        this.major = major == null ? "" : major;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public void setIdNumber(String idNumber) {
        this.idNumber = idNumber == null ? "" : idNumber;
    }

    public String getPhotoUri() {
        return photoUri;
    }

    public void setPhotoUri(String photoUri) {
        this.photoUri = photoUri == null ? "" : photoUri;
    }
}
