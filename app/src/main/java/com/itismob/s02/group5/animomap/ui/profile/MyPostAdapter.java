package com.itismob.s02.group5.animomap.ui.profile;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.itismob.s02.group5.animomap.R;

import java.util.List;
import java.util.function.LongConsumer;

/**
 * Shows the student's posts on Profile, with a status badge on New Place Recommendations.
 */
public class MyPostAdapter extends RecyclerView.Adapter<MyPostAdapter.PostViewHolder> {

    private final List<MyPost> posts;
    private final LongConsumer onPostSelected;
    private final LongConsumer onPostDeleteRequested;

    public MyPostAdapter(List<MyPost> posts) {
        this(posts, null);
    }

    MyPostAdapter(List<MyPost> posts, LongConsumer onPostSelected) {
        this(posts, onPostSelected, null);
    }

    MyPostAdapter(List<MyPost> posts, LongConsumer onPostSelected,
                  LongConsumer onPostDeleteRequested) {
        this.posts = posts;
        this.onPostSelected = onPostSelected;
        this.onPostDeleteRequested = onPostDeleteRequested;
    }

    @NonNull
    @Override
    public PostViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_my_post, parent, false);
        return new PostViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PostViewHolder holder, int position) {
        MyPost post = posts.get(position);
        Context context = holder.itemView.getContext();

        holder.tvPostTitle.setText(post.getTitle());
        holder.tvPostMeta.setText(context.getString(R.string.my_item_meta,
                post.getCategory(), post.getPostedAgo()));
        showStatus(holder.tvPostStatus, post.getStatus());
        if (onPostSelected != null) {
            holder.itemView.setOnClickListener(view -> onPostSelected.accept(post.getId()));
        }
        holder.more.setVisibility(onPostDeleteRequested == null ? View.GONE : View.VISIBLE);
        holder.more.setOnClickListener(onPostDeleteRequested == null ? null
                : view -> ContributionActions.showDeleteMenu(view, R.string.profile_delete_post,
                        () -> onPostDeleteRequested.accept(post.getId())));
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    /*
     * STATUS BADGE: yellow for Pending, teal for Approved, red for Rejected.
     * Regular posts don't need moderator review, so their badge stays hidden.
     */
    private void showStatus(TextView badge, String status) {
        int labelRes;
        int textColorRes;
        int backgroundColorRes;

        switch (status) {
            case MyPost.STATUS_PENDING:
                labelRes = R.string.status_pending;
                textColorRes = R.color.status_pending_text;
                backgroundColorRes = R.color.status_pending_bg;
                break;
            case MyPost.STATUS_APPROVED:
                labelRes = R.string.status_approved;
                textColorRes = R.color.status_approved_text;
                backgroundColorRes = R.color.status_approved_bg;
                break;
            case MyPost.STATUS_REJECTED:
                labelRes = R.string.status_rejected;
                textColorRes = R.color.status_rejected_text;
                backgroundColorRes = R.color.status_rejected_bg;
                break;
            default:
                badge.setVisibility(View.GONE);
                return;
        }

        Context context = badge.getContext();
        badge.setText(labelRes);
        badge.setTextColor(ContextCompat.getColor(context, textColorRes));
        badge.setBackgroundTintList(ContextCompat.getColorStateList(context, backgroundColorRes));
        badge.setVisibility(View.VISIBLE);
    }

    static class PostViewHolder extends RecyclerView.ViewHolder {
        final TextView tvPostTitle, tvPostMeta, tvPostStatus;
        final View more;

        PostViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPostTitle = itemView.findViewById(R.id.tvPostTitle);
            tvPostMeta = itemView.findViewById(R.id.tvPostMeta);
            tvPostStatus = itemView.findViewById(R.id.tvPostStatus);
            more = itemView.findViewById(R.id.my_post_more);
        }
    }
}
