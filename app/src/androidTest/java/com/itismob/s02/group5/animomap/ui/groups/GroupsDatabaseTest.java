package com.itismob.s02.group5.animomap.ui.groups;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.GroupMembersTable;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.data.UserAccount;
import com.itismob.s02.group5.animomap.data.UserRepository;
import com.itismob.s02.group5.animomap.data.UsersTable;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * Runs on an emulator (right-click this file > Run). Like PlaceReviewRepositoryTest, it makes two
 * temporary students and deletes them afterwards (their groups and memberships go with them),
 * so the demo data stays the same. It does log out whoever was logged in.
 *
 * Covers: creating a group, joining with its invite code as a second account, joining twice,
 * switching accounts, blocking non-members from group details, and the demo groups.
 */
@RunWith(AndroidJUnit4.class)
public class GroupsDatabaseTest {

    private static final long ALEX = 2;            // demo account, in CCS Friends, Between Classes, Study Squad
    private static final long THESIS_BUDDIES = 4;  // demo group THS2BD (Alex isn't in it)

    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private UserAccount first;
    private UserAccount second;

    @Before
    public void makeTemporaryStudents() throws Exception {
        long stamp = System.currentTimeMillis();
        first = makeStudent("groups_test_a_" + stamp);
        second = makeStudent("groups_test_b_" + stamp);
    }

    @After
    public void cleanUp() throws Exception {
        onDatabase(() -> {
            SQLiteDatabase db = AnimoMapDatabase.getInstance(context).getWritableDatabase();
            for (UserAccount account : new UserAccount[]{first, second}) {
                if (account != null) {
                    db.delete(UsersTable.TABLE_NAME, UsersTable.COLUMN_ID + " = ?",
                            new String[]{String.valueOf(account.getId())});
                }
            }
            // Undo Alex joining Thesis Buddies in demoGroupsCanBeJoinedWithTheirCode
            db.delete(GroupMembersTable.TABLE_NAME, GroupMembersTable.COLUMN_GROUP_ID + " = ? AND "
                    + GroupMembersTable.COLUMN_USER_ID + " = ?",
                    new String[]{String.valueOf(THESIS_BUDDIES), String.valueOf(ALEX)});
            return null;
        });
        Session.logOut(context);
    }

    @Test
    public void createJoinAndSwitchAccounts() throws Exception {
        // 1. The first student creates a group: they are its creator and OWNER, and it has a valid code
        Session.logIn(context, first);
        assertTrue(onDatabase(() -> GroupsDataSource.getMyGroups(context)).isEmpty());
        GroupItem created = onDatabase(() -> GroupsDataSource.createGroup(context, "Org Mates", "For org stuff"));
        assertNotNull(created);
        assertEquals(first.getId(), created.getCreatedById());
        assertEquals(1, created.getMemberCount());
        assertTrue(created.getMembers().get(0).isOwner());
        assertEquals(0, GroupsDataSource.validateInviteCode(created.getInviteCode()));

        // 2. Switch accounts: the second student can't see the group, even by its ID
        Session.logIn(context, second);
        assertTrue(onDatabase(() -> GroupsDataSource.getMyGroups(context)).isEmpty());
        assertNull(onDatabase(() -> GroupsDataSource.findGroupForMember(context, created.getId())));

        // 3. They join with the invite code (typed in lowercase); joining again adds nothing
        GroupItem found = onDatabase(() ->
                GroupsDataSource.findByCode(context, created.getInviteCode().toLowerCase()));
        assertNotNull(found);
        assertFalse(found.hasMe());
        assertTrue(found.getMembers().isEmpty());   // non-members don't get the member list
        assertTrue(onDatabase(() -> GroupsDataSource.joinGroup(context, found.getId())));
        assertFalse(onDatabase(() -> GroupsDataSource.joinGroup(context, found.getId())));
        assertEquals(1, onDatabase(() -> DatabaseUtils.queryNumEntries(
                AnimoMapDatabase.getInstance(context).getReadableDatabase(), GroupMembersTable.TABLE_NAME,
                "group_id = ? AND user_id = ?",
                new String[]{String.valueOf(created.getId()), String.valueOf(second.getId())})).intValue());

        // 4. Members show with their real user IDs and names, the owner first
        GroupItem secondsView = onDatabase(() -> GroupsDataSource.findGroupForMember(context, created.getId()));
        assertNotNull(secondsView);
        assertEquals(2, secondsView.getMemberCount());
        List<GroupMember> members = secondsView.getMembers();
        assertEquals(first.getId(), members.get(0).getUserId());
        assertEquals(first.getFullName(), members.get(0).getName());
        assertTrue(members.get(0).isOwner());
        assertFalse(members.get(0).isMe());
        assertEquals(second.getId(), members.get(1).getUserId());
        assertFalse(members.get(1).isOwner());
        assertTrue(members.get(1).isMe());

        // 5. Switch back: the first student now sees 2 members
        Session.logIn(context, first);
        List<GroupItem> firstsGroups = onDatabase(() -> GroupsDataSource.getMyGroups(context));
        assertEquals(1, firstsGroups.size());
        assertEquals(2, firstsGroups.get(0).getMemberCount());
    }

