package com.itismob.s02.group5.animomap.ui.profile;

import com.itismob.s02.group5.animomap.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Profile fallback for the prototype Groups screen, which opens profiles by display name.
 */
public final class OtherUsersDataSource {

    private OtherUsersDataSource() {
    }

    private static List<OtherUser> getUsers() {
        List<OtherUser> users = new ArrayList<>();
        users.add(new OtherUser("Mika S.", "mika_s", "Always hunting for quiet study spots.",
                "College of Computer Studies (CCS)", "BS Computer Science",
                R.drawable.community_avatar_placeholder));
        users.add(new OtherUser("Bea R.", "bea_r", "I know where every charging outlet on campus is.",
                "College of Science (COS)", "BS Biology", 0));
        users.add(new OtherUser("Luis D.", "luis_d", "Usually in Goks between classes.",
                "Ramon V. del Rosario College of Business (RVR-COB)", "BS Accountancy", 0));
        users.add(new OtherUser("Ana M.", "ana_m", "Coffee, books, and quiet corners.",
                "College of Liberal Arts (CLA)", "BS Psychology", 0));
        // Carlo hasn't added a bio or school details, so those stay hidden on his profile
        users.add(new OtherUser("Carlo P.", "carlo_p", "", "", "", 0));
        users.add(new OtherUser("Nina T.", "nina_t", "Sharing small campus finds.",
                "College of Computer Studies (CCS)", "BS Information Systems", 0));
        return users;
    }

    /*
     * FIND: the student with this name. If they aren't in the sample list
     * (for example, a comment author added later), a basic profile is made from the name.
     */
    public static OtherUser findByName(String name) {
        for (OtherUser user : getUsers()) {
            if (user.getName().equals(name)) {
                return user;
            }
        }
        return new OtherUser(name, makeUsername(name), "", "", "", 0);
    }

    // ---------- Helpers ----------

    // Makes a username from a name. Example: "Juan D." becomes "juan_d"
    private static String makeUsername(String name) {
        String username = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        return username.replaceAll("^_+|_+$", "");   // remove "_" at the start or end
    }
}
