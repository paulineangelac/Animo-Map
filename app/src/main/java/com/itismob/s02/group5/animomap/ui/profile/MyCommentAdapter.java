package com.itismob.s02.group5.animomap.ui.profile;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.itismob.s02.group5.animomap.R;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

final class MyCommentAdapter extends RecyclerView.Adapter<MyCommentAdapter.CommentHolder> {
    private final List<MyComment> comments;
    private final Consumer<MyComment> onSelected;
    private final LongConsumer onDelete;

    MyCommentAdapter(List<MyComment> comments, Consumer<MyComment> onSelected, LongConsumer onDelete) {
        this.comments = comments;
        this.onSelected = onSelected;
        this.onDelete = onDelete;
    }

    @NonNull
    @Override
    public CommentHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new CommentHolder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_my_comment, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull CommentHolder holder, int position) {
        MyComment comment = comments.get(position);
        holder.body.setText(comment.body);
        holder.post.setText(holder.post.getContext().getString(
                R.string.profile_comment_post, comment.postTitle, comment.postedAgo));
        holder.itemView.setOnClickListener(view -> onSelected.accept(comment));
        holder.more.setOnClickListener(view -> ContributionActions.showDeleteMenu(view,
                R.string.contribution_delete_comment, () -> onDelete.accept(comment.id)));
    }

    @Override
    public int getItemCount() {
        return comments.size();
    }

    static final class CommentHolder extends RecyclerView.ViewHolder {
        final TextView body, post;
        final View more;

        CommentHolder(View view) {
            super(view);
            body = view.findViewById(R.id.my_comment_body);
            post = view.findViewById(R.id.my_comment_post);
            more = view.findViewById(R.id.my_comment_more);
        }
    }
}
