package com.itismob.s02.group5.animomap.ui.map;

import android.content.Context;
import android.database.Cursor;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.PlacesTable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads the campus places (buildings, food, restrooms, study and hangout areas) from the database.
 *
 * Call loadPlaces() inside AnimoMapDatabase.runInBackground(...), never on the main thread.
 * It also keeps the places it loaded in memory, so getPlaces() and findPlace() can be used
 * anywhere, even on the main thread. Screens call loadPlaces() again when they come back,
 * so places that moderators approve show up on the map.
 */
public class PlaceRepository {

    // Each place joined with the building it is in or beside, so the building's name can be shown.
    // Places are listed in the order they were added: built-in places first, then community places.
    private static final String SELECT_PLACES = "SELECT p._id, p.name, p.short_label, p.subtitle, "
            + "p.category, p.latitude, p.longitude, p.has_marker, parent.name, p.floor, p.room, "
            + "p.description FROM places p "
            + "LEFT JOIN places parent ON parent._id = p.parent_place_id "
            + "ORDER BY p.rowid";

    // How many places the Recently Added row shows.
    private static final int RECENTLY_ADDED_LIMIT = 5;

    // Recently Added: community places a moderator approved, newest first, by the date they went
    // on the map. Pending recommendations never show here: their place row only exists once approved.
    private static final String SELECT_RECENTLY_ADDED = "SELECT _id FROM places "
            + "WHERE source = ? AND published_at IS NOT NULL "
            + "ORDER BY published_at DESC LIMIT " + RECENTLY_ADDED_LIMIT;

    // The places from the last loadPlaces(). Empty until the first load finishes.
    // "volatile" makes a list saved on the background thread visible to the main thread right away.
    private static volatile List<MapPlace> cachedPlaces = Collections.emptyList();
    // The Popular Hotspots (most popular first) and Recently Added places (newest first) of the last load
    private static volatile List<MapPlace> cachedHotspots = Collections.emptyList();
    private static volatile List<MapPlace> cachedRecentlyAdded = Collections.emptyList();

    private final AnimoMapDatabase database;
    private final PlacePopularityRepository popularity;

    public PlaceRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
        popularity = new PlacePopularityRepository(context);
    }

    /*
     * LOAD PLACES: reads every place from the database and remembers the list for getPlaces().
     */
    public List<MapPlace> loadPlaces() {
        // Hotspots depend on recent reviews and votes, so they are looked up on every load
        List<String> hotspotIds = popularity.loadHotspotIds();
        List<MapPlace> places = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(SELECT_PLACES, null)) {
            while (cursor.moveToNext()) {
                String id = cursor.getString(0);
                places.add(new MapPlace(
                        id,
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        MapPlace.Category.valueOf(cursor.getString(4)),
                        cursor.getDouble(5),
                        cursor.getDouble(6),
                        cursor.getInt(7) == 1,
                        cursor.isNull(8) ? "" : cursor.getString(8),   // building name, "" for none
                        cursor.getInt(9),
                        cursor.getString(10),
                        cursor.getString(11),
                        hotspotIds.contains(id)));
            }
        }
        cachedHotspots = Collections.unmodifiableList(placesInOrder(places, hotspotIds));
        cachedPlaces = Collections.unmodifiableList(places);
        cachedRecentlyAdded = loadRecentlyAdded(places);
        return cachedPlaces;
    }

    /*
     * RECENTLY ADDED: reads the IDs of the newest approved community places, then picks those
     * places out of the list that was just loaded, keeping the newest-first order.
     */
    private List<MapPlace> loadRecentlyAdded(List<MapPlace> places) {
        List<MapPlace> recentlyAdded = new ArrayList<>();
        try (Cursor cursor = database.getReadableDatabase().rawQuery(SELECT_RECENTLY_ADDED,
                new String[]{PlacesTable.SOURCE_COMMUNITY})) {
            while (cursor.moveToNext()) {
                MapPlace place = findIn(places, cursor.getString(0));
                if (place != null) {
                    recentlyAdded.add(place);
                }
            }
        }
        return Collections.unmodifiableList(recentlyAdded);
    }

    /** The places from the last loadPlaces(), or an empty list if they haven't loaded yet. */
    public static List<MapPlace> getPlaces() {
        return cachedPlaces;
    }

    /** The Popular Hotspots from the last loadPlaces(), most popular first. */
    public static List<MapPlace> getHotspots() {
        return cachedHotspots;
    }

    /** The newly approved community places from the last loadPlaces(), newest first. */
    public static List<MapPlace> getRecentlyAdded() {
        return cachedRecentlyAdded;
    }

    /** The loaded place with this ID, or null if there is none (or places haven't loaded yet). */
    public static MapPlace findPlace(String id) {
        return findIn(cachedPlaces, id);
    }

    /** The place with this ID in the given list, or null if it isn't there. */
    private static MapPlace findIn(List<MapPlace> places, String id) {
        if (id == null) {
            return null;
        }
        for (MapPlace place : places) {
            if (place.getId().equals(id)) {
                return place;
            }
        }
        return null;
    }

    /** The loaded campus buildings that have their own map marker, for "where am I" pickers. */
    public static List<MapPlace> getBuildings() {
        List<MapPlace> buildings = new ArrayList<>();
        for (MapPlace place : cachedPlaces) {
            if (place.getCategory() == MapPlace.Category.BUILDING && place.hasMapMarker()) {
                buildings.add(place);
            }
        }
        return buildings;
    }

    // The loaded places that match the IDs, in the order of the IDs
    private static List<MapPlace> placesInOrder(List<MapPlace> places, List<String> ids) {
        List<MapPlace> ordered = new ArrayList<>();
        for (String id : ids) {
            for (MapPlace place : places) {
                if (place.getId().equals(id)) {
                    ordered.add(place);
                    break;
                }
            }
        }
        return ordered;
    }
}
