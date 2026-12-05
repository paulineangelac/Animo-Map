package com.itismob.s02.group5.animomap.ui.profile;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.snackbar.Snackbar;
import com.itismob.s02.group5.animomap.MainActivity;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.auth.LoginActivity;
import com.itismob.s02.group5.animomap.ui.community.CommunityPostDetailsActivity;
import com.itismob.s02.group5.animomap.ui.groups.GroupsDataSource;
import com.itismob.s02.group5.animomap.ui.moderation.ModerationRepository;
import com.itismob.s02.group5.animomap.ui.moderation.ModeratorActivity;
import com.itismob.s02.group5.animomap.ui.moderation.UserRole;

/** Profile screen: shows the student's profile, opens Edit Profile, and lets them log out. */
public class ProfileFragment extends Fragment {

    // Views
    private ShapeableImageView ivProfilePhoto;
    private TextView tvProfileInitials, tvProfileName, tvProfileUsername, tvProfileBio, tvProfileDetails;
    private TextView tvPostsHeading, tvReviewsHeading, tvCommentsHeading, commentsEmpty;
    private TextView tvModeratorSummary, savedPostsEmpty;
    private Button btnEditProfile, btnLogout, btnOpenModeratorTools;
    private RecyclerView rvMyPosts, rvMyReviews, rvMyComments, rvSavedPosts;
    private View cardModeratorTools;

