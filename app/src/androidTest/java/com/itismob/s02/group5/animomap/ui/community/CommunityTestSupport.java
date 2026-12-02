package com.itismob.s02.group5.animomap.ui.community;

import android.content.Context;

import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.data.UserAccount;
import com.itismob.s02.group5.animomap.data.UserRepository;

import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertNotNull;

final class CommunityTestSupport {
    static final long MODERATOR = 1;
    static final long ALEX = 2;
    static final long MIKA = 3;
    static final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private CommunityTestSupport() { }

    static void signIn(long userId) throws Exception {
        // Community tests use the real saved accounts without re-testing password hashing.
        UserAccount account = onDatabase(() -> new UserRepository(context).findById(userId));
        assertNotNull(account);
        Session.logIn(context, account);
    }

    static void awaitDatabase() throws Exception {
        // A completed write can schedule a separate read when its UI callback runs.
        for (int i = 0; i < 2; i++) {
            onDatabase(() -> null);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    static void deletePost(long postId) throws Exception {
        onDatabase(() -> AnimoMapDatabase.getInstance(context).getWritableDatabase().delete(
                PostsTable.TABLE_NAME, PostsTable.COLUMN_ID + " = ?",
                new String[]{String.valueOf(postId)}));
    }

    static <T> T onDatabase(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        AnimoMapDatabase.runInBackground(task);
        return task.get(45, TimeUnit.SECONDS);
    }
}
