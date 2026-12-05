package com.itismob.s02.group5.animomap.ui.profile;

import android.app.Activity;
import android.database.sqlite.SQLiteException;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.PopupMenu;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;

import java.util.function.Consumer;
import java.util.function.LongPredicate;

/** Shares delete menus, confirmation, and background work between Profile and Post Details. */
public final class ContributionActions {
    private ContributionActions() { }

    public static void showDeleteMenu(View anchor, int label, Runnable onDelete) {
        PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
        menu.getMenu().add(label).setOnMenuItemClickListener(item -> {
            onDelete.run();
            return true;
        });
        menu.show();
    }

    public static void confirmDeletePost(Activity activity, long postId, Consumer<Boolean> onResult) {
        ContributionsRepository repository = new ContributionsRepository(activity);
        confirm(activity, R.string.profile_delete_post, R.string.profile_delete_post_title,
                R.string.profile_delete_post_message,
                userId -> repository.deleteOwnPost(postId, userId), onResult);
    }

    public static void confirmDeleteComment(Activity activity, long commentId, Consumer<Boolean> onResult) {
        ContributionsRepository repository = new ContributionsRepository(activity);
        confirm(activity, R.string.contribution_delete_comment, R.string.contribution_delete_comment_title,
                R.string.contribution_delete_comment_message,
                userId -> repository.deleteOwnComment(commentId, userId), onResult);
    }

    private static void confirm(Activity activity, int label, int title, int message,
                                LongPredicate delete, Consumer<Boolean> onResult) {
        long userId = Session.getCurrentUserId(activity);
        if (userId == Session.NO_USER) return;
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(label, (dialog, which) -> {
                    if (Session.getCurrentUserId(activity) != userId) return;
                    AnimoMapDatabase.runInBackground(() -> {
                        boolean deleted;
                        try {
                            deleted = delete.test(userId);
                        } catch (SQLiteException error) {
                            Log.e("ContributionActions", "Could not delete contribution", error);
                            deleted = false;
                        }
                        boolean success = deleted;
                        activity.runOnUiThread(() -> {
                            if (!activity.isFinishing() && !activity.isDestroyed()
                                    && Session.getCurrentUserId(activity) == userId) {
                                onResult.accept(success);
                            }
                        });
                    });
                })
                .show();
    }
}
