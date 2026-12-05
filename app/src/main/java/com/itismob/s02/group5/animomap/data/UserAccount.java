package com.itismob.s02.group5.animomap.data;

/**
 * One row of the users table: an account and its public details.
 */
public class UserAccount {

    private final long id;
    private final String email;
    private final String fullName;
    private final String username;   // saved without the "@"
    private final String photoUri;   // "" when there's no photo

    public UserAccount(long id, String email, String fullName, String username, String photoUri) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.username = username;
        this.photoUri = photoUri == null ? "" : photoUri;
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getPhotoUri() {
        return photoUri;
    }
}
