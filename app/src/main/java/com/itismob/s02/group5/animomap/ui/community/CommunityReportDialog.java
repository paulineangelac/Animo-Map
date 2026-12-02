package com.itismob.s02.group5.animomap.ui.community;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.PopupMenu;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.itismob.s02.group5.animomap.ui.moderation.ModerationRepository;

import java.util.ArrayList;
import java.util.List;

final class CommunityReportDialog {
    interface ResultListener {
        void showResult(int message, boolean unavailable);
    }

    private static final int[] REASONS = {
            R.string.community_report_false_info, R.string.community_report_promotion,
            R.string.community_report_harassment, R.string.community_report_wrong_location,
            R.string.community_report_safety, R.string.community_report_inappropriate,
            R.string.community_report_other
    };

    private CommunityReportDialog() { }

    static void showMenu(Activity activity, View anchor, long postId, ResultListener listener) {
        PopupMenu menu = new PopupMenu(activity, anchor);
        menu.getMenu().add(R.string.community_report_post).setOnMenuItemClickListener(item -> {
            show(activity, postId, listener);
            return true;
        });
        menu.show();
    }

    private static void show(Activity activity, long postId, ResultListener listener) {
        long reporterId = Session.getCurrentUserId(activity);
        if (reporterId == Session.NO_USER) {
            listener.showResult(R.string.community_report_failed, false);
            return;
        }
        View form = activity.getLayoutInflater().inflate(R.layout.dialog_community_report, null);
        LinearLayout options = form.findViewById(R.id.report_reasons);
        EditText other = form.findViewById(R.id.report_other);
        EditText extra = form.findViewById(R.id.report_extra);
        List<MaterialCheckBox> boxes = new ArrayList<>();

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.community_report_title)
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.community_report_submit, null)
                .show();
        Button submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        submit.setEnabled(false);
        submit.setBackgroundResource(R.drawable.bg_community_report_submit);
        submit.setBackgroundTintList(null);
        submit.setTextColor(activity.getColor(R.color.text_primary));
        cancel.setBackgroundResource(R.drawable.bg_community_report_cancel);
        cancel.setBackgroundTintList(null);
        cancel.setTextColor(activity.getColor(R.color.text_primary));
        styleDialogWindow(dialog);
        styleInput(activity, other);
        styleInput(activity, extra);
        for (int reason : REASONS) {
            MaterialCheckBox box = new MaterialCheckBox(activity);
            box.setText(reason);
            box.setTextColor(activity.getColor(R.color.text_primary));
            box.setMinHeight(Math.round(48 * activity.getResources().getDisplayMetrics().density));
            box.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{activity.getColor(R.color.accent_teal),
                            activity.getColor(R.color.text_secondary)}));
            options.addView(box);
            boxes.add(box);
            box.setOnCheckedChangeListener((view, checked) -> {
                if (reason == R.string.community_report_other) {
                    other.setVisibility(checked ? View.VISIBLE : View.GONE);
                    other.setError(null);
                }
                submit.setEnabled(boxes.stream().anyMatch(MaterialCheckBox::isChecked));
            });
        }
        submit.setOnClickListener(v -> {
            List<CharSequence> selected = new ArrayList<>();
            for (int i = 0; i < boxes.size(); i++) {
                MaterialCheckBox box = boxes.get(i);
                if (!box.isChecked()) continue;
                if (REASONS[i] == R.string.community_report_other) {
                    String otherReason = CommunityDraft.trim(other.getText().toString());
                    if (otherReason.isEmpty()) {
                        other.setError(activity.getString(R.string.community_report_other_required));
                        other.requestFocus();
                        return;
                    }
                    selected.add(activity.getString(R.string.community_report_other_with_text, otherReason));
                } else {
                    selected.add(box.getText());
                }
            }
            if (selected.isEmpty()) return;
            String context = CommunityDraft.trim(extra.getText().toString());
            if (!context.isEmpty()) {
                selected.add(activity.getString(R.string.community_report_context_with_text, context));
            }
            String reason = TextUtils.join("\n", selected);
            setSubmitting(dialog, boxes, other, extra, true);
            ModerationRepository moderation = new ModerationRepository(activity);
            AnimoMapDatabase.runInBackground(() -> {
                ModerationRepository.ReportResult result;
                try {
                    result = moderation.submitReport(postId, reporterId, reason);
                } catch (RuntimeException e) {
                    Log.e("CommunityReport", "Could not send a report", e);
                    result = null;
                }
                ModerationRepository.ReportResult outcome = result;
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()
                            || Session.getCurrentUserId(activity) != reporterId) return;
                    if (outcome == null) {
                        setSubmitting(dialog, boxes, other, extra, false);
                        extra.setError(activity.getString(R.string.community_report_failed));
                        return;
                    }
                    dialog.dismiss();
                    switch (outcome) {
                        case SUBMITTED:
                            listener.showResult(R.string.community_report_submitted, false);
                            break;
                        case ALREADY_REPORTED:
                            listener.showResult(R.string.community_report_duplicate, false);
                            break;
                        case POST_UNAVAILABLE:
                            listener.showResult(R.string.community_details_missing, true);
                            break;
                    }
                });
            });
        });
    }

    private static void setSubmitting(AlertDialog dialog, List<MaterialCheckBox> boxes,
                                      EditText other, EditText extra, boolean submitting) {
        for (MaterialCheckBox box : boxes) box.setEnabled(!submitting);
        other.setEnabled(!submitting);
        extra.setEnabled(!submitting);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!submitting);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!submitting);
        dialog.setCancelable(!submitting);
    }

    private static void styleDialogWindow(AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(R.drawable.bg_community_report_dialog);
        }
        Button submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        for (Button button : new Button[]{cancel, submit}) {
            button.setAllCaps(false);
            button.setMinHeight(Math.round(48 * button.getResources().getDisplayMetrics().density));
        }
    }

    private static void styleInput(Activity activity, EditText input) {
        input.setBackgroundResource(R.drawable.bg_community_report_input);
        input.setBackgroundTintList(null);
        input.setTextColor(activity.getColor(R.color.text_primary));
        input.setHintTextColor(activity.getColor(R.color.text_secondary));
        int horizontalPadding = Math.round(12 * activity.getResources().getDisplayMetrics().density);
        input.setPadding(horizontalPadding, input.getPaddingTop(), horizontalPadding,
                input.getPaddingBottom());
    }
}
