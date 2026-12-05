package com.itismob.s02.group5.animomap.ui.map;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Rect;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository.SaveResult;
import com.itismob.s02.group5.animomap.ui.map.PlaceReviewRepository.SortOrder;

import java.util.Collections;
import java.util.List;

/**
 * Fills the details part of the map place card. The average rating is always visible; the
 * description, the student's own star rating, reviews (expandable, sortable), and the
 * write-a-review button sit behind a "Details and reviews" toggle so the card stays short.
 * Ratings and reviews are read from and saved to SQLite by {@link PlaceReviewRepository}.
 */
public class PlaceDetailsController {
    /** Reviews shown before the student expands the list. */
    private static final int COLLAPSED_REVIEWS = 2;

    // The order of the choices in R.array.place_review_sort_options
    private static final SortOrder[] SORT_ORDERS = {
            SortOrder.MOST_RECENT, SortOrder.MOST_RELEVANT, SortOrder.ALL_TIME};

    private final Context context;
    private final PlaceReviewRepository repository;
    private final TextView description, ratingSummary, reviewsEmpty, reviewsToggle, detailsToggle;
    private final View detailsGroup;
    private final ScrollView placeScroll;
    private final LinearLayout starsRow, reviewsList;
    private final Spinner sortSpinner;
    private final View deleteButton;
    private final ImageView[] starViews = new ImageView[5];
    private MapPlace place;
    private boolean detailsOpen;
    private boolean expanded;
    private boolean focusOwnReview;
    private View reviewToReveal;
    private SortOrder sortOrder = SortOrder.MOST_RECENT;
    /** The reviews from the last database load. Null until the first load finishes. */
    private PlaceReviewRepository.Reviews loaded;
    /** Called whenever the card's content gets taller or shorter, so the card can resize. */
    private Runnable onContentChanged;

    public PlaceDetailsController(View root) {
        context = root.getContext();
        repository = new PlaceReviewRepository(context);
        description = root.findViewById(R.id.tv_map_place_description);
        ratingSummary = root.findViewById(R.id.tv_map_place_rating);
        detailsGroup = root.findViewById(R.id.map_place_expanded);
        placeScroll = root.findViewById(R.id.map_place_scroll);
        detailsToggle = root.findViewById(R.id.tv_map_details_toggle);
        starsRow = root.findViewById(R.id.ll_map_rating_stars);
        sortSpinner = root.findViewById(R.id.sp_map_review_sort);
        reviewsList = root.findViewById(R.id.ll_map_reviews);
        reviewsEmpty = root.findViewById(R.id.tv_map_reviews_empty);
        reviewsToggle = root.findViewById(R.id.tv_map_reviews_toggle);
        createStarButtons();
        createSortSpinner();
        detailsToggle.setOnClickListener(view -> {
            detailsOpen = !detailsOpen;
            showDetailsGroup();
            notifyContentChanged();
        });
        reviewsToggle.setOnClickListener(view -> {
            expanded = !expanded;
            showReviews();
            notifyContentChanged();
        });
        root.findViewById(R.id.btn_map_write_review).setOnClickListener(view -> openReviewDialog());
        deleteButton = root.findViewById(R.id.btn_map_delete_review);
        deleteButton.setOnClickListener(view -> confirmDeleteReview());
    }

    public void setOnContentChangedListener(Runnable listener) {
        onContentChanged = listener;
    }

    private void notifyContentChanged() {
        if (onContentChanged != null) { onContentChanged.run(); }
    }

