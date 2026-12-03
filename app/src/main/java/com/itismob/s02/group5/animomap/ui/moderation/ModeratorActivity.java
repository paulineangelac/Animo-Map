package com.itismob.s02.group5.animomap.ui.moderation;

import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;

import java.util.ArrayList;
import java.util.List;

/**
 * Moderator tools: approve or reject New Place Recommendations, and keep or remove reported posts.
 * Everything is loaded from and saved to the database. Only opens for a moderator.
 */
public class ModeratorActivity extends AppCompatActivity {

    // Category names saved in the places table, in the same order as R.array.moderation_place_categories
    // Position 0 is the "Choose a category" prompt, so it has no value.
    // Position 0 is the "Choose a category" prompt, so it has no value.
    private static final String[] CATEGORY_VALUES = {null, "FOOD", "STUDY", "HANGOUT", "RESTROOM", "BUILDING"};

    // Views
    private ImageButton btnBack;
    private TextView tvRecommendationsCount, tvReportsCount;
    private RecyclerView rvRecommendations, rvReports;

    // The two lists (filled from the database) and their adapters
    private final List<PlaceRecommendation> recommendations = new ArrayList<>();
    private final List<ReportedPost> reports = new ArrayList<>();
    private RecommendationReviewAdapter recommendationAdapter;
    private ReportedPostAdapter reportAdapter;

    private ModerationRepository moderation;
    private long moderatorId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Only moderators can use this screen (decisions are checked again in the database)
        if (!UserRole.isModerator(this)) {
            Toast.makeText(this, "Only moderators can open this screen", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        moderation = new ModerationRepository(this);
        moderatorId = Session.getCurrentUserId(this);

        // Light status bar icons, since Animo Map always uses a dark background
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_moderator);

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
        tvRecommendationsCount = findViewById(R.id.tvRecommendationsCount);
        tvReportsCount = findViewById(R.id.tvReportsCount);
        rvRecommendations = findViewById(R.id.rvRecommendations);
        rvReports = findViewById(R.id.rvReports);

        // Buttons
        btnBack.setOnClickListener(v -> finish());

        // New Place Recommendations list
        recommendationAdapter = new RecommendationReviewAdapter(recommendations,
                new RecommendationReviewAdapter.Listener() {
                    @Override
                    public void onApprove(PlaceRecommendation recommendation) {
                        showApproveDialog(recommendation);
                    }

                    @Override
                    public void onReject(PlaceRecommendation recommendation) {
                        confirmReject(recommendation);
                    }
                });
        rvRecommendations.setLayoutManager(new LinearLayoutManager(this));
        rvRecommendations.setAdapter(recommendationAdapter);

        // Reported posts list
        reportAdapter = new ReportedPostAdapter(reports, new ReportedPostAdapter.Listener() {
            @Override
            public void onKeep(ReportedPost report) {
                runDecision(() -> moderation.keepPost(report.getPostId(), moderatorId),
                        "Report closed. The post stays up.");
            }

            @Override
            public void onRemove(ReportedPost report) {
                confirmRemove(report);
            }
        });
        rvReports.setLayoutManager(new LinearLayoutManager(this));
        rvReports.setAdapter(reportAdapter);

        loadQueue();
    }

    /*
     * LOAD QUEUE: reads both lists from the database in the background, then shows them.
     */
    private void loadQueue() {
        AnimoMapDatabase.runInBackground(() -> {
            List<PlaceRecommendation> loadedRecommendations = moderation.loadRecommendations();
            List<ReportedPost> loadedReports = moderation.loadReportQueue();

            runOnUiThread(() -> {
                recommendations.clear();
                recommendations.addAll(loadedRecommendations);
                recommendationAdapter.notifyDataSetChanged();

                reports.clear();
                reports.addAll(loadedReports);
                reportAdapter.notifyDataSetChanged();

                showCounts();
            });
        });
    }

