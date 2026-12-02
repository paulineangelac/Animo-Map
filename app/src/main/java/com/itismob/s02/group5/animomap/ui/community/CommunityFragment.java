package com.itismob.s02.group5.animomap.ui.community;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;

import java.util.List;

public class CommunityFragment extends Fragment {
    private static final String STATE_FILTER = "filter";
    private CommunityRepository.Filter selectedCategory = CommunityRepository.Filter.RECENT;
    private CommunityRepository repository;
    private int feedRequest;
    private long pendingPostId = -1;
    private CommunityFeedAdapter adapter;
    private RecyclerView recyclerView;
    private TextView emptyState;
    private TextView filterControl;
    private Menu filterOptions;
    private View reviewNotice;

    private final ActivityResultLauncher<Intent> composer =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != Activity.RESULT_OK || data == null) return;
                pendingPostId = data.getLongExtra(CreateCommunityPostActivity.EXTRA_POST_ID, -1);
                if (selectedCategory == CommunityRepository.Filter.SAVED
                        || (selectedCategory == CommunityRepository.Filter.POI_CANDIDATES
                        && !data.getBooleanExtra(CreateCommunityPostActivity.EXTRA_IS_RECOMMENDATION, false))) {
                    selectedCategory = CommunityRepository.Filter.RECENT;
                }
                if (getView() != null) showSelectedCategory();
                showMessage(R.string.community_post_published);
            });

    public CommunityFragment() {
        // Required empty public constructor
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_community, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState != null) {
            String filter = savedInstanceState.getString(STATE_FILTER);
            if (filter != null) selectedCategory = CommunityRepository.Filter.valueOf(filter);
        }
        repository = new CommunityRepository(requireContext());
        recyclerView = view.findViewById(R.id.community_recycler);
        emptyState = view.findViewById(R.id.community_empty_state);
        filterControl = view.findViewById(R.id.community_filter);
        reviewNotice = view.findViewById(R.id.community_review_notice);

        // Inflate the definitions here and keep the existing styled popup for display.
        PopupMenu menu = new PopupMenu(requireContext(), filterControl);
        menu.inflate(R.menu.community_feed_filters);
        filterOptions = menu.getMenu();

        adapter = new CommunityFeedAdapter(new CommunityFeedAdapter.Listener() {
            @Override
            public void onPostSelected(CommunityPost post) {
                openDetails(post, false);
            }

            @Override
            public void onCommentsSelected(CommunityPost post) {
                openDetails(post, true);
            }

            @Override
            public void onUpvoteToggled(CommunityPost post) {
                togglePostAction(post.getId(), false);
            }

            @Override
            public void onBookmarkToggled(CommunityPost post) {
                togglePostAction(post.getId(), true);
            }

            @Override
            public void onPostMenu(CommunityPost post, View anchor) {
                View currentView = getView();
                CommunityReportDialog.showMenu(requireActivity(), anchor, post.getId(),
                        (message, unavailable) -> {
                            if (getView() != currentView) return;
                            showMessage(message);
                            if (unavailable) showSelectedCategory();
                        });
            }

            @Override
            public void onPhotoSelected(CommunityPost post, int photoIndex) {
                CommunityPhotoViewerActivity.open(requireContext(), post, photoIndex);
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        recyclerView.setHasFixedSize(false);

        view.findViewById(R.id.community_create_post).setOnClickListener(
                v -> composer.launch(new Intent(requireContext(), CreateCommunityPostActivity.class)));
        filterControl.setOnClickListener(v -> showFilterMenu());

    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) showSelectedCategory();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isResumed() && getView() != null) showSelectedCategory();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(STATE_FILTER, selectedCategory.name());
    }

    private void openDetails(CommunityPost post, boolean openComments) {
        startActivity(CommunityPostDetailsActivity.intent(requireContext(), post.getId(), openComments));
    }

    private void togglePostAction(long postId, boolean bookmark) {
        Activity activity = requireActivity();
        View requestedView = getView();
        long userId = Session.getCurrentUserId(activity);
        AnimoMapDatabase.runInBackground(() -> {
            boolean updated;
            try {
                updated = bookmark ? repository.toggleBookmark(postId, userId)
                        : repository.toggleVote(postId, userId);
            } catch (RuntimeException e) {
                Log.e("CommunityFeed", "Could not update a post action", e);
                updated = false;
            }
            boolean success = updated;
            activity.runOnUiThread(() -> {
                if (getView() != requestedView || Session.getCurrentUserId(activity) != userId) return;
                if (!success) showMessage(bookmark
                        ? R.string.community_bookmark_failed : R.string.community_vote_failed);
                showSelectedCategory();
            });
        });
    }

    private void showSelectedCategory() {
        View requestedView = getView();
        if (requestedView == null) return;
        Activity activity = requireActivity();
        long userId = Session.getCurrentUserId(activity);
        CommunityRepository.Filter filter = selectedCategory;
        int request = ++feedRequest;
        MenuItem selectedOption = filterOptions.findItem(filter.menuItemId);
        selectedOption.setChecked(true);
        filterControl.setText(selectedOption.getTitle());
        reviewNotice.setVisibility(filter == CommunityRepository.Filter.POI_CANDIDATES
                ? View.VISIBLE : View.GONE);

        AnimoMapDatabase.runInBackground(() -> {
            try {
                List<CommunityPost> posts = repository.loadFeed(userId, filter);
                activity.runOnUiThread(() -> {
                    if (request == feedRequest && getView() == requestedView
                            && Session.getCurrentUserId(activity) == userId) showPosts(posts);
                });
            } catch (RuntimeException e) {
                Log.e("CommunityFeed", "Could not load posts", e);
                activity.runOnUiThread(() -> {
                    if (request == feedRequest && getView() == requestedView) {
                        showMessage(R.string.community_load_failed);
                    }
                });
            }
        });
    }

    private void showPosts(List<CommunityPost> posts) {
        adapter.updatePosts(posts);
        boolean isEmpty = posts.isEmpty();
        emptyState.setText(selectedCategory == CommunityRepository.Filter.SAVED
                ? R.string.community_saved_empty : R.string.community_empty_feed);
        emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        if (pendingPostId > 0) {
            for (int i = 0; i < posts.size(); i++) {
                if (posts.get(i).getId() == pendingPostId) {
                    recyclerView.scrollToPosition(i);
                    break;
                }
            }
            pendingPostId = -1;
        }
    }

    private void showFilterMenu() {
        LinearLayout menu = new LinearLayout(requireContext());
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(4), dp(4), dp(4), dp(4));
        menu.setBackgroundResource(R.drawable.bg_community_dropdown);
        PopupWindow popup = new PopupWindow(menu, dp(208), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(8));
        for (int i = 0; i < filterOptions.size(); i++) {
            MenuItem option = filterOptions.getItem(i);
            TextView row = (TextView) getLayoutInflater().inflate(
                    R.layout.item_community_filter_option, menu, false);
            boolean selected = option.isChecked();
            CharSequence title = option.getTitle();
            row.setText(selected
                    ? getString(R.string.community_filter_option_selected, title) : title);
            row.setTextColor(requireContext().getColor(selected ? R.color.accent_teal : R.color.text_primary));
            row.setContentDescription(selected
                    ? getString(R.string.community_filter_option_accessibility_selected, title) : title);
            row.setOnClickListener(v -> {
                selectFilter(option.getItemId());
                popup.dismiss();
            });
            menu.addView(row);
        }
        popup.showAsDropDown(filterControl, 0, dp(4));
    }

    private void selectFilter(int itemId) {
        for (CommunityRepository.Filter category : CommunityRepository.Filter.values()) {
            if (category.menuItemId == itemId) {
                selectedCategory = category;
                showSelectedCategory();
                return;
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showMessage(int messageResourceId) {
        View view = getView();
        if (view != null) {
            Snackbar.make(view, messageResourceId, Snackbar.LENGTH_SHORT).show();
        }
    }
}