    public ProfileFragment() {
        // Required empty public constructor
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Instantiate views
        ivProfilePhoto = view.findViewById(R.id.ivProfilePhoto);
        tvProfileInitials = view.findViewById(R.id.tvProfileInitials);
        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileUsername = view.findViewById(R.id.tvProfileUsername);
        tvProfileBio = view.findViewById(R.id.tvProfileBio);
        tvProfileDetails = view.findViewById(R.id.tvProfileDetails);
        btnEditProfile = view.findViewById(R.id.btnEditProfile);
        btnLogout = view.findViewById(R.id.btnLogout);
        tvPostsHeading = view.findViewById(R.id.tvPostsHeading);
        tvReviewsHeading = view.findViewById(R.id.tvReviewsHeading);
        tvCommentsHeading = view.findViewById(R.id.tvCommentsHeading);
        commentsEmpty = view.findViewById(R.id.myCommentsEmpty);
        rvMyPosts = view.findViewById(R.id.rvMyPosts);
        rvMyReviews = view.findViewById(R.id.rvMyReviews);
        rvMyComments = view.findViewById(R.id.rvMyComments);
        savedPostsEmpty = view.findViewById(R.id.savedPostsEmpty);
        rvSavedPosts = view.findViewById(R.id.rvSavedPosts);
        cardModeratorTools = view.findViewById(R.id.cardModeratorTools);
        tvModeratorSummary = view.findViewById(R.id.tvModeratorSummary);
        btnOpenModeratorTools = view.findViewById(R.id.btnOpenModeratorTools);

        rvMyPosts.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvMyReviews.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvMyComments.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSavedPosts.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Buttons
        btnEditProfile.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        btnLogout.setOnClickListener(v -> confirmLogout());
        btnOpenModeratorTools.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ModeratorActivity.class)));
    }

    /*
     * Runs every time Profile comes back into view, so edits, new posts, reviews,
     * and bookmarks show up. Everything is read from the database in the background.
     */
    @Override
    public void onResume() {
        super.onResume();
        loadProfileScreen();
    }

    // MainActivity hides and shows tabs instead of recreating them, so also reload when shown again
    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            loadProfileScreen();
        }
    }

    private void loadProfileScreen() {
        if (getView() == null) {
            return;
        }
        long userId = Session.getCurrentUserId(requireContext());
        boolean isModerator = UserRole.isModerator(requireContext());

        ProfileRepository profiles = new ProfileRepository(requireContext());
        ContributionsRepository contributions = new ContributionsRepository(requireContext());
        ModerationRepository moderation = new ModerationRepository(requireContext());

        AnimoMapDatabase.runInBackground(() -> {
            UserProfile profile = profiles.loadProfile(userId);
            List<MyPost> posts = contributions.loadMyPosts(userId);
            List<MyReview> reviews = contributions.loadMyReviews(userId);
            List<MyComment> comments = contributions.loadMyComments(userId);
            List<MyPost> saved = contributions.loadSavedPosts(userId);
            int pendingRecommendations = isModerator ? moderation.countPendingRecommendations() : 0;
            int openReports = isModerator ? moderation.countOpenReportedPosts() : 0;

            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                // The student logged out or switched accounts while this was loading
                if (getView() == null || !isAdded() || Session.getCurrentUserId(requireContext()) != userId) {
                    return;
                }
                if (profile != null) {
                    showProfile(profile);
                    // Keeps the Session's quick copy (used by other screens) in sync
                    Session.updateProfile(requireContext(), profile.getFullName(),
                            profile.getUsername(), profile.getPhotoUri());
                }
                showMyContributions(posts, reviews, comments, saved);
                showModeratorTools(isModerator, pendingRecommendations, openReports);
            });
        });
    }

    /*
     * MODERATOR TOOLS: only moderators see this card. It shows how many items still need review.
     */
    private void showModeratorTools(boolean isModerator, int pendingRecommendations, int openReports) {
        if (!isModerator) {
            cardModeratorTools.setVisibility(View.GONE);
            return;
        }
        tvModeratorSummary.setText(getString(R.string.moderator_card_summary,
                pendingRecommendations, openReports));
        cardModeratorTools.setVisibility(View.VISIBLE);
    }

    /*
     * SHOW PROFILE: fills the profile card with the saved details.
     */
    private void showProfile(UserProfile profile) {
        tvProfileName.setText(profile.getFullName());
        tvProfileUsername.setText(getString(R.string.profile_username_format, profile.getUsername()));

        // Hide the bio and school details when they're empty
        tvProfileBio.setText(profile.getBio());
        tvProfileBio.setVisibility(TextUtils.isEmpty(profile.getBio()) ? View.GONE : View.VISIBLE);
        String schoolDetails = profile.getSchoolDetails();
        tvProfileDetails.setText(schoolDetails);
        tvProfileDetails.setVisibility(TextUtils.isEmpty(schoolDetails) ? View.GONE : View.VISIBLE);

        // Show the photo if one was picked, otherwise the initials
        if (TextUtils.isEmpty(profile.getPhotoUri())) {
            ivProfilePhoto.setVisibility(View.GONE);
            tvProfileInitials.setVisibility(View.VISIBLE);
            tvProfileInitials.setText(profile.getInitials());
        } else {
            ivProfilePhoto.setImageURI(null); // forces a refresh when the photo changes
            ivProfilePhoto.setImageURI(Uri.parse(profile.getPhotoUri()));
            ivProfilePhoto.setVisibility(View.VISIBLE);
            tvProfileInitials.setVisibility(View.GONE);
        }
    }

    /*
     * MY CONTRIBUTIONS: the student's posts (with review status), place reviews, and saved posts.
     * Tapping a saved post opens it in Community.
     */
    private void showMyContributions(List<MyPost> posts, List<MyReview> reviews,
                                     List<MyComment> comments, List<MyPost> saved) {
        tvPostsHeading.setText(getString(R.string.profile_posts_count, posts.size()));
        rvMyPosts.setAdapter(new MyPostAdapter(posts,
                postId -> CommunityPostDetailsActivity.open(requireContext(), postId),
                this::confirmDeletePost));

        tvReviewsHeading.setText(getString(R.string.profile_reviews_count, reviews.size()));
        rvMyReviews.setAdapter(new MyReviewAdapter(reviews,
                placeId -> ((MainActivity) requireActivity()).openPlaceReview(placeId)));

        tvCommentsHeading.setText(getString(R.string.profile_comments_count, comments.size()));
        commentsEmpty.setVisibility(comments.isEmpty() ? View.VISIBLE : View.GONE);
        rvMyComments.setAdapter(new MyCommentAdapter(comments,
                comment -> CommunityPostDetailsActivity.openComment(requireContext(), comment.postId, comment.id),
                this::confirmDeleteComment));

        savedPostsEmpty.setVisibility(saved.isEmpty() ? View.VISIBLE : View.GONE);
        rvSavedPosts.setAdapter(new MyPostAdapter(saved,
                postId -> CommunityPostDetailsActivity.open(requireContext(), postId)));
    }

    private void confirmDeletePost(long postId) {
        View requestedView = requireView();
        ContributionActions.confirmDeletePost(requireActivity(), postId,
                deleted -> afterDelete(requestedView, deleted ? R.string.profile_post_deleted
                        : R.string.profile_post_delete_failed));
    }

    private void confirmDeleteComment(long commentId) {
        View requestedView = requireView();
        ContributionActions.confirmDeleteComment(requireActivity(), commentId,
                deleted -> afterDelete(requestedView, deleted ? R.string.contribution_comment_deleted
                        : R.string.contribution_comment_delete_failed));
    }

    private void afterDelete(View requestedView, int message) {
        if (getView() != requestedView) return;
        loadProfileScreen();
        Snackbar.make(requestedView, message, Snackbar.LENGTH_SHORT)
                .setAnchorView(R.id.bottom_navigation).show();
    }

    /*
     * LOG OUT: asks first, so a stray tap doesn't log the student out.
     */
    private void confirmLogout() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Log out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log out", (dialog, which) -> logOut())
                .setNegativeButton("Cancel", null)
                .show();
    }

    /*
     * Forgets who is logged in (their account and data stay in the database), turns location
     * sharing off, then opens the Login screen and clears every screen behind it,
     * so pressing Back after logging out can't return to the app.
     */
    private void logOut() {
        Session.logOut(requireContext());
        GroupsDataSource.setMySharing(GroupsDataSource.AUDIENCE_OFF, "");
        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