    /** Shows the details of a place. Pass visible = false to hide them (for example in demo-route mode). */
    public void bind(MapPlace newPlace, boolean visible) {
        if (place != newPlace) {
            place = newPlace;
            expanded = false;
            detailsOpen = false;
            focusOwnReview = false;
            reviewToReveal = null;
            loaded = null;   // the old place's reviews must not show on the new place
            reviewsList.removeAllViews();
        }
        boolean show = visible && place != null;
        ratingSummary.setVisibility(show ? View.VISIBLE : View.GONE);
        detailsToggle.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) {
            detailsGroup.setVisibility(View.GONE);
            return;
        }
        description.setText(place.getDescription());
        description.setVisibility(place.getDescription().isEmpty() ? View.GONE : View.VISIBLE);
        showDetailsGroup();
        loadReviews();
    }

    /** Profile can link to an older review, so show the complete list and scroll to the author's row. */
    void showOwnReview() {
        detailsOpen = true;
        expanded = true;
        focusOwnReview = true;
        sortOrder = SortOrder.ALL_TIME;
        sortSpinner.setSelection(2);
        showDetailsGroup();
        notifyContentChanged();
        loadReviews();
    }

    /** Scroll after MapFragment has measured and capped the place card's height. */
    void revealOwnReviewIfReady() {
        if (reviewToReveal == null || reviewToReveal.getHeight() == 0) return;
        if (reviewToReveal.isShown()) {
            Rect bounds = new Rect();
            reviewToReveal.getDrawingRect(bounds);
            placeScroll.offsetDescendantRectToMyCoords(reviewToReveal, bounds);
            placeScroll.scrollTo(0, bounds.top);
        }
        reviewToReveal = null;
    }

    /** Opens or closes the part of the card below the toggle, and updates the toggle's label. */
    private void showDetailsGroup() {
        detailsGroup.setVisibility(detailsOpen ? View.VISIBLE : View.GONE);
        detailsToggle.setText(detailsOpen ? R.string.place_details_hide : R.string.place_details_show);
    }

    private void createStarButtons() {
        float density = context.getResources().getDisplayMetrics().density;
        int size = (int) (48 * density);
        int padding = (int) (10 * density);
        for (int i = 0; i < starViews.length; i++) {
            final int stars = i + 1;
            ImageView star = new ImageView(context);
            star.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            star.setPadding(padding, padding, padding, padding);
            star.setContentDescription(context.getString(R.string.place_star_description, stars));
            star.setBackgroundResource(android.R.color.transparent);
            star.setOnClickListener(view -> saveRating(stars));
            starViews[i] = star;
            starsRow.addView(star);
        }
    }

    /** The sort drop-down: choosing another option reloads the written reviews in that order. */
    private void createSortSpinner() {
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                context, R.array.place_review_sort_options, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sortSpinner.setAdapter(adapter);
        sortSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (SORT_ORDERS[position] == sortOrder) { return; }   // also skips the first automatic call
                sortOrder = SORT_ORDERS[position];
                loadReviews();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    // ---------- Database ----------

    /*
     * LOAD REVIEWS: reads the count, average, the student's own review, and the written reviews
     * from SQLite in the background, then shows them. Results for a place or sort order the
     * student has already left are ignored.
     */
    private void loadReviews() {
        final MapPlace requestedPlace = place;
        final SortOrder requestedOrder = sortOrder;
        final long userId = Session.getCurrentUserId(context);
        AnimoMapDatabase.runInBackground(() -> {
            PlaceReviewRepository.Reviews data =
                    repository.loadReviews(requestedPlace.getId(), userId, requestedOrder);
            detailsGroup.post(() -> {
                if (place != requestedPlace || sortOrder != requestedOrder) { return; }
                loaded = data;
                showRatingSummary();
                showMyRating();
                showReviews();
                notifyContentChanged();
            });
        });
    }

    /** Saves the tapped star rating, then reloads so the summary and My Reviews data are current. */
    private void saveRating(int stars) {
        if (place == null) { return; }
        final String placeId = place.getId();
        final long userId = Session.getCurrentUserId(context);
        AnimoMapDatabase.runInBackground(() -> {
            SaveResult result = repository.saveRating(userId, placeId, stars);
            detailsGroup.post(() -> {
                if (result != SaveResult.SAVED) {
                    Toast.makeText(context, R.string.place_review_save_failed, Toast.LENGTH_SHORT).show();
                } else if (place != null && place.getId().equals(placeId)) {
                    loadReviews();
                }
            });
        });
    }

    /** Asks before deleting, since the rating and the written review cannot be brought back. */
    private void confirmDeleteReview() {
        if (place == null) { return; }
        final String placeId = place.getId();
        new AlertDialog.Builder(context)
                .setTitle(R.string.place_delete_review_title)
                .setMessage(context.getString(R.string.place_delete_review_message, place.getName()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.place_delete_review, (dialog, which) -> deleteReview(placeId))
                .show();
    }

    /** Deletes the student's review in the background, then reloads the card. */
    private void deleteReview(String placeId) {
        final long userId = Session.getCurrentUserId(context);
        AnimoMapDatabase.runInBackground(() -> {
            boolean deleted = repository.deleteReview(userId, placeId);
            detailsGroup.post(() -> {
                Toast.makeText(context, deleted ? R.string.place_review_deleted
                        : R.string.place_review_save_failed, Toast.LENGTH_SHORT).show();
                if (place != null && place.getId().equals(placeId)) { loadReviews(); }
            });
        });
    }

    // ---------- Showing the loaded reviews ----------

    private void showRatingSummary() {
        if (loaded == null || loaded.count == 0) {
            ratingSummary.setText(R.string.place_no_reviews);
        } else {
            ratingSummary.setText(context.getResources().getQuantityString(
                    R.plurals.place_rating_summary, loaded.count, loaded.average, loaded.count));
        }
    }

    private void showMyRating() {
        int mine = loaded == null ? 0 : loaded.myRating;
        // A rating always means the student has a review row, so there is something to delete
        deleteButton.setVisibility(mine > 0 ? View.VISIBLE : View.GONE);
        int filled = ContextCompat.getColor(context, R.color.accent_teal);
        int empty = ContextCompat.getColor(context, R.color.text_secondary);
        for (int i = 0; i < starViews.length; i++) {
            boolean isFilled = i < mine;
            starViews[i].setImageResource(isFilled ? R.drawable.ic_star_filled : R.drawable.ic_star_outline);
            starViews[i].setColorFilter(isFilled ? filled : empty);
        }
    }

    /** Lists the written reviews: two at first, all of them once expanded. */
    private void showReviews() {
        List<PlaceReview> written = loaded == null ? Collections.emptyList() : loaded.written;
        boolean revealOwnReview = focusOwnReview || reviewToReveal != null;
        reviewToReveal = null;
        reviewsList.removeAllViews();
        int shown = expanded ? written.size() : Math.min(COLLAPSED_REVIEWS, written.size());
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < shown; i++) {
            PlaceReview review = written.get(i);
            View row = inflater.inflate(R.layout.item_map_review, reviewsList, false);
            String author = review.isMine() ? context.getString(R.string.place_review_you) : review.getAuthor();
            ((TextView) row.findViewById(R.id.tv_review_meta)).setText(context.getString(
                    R.string.place_review_meta, author, review.getStars(), review.getTimeAgo()));
            ((TextView) row.findViewById(R.id.tv_review_comment)).setText(review.getComment());
            reviewsList.addView(row);
            if (revealOwnReview && detailsOpen && review.isMine()) {
                reviewToReveal = row;
            }
        }
        focusOwnReview = false;
        reviewsEmpty.setText(sortOrder == SortOrder.MOST_RECENT
                ? R.string.place_no_recent_reviews : R.string.place_no_written_reviews);
        reviewsEmpty.setVisibility(loaded != null && written.isEmpty() ? View.VISIBLE : View.GONE);
        boolean canExpand = written.size() > COLLAPSED_REVIEWS;
        reviewsToggle.setVisibility(canExpand ? View.VISIBLE : View.GONE);
        reviewsToggle.setText(expanded ? context.getString(R.string.place_show_fewer_reviews)
                : context.getString(R.string.place_show_all_reviews, written.size()));
    }

    // ---------- Write or edit a review ----------

    /**
     * Opens the write-a-review dialog. A star rating comes first, because a review uses it.
     * If the student already wrote a review, the dialog starts with their text so they can edit it.
     */
    private void openReviewDialog() {
        if (place == null || loaded == null) { return; }
        int rating = loaded.myRating;
        if (rating == 0) {
            Toast.makeText(context, R.string.place_review_need_rating, Toast.LENGTH_SHORT).show();
            return;
        }
        final String placeId = place.getId();
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_write_review, null);
        ((TextView) dialogView.findViewById(R.id.tv_review_dialog_title)).setText(
                context.getString(R.string.place_review_dialog_title, place.getName()));
        ((TextView) dialogView.findViewById(R.id.tv_review_dialog_rating)).setText(
                context.getString(R.string.place_review_dialog_rating, rating));
        EditText input = dialogView.findViewById(R.id.et_review_dialog);
        input.setText(loaded.myComment);
        input.setSelection(input.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(context).setView(dialogView).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialogView.findViewById(R.id.btn_review_dialog_cancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_review_dialog_submit).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (!PlaceReviewRepository.hasReviewContent(text)) {
                // Keep the dialog open and point at the field, so the student does not lose it.
                input.setError(context.getString(R.string.place_review_need_text));
                return;
            }
            final long userId = Session.getCurrentUserId(context);
            AnimoMapDatabase.runInBackground(() -> {
                SaveResult result = repository.saveReview(userId, placeId, text);
                input.post(() -> onReviewSaved(result, dialog, input, placeId));
            });
        });
        dialog.show();
    }

    /** Runs on the main thread after saveReview(): closes the dialog, or explains what went wrong. */
    private void onReviewSaved(SaveResult result, AlertDialog dialog, EditText input, String placeId) {
        switch (result) {
            case SAVED:
                dialog.dismiss();
                Toast.makeText(context, R.string.place_review_posted, Toast.LENGTH_SHORT).show();
                if (place != null && place.getId().equals(placeId)) { loadReviews(); }
                break;
            case EMPTY_REVIEW:
                input.setError(context.getString(R.string.place_review_need_text));
                break;
            case REVIEW_TOO_LONG:
                input.setError(context.getString(R.string.place_review_too_long,
                        PlaceReviewRepository.MAX_REVIEW_LENGTH));
                break;
            case NEED_RATING:
                dialog.dismiss();
                Toast.makeText(context, R.string.place_review_need_rating, Toast.LENGTH_SHORT).show();
                break;
            default:
                Toast.makeText(context, R.string.place_review_save_failed, Toast.LENGTH_SHORT).show();
                break;
        }
    }
}
