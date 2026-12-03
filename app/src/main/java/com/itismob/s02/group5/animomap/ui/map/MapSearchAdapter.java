package com.itismob.s02.group5.animomap.ui.map;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.itismob.s02.group5.animomap.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays the lists in the map search panel: matching places, or (when the search box is empty)
 * sections such as recent places, recently added places, and popular hotspots.
 */
public class MapSearchAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnPlaceClickListener {
        void onPlaceClick(MapPlace place);
    }

    /** What the icon of a row shows. */
    public enum Kind { RESULT, RECENT, HOTSPOT }

    private static final int TYPE_HEADING = 0;
    private static final int TYPE_PLACE = 1;

    // One row is either a section heading or a place
    private static class Row {
        final String heading;     // null for a place row
        final MapPlace place;
        final Kind kind;

        Row(String heading, MapPlace place, Kind kind) {
            this.heading = heading;
            this.place = place;
            this.kind = kind;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final List<Row> pendingRows = new ArrayList<>();   // sections being built, not shown yet
    private final OnPlaceClickListener listener;

    public MapSearchAdapter(OnPlaceClickListener listener) {
        this.listener = listener;
    }

    /** Shows one plain list, without headings: search results, or recent places when recent is true. */
    public void setPlaces(List<MapPlace> newPlaces, boolean recent) {
        List<Row> newRows = new ArrayList<>();
        for (MapPlace place : newPlaces) {
            newRows.add(new Row(null, place, recent ? Kind.RECENT : Kind.RESULT));
        }
        showRows(newRows);
    }

    /** Starts a list made of several sections. Add sections, then call showSections(). */
    public void clearSections() {
        pendingRows.clear();
    }

    /** Adds a heading followed by its places. A section with no places is skipped. */
    public void addSection(String heading, List<MapPlace> sectionPlaces, Kind kind) {
        if (sectionPlaces.isEmpty()) { return; }
        pendingRows.add(new Row(heading, null, kind));
        for (MapPlace place : sectionPlaces) {
            pendingRows.add(new Row(null, place, kind));
        }
    }

    public void showSections() {
        showRows(new ArrayList<>(pendingRows));
    }

    // The lists are short and replaced as a whole, so a full refresh is fine here.
    @SuppressLint("NotifyDataSetChanged")
    private void showRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).heading != null ? TYPE_HEADING : TYPE_PLACE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADING) {
            return new HeadingViewHolder(inflater.inflate(R.layout.item_map_search_heading, parent, false));
        }
        return new PlaceViewHolder(inflater.inflate(R.layout.item_map_search_result, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (row.heading != null) {
            ((HeadingViewHolder) holder).heading.setText(row.heading);
            return;
        }
        bindPlace((PlaceViewHolder) holder, row.place, row.kind);
    }

    private void bindPlace(PlaceViewHolder holder, MapPlace place, Kind kind) {
        holder.name.setText(place.getName());
        Context context = holder.itemView.getContext();
        String categoryName = context.getString(MapPlace.categoryLabelRes(place.getCategory()));
        if (place.isHotspot()) {
            categoryName = context.getString(R.string.place_hotspot_category, categoryName);
        }
        String location = place.getLocationLine();
        // "Restroom · Henry Sy Sr. Hall · Floor 3", or just "Building" when there is nothing more to say.
        holder.subtitle.setText(location.equals(categoryName) ? categoryName
                : categoryName + " · " + location);
        if (kind == Kind.RECENT) {
            holder.icon.setImageResource(R.drawable.ic_map_history);
            ImageViewCompat.setImageTintList(holder.icon, null);
            holder.icon.setContentDescription(context.getString(R.string.map_recent_place_description));
        } else if (kind == Kind.HOTSPOT) {
            holder.icon.setImageResource(R.drawable.ic_marker_hotspot);
            ImageViewCompat.setImageTintList(holder.icon, ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.hotspot_amber)));
            holder.icon.setContentDescription(context.getString(R.string.place_hotspot_label));
        } else {
            // Search results show the category symbol so places can be told apart at a glance.
            holder.icon.setImageResource(MapPlace.glyphRes(place));
            ImageViewCompat.setImageTintList(holder.icon, ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.accent_teal)));
            holder.icon.setContentDescription(categoryName);
        }
        holder.itemView.setOnClickListener(view -> listener.onPlaceClick(place));
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class PlaceViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name;
        final TextView subtitle;

        PlaceViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.iv_search_result_icon);
            name = itemView.findViewById(R.id.tv_search_result_name);
            subtitle = itemView.findViewById(R.id.tv_search_result_subtitle);
        }
    }

    static class HeadingViewHolder extends RecyclerView.ViewHolder {
        final TextView heading;

        HeadingViewHolder(@NonNull View itemView) {
            super(itemView);
            heading = itemView.findViewById(R.id.tv_search_section_heading);
        }
    }
}
