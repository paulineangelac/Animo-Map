package com.itismob.s02.group5.animomap.ui.community;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Future;

/** Keeps draft images and in-progress imports across rotation, in memory only. */
public final class DraftPhotoViewModel extends ViewModel {
    static final int MAX_PHOTOS = 6;
    static final long PUBLISH_FAILED = -1;

    private final List<Photo> photos = new ArrayList<>();
    private final MutableLiveData<List<Photo>> previews =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Long> publishResult = new MutableLiveData<>();
    private boolean publishing;
    private boolean publishingRecommendation;

    LiveData<List<Photo>> previews() { return previews; }

    List<Photo> photos() { return photos; }

    LiveData<Long> publishResult() { return publishResult; }

    boolean isPublishing() { return publishing; }

    boolean isPublishingRecommendation() { return publishingRecommendation; }

    // Keep an in-flight save across rotation, alongside the photo draft.
    void publish(Context context, long userId, CommunityPostType type, String name, String body,
                 PostLocation location, List<byte[]> images) {
        if (publishing) return;
        publishing = true;
        publishingRecommendation = type == CommunityPostType.POI_RECOMMENDATION;
        CommunityRepository repository = new CommunityRepository(context);
        Handler main = new Handler(Looper.getMainLooper());
        AnimoMapDatabase.runInBackground(() -> {
            long postId;
            try {
                postId = repository.createPost(userId, type, name, body, location, images);
            } catch (IOException | RuntimeException e) {
                Log.e("CommunityComposer", "Could not publish the post", e);
                postId = PUBLISH_FAILED;
            }
            long result = postId;
            main.post(() -> {
                publishing = false;
                publishResult.setValue(result);
            });
        });
    }

    void clearPublishResult() {
        publishResult.setValue(null);
    }

    boolean add(ContentResolver resolver, List<Uri> picked) {
        boolean overflow = false;
        for (Uri uri : picked) {
            if (contains(uri)) continue;
            if (photos.size() == MAX_PHOTOS) {
                overflow = true;
                break;
            }
            Photo photo = new Photo(uri);
            photos.add(photo);
            photo.job = PostPhotoLoader.importPhoto(resolver, uri, image -> {
                if (!photos.contains(photo)) return;
                photo.job = null;
                photo.image = image;
                showChanges();
            });
        }
        showChanges();
        return overflow;
    }

    void remove(Photo photo) {
        if (photo.job != null) photo.job.cancel(true);
        photos.remove(photo);
        showChanges();
    }

    @Override
    protected void onCleared() {
        for (Photo photo : photos) {
            if (photo.job != null) photo.job.cancel(true);
        }
        photos.clear();
    }

    private boolean contains(Uri uri) {
        for (Photo photo : photos) {
            if (photo.source.equals(uri)) return true;
        }
        return false;
    }

    private void showChanges() {
        previews.setValue(new ArrayList<>(photos));
    }

    static final class Photo {
        final Uri source;
        byte[] image;
        Future<?> job;

        Photo(Uri source) { this.source = source; }
    }
}
