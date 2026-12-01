package com.itismob.s02.group5.animomap.ui.moderation;

import android.content.Context;

import com.itismob.s02.group5.animomap.data.Session;

/**
 * Says whether the logged-in account is a moderator.
 * The role comes from the account's record in the database (saved in the Session when they log in).
 */
public final class UserRole {

    private UserRole() {
    }

    /*
     * IS MODERATOR: true only for accounts with the Moderator role.
     */
    public static boolean isModerator(Context context) {
        return Session.isModerator(context);
    }
}