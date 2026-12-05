package com.itismob.s02.group5.animomap.ui.groups;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.ui.profile.OtherProfileActivity;

import java.util.List;

/**
 * Shows a group's members in Group Details: profile picture, name, and username from the
 * users and profiles tables, and the campus building they share with this group (demo data).
 * Tapping another member opens their public profile.
 */
public class GroupMemberAdapter extends RecyclerView.Adapter<GroupMemberAdapter.MemberViewHolder> {

    private final GroupItem group;
    private final List<GroupMember> members;

    public GroupMemberAdapter(GroupItem group) {
        this.group = group;
        this.members = group.getMembers();
    }

    @NonNull
    @Override
    public MemberViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_group_member, parent, false);
        return new MemberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MemberViewHolder holder, int position) {
        GroupMember member = members.get(position);
        Context context = holder.itemView.getContext();

        // Name, username, and photo come from the member's row in the users table
        String name = member.getName();
        String shownName = member.isMe() ? context.getString(R.string.group_member_you, name) : name;
        if (member.isOwner()) {
            shownName = context.getString(R.string.group_member_owner, shownName);
        }
        holder.tvName.setText(shownName);
        holder.tvUsername.setText(context.getString(R.string.profile_username_format, member.getUsername()));

        if (TextUtils.isEmpty(member.getPhotoUri())) {
            showInitials(holder, getInitials(name));
        } else {
            holder.ivPhoto.setImageURI(null);   // forces a refresh if the photo changed
            holder.ivPhoto.setImageURI(Uri.parse(member.getPhotoUri()));
            showPhoto(holder, context, name);
        }

        if (member.isMe()) {
            // your row: your own profile is on the Profile tab, so it isn't clickable
            holder.ivChevron.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
        } else {
            // other members: tapping opens their public profile, found by their user ID
            holder.ivChevron.setVisibility(View.VISIBLE);
            holder.itemView.setOnClickListener(v -> OtherProfileActivity.open(context, member.getUserId()));
        }

        bindPresence(holder, context, GroupsDataSource.getPresence(group, member));
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    // Example: "Mika S." becomes "MS"
    private static String getInitials(String name) {
        StringBuilder initials = new StringBuilder();
        for (String word : name.trim().split("\\s+")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials.append(Character.toUpperCase(word.charAt(0)));
            }
        }
        return initials.toString();
    }

    /*
     * PRESENCE: "Gokongwei Hall · Updated 2 minutes ago", or "Not sharing their location".
     */
    private void bindPresence(MemberViewHolder holder, Context context, CampusPresence presence) {
        if (presence == null) {
            holder.tvPresence.setText(R.string.group_member_not_sharing);
            holder.tvPresence.setTextColor(context.getColor(R.color.text_secondary));
            holder.ivPresenceIcon.setVisibility(View.GONE);
        } else {
            holder.tvPresence.setText(context.getString(R.string.group_member_presence,
                    presence.getBuildingName(), presence.getUpdatedAgo(context)));
            holder.tvPresence.setTextColor(context.getColor(R.color.text_primary));
            holder.ivPresenceIcon.setVisibility(View.VISIBLE);
        }
    }

    private void showInitials(MemberViewHolder holder, String initials) {
        holder.tvInitials.setText(initials);
        holder.tvInitials.setVisibility(View.VISIBLE);
        holder.ivPhoto.setVisibility(View.GONE);
    }

    private void showPhoto(MemberViewHolder holder, Context context, String name) {
        holder.ivPhoto.setContentDescription(context.getString(R.string.group_member_avatar_description, name));
        holder.ivPhoto.setVisibility(View.VISIBLE);
        holder.tvInitials.setVisibility(View.GONE);
    }

    static class MemberViewHolder extends RecyclerView.ViewHolder {
        final TextView tvInitials, tvName, tvUsername, tvPresence;
        final ShapeableImageView ivPhoto;
        final ImageView ivPresenceIcon, ivChevron;

        MemberViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvMemberInitials);
            ivPhoto = itemView.findViewById(R.id.ivMemberPhoto);
            tvName = itemView.findViewById(R.id.tvMemberName);
            tvUsername = itemView.findViewById(R.id.tvMemberUsername);
            tvPresence = itemView.findViewById(R.id.tvMemberPresence);
            ivPresenceIcon = itemView.findViewById(R.id.ivMemberPresenceIcon);
            ivChevron = itemView.findViewById(R.id.ivMemberChevron);
        }
    }
}
