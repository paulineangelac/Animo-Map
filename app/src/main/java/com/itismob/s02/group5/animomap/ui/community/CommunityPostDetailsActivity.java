package com.itismob.s02.group5.animomap.ui.community;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.profile.ContributionActions;
import com.itismob.s02.group5.animomap.ui.profile.UserProfile;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class CommunityPostDetailsActivity extends AppCompatActivity {
    static final String EXTRA_POST_ID = "community.details.post_id";
    static final String EXTRA_OPEN_COMMENTS = "community.details.open_comments";
    private static final String EXTRA_COMMENT_ID = "community.details.comment_id";
    private static final String STATE_NEWEST_FIRST = "newest_first";

    private CommunityPost post;
    private CommunityRepository repository;
    private long postId;
    private View root;
    private View send;
    private EditText commentInput;
    private RecyclerView list;
    private LinearLayoutManager layout;
    private CommunityPostDetailsAdapter adapter;
    private List<CommunityComment> savedComments = Collections.emptyList();
    private boolean newestFirst = true;
    private boolean focusComments;
    private long requestedCommentId;
    private boolean saving;

    public static void open(Context context, long postId) {
        context.startActivity(intent(context, postId, false));
    }

    public static void openComment(Context context, long postId, long commentId) {
        context.startActivity(intent(context, postId, true).putExtra(EXTRA_COMMENT_ID, commentId));
    }

    static Intent intent(Context context, long postId, boolean openComments) {
        return new Intent(context, CommunityPostDetailsActivity.class)
                .putExtra(EXTRA_POST_ID, postId)
                .putExtra(EXTRA_OPEN_COMMENTS, openComments);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CommunityWindow.enableEdgeToEdge(this);
        setContentView(R.layout.activity_community_post_details);
        root = findViewById(R.id.post_details_root);
        CommunityWindow.applyInsets(root, true);
        commentInput = findViewById(R.id.post_details_comment_input);
        repository = new CommunityRepository(this);
        postId = getIntent().getLongExtra(EXTRA_POST_ID, -1);
        focusComments = state == null && getIntent().getBooleanExtra(EXTRA_OPEN_COMMENTS, false);
        requestedCommentId = getIntent().getLongExtra(EXTRA_COMMENT_ID, -1);

        if (state != null) {
            newestFirst = state.getBoolean(STATE_NEWEST_FIRST, true);
        }

        list = findViewById(R.id.post_details_list);
        layout = new LinearLayoutManager(this);
        list.setLayoutManager(layout);
        send = findViewById(R.id.post_details_send);
        send.setEnabled(false);
        send.setOnClickListener(view -> submitComment());
        findViewById(R.id.post_details_back).setOnClickListener(view -> finish());

    }

    @Override
    protected void onResume() {
        super.onResume();
        long userId = Session.getCurrentUserId(this);
        AnimoMapDatabase.runInBackground(() -> loadPost(userId, null));
    }

    // Called on the database executor so the refresh follows the write in order.
    private void loadPost(long userId, Runnable afterLoad) {
        try {
            CommunityPost loaded = repository.loadPost(postId, userId);
            List<CommunityComment> comments = loaded == null ? Collections.emptyList()
                    : repository.loadComments(postId);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()
                        || Session.getCurrentUserId(this) != userId) return;
                if (loaded == null) {
                    showUnavailable(R.string.community_details_missing);
                    return;
                }
                post = loaded;
                savedComments = comments;
                if (adapter == null) {
                    adapter = new CommunityPostDetailsAdapter(UserProfile.load(this),
                            this::showSortMenu, this::showPostMenu, view -> toggleVote(), this::showCommentMenu);
                    list.setAdapter(adapter);
                }
                refreshComments();
                if (afterLoad != null) afterLoad.run();
                send.setEnabled(!saving && userId != Session.NO_USER);
                if (focusComments) {
                    focusComments = false;
                    layout.scrollToPositionWithOffset(adapter.positionForComment(requestedCommentId), 0);
                }
            });
        } catch (RuntimeException e) {
            Log.e("CommunityDetails", "Could not load the post", e);
            runOnUiThread(() -> showUnavailable(R.string.community_load_failed));
        }
    }

    private void showUnavailable(int message) {
        if (isFinishing() || isDestroyed()) return;
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(STATE_NEWEST_FIRST, newestFirst);
    }

    private void refreshComments() {
        List<CommunityComment> comments = new ArrayList<>(savedComments);
        if (!newestFirst && comments.size() > 1) Collections.reverse(comments);
        adapter.showContent(post, comments, newestFirst);
    }

    private void showSortMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(R.string.community_filter_recent)
                .setCheckable(true).setChecked(newestFirst)
                .setOnMenuItemClickListener(item -> {
                    selectSort(true);
                    return true;
                });
        menu.getMenu().add(R.string.community_comments_oldest)
                .setCheckable(true).setChecked(!newestFirst)
                .setOnMenuItemClickListener(item -> {
                    selectSort(false);
                    return true;
                });
        menu.getMenu().setGroupCheckable(Menu.NONE, true, true);
        menu.show();
    }

    private void selectSort(boolean sortNewestFirst) {
        if (newestFirst == sortNewestFirst) return;
        newestFirst = sortNewestFirst;
        refreshComments();
        scrollToComments();
    }

    private void submitComment() {
        String body = CommunityDraft.trim(commentInput.getText().toString());
        if (CommunityRepository.isBlankComment(body)) {
            commentInput.requestFocus();
            commentInput.setError(getString(R.string.community_comment_required));
            return;
        }

        long userId = Session.getCurrentUserId(this);
        saveAction(userId, () -> repository.addComment(postId, userId, body),
                R.string.community_comment_failed, () -> {
                    if (body.equals(CommunityDraft.trim(commentInput.getText().toString()))) {
                        commentInput.setText("");
                        commentInput.setError(null);
                        getSystemService(InputMethodManager.class)
                                .hideSoftInputFromWindow(commentInput.getWindowToken(), 0);
                        root.requestFocus();
                    }
                    if (newestFirst) scrollToComments();
                    else layout.scrollToPositionWithOffset(adapter.getItemCount() - 1, 0);
                });
    }

    private void toggleVote() {
        long userId = Session.getCurrentUserId(this);
        saveAction(userId, () -> repository.toggleVote(postId, userId),
                R.string.community_vote_failed, null);
    }

    private void saveAction(long userId, BooleanSupplier action, int error, Runnable onSuccess) {
        if (post == null || saving || userId == Session.NO_USER) return;
        saving = true;
        send.setEnabled(false);
        AnimoMapDatabase.runInBackground(() -> {
            boolean saved = false;
            try {
                saved = action.getAsBoolean();
            } catch (RuntimeException e) {
                Log.e("CommunityDetails", "Could not save a post action", e);
            }
            boolean success = saved;
            loadPost(userId, () -> {
                saving = false;
                if (!success) showMessage(error);
                else if (onSuccess != null) onSuccess.run();
            });
        });
    }

    private void scrollToComments() {
        layout.scrollToPositionWithOffset(CommunityPostDetailsAdapter.COMMENTS_POSITION, 0);
    }

    private void showPostMenu(View anchor) {
        if (post == null) return;
        if (post.getAuthorId() == Session.getCurrentUserId(this)) {
            ContributionActions.showDeleteMenu(anchor, R.string.profile_delete_post, () ->
                    ContributionActions.confirmDeletePost(this, postId, deleted -> {
                        if (deleted) showUnavailable(R.string.profile_post_deleted);
                        else showMessage(R.string.profile_post_delete_failed);
                    }));
            return;
        }
        CommunityReportDialog.showMenu(this, anchor, postId, (message, unavailable) -> {
            if (unavailable) showUnavailable(message);
            else showMessage(message);
        });
    }

    private void showCommentMenu(View anchor, CommunityComment comment) {
        if (comment.authorId != Session.getCurrentUserId(this)) return;
        ContributionActions.showDeleteMenu(anchor, R.string.contribution_delete_comment, () ->
                ContributionActions.confirmDeleteComment(this, comment.id, deleted -> {
                    long userId = Session.getCurrentUserId(this);
                    AnimoMapDatabase.runInBackground(() -> loadPost(userId, () ->
                            showMessage(deleted ? R.string.contribution_comment_deleted
                                    : R.string.contribution_comment_delete_failed)));
                }));
    }

    private void showMessage(int message) {
        Snackbar.make(root, message, Snackbar.LENGTH_SHORT)
                .setAnchorView(R.id.post_details_composer).show();
    }
}