    /*
     * APPROVE: the moderator checks the name, category, and location first.
     * "Add to map" makes a new place. "Already on map" links it to the place the post mentions.
     */
    private void showApproveDialog(PlaceRecommendation recommendation) {
        View form = LayoutInflater.from(this).inflate(R.layout.dialog_approve_place, null);
        EditText etName = form.findViewById(R.id.etApprovePlaceName);
        Spinner spCategory = form.findViewById(R.id.spApprovePlaceCategory);
        TextView tvLocation = form.findViewById(R.id.tvApprovePlaceLocation);

        etName.setText(recommendation.getTitle());
        ArrayAdapter<CharSequence> categoryAdapter = ArrayAdapter.createFromResource(
                this, R.array.moderation_place_categories, android.R.layout.simple_spinner_item);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCategory.setAdapter(categoryAdapter);
        tvLocation.setText(locationText(recommendation));

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.moderation_approve_title)
                .setView(form)
                .setPositiveButton(R.string.moderation_add_to_map, null)   // checked below before closing
                .setNegativeButton(R.string.moderation_cancel, null);
        if (recommendation.mentionsExistingPlace()) {
            builder.setNeutralButton(R.string.moderation_link_existing, (dialog, which) ->
                    runDecision(() -> moderation.approveAsExistingPlace(recommendation.getPostId(), moderatorId),
                            "Approved and linked to " + recommendation.getExistingPlaceName()));
        }
        AlertDialog dialog = builder.show();

        // "Add to map" only closes the dialog when the place name isn't empty
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (TextUtils.isEmpty(name)) {
                etName.setError("Enter the place name");
                etName.requestFocus();
                return;
            }
            String category = CATEGORY_VALUES[spCategory.getSelectedItemPosition()];
            if (category == null) {
                Toast.makeText(this, "Choose a category", Toast.LENGTH_SHORT).show();
                spCategory.performClick();   // opens the category list
                return;
            }
            dialog.dismiss();
            runDecision(() -> moderation.approveAsNewPlace(recommendation.getPostId(), moderatorId, name, category),
                    "Approved. " + name + " is now on the map.");
        });
    }

    /*
     * REJECT: asks first. The post stays in the feed but never goes on the map.
     */
    private void confirmReject(PlaceRecommendation recommendation) {
        new AlertDialog.Builder(this)
                .setTitle("Reject recommendation")
                .setMessage("Reject \"" + recommendation.getTitle() + "\"? It won't be added to the map.")
                .setPositiveButton("Reject", (dialog, which) ->
                        runDecision(() -> moderation.rejectRecommendation(recommendation.getPostId(), moderatorId),
                                "Recommendation rejected"))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /*
     * REMOVE POST: asks first. The post disappears from the feed, profiles, and old links.
     */
    private void confirmRemove(ReportedPost report) {
        new AlertDialog.Builder(this)
                .setTitle("Remove post")
                .setMessage("Remove \"" + report.getPostTitle() + "\" from Community?")
                .setPositiveButton("Remove", (dialog, which) ->
                        runDecision(() -> moderation.removePost(report.getPostId(), moderatorId),
                                "Post removed"))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- Helpers ----------

    // A moderator decision that runs in the database and returns what happened
    private interface Decision {
        ModerationRepository.DecisionResult run();
    }

    /*
     * Saves a decision in the background, shows what happened, and reloads both lists.
     */
    private void runDecision(Decision decision, String doneMessage) {
        AnimoMapDatabase.runInBackground(() -> {
            ModerationRepository.DecisionResult result = decision.run();

            runOnUiThread(() -> {
                String message;
                switch (result) {
                    case DONE:
                        message = doneMessage;
                        break;
                    case ALREADY_DECIDED:
                        message = "This was already decided";
                        break;
                    case NO_LOCATION:
                        message = "This recommendation has no location to put on the map";
                        break;
                    default:
                        message = "Only moderators can do this";
                        break;
                }
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                loadQueue();
            });
        });
    }

    // Where the new place would go: the student's pin, or the place the post mentions
    private String locationText(PlaceRecommendation recommendation) {
        if (recommendation.hasPin()) {
            return getString(R.string.moderation_location_pin,
                    recommendation.getLatitude(), recommendation.getLongitude());
        }
        if (recommendation.mentionsExistingPlace()) {
            return getString(R.string.moderation_location_at, recommendation.getExistingPlaceName());
        }
        return recommendation.getPlaceName().isEmpty()
                ? "No location given" : recommendation.getPlaceName();
    }

    // Updates "n waiting for review" under each heading
    private void showCounts() {
        int pendingRecommendations = 0;
        for (PlaceRecommendation recommendation : recommendations) {
            if (recommendation.isPending()) {
                pendingRecommendations++;
            }
        }
        int openReports = 0;
        for (ReportedPost report : reports) {
            if (report.isOpen()) {
                openReports++;
            }
        }
        tvRecommendationsCount.setText(getString(R.string.moderation_waiting_count, pendingRecommendations));
        tvReportsCount.setText(getString(R.string.moderation_waiting_count, openReports));
    }
}