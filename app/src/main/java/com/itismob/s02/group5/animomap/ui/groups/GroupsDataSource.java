package com.itismob.s02.group5.animomap.ui.groups;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.UserAccounts;
import com.itismob.s02.group5.animomap.ui.map.CampusMapData;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;
import com.itismob.s02.group5.animomap.ui.map.PlaceRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

/**
 * Groups, memberships, and invite codes, saved in SQLite (see AnimoMapDatabase).
 *
 * - Every group remembers the account that created it.
 * - Memberships are saved per account, so they stay after closing the app or switching accounts.
 * - Only members can load a group's details and member list.
 *
 * Campus presence (who is sharing which building) is NOT saved: it's demo data kept in memory.
 * The sample students always "share" a building, and the logged-in student's own sharing
 * resets on log out or when the app closes.
 *
 * Sample invite codes (a new account starts with no groups):
 *   CCS4FR, BTW8CL, STD3SQ, THS2BD, GREEN5
 */
public final class GroupsDataSource {

    // Rules for names and invite codes
    public static final int NAME_MIN_LENGTH = 3;
    public static final int NAME_MAX_LENGTH = 40;
    public static final int DESCRIPTION_MAX_LENGTH = 120;
    public static final int CODE_LENGTH = 6;
    // Letters and numbers that are easy to read aloud. 0/O and 1/I are left out so they aren't mixed up.
    static final String CODE_CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    // Who the student shares their building with
    public static final String AUDIENCE_OFF = "off";
    public static final String AUDIENCE_ALL = "all";
    // Any other audience value is the id of one group, as text.

    // ---------- SQL ----------

    // Group details, the creator's name, and how many members it has
    private static final String SELECT_GROUP =
            "SELECT g.id, g.name, g.description, g.invite_code, g.created_by, u.full_name, g.created_at, "
                    + "(SELECT COUNT(*) FROM group_members c WHERE c.group_id = g.id) AS member_count "
                    + "FROM campus_groups g "
                    + "LEFT JOIN users u ON u.id = g.created_by ";

    // My Groups: only groups the user is a member of, most recently joined first
    static final String SQL_MY_GROUPS = SELECT_GROUP
            + "JOIN group_members m ON m.group_id = g.id AND m.user_id = ? "
            + "ORDER BY m.joined_at DESC";

    static final String SQL_GROUP_BY_ID = SELECT_GROUP + "WHERE g.id = ?";
    static final String SQL_GROUP_BY_CODE = SELECT_GROUP + "WHERE g.invite_code = ?";

    static final String SQL_MEMBERS =
            "SELECT u.id, u.full_name, u.username, u.photo_uri "
                    + "FROM group_members m JOIN users u ON u.id = m.user_id "
                    + "WHERE m.group_id = ? ORDER BY m.joined_at ASC";

    static final String SQL_IS_MEMBER = "SELECT 1 FROM group_members WHERE group_id = ? AND user_id = ?";
    static final String SQL_CODE_EXISTS = "SELECT 1 FROM campus_groups WHERE invite_code = ?";

    // ---------- Presence (memory only) ----------

    private static String myAudience = AUDIENCE_OFF;
    private static String myBuildingName = "";
    private static long myUpdatedAtMillis = 0;

    // Sample presence for other students, as if they shared their building a few minutes ago
    private static final Map<String, CampusPresence> SAMPLE_PRESENCE = createSamplePresence();

    private static final Random RANDOM = new Random();

    private GroupsDataSource() {
    }

    // =====================================================================
    // Reading groups
    // =====================================================================

    /** The logged-in student's groups (with members), most recently created or joined first. */
    public static List<GroupItem> getMyGroups(Context context) {
        List<GroupItem> groups = new ArrayList<>();
        long me = UserAccounts.getCurrentUserId(context);
        if (me == UserAccounts.NO_USER) {
            return groups;
        }
        SQLiteDatabase db = db(context);
        try (Cursor cursor = db.rawQuery(SQL_MY_GROUPS, args(me))) {
            while (cursor.moveToNext()) {
                groups.add(readGroup(cursor, true, loadMembers(db, cursor.getLong(0), me)));
            }
        }
        return groups;
    }

