package com.itismob.s02.group5.animomap.ui.groups;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.UserAccounts;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Creating group, joining with invite code as 2nd acc, joining twice, switching accs, reopening app, blocking non-members from seeing details
 */
@RunWith(AndroidJUnit4.class)
public class GroupsDatabaseTest {

    private static final String TEST_DATABASE = "groups_test.db";
    private static final String ALICE = "alice_test@dlsu.edu.ph";
    private static final String BEN = "ben_test@dlsu.edu.ph";

    private Context context;

    @Before
    public void useTestDatabase() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(TEST_DATABASE);
        AnimoMapDatabase.useDatabaseForTests(context, TEST_DATABASE);
    }

    @After
    public void backToRealDatabase() {
        UserAccounts.logOut(context);
        AnimoMapDatabase.useDatabaseForTests(context, null);
        context.deleteDatabase(TEST_DATABASE);
    }

    @Test
    public void newAccountStartsWithNoGroups() {
        UserAccounts.logIn(context, ALICE);
        assertTrue(GroupsDataSource.getMyGroups(context).isEmpty());
    }

    @Test
    public void createJoinSwitchAccountsAndReopen() {
        // 1. Alice creates a group: she is its creator and only member, and it has a valid code
        long alice = UserAccounts.logIn(context, ALICE);
        GroupItem created = GroupsDataSource.createGroup(context, "Org Mates", "For org stuff");
        assertNotNull(created);
        assertEquals(alice, created.getCreatedById());
        assertEquals(1, created.getMemberCount());
        assertEquals(0, GroupsDataSource.validateInviteCode(created.getInviteCode()));

        // 2. Switch to Ben: he can't see Alice's group yet, even by id
        UserAccounts.logOut(context);
        long ben = UserAccounts.logIn(context, BEN);
        assertNotEquals(alice, ben);
        assertTrue(GroupsDataSource.getMyGroups(context).isEmpty());
        assertNull(GroupsDataSource.findGroupForMember(context, created.getId()));

        // 3. Ben joins with the invite code (typed in lowercase); joining again adds nothing
        GroupItem found = GroupsDataSource.findByCode(context, created.getInviteCode().toLowerCase());
        assertNotNull(found);
        assertFalse(found.hasMe());
        assertTrue(found.getMembers().isEmpty());   // non-members don't get the member list
        assertTrue(GroupsDataSource.joinGroup(context, found.getId()));
        assertFalse(GroupsDataSource.joinGroup(context, found.getId()));

        GroupItem bensView = GroupsDataSource.findGroupForMember(context, created.getId());
        assertNotNull(bensView);
        assertEquals(2, bensView.getMemberCount());
        List<GroupMember> members = bensView.getMembers();
        assertEquals(alice, members.get(0).getUserId());
        assertEquals("Alice Test", members.get(0).getName());
        assertFalse(members.get(0).isMe());
        assertEquals(ben, members.get(1).getUserId());
        assertTrue(members.get(1).isMe());

        // 4. Switch back to Alice: she sees 2 members
        UserAccounts.logOut(context);
        UserAccounts.logIn(context, ALICE);
        assertEquals(2, GroupsDataSource.getMyGroups(context).get(0).getMemberCount());

        // 5. "Reopen the app": close the database and open it again, then log in as Ben
        AnimoMapDatabase.useDatabaseForTests(context, TEST_DATABASE);
        UserAccounts.logOut(context);
        assertEquals(ben, UserAccounts.logIn(context, BEN));
        List<GroupItem> bensGroups = GroupsDataSource.getMyGroups(context);
        assertEquals(1, bensGroups.size());
        assertEquals("Org Mates", bensGroups.get(0).getName());
        assertEquals(created.getInviteCode(), bensGroups.get(0).getInviteCode());
    }

    @Test
    public void sampleGroupsCanBeJoinedAndCodesStayUnique() {
        UserAccounts.logIn(context, ALICE);
        GroupItem thesis = GroupsDataSource.findByCode(context, "THS2BD");
        assertNotNull(thesis);
        assertEquals("Nina T.", thesis.getCreatedByName());
        assertTrue(GroupsDataSource.joinGroup(context, thesis.getId()));
        assertEquals(3, GroupsDataSource.findGroupForMember(context, thesis.getId()).getMemberCount());

        // Several new groups never reuse a code
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (int i = 0; i < 10; i++) {
            GroupItem group = GroupsDataSource.createGroup(context, "Group " + i, "");
            assertTrue(codes.add(group.getInviteCode()));
            assertNotEquals("THS2BD", group.getInviteCode());
        }
    }

    @Test
    public void invalidGroupsAreNotSaved() {
        UserAccounts.logIn(context, ALICE);
        assertNull(GroupsDataSource.createGroup(context, "ab", ""));
        assertNotNull(GroupsDataSource.createGroup(context, "Org Mates", ""));
        assertNull(GroupsDataSource.createGroup(context, "org mates", ""));   // same name as one of hers
        assertEquals(1, GroupsDataSource.getMyGroups(context).size());
    }

    @Test
    public void loggedOutUsersCantCreateOrJoin() {
        UserAccounts.logOut(context);
        assertNull(GroupsDataSource.createGroup(context, "Org Mates", ""));
        GroupItem thesis = GroupsDataSource.findByCode(context, "THS2BD");
        assertFalse(GroupsDataSource.joinGroup(context, thesis.getId()));
        assertTrue(GroupsDataSource.getMyGroups(context).isEmpty());
    }
}
