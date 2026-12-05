package com.itismob.s02.group5.animomap.ui.groups;

import java.util.ArrayList;
import java.util.List;

/**
 * A private (invite-only) group, read from the campus_groups table.
 * Students can only join it with its invite code.
 *
 * The member list is only filled for groups the logged-in student belongs to.
 * For a group found by invite code (before joining), getMembers() is empty.
 */
public class GroupItem {

    private final long id;
    private final String name;
    private final String description;   // "" when the creator left it empty
    private final String inviteCode;    // 6 letters or numbers, e.g. "K7Q2MX"
    private final long createdById;     // user id of the account that created it
    private final String createdByName;
    private final long createdAtMillis;
    private final int memberCount;
    private final boolean iAmMember;    // true when the logged-in student is in this group
    private final List<GroupMember> members;

    public GroupItem(long id, String name, String description, String inviteCode,
                     long createdById, String createdByName, long createdAtMillis,
                     int memberCount, boolean iAmMember, List<GroupMember> members) {
        this.id = id;
        this.name = name;
        this.description = description == null ? "" : description;
        this.inviteCode = inviteCode;
        this.createdById = createdById;
        this.createdByName = createdByName == null ? "" : createdByName;
        this.createdAtMillis = createdAtMillis;
        this.memberCount = memberCount;
        this.iAmMember = iAmMember;
        this.members = new ArrayList<>(members);
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getInviteCode() {
        return inviteCode;
    }

    public long getCreatedById() {
        return createdById;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    /** A copy of the member list, so screens can't change the group by accident. */
    public List<GroupMember> getMembers() {
        return new ArrayList<>(members);
    }

    public int getMemberCount() {
        return memberCount;
    }

    /** True when the logged-in student is one of the members. */
    public boolean hasMe() {
        return iAmMember;
    }
}