    /*
     * A group with its members, ONLY if the logged-in student belongs to it.
     * Returns null for non-members (or if the group doesn't exist), so details stay private.
     */
    public static GroupItem findGroupForMember(Context context, long groupId) {
        long me = UserAccounts.getCurrentUserId(context);
        SQLiteDatabase db = db(context);
        if (me == UserAccounts.NO_USER || !isMember(db, groupId, me)) {
            return null;
        }
        try (Cursor cursor = db.rawQuery(SQL_GROUP_BY_ID, args(groupId))) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return readGroup(cursor, true, loadMembers(db, groupId, me));
        }
    }

    /*
     * The group that uses this invite code, or null. Used by "Join with code".
     * Its member list is left empty, since the student isn't a member yet.
     */
    public static GroupItem findByCode(Context context, String code) {
        long me = UserAccounts.getCurrentUserId(context);
        SQLiteDatabase db = db(context);
        try (Cursor cursor = db.rawQuery(SQL_GROUP_BY_CODE, new String[]{normalizeCode(code)})) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            boolean iAmMember = me != UserAccounts.NO_USER && isMember(db, cursor.getLong(0), me);
            return readGroup(cursor, iAmMember, new ArrayList<>());
        }
    }

    // =====================================================================
    // Creating and joining
    // =====================================================================

    /*
     * CREATE: saves a new invite-only group made by the logged-in student, with a new unique
     * invite code, and adds them as its first member. Both happen together or not at all.
     * Returns the new group, or null if no one is logged in or the name/description isn't valid.
     */
    public static GroupItem createGroup(Context context, String name, String description) {
        long me = UserAccounts.getCurrentUserId(context);
        String cleanName = name == null ? "" : name.trim();
        String cleanDescription = description == null ? "" : description.trim();
        if (me == UserAccounts.NO_USER
                || validateGroupName(cleanName, getMyGroups(context)) != 0
                || validateDescription(cleanDescription) != 0) {
            return null;
        }

        SQLiteDatabase db = db(context);
        long now = System.currentTimeMillis();
        long groupId;
        db.beginTransaction();
        try {
            ContentValues group = new ContentValues();
            group.put(AnimoMapDatabase.GROUP_NAME, cleanName);
            group.put(AnimoMapDatabase.GROUP_DESCRIPTION, cleanDescription);
            group.put(AnimoMapDatabase.GROUP_INVITE_CODE, generateInviteCode(RANDOM, code -> codeExists(db, code)));
            group.put(AnimoMapDatabase.GROUP_CREATED_BY, me);
            group.put(AnimoMapDatabase.GROUP_CREATED_AT, now);
            groupId = db.insertOrThrow(AnimoMapDatabase.TABLE_GROUPS, null, group);

            addMembership(db, groupId, me, now);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return findGroupForMember(context, groupId);
    }

    /*
     * JOIN: adds the logged-in student to the group.
     * Returns true if they joined now, false if they were already a member (nothing is added twice).
     */
    public static boolean joinGroup(Context context, long groupId) {
        long me = UserAccounts.getCurrentUserId(context);
        if (me == UserAccounts.NO_USER) {
            return false;
        }
        SQLiteDatabase db = db(context);
        if (isMember(db, groupId, me)) {
            return false;
        }
        // The (group_id, user_id) primary key + CONFLICT_IGNORE is a second safety net against duplicates
        return addMembership(db, groupId, me, System.currentTimeMillis()) != -1;
    }

    // =====================================================================
    // Validation
    // =====================================================================

    /*
     * Checks a new group's name. Returns 0 when it's fine, otherwise the string resource of the error.
     * A student can't have two groups with the same name, so they can tell them apart.
     */
    public static int validateGroupName(String name, List<GroupItem> myGroups) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty()) {
            return R.string.groups_error_empty_group_name;
        }
        if (cleanName.length() < NAME_MIN_LENGTH) {
            return R.string.groups_error_name_too_short;
        }
        if (cleanName.length() > NAME_MAX_LENGTH) {
            return R.string.groups_error_name_too_long;
        }
        for (GroupItem group : myGroups) {
            if (group.getName().equalsIgnoreCase(cleanName)) {
                return R.string.groups_error_name_taken;
            }
        }
        return 0;
    }

    /** Checks the optional description. Returns 0 when it's fine, otherwise the error's string resource. */
    public static int validateDescription(String description) {
        String cleanDescription = description == null ? "" : description.trim();
        if (cleanDescription.length() > DESCRIPTION_MAX_LENGTH) {
            return R.string.groups_error_description_too_long;
        }
        return 0;
    }

    /*
     * Checks the shape of an invite code (not whether a group uses it).
     * Returns 0 when it's fine, otherwise the error's string resource.
     */
    public static int validateInviteCode(String code) {
        String cleanCode = normalizeCode(code);
        if (cleanCode.isEmpty()) {
            return R.string.groups_error_empty_code;
        }
        if (cleanCode.length() != CODE_LENGTH) {
            return R.string.groups_error_invalid_code;
        }
        for (int i = 0; i < cleanCode.length(); i++) {
            if (CODE_CHARACTERS.indexOf(cleanCode.charAt(i)) < 0) {
                return R.string.groups_error_invalid_code;
            }
        }
        return 0;
    }

    /** Removes spaces and dashes and uses capital letters. Example: " k7q-2mx " becomes "K7Q2MX". */
    public static String normalizeCode(String code) {
        if (code == null) {
            return "";
        }
        return code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    /*
     * A random 6-character code that isUsed says no group has yet.
     * The database also has a UNIQUE rule on invite_code, as a second safety net.
     */
    static String generateInviteCode(Random random, Predicate<String> isUsed) {
        while (true) {
            StringBuilder code = new StringBuilder();
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_CHARACTERS.charAt(random.nextInt(CODE_CHARACTERS.length())));
            }
            if (!isUsed.test(code.toString())) {
                return code.toString();
            }
        }
    }

    // =====================================================================
    // Campus presence (demo data, memory only)
    // =====================================================================

    /** "off", "all", or the id of the one group the student shares with. */
    public static String getMyAudience() {
        return myAudience;
    }

    public static String getMyBuildingName() {
        return myBuildingName;
    }

    public static boolean isSharingOn() {
        return !AUDIENCE_OFF.equals(myAudience);
    }

    /** True when the student's building is visible to this group. */
    public static boolean isSharingWith(long groupId) {
        return AUDIENCE_ALL.equals(myAudience) || myAudience.equals(String.valueOf(groupId));
    }

    /*
     * Turns the student's sharing on or off.
     * audience: AUDIENCE_OFF, AUDIENCE_ALL, or a group id as text. buildingName is ignored when turning it off.
     * Joining a group never calls this, so joining never turns sharing on by itself.
     */
    public static void setMySharing(String audience, String buildingName) {
        if (audience == null || AUDIENCE_OFF.equals(audience)) {
            myAudience = AUDIENCE_OFF;
            myBuildingName = "";
            myUpdatedAtMillis = 0;
        } else {
            myAudience = audience;
            myBuildingName = buildingName;
            myUpdatedAtMillis = System.currentTimeMillis();
        }
    }

    /*
     * What this member shares with this group, or null if they aren't sharing with it.
     * Demo: the sample students "share" with every group they're in. Other real accounts
     * show as not sharing, since presence isn't sent between accounts yet.
     */
    public static CampusPresence getPresence(GroupItem group, GroupMember member) {
        if (member.isMe()) {
            if (isSharingWith(group.getId())) {
                return new CampusPresence(myBuildingName, myUpdatedAtMillis);
            }
            return null;
        }
        CampusPresence sample = SAMPLE_PRESENCE.get(member.getUsername());
        if (sample == null) {
            return null;
        }
        // Sample presence stores a place ID. The name is looked up now, because the places
        // may not have been loaded from the database yet when SAMPLE_PRESENCE was created.
        return new CampusPresence(buildingName(sample.getBuildingName()), sample.getUpdatedAtMillis());
    }

    /** How many members of the group are sharing their building right now. */
    public static int countSharing(GroupItem group) {
        int count = 0;
        for (GroupMember member : group.getMembers()) {
            if (getPresence(group, member) != null) {
                count++;
            }
        }
        return count;
    }

    /** The newest presence update in the group, or null if no one is sharing. */
    public static CampusPresence getLatestPresence(GroupItem group) {
        CampusPresence latest = null;
        for (GroupMember member : group.getMembers()) {
            CampusPresence presence = getPresence(group, member);
            if (presence != null
                    && (latest == null || presence.getUpdatedAtMillis() > latest.getUpdatedAtMillis())) {
                latest = presence;
            }
        }
        return latest;
    }

    /** Names of the campus buildings a student can choose to share. */
    public static List<String> getCampusBuildingNames() {
        List<String> names = new ArrayList<>();
        for (MapPlace place : PlaceRepository.getPlaces()) {
            // Buildings have their own marker. Classrooms are also BUILDING places but have no marker.
            if (place.getCategory() == MapPlace.Category.BUILDING && place.hasMapMarker()) {
                names.add(place.getName());
            }
        }
        return names;
    }

    // =====================================================================
    // Database helpers
    // =====================================================================

    private static SQLiteDatabase db(Context context) {
        return AnimoMapDatabase.getInstance(context).getWritableDatabase();
    }

    private static String[] args(long... values) {
        String[] result = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = String.valueOf(values[i]);
        }
        return result;
    }

    // Reads one row of SELECT_GROUP
    private static GroupItem readGroup(Cursor cursor, boolean iAmMember, List<GroupMember> members) {
        return new GroupItem(
                cursor.getLong(0),            // id
                cursor.getString(1),          // name
                cursor.getString(2),          // description
                cursor.getString(3),          // invite_code
                cursor.getLong(4),            // created_by
                cursor.getString(5),          // creator's full_name
                cursor.getLong(6),            // created_at
                cursor.getInt(7),             // member_count
                iAmMember,
                members);
    }

    private static List<GroupMember> loadMembers(SQLiteDatabase db, long groupId, long me) {
        List<GroupMember> members = new ArrayList<>();
        try (Cursor cursor = db.rawQuery(SQL_MEMBERS, args(groupId))) {
            while (cursor.moveToNext()) {
                long userId = cursor.getLong(0);
                members.add(new GroupMember(userId, cursor.getString(1), cursor.getString(2),
                        cursor.getString(3), userId == me));
            }
        }
        return members;
    }

    private static boolean isMember(SQLiteDatabase db, long groupId, long userId) {
        try (Cursor cursor = db.rawQuery(SQL_IS_MEMBER, args(groupId, userId))) {
            return cursor.moveToFirst();
        }
    }

    private static boolean codeExists(SQLiteDatabase db, String code) {
        try (Cursor cursor = db.rawQuery(SQL_CODE_EXISTS, new String[]{code})) {
            return cursor.moveToFirst();
        }
    }

    // Returns the new row id, or -1 if this user was already a member
    private static long addMembership(SQLiteDatabase db, long groupId, long userId, long joinedAt) {
        ContentValues member = new ContentValues();
        member.put(AnimoMapDatabase.MEMBER_GROUP_ID, groupId);
        member.put(AnimoMapDatabase.MEMBER_USER_ID, userId);
        member.put(AnimoMapDatabase.MEMBER_JOINED_AT, joinedAt);
        return db.insertWithOnConflict(AnimoMapDatabase.TABLE_MEMBERS, null, member,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    // =====================================================================
    // Campus data
    // =====================================================================

    /*
     * Some sample students are sharing their building, as of a few minutes before the app opened.
     * Luis and Carlo aren't sharing, so their rows show "Not sharing their location".
     * The building is saved as a place ID here. getPresence() turns it into a name.
     */
    private static Map<String, CampusPresence> createSamplePresence() {
        long now = System.currentTimeMillis();
        long minute = 60L * 1000;
        Map<String, CampusPresence> presence = new HashMap<>();
        presence.put("mika_s", new CampusPresence("gokongwei", now - 2 * minute));
        presence.put("nina_t", new CampusPresence("andrew", now - 5 * minute));
        presence.put("bea_r", new CampusPresence(CampusMapData.HENRY_SY, now - 15 * minute));
        presence.put("ana_m", new CampusPresence("velasco", now - 38 * minute));
        return presence;
    }

    private static String buildingName(String placeId) {
        MapPlace place = PlaceRepository.findPlace(placeId);
        return place == null ? placeId : place.getName();
    }
}
