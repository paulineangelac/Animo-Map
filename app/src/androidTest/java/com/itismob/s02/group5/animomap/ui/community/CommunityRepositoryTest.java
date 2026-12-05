package com.itismob.s02.group5.animomap.ui.community;

import android.database.DatabaseUtils;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PlacesTable;
import com.itismob.s02.group5.animomap.data.PostPhotosTable;
import com.itismob.s02.group5.animomap.data.PostsTable;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;
import com.itismob.s02.group5.animomap.ui.moderation.ModerationRepository;
import com.itismob.s02.group5.animomap.ui.moderation.ReportedPost;
import com.itismob.s02.group5.animomap.ui.profile.ContributionsRepository;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.context;
import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.ALEX;
import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.MIKA;
import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.MODERATOR;
import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.onDatabase;
import static com.itismob.s02.group5.animomap.ui.community.CommunityTestSupport.signIn;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class CommunityRepositoryTest {

    /** Run "write", force-stop the app, then run "read" with the same restartRun argument. */
    @Test
    public void survivesAnAppProcessRestart() throws Exception {
        String phase = InstrumentationRegistry.getArguments().getString("restartPhase");
        String run = InstrumentationRegistry.getArguments().getString("restartRun");
        assumeTrue(run != null && ("write".equals(phase) || "read".equals(phase)));
        String alexBody = "Community restart " + run + " from Alex.";
        String mikaBody = "Community restart " + run + " from Mika.";
        CommunityRepository repository = new CommunityRepository(context);

        if ("write".equals(phase)) {
            signIn(ALEX);
            long alex = Session.getCurrentUserId(context);
            long alexPost = onDatabase(() -> {
                MapPlace place = repository.loadPlaces().stream()
                        .filter(item -> "henry_sy".equals(item.getId()))
                        .findFirst().orElseThrow(AssertionError::new);
                long postId = repository.createPost(alex, CommunityPostType.CAMPUS_UPDATES,
                        "", alexBody, PostLocation.fromPlace(place), Collections.emptyList());
                assertFalse(repository.addComment(postId, alex, " \u00a0\n"));
                assertTrue(repository.addComment(postId, alex, "A comment from Alex."));
                return postId;
            });
            signIn(MIKA);
            long mika = Session.getCurrentUserId(context);
            onDatabase(() -> {
                repository.createPost(mika, CommunityPostType.POI_RECOMMENDATION, "Restart test pin",
                        mikaBody, PostLocation.pin(context, 14.56432, 120.99320),
                        Arrays.asList(photo(Color.GREEN), photo(Color.BLUE)));
                assertTrue(repository.toggleVote(alexPost, mika));
                assertTrue(repository.toggleBookmark(alexPost, mika));
                assertTrue(repository.addComment(alexPost, mika, "A reply from Mika."));
                return null;
            });
            return;
        }

        long viewer = Session.getCurrentUserId(context);
        assertEquals(MIKA, viewer);
        List<CommunityPost> posts = onDatabase(() -> repository.loadFeed(viewer,
                CommunityRepository.Filter.RECENT));
        CommunityPost alexPost = findByBody(posts, alexBody);
        CommunityPost mikaPost = findByBody(posts, mikaBody);
        try {
            assertEquals(ALEX, alexPost.getAuthorId());
            assertEquals("henry_sy", alexPost.getLocation().placeId);
            assertEquals(MIKA, mikaPost.getAuthorId());
            assertTrue(alexPost.isUpvoted());
            assertEquals(1, alexPost.getUpvoteCount());
            assertTrue(alexPost.isSaved());
            assertEquals(2, alexPost.getCommentCount());
            List<CommunityComment> comments = onDatabase(() -> repository.loadComments(alexPost.getId()));
            assertEquals(2, comments.size());
            assertEquals(MIKA, comments.get(0).authorId);
            assertEquals(ALEX, comments.get(1).authorId);
            ContributionsRepository contributions = new ContributionsRepository(context);
            assertTrue(onDatabase(() -> contributions.loadSavedPosts(MIKA)).stream()
                    .anyMatch(post -> post.getId() == alexPost.getId()));
            signIn(ALEX);
            long otherViewer = Session.getCurrentUserId(context);
            assertFalse(onDatabase(() -> repository.loadFeed(otherViewer, CommunityRepository.Filter.SAVED))
                    .stream().anyMatch(post -> post.getId() == alexPost.getId()));
            assertFalse(onDatabase(() -> contributions.loadSavedPosts(otherViewer)).stream()
                    .anyMatch(post -> post.getId() == alexPost.getId()));
            CommunityPost details = onDatabase(() -> repository.loadPost(mikaPost.getId(), viewer));
            assertEquals("Restart test pin", details.getLocation().name);
            assertEquals(2, details.getPhotos().size());
            assertPhotoColor(details.getPhotos().get(0), Color.GREEN);
            assertPhotoColor(details.getPhotos().get(1), Color.BLUE);
        } finally {
            deletePost(alexPost.getId());
            deletePost(mikaPost.getId());
        }
    }

    @Test
    public void duplicateReportsAreScopedToTheReporterAndReachTheExistingQueue() throws Exception {
        CommunityRepository repository = new CommunityRepository(context);
        ModerationRepository moderation = new ModerationRepository(context);
        long postId = onDatabase(() -> repository.createPost(MIKA, CommunityPostType.GENERAL_DISCUSSION,
                "", "Student reports test", null, Collections.emptyList()));
        try {
            signIn(ALEX);
            long firstReporter = Session.getCurrentUserId(context);
            assertEquals(ModerationRepository.ReportResult.SUBMITTED,
                    onDatabase(() -> moderation.submitReport(postId, firstReporter, "False/outdated info")));
            assertEquals(ModerationRepository.ReportResult.ALREADY_REPORTED,
                    onDatabase(() -> moderation.submitReport(postId, firstReporter, "Wrong location/off topic")));

            signIn(MIKA);
            long secondReporter = Session.getCurrentUserId(context);
            assertEquals(ModerationRepository.ReportResult.SUBMITTED,
                    onDatabase(() -> moderation.submitReport(postId, secondReporter, "Unauthorized promotion")));
            ReportedPost queued = onDatabase(moderation::loadReportQueue).stream()
                    .filter(item -> item.getPostId() == postId)
                    .findFirst().orElseThrow(AssertionError::new);
            assertEquals(2, queued.getReportCount());
            assertTrue(queued.getReasons().contains("False/outdated info"));
            assertTrue(queued.getReasons().contains("Unauthorized promotion"));
            assertTrue(queued.isOpen());
            assertNotNull(onDatabase(() -> repository.loadPost(postId, secondReporter)));
        } finally {
            deletePost(postId);
        }
    }

    @Test
    public void twoAccountsSeePostsPhotosAndTheirOwnVotesAfterReopeningDatabase() throws Exception {
        CommunityRepository repository = new CommunityRepository(context);
        signIn(ALEX);
        long alex = Session.getCurrentUserId(context);
        long first = onDatabase(() -> repository.createPost(alex, CommunityPostType.CAMPUS_UPDATES,
                "", "Alex's campus update.", null, Collections.emptyList()));

        signIn(MIKA);
        long mika = Session.getCurrentUserId(context);
        long second = onDatabase(() -> repository.createPost(mika, CommunityPostType.POI_RECOMMENDATION,
                "Shaded study nook", "Two tables and a bench.",
                PostLocation.pin(context, 14.56432, 120.99320),
                Arrays.asList(photo(Color.GREEN), photo(Color.BLUE))));
        try {
            onDatabase(() -> {
                assertTrue(repository.toggleVote(first, alex));
                assertTrue(repository.toggleVote(first, mika));
                assertTrue(repository.toggleVote(second, mika));
                AnimoMapDatabase.getInstance(context).close();

                CommunityRepository reopened = new CommunityRepository(context);
                CommunityPost firstPost = reopened.loadPost(first, mika);
                CommunityPost secondPost = reopened.loadPost(second, alex);
                assertEquals(alex, firstPost.getAuthorId());
                assertEquals(mika, secondPost.getAuthorId());
                assertEquals("Shaded study nook", secondPost.getTitle());
                assertEquals("Shaded study nook", secondPost.getLocation().name);
                assertNull(secondPost.getLocation().placeId);
                assertEquals(14.56432, secondPost.getLocation().latitude, 0);
                assertEquals(120.99320, secondPost.getLocation().longitude, 0);
                assertEquals(PostsTable.STATUS_PENDING, secondPost.getMapStatus());
                assertEquals(2, secondPost.getPhotos().size());
                assertPhotoColor(secondPost.getPhotos().get(0), Color.GREEN);
                assertPhotoColor(secondPost.getPhotos().get(1), Color.BLUE);

                assertTrue(firstPost.isUpvoted());
                assertFalse(secondPost.isUpvoted());
                assertEquals(2, firstPost.getUpvoteCount());
                List<CommunityPost> popular = reopened.loadFeed(alex, CommunityRepository.Filter.RECOMMENDED);
                assertTrue(indexOf(popular, first) < indexOf(popular, second));
                assertTrue(reopened.toggleVote(first, mika));
                assertFalse(reopened.loadPost(first, mika).isUpvoted());
                assertTrue(reopened.loadPost(first, alex).isUpvoted());
                popular = reopened.loadFeed(alex, CommunityRepository.Filter.RECOMMENDED);
                assertTrue(indexOf(popular, second) < indexOf(popular, first));
                return null;
            });
        } finally {
            deletePost(first);
            deletePost(second);
        }
    }

    @Test
    public void removedPostIsExcludedFromFeedAndLookup() throws Exception {
        signIn(ALEX);
        long student = Session.getCurrentUserId(context);
        CommunityRepository repository = new CommunityRepository(context);
        long post = onDatabase(() -> repository.createPost(student, CommunityPostType.CAMPUS_TIPS,
                "", "Moderation visibility fixture.", null, Collections.emptyList()));
        try {
            onDatabase(() -> {
                ModerationRepository moderation = new ModerationRepository(context);
                assertEquals(ModerationRepository.ReportResult.SUBMITTED,
                        moderation.submitReport(post, student, "Test report"));
                assertEquals(ModerationRepository.DecisionResult.DONE,
                        moderation.removePost(post, MODERATOR));
                assertNull(repository.loadPost(post, student));
                for (CommunityRepository.Filter filter : CommunityRepository.Filter.values()) {
                    for (CommunityPost item : repository.loadFeed(student, filter)) {
                        assertTrue(item.getId() != post);
                    }
                }
                assertFalse(repository.toggleVote(post, student));
                return null;
            });
        } finally {
            deletePost(post);
        }
    }

    @Test
    public void onlyAuthorCanDeleteAndExistingReportsStayReviewable() throws Exception {
        CommunityRepository community = new CommunityRepository(context);
        ContributionsRepository contributions = new ContributionsRepository(context);
        ModerationRepository moderation = new ModerationRepository(context);
        long postId = onDatabase(() -> community.createPost(ALEX, CommunityPostType.POI_RECOMMENDATION,
                "Owner deletion fixture", "A pending map recommendation.",
                PostLocation.pin(context, 14.5648, 120.9933), Collections.emptyList()));
        assertTrue(postId > 0);
        try {
            onDatabase(() -> {
                assertTrue(community.toggleBookmark(postId, MIKA));
                assertEquals(ModerationRepository.ReportResult.SUBMITTED,
                        moderation.submitReport(postId, MIKA, "Test report"));
                assertFalse(contributions.deleteOwnPost(postId, MIKA));
                assertNotNull(community.loadPost(postId, MIKA));
                assertTrue(contributions.loadSavedPosts(MIKA).stream()
                        .anyMatch(post -> post.getId() == postId));

                assertTrue(contributions.deleteOwnPost(postId, ALEX));
                assertFalse(contributions.deleteOwnPost(postId, ALEX));
                assertNull(community.loadPost(postId, MIKA));
                for (CommunityRepository.Filter filter : CommunityRepository.Filter.values()) {
                    assertFalse(community.loadFeed(MIKA, filter).stream()
                            .anyMatch(post -> post.getId() == postId));
                }
                assertFalse(contributions.loadMyPosts(ALEX).stream().anyMatch(post -> post.getId() == postId));
                assertFalse(contributions.loadSavedPosts(MIKA).stream().anyMatch(post -> post.getId() == postId));
                assertFalse(contributions.loadPublicPosts(ALEX).stream().anyMatch(post -> post.getId() == postId));
                assertTrue(moderation.loadReportQueue().stream()
                        .anyMatch(report -> report.getPostId() == postId && report.isOpen()));
                assertEquals(ModerationRepository.DecisionResult.DONE, moderation.keepPost(postId, MODERATOR));
                assertNull(community.loadPost(postId, MIKA));
                assertEquals(ModerationRepository.DecisionResult.ALREADY_DECIDED,
                        moderation.approveAsNewPlace(postId, MODERATOR, "Deleted recommendation", "STUDY"));
                assertEquals(0, DatabaseUtils.queryNumEntries(
                        AnimoMapDatabase.getInstance(context).getReadableDatabase(), PlacesTable.TABLE_NAME,
                        PlacesTable.COLUMN_ID + " = ?", new String[]{"community_post_" + postId}));
                return null;
            });
        } finally {
            CommunityTestSupport.deletePost(postId);
        }
    }

    @Test
    public void failedAttachmentAndFailedInsertLeaveNoPartialPostOrPhoto() throws Exception {
        signIn(ALEX);
        long student = Session.getCurrentUserId(context);
        onDatabase(() -> {
            CommunityRepository repository = new CommunityRepository(context);
            File directory = new File(context.getFilesDir(), PostPhotosTable.PHOTO_FOLDER);
            String[] originalFiles = listPhotoNames(directory);
            int originalSize = repository.loadFeed(student, CommunityRepository.Filter.RECENT).size();
            try {
                repository.createPost(student, CommunityPostType.CAMPUS_TIPS, "", "Failed photo.",
                        null, Arrays.asList(photo(Color.BLUE), new byte[0]));
                fail("Expected the attachment save to fail");
            } catch (IOException expected) {
                assertArrayEquals(originalFiles, listPhotoNames(directory));
            }

            MapPlace missing = new MapPlace("missing_test_place", "Missing place", "", "",
                    MapPlace.Category.BUILDING, 14.56, 120.99, true);
            try {
                repository.createPost(student, CommunityPostType.CAMPUS_TIPS, "", "Invalid place.",
                        PostLocation.fromPlace(missing), Collections.singletonList(photo(Color.BLUE)));
                fail("Expected the database to reject the missing place");
            } catch (android.database.sqlite.SQLiteConstraintException expected) {
                assertArrayEquals(originalFiles, listPhotoNames(directory));
            }
            assertEquals(originalSize, repository.loadFeed(student, CommunityRepository.Filter.RECENT).size());
            return null;
        });
    }

    private int indexOf(List<CommunityPost> posts, long postId) {
        for (int i = 0; i < posts.size(); i++) {
            if (posts.get(i).getId() == postId) return i;
        }
        throw new AssertionError("Post not found in the feed: " + postId);
    }

    private CommunityPost findByBody(List<CommunityPost> posts, String body) {
        for (CommunityPost post : posts) {
            if (body.equals(post.getDescription())) return post;
        }
        throw new AssertionError("Post was not saved: " + body);
    }

    private byte[] photo(int color) {
        Bitmap bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(color);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes);
        bitmap.recycle();
        return bytes.toByteArray();
    }

    private void assertPhotoColor(File file, int color) {
        assertTrue(file.isFile());
        assertEquals(new File(context.getFilesDir(), PostPhotosTable.PHOTO_FOLDER), file.getParentFile());
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath());
        assertNotNull(bitmap);
        assertEquals(color, bitmap.getPixel(0, 0));
        bitmap.recycle();
    }

    private String[] listPhotoNames(File directory) {
        String[] names = directory.list();
        if (names == null) return new String[0];
        Arrays.sort(names);
        return names;
    }

    private void deletePost(long postId) throws Exception {
        onDatabase(() -> {
            CommunityPost post = new CommunityRepository(context).loadPost(postId, Session.NO_USER);
            if (post != null) {
                for (File photo : post.getPhotos()) photo.delete();
            }
            AnimoMapDatabase.getInstance(context).getWritableDatabase().delete(PostsTable.TABLE_NAME,
                    PostsTable.COLUMN_ID + " = ?", new String[]{String.valueOf(postId)});
            return null;
        });
    }
}
