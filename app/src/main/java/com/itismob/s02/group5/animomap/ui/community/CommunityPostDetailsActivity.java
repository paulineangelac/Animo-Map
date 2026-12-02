package com.itismob.s02.group5.animomap.ui.community;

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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.profile.UserProfile;

import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

public class CommunityPostDetailsActivity extends AppCompatActivity {
    static final String EXTRA_POST_ID = "community.details.post_id";
    static final String EXTRA_OPEN_COMMENTS = "community.details.open_comments";
    private static final String STATE_NEWEST_FIRST = "newest_first";

    private CommunityPost post;
    private UserProfile profile;
    private View root;
    private EditText commentInput;
    private LinearLayoutManager layout;
    private CommunityPostDetailsAdapter adapter;
    private List<CommunityComment> savedComments = Collections.emptyList();
    private boolean newestFirst = true;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        CommunityWindow.enableEdgeToEdge(this);
        setContentView(R.layout.activity_community_post_details);
        root = findViewById(R.id.post_details_root);
        CommunityWindow.applyInsets(root, true);
        commentInput = findViewById(R.id.post_details_comment_input);
        profile = UserProfile.load(this);

        if (state != null) {
            newestFirst = state.getBoolean(STATE_NEWEST_FIRST, true);
        }

        RecyclerView list = findViewById(R.id.post_details_list);
        layout = new LinearLayoutManager(this);
        list.setLayoutManager(layout);
        View send = findViewById(R.id.post_details_send);
        send.setEnabled(false);
        send.setOnClickListener(view -> submitComment());
        findViewById(R.id.post_details_back).setOnClickListener(view -> finish());

        long postId = getIntent().getLongExtra(EXTRA_POST_ID, -1);
        long userId = Session.getCurrentUserId(this);
        CommunityRepository repository = new CommunityRepository(this);
        AnimoMapDatabase.runInBackground(() -> {
            try {
                CommunityPost loaded = repository.loadPost(postId, userId);
                List<CommunityComment> comments = loaded == null ? Collections.emptyList()
                        : repository.loadComments(postId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (loaded == null) {
                        showUnavailable(R.string.community_details_missing);
                        return;
                    }
                    post = loaded;
                    savedComments = comments;
                    adapter = new CommunityPostDetailsAdapter(post, profile,
                            this::showSortMenu, this::showPostMenu);
                    list.setAdapter(adapter);
                    refreshComments();
                    send.setEnabled(userId != Session.NO_USER);
                    // RecyclerView restores the previous position after recreation.
                    if (state == null && getIntent().getBooleanExtra(EXTRA_OPEN_COMMENTS, false)) {
                        scrollToComments();
                    }
                });
            } catch (RuntimeException e) {
                Log.e("CommunityDetails", "Could not load the post", e);
                runOnUiThread(() -> showUnavailable(R.string.community_load_failed));
            }
        });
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
        List<CommunityComment> comments = new ArrayList<>(SessionComments.get(post.getId()));
        comments.addAll(savedComments);
        if (!newestFirst && comments.size() > 1) Collections.reverse(comments);
        adapter.showComments(comments, newestFirst);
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
        if (body.isEmpty()) {
            commentInput.requestFocus();
            commentInput.setError(getString(R.string.community_comment_required));
            return;
        }

        SessionComments.add(post.getId(), new CommunityComment(profile.getUserId(),
                profile.getFullName(), profile.getUsername(), profile.getPhotoUri(), body,
                System.currentTimeMillis()));
        commentInput.setText("");
        commentInput.setError(null);
        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(commentInput.getWindowToken(), 0);
        root.requestFocus();
        refreshComments();
        if (newestFirst) {
            scrollToComments();
        } else {
            layout.scrollToPositionWithOffset(adapter.getItemCount() - 1, 0);
        }
    }

    private void scrollToComments() {
        layout.scrollToPositionWithOffset(CommunityPostDetailsAdapter.COMMENTS_POSITION, 0);
    }

    private void showPostMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(R.string.community_report_post).setOnMenuItemClickListener(item -> {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.community_report_post)
                    .setMessage(R.string.community_report_confirmation)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.community_report_confirm, (dialog, which) ->
                            Snackbar.make(root, R.string.community_report_acknowledgement,
                                            Snackbar.LENGTH_SHORT)
                                    .setAnchorView(R.id.post_details_composer)
                                    .show())
                    .show();
            return true;
        });
        menu.show();
    }
}