    @Test
    public void demoGroupsCanBeJoinedWithTheirCode() throws Exception {
        UserAccount alex = onDatabase(() -> new UserRepository(context).findById(ALEX));
        Session.logIn(context, alex);
        assertEquals(3, onDatabase(() -> GroupsDataSource.getMyGroups(context)).size());

        GroupItem thesis = onDatabase(() -> GroupsDataSource.findByCode(context, "THS2BD"));
        assertNotNull(thesis);
        assertEquals("Nina Torres", thesis.getCreatedByName());
        assertFalse(thesis.hasMe());
        assertTrue(onDatabase(() -> GroupsDataSource.joinGroup(context, thesis.getId())));
        assertEquals(3, onDatabase(() -> GroupsDataSource.findGroupForMember(context, thesis.getId())).getMemberCount());
    }

    @Test
    public void newCodesAreUniqueAndInvalidGroupsAreNotSaved() throws Exception {
        Session.logIn(context, first);
        assertNull(onDatabase(() -> GroupsDataSource.createGroup(context, "ab", "")));

        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            String name = "Group " + i;
            GroupItem group = onDatabase(() -> GroupsDataSource.createGroup(context, name, ""));
            assertNotNull(group);
            assertTrue(codes.add(group.getInviteCode()));
        }
        assertNull(onDatabase(() -> GroupsDataSource.createGroup(context, "group 0", "")));   // same name as one of theirs
        assertEquals(5, onDatabase(() -> GroupsDataSource.getMyGroups(context)).size());
    }

    @Test
    public void loggedOutUsersCantCreateOrJoin() throws Exception {
        Session.logOut(context);
        assertNull(onDatabase(() -> GroupsDataSource.createGroup(context, "Org Mates", "")));
        assertFalse(onDatabase(() -> GroupsDataSource.joinGroup(context, THESIS_BUDDIES)));
        assertTrue(onDatabase(() -> GroupsDataSource.getMyGroups(context)).isEmpty());
    }

    // ---------- Helpers ----------

    private UserAccount makeStudent(String username) throws Exception {
        String email = username + "@dlsu.edu.ph";
        return onDatabase(() -> {
            UserRepository users = new UserRepository(context);
            assertEquals(UserRepository.RegisterResult.SUCCESS,
                    users.register("Test " + username, username, "2005-01-01", email, "password123"));
            return users.checkLogin(email, "password123");
        });
    }

    // Runs database work on the app's database thread, like the screens do, and waits for it
    private static <T> T onDatabase(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        AnimoMapDatabase.runInBackground(task);
        return task.get(45, TimeUnit.SECONDS);
    }
}
