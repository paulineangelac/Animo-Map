package com.itismob.s02.group5.animomap.ui.community;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.lifecycle.Lifecycle;

import com.itismob.s02.group5.animomap.MainActivity;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.ReviewsTable;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.data.UsersTable;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository;
import com.itismob.s02.group5.animomap.ui.profile.ContributionsRepository;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.hamcrest.Matcher;

import java.util.Collections;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.hasErrorText;
import static androidx.test.espresso.matcher.ViewMatchers.hasSibling;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.CoreMatchers.allOf;
import static org.hamcrest.CoreMatchers.not;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class CommunityPostDetailsTest {
    @Test
    public void authorCanCancelOrDeleteTheirPostFromProfile() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        CommunityRepository repository = new CommunityRepository(CommunityTestSupport.context);
        String body = "Delete from Profile. " + System.currentTimeMillis();
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.ALEX, CommunityPostType.GENERAL_DISCUSSION, "", body,
                null, Collections.emptyList()));
        Matcher<View> ownPost = isDescendantOfA(withId(R.id.rvMyPosts));
        Matcher<View> more = allOf(withId(R.id.my_post_more), ownPost, hasSibling(withText(body)));

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), isDisplayed())).check(matches(isDisplayed()));

            onView(withId(R.id.navigation_profile)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), ownPost)).perform(scrollTo(), click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_description)).check(matches(withText(body)));
            onView(withId(R.id.post_details_back)).perform(click());
            CommunityTestSupport.awaitDatabase();

            onView(more).perform(scrollTo(), click());
            onView(withText(R.string.profile_delete_post)).perform(click());
            onView(withText(R.string.profile_delete_post_title)).check(matches(isDisplayed()));
            onView(withId(android.R.id.button2)).perform(click());
            onView(allOf(withText(body), ownPost)).check(matches(isDisplayed()));

            onView(more).perform(click());
            onView(withText(R.string.profile_delete_post)).perform(click());
            onView(withId(android.R.id.button1)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), ownPost)).check(doesNotExist());

            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), isDisplayed())).check(doesNotExist());
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void authorCanDeleteFromPostDetailsAndItDisappearsFromProfile() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        CommunityRepository repository = new CommunityRepository(CommunityTestSupport.context);
        String body = "Delete in details. " + System.currentTimeMillis();
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.ALEX, CommunityPostType.GENERAL_DISCUSSION, "", body,
                null, Collections.emptyList()));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withText(body)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_more)).perform(click());
            onView(withText(R.string.profile_delete_post)).perform(click());
            onView(withId(android.R.id.button1)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), isDisplayed())).check(doesNotExist());
            onView(withId(R.id.navigation_profile)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withText(body), isDescendantOfA(withId(R.id.rvMyPosts)))).check(doesNotExist());
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void myCommentsOpenTheExactCommentAndDeleteFromEitherScreen() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        Context context = CommunityTestSupport.context;
        CommunityRepository repository = new CommunityRepository(context);
        String postBody = "Comment navigation fixture. " + System.currentTimeMillis();
        String fromDetails = "Delete this comment in Post Details.";
        String fromProfile = "Delete this comment from Profile.";
        String otherComment = "Another student's comment.";
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.MIKA, CommunityPostType.GENERAL_DISCUSSION, "", postBody,
                null, Collections.emptyList()));
        try {
            CommunityTestSupport.onDatabase(() -> {
                assertTrue(repository.addComment(postId, CommunityTestSupport.ALEX, fromDetails));
                for (int i = 0; i < 8; i++) {
                    assertTrue(repository.addComment(postId, CommunityTestSupport.MIKA, "Newer comment " + i));
                }
                assertTrue(repository.addComment(postId, CommunityTestSupport.ALEX, fromProfile));
                assertTrue(repository.addComment(postId, CommunityTestSupport.MIKA, otherComment));
                long otherId = repository.loadComments(postId).get(0).id;
                assertFalse(new ContributionsRepository(context).deleteOwnComment(otherId, CommunityTestSupport.ALEX));
                return null;
            });
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                onView(withId(R.id.navigation_profile)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.my_comment_body), withText(fromDetails))).perform(scrollTo(), click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.comment_text), withText(fromDetails))).check(matches(isDisplayed()));
                onView(commentMenu(R.id.details_comment_more, fromDetails)).perform(click());
                onView(withText(R.string.contribution_delete_comment)).perform(click());
                onView(withId(android.R.id.button2)).perform(click());
                onView(allOf(withId(R.id.comment_text), withText(fromDetails))).check(matches(isDisplayed()));
                onView(commentMenu(R.id.details_comment_more, fromDetails)).perform(click());
                onView(withText(R.string.contribution_delete_comment)).perform(click());
                onView(withId(android.R.id.button1)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.comment_text), withText(fromDetails))).check(doesNotExist());
                onView(withId(R.id.post_details_back)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.my_comment_body), withText(fromDetails))).check(doesNotExist());

                onView(commentMenu(R.id.my_comment_more, fromProfile)).perform(scrollTo(), click());
                onView(withText(R.string.contribution_delete_comment)).perform(click());
                onView(withId(android.R.id.button1)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.my_comment_body), withText(fromProfile))).check(doesNotExist());

                onView(withId(R.id.navigation_community)).perform(click());
                CommunityTestSupport.awaitDatabase();
                Matcher<View> inPost = isDescendantOfA(allOf(
                        withId(R.id.community_post_card), hasDescendant(withText(postBody))));
                onView(allOf(withId(R.id.community_comments_button), inPost)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.comment_text), withText(otherComment))).check(matches(isDisplayed()));
                onView(commentMenu(R.id.details_comment_more, otherComment)).check(matches(not(isDisplayed())));
                assertFalse(CommunityTestSupport.onDatabase(() -> repository.loadComments(postId).stream()
                        .anyMatch(comment -> fromProfile.equals(comment.text) || fromDetails.equals(comment.text))));
            }
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    private static Matcher<View> commentMenu(int id, String body) {
        return allOf(withId(id), hasSibling(hasDescendant(withText(body))));
    }

    @Test
    public void writtenReviewOpensItsPlaceAndRatingOnlyDoesNotAppear() throws Exception {
        Context context = CommunityTestSupport.context;
        long now = System.currentTimeMillis();
        long userId = CommunityTestSupport.onDatabase(() -> {
            ContentValues account = new ContentValues();
            account.put(UsersTable.COLUMN_EMAIL, "review" + now + "@dlsu.edu.ph");
            account.put(UsersTable.COLUMN_USERNAME, "review" + now);
            account.put(UsersTable.COLUMN_FULL_NAME, "Review navigation test");
            account.put(UsersTable.COLUMN_PASSWORD_HASH, "test");
            account.put(UsersTable.COLUMN_PASSWORD_SALT, "test");
            account.put(UsersTable.COLUMN_CREATED_AT, now);
            return AnimoMapDatabase.getInstance(context).getWritableDatabase()
                    .insertOrThrow(UsersTable.TABLE_NAME, null, account);
        });
        String body = "My written review of Henry Sy.";
        try {
            CommunityTestSupport.signIn(userId);
            CommunityTestSupport.onDatabase(() -> {
                PlaceReviewRepository reviews = new PlaceReviewRepository(context);
                reviews.saveRating(userId, "henry_sy", 5);
                reviews.saveReview(userId, "henry_sy", body);
                reviews.saveRating(userId, "gokongwei", 4);
                ContentValues old = new ContentValues();
                old.put(ReviewsTable.COLUMN_CREATED_AT, now - 60L * 24 * 60 * 60 * 1000);
                old.putNull(ReviewsTable.COLUMN_UPDATED_AT);
                AnimoMapDatabase.getInstance(context).getWritableDatabase().update(ReviewsTable.TABLE_NAME, old,
                        ReviewsTable.COLUMN_USER_ID + " = ? AND " + ReviewsTable.COLUMN_PLACE_ID + " = ?",
                        new String[]{String.valueOf(userId), "henry_sy"});
                return null;
            });
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                onView(withId(R.id.navigation_profile)).perform(click());
                CommunityTestSupport.awaitDatabase();
                onView(allOf(withId(R.id.tvReviewPlace), withText("Gokongwei Hall"))).check(doesNotExist());
                onView(allOf(withId(R.id.tvReviewComment), withText(body))).perform(scrollTo(), click());
                CommunityTestSupport.awaitDatabase();
                onView(withId(R.id.tv_map_place_name)).check(matches(withText("Henry Sy Sr. Hall")));
                onView(allOf(withId(R.id.tv_review_comment), withText(body))).check(matches(isDisplayed()));
            }
        } finally {
            CommunityTestSupport.onDatabase(() -> AnimoMapDatabase.getInstance(context).getWritableDatabase()
                    .delete(UsersTable.TABLE_NAME, UsersTable.COLUMN_ID + " = ?",
                            new String[]{String.valueOf(userId)}));
        }
    }

    @Test
    public void feedOpensDetailsAndShowsUpdatedCountAfterComment() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        String body = "Post details test without attachments. " + System.currentTimeMillis();
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long authorId = Session.getCurrentUserId(context);
        CommunityTestSupport.onDatabase(() -> new CommunityRepository(context).createPost(authorId,
                CommunityPostType.GENERAL_DISCUSSION, "", body, null, Collections.emptyList()));
        Matcher<View> inPost = isDescendantOfA(allOf(
                withId(R.id.community_post_card), hasDescendant(withText(body))));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.navigation_community)).perform(click());
            onView(withId(R.id.community_filter)).perform(click());
            onView(withText(R.string.community_filter_all)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withId(R.id.community_upvote_button), inPost)).perform(click());

            onView(withText(body)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_description)).check(matches(withText(body)));
            onView(withId(R.id.details_vote_count)).check(matches(withText(
                    context.getResources().getQuantityString(R.plurals.community_upvote_total, 1, 1))));
            onView(withId(R.id.details_location_label)).check(matches(not(isDisplayed())));
            onView(withId(R.id.community_post_photo_area)).check(matches(not(isDisplayed())));
            onView(withId(R.id.details_vote_count)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_vote_count)).check(matches(withText(
                    context.getResources().getQuantityString(R.plurals.community_upvote_total, 0, 0))));
            onView(withId(R.id.details_vote_count)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_vote_count)).check(matches(isSelected()));
            onView(withId(R.id.post_details_back)).perform(click());

            onView(allOf(withId(R.id.community_comments_button), inPost)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withText(R.string.community_no_comments)).check(matches(isDisplayed()));
            onView(withId(R.id.post_details_comment_input)).perform(replaceText(" \u00a0  "));
            onView(withId(R.id.post_details_send)).perform(click());
            onView(withId(R.id.post_details_comment_input)).check(matches(
                    hasErrorText(context.getString(R.string.community_comment_required))));

            onView(withId(R.id.post_details_comment_input))
                    .perform(click(), replaceText("See you at the library."));
            onView(withId(R.id.post_details_send)).check(matches(isDisplayed())).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withText("See you at the library.")).check(matches(isDisplayed()));
            onView(withId(R.id.details_comments_heading)).check(matches(
                    withText(context.getString(R.string.community_comments_heading, 1))));
            onView(withId(R.id.post_details_back)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.community_filter)).check(matches(withText(R.string.community_filter_all)));
            onView(allOf(withId(R.id.community_comments_button), inPost)).check(matches(withText(
                    context.getResources().getQuantityString(R.plurals.community_comments_count, 1, 1))));
        }
    }

    @Test
    public void reportMenuSubmitsOnceAndDoesNotPublishACancelledReport() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        Context context = CommunityTestSupport.context;
        CommunityRepository repository = new CommunityRepository(context);
        String body = "Post to report. " + System.currentTimeMillis();
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.MIKA, CommunityPostType.GENERAL_DISCUSSION, "", body,
                null, Collections.emptyList()));
        String longContext = String.join("", Collections.nCopies(320, "a"));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            Matcher<View> inPost = isDescendantOfA(allOf(
                    withId(R.id.community_post_card), hasDescendant(withText(body))));
            onView(allOf(withId(R.id.community_post_more), inPost)).perform(click());
            onView(withText(R.string.community_report_post)).perform(click());
            onView(withText(R.string.community_report_prompt)).check(matches(isDisplayed()));
            onView(withText(R.string.community_report_submit)).check(matches(not(isEnabled())));
            onView(withText(android.R.string.cancel)).perform(click());

            onView(withText(body)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_more)).perform(click());
            onView(withText(R.string.profile_delete_post)).check(doesNotExist());
            onView(withText(R.string.community_report_post)).perform(click());
            onView(withText(R.string.community_report_false_info)).perform(scrollTo(), click());
            onView(withId(R.id.report_extra)).perform(scrollTo(), replaceText(longContext));
            onView(withId(R.id.report_extra)).check(matches(withText(longContext.substring(0, 300))));
            onView(withText(R.string.community_report_submit)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withText(R.string.community_report_submitted)).check(matches(isDisplayed()));
            onView(withId(R.id.details_post_more)).perform(click());
            onView(withText(R.string.community_report_post)).perform(click());
            onView(withText(R.string.community_report_safety)).perform(scrollTo(), click());
            onView(withText(R.string.community_report_submit)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withText(R.string.community_report_duplicate)).check(matches(isDisplayed()));
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void bookmarkAppearsInCommunityAndInMyContributionsAndOpensThePost() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        Context context = CommunityTestSupport.context;
        CommunityRepository repository = new CommunityRepository(context);
        String body = "Saved from Community. " + System.currentTimeMillis();
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.MIKA, CommunityPostType.GENERAL_DISCUSSION, "", body,
                null, Collections.emptyList()));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            Matcher<View> inPost = isDescendantOfA(allOf(
                    withId(R.id.community_post_card), hasDescendant(withText(body))));
            onView(allOf(withId(R.id.community_save_button), inPost)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.community_filter)).perform(click());
            onView(withText(R.string.community_saved_posts)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(allOf(withId(R.id.community_save_button), inPost)).check(matches(isSelected()));
            onView(withId(R.id.navigation_profile)).perform(click());
            CommunityTestSupport.awaitDatabase();
            Matcher<View> savedCard = allOf(withText(body), isDescendantOfA(withId(R.id.rvSavedPosts)));
            onView(savedCard).perform(scrollTo(), click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_description)).check(matches(withText(body)));
            onView(withId(R.id.post_details_back)).perform(click());
            onView(withId(R.id.navigation_community)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.community_filter)).check(matches(withText(R.string.community_saved_posts)));
            onView(allOf(withId(R.id.community_save_button), inPost))
                    .check(matches(isSelected())).perform(click());
            CommunityTestSupport.awaitDatabase();
            assertFalse(CommunityTestSupport.onDatabase(() ->
                    repository.loadPost(postId, CommunityTestSupport.ALEX)).isSaved());
            onView(allOf(withText(body), inPost, isDisplayed())).check(doesNotExist());
            onView(withId(R.id.navigation_profile)).perform(click());
            CommunityTestSupport.awaitDatabase();
            onView(savedCard).check(doesNotExist());
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void returningToDetailsReloadsTheSavedPost() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        Context context = CommunityTestSupport.context;
        CommunityRepository repository = new CommunityRepository(context);
        long postId = CommunityTestSupport.onDatabase(() -> repository.createPost(
                CommunityTestSupport.MIKA, CommunityPostType.GENERAL_DISCUSSION, "",
                "Before editing", null, Collections.emptyList()));
        try (ActivityScenario<CommunityPostDetailsActivity> scenario = ActivityScenario.launch(
                CommunityPostDetailsActivity.intent(context, postId, false))) {
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_description)).check(matches(withText("Before editing")));
            scenario.moveToState(Lifecycle.State.STARTED);
            CommunityTestSupport.onDatabase(() -> {
                ContentValues changes = new ContentValues();
                changes.put(PostsTable.COLUMN_DESCRIPTION, "After editing");
                return AnimoMapDatabase.getInstance(context).getWritableDatabase()
                        .update(PostsTable.TABLE_NAME, changes, PostsTable.COLUMN_ID + " = ?",
                                new String[]{String.valueOf(postId)});
            });
            scenario.moveToState(Lifecycle.State.RESUMED);
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_post_description)).check(matches(withText("After editing")));
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void commentsEntryKeepsSortAndDraftThroughRecreation() throws Exception {
        CommunityTestSupport.signIn(CommunityTestSupport.ALEX);
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long postId = 5;  // The seeded Learning Commons post has comments.
        Intent intent = new Intent(context, CommunityPostDetailsActivity.class)
                .putExtra(CommunityPostDetailsActivity.EXTRA_POST_ID, postId)
                .putExtra(CommunityPostDetailsActivity.EXTRA_OPEN_COMMENTS, true);
        try (ActivityScenario<CommunityPostDetailsActivity> scenario = ActivityScenario.launch(intent)) {
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.details_comments_sort))
                    .check(matches(withText(R.string.community_filter_recent))).perform(click());
            onView(withText(R.string.community_comments_oldest)).perform(click());
            onView(withId(R.id.details_comments_sort))
                    .check(matches(withText(R.string.community_comments_oldest)));
            onView(withId(R.id.post_details_comment_input)).perform(replaceText("An unfinished reply."));
            scenario.recreate();
            CommunityTestSupport.awaitDatabase();
            onView(withId(R.id.post_details_comment_input))
                    .check(matches(withText("An unfinished reply.")));
            onView(withId(R.id.details_comments_sort))
                    .check(matches(withText(R.string.community_comments_oldest)));
        }
    }
}
