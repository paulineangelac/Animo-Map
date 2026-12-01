package com.itismob.s02.group5.animomap.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;

import java.util.ArrayList;
import java.util.List;

/**
 * Another student's profile: their public info and posts only.
 * Email, birthday, ID number, and password are never loaded, so they can't be shown.
 * There's no Edit profile, Log out, or status badge here, so nothing can be changed.
 */
public class OtherProfileActivity extends AppCompatActivity {

    // Keys for which student to show: their account ID, or their name from a sample post
    public static final String EXTRA_USER_ID = "extra_user_id";
    public static final String EXTRA_AUTHOR_NAME = "extra_author_name";

    // Views
    private ImageButton btnBack;
    private ShapeableImageView ivOtherPhoto;
    private TextView tvOtherInitials, tvOtherName, tvOtherUsername, tvOtherBio, tvOtherDetails;
    private TextView tvOtherPostsHeading, tvOtherNoPosts;
    private RecyclerView rvOtherPosts;

    /*
     * OPEN BY USER ID: use this once your records save the author's or member's user ID.
     * Example: OtherProfileActivity.open(context, post.getAuthorId());
     */
    public static void open(Context context, long userId) {
        Intent intent = new Intent(context, OtherProfileActivity.class);
        intent.putExtra(EXTRA_USER_ID, userId);
        context.startActivity(intent);
    }

    /*
     * OPEN BY NAME: for sample posts, comments, and group members that only have a name for now.
     * Example: OtherProfileActivity.open(context, post.getAuthorName());
     */
    public static void open(Context context, String authorName) {
        Intent intent = new Intent(context, OtherProfileActivity.class);
        intent.putExtra(EXTRA_AUTHOR_NAME, authorName);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Light status bar icons, since Animo Map always uses a dark background
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_other_profile);

        // Keep the screen clear of the status bar and navigation bar
        View root = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        final int padLeft = root.getPaddingLeft();
        final int padTop = root.getPaddingTop();
        final int padRight = root.getPaddingRight();
        final int padBottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(padLeft + bars.left, padTop + bars.top, padRight + bars.right, padBottom + bars.bottom);
            return insets;
        });

        // Instantiate views
        btnBack = findViewById(R.id.btnBack);
        ivOtherPhoto = findViewById(R.id.ivOtherPhoto);
        tvOtherInitials = findViewById(R.id.tvOtherInitials);
        tvOtherName = findViewById(R.id.tvOtherName);
        tvOtherUsername = findViewById(R.id.tvOtherUsername);
        tvOtherBio = findViewById(R.id.tvOtherBio);
        tvOtherDetails = findViewById(R.id.tvOtherDetails);
        tvOtherPostsHeading = findViewById(R.id.tvOtherPostsHeading);
        tvOtherNoPosts = findViewById(R.id.tvOtherNoPosts);
        rvOtherPosts = findViewById(R.id.rvOtherPosts);

        // Buttons
        btnBack.setOnClickListener(v -> finish());

        // Which student to show
        long userId = getIntent().getLongExtra(EXTRA_USER_ID, Session.NO_USER);
        String authorName = getIntent().getStringExtra(EXTRA_AUTHOR_NAME);
        if (userId == Session.NO_USER && TextUtils.isEmpty(authorName)) {
            Toast.makeText(this, "Profile not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Load their public profile from the database in the background
        ProfileRepository profiles = new ProfileRepository(this);
        AnimoMapDatabase.runInBackground(() -> {
            OtherUser user = (userId != Session.NO_USER)
                    ? profiles.loadPublicProfile(userId)
                    : findByName(profiles, authorName);
            // Posts are still sample data until community posts are saved in the database
            List<MyPost> posts = TextUtils.isEmpty(authorName)
                    ? new ArrayList<>() : OtherUsersDataSource.getPostsBy(authorName);

            runOnUiThread(() -> {
                if (user == null) {
                    Toast.makeText(this, "Profile not found", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }
                showUser(user);
                showPosts(posts);
            });
        });
    }

    /*
     * FIND BY NAME: sample posts only have a name like "Mika S.". If that sample student
     * has a real account (same username, e.g. mika_s), show the real profile from the database.
     * Otherwise show the sample profile.
     */
    private OtherUser findByName(ProfileRepository profiles, String authorName) {
        OtherUser sample = OtherUsersDataSource.findByName(authorName);
        OtherUser real = profiles.loadPublicProfileByUsername(sample.getUsername());
        return real != null ? real : sample;
    }

    /*
     * SHOW USER: fills the card with the student's photo or initials, name, username, bio, and school.
     */
    private void showUser(OtherUser user) {
        tvOtherName.setText(user.getName());
        tvOtherUsername.setText(getString(R.string.profile_username_format, user.getUsername()));

        // Their saved photo, a sample photo, or otherwise their initials
        if (!TextUtils.isEmpty(user.getPhotoUri())) {
            ivOtherPhoto.setImageURI(Uri.parse(user.getPhotoUri()));
            ivOtherPhoto.setVisibility(View.VISIBLE);
            tvOtherInitials.setVisibility(View.GONE);
        } else if (user.getAvatarResId() != 0) {
            ivOtherPhoto.setImageResource(user.getAvatarResId());
            ivOtherPhoto.setVisibility(View.VISIBLE);
            tvOtherInitials.setVisibility(View.GONE);
        } else {
            tvOtherInitials.setText(user.getInitials());
            tvOtherInitials.setVisibility(View.VISIBLE);
            ivOtherPhoto.setVisibility(View.GONE);
        }

        // Hide the bio and school details if the student left them empty
        showOrHide(tvOtherBio, user.getBio());
        showOrHide(tvOtherDetails, user.getSchoolDetails());
    }

    /*
     * SHOW POSTS: lists the student's posts, or "No posts yet".
     * Reuses MyPostAdapter from My Contributions.
     */
    private void showPosts(List<MyPost> posts) {
        tvOtherPostsHeading.setText(getString(R.string.profile_posts_count, posts.size()));
        tvOtherNoPosts.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
        rvOtherPosts.setLayoutManager(new LinearLayoutManager(this));
        rvOtherPosts.setAdapter(new MyPostAdapter(posts));
    }

    // ---------- Helpers ----------

    // Shows the text, or hides the view if there's nothing to show
    private void showOrHide(TextView view, String text) {
        if (TextUtils.isEmpty(text)) {
            view.setVisibility(View.GONE);
        } else {
            view.setText(text);
            view.setVisibility(View.VISIBLE);
        }
    }
}