package com.itismob.s02.group5.animomap.data;

/**
 * One account from the users table, without the password columns.
 * UserRepository makes these; Session.logIn(...) remembers the one that logged in.
 */
public class UserAccount {

    private final long id;
    private final String email;
    private final String username;   // saved without the "@"
    private final String fullName;
    private final String role;       // UsersTable.ROLE_STUDENT or UsersTable.ROLE_MODERATOR

    public UserAccount(long id, String email, String username, String fullName, String role) {
        this.id = id;
        this.email = email;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }

    public boolean isModerator() {
        return UsersTable.ROLE_MODERATOR.equals(role);
    }
}
