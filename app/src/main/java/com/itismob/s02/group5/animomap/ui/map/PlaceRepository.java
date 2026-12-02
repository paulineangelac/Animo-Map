package com.itismob.s02.group5.animomap.ui.map;

import android.content.Context;
import android.database.Cursor;

import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;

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

    // The places from the last loadPlaces(). Empty until the first load finishes.
    // "volatile" makes a list saved on the background thread visible to the main thread right away.
    private static volatile List<MapPlace> cachedPlaces = Collections.emptyList();

    private final AnimoMapDatabase database;

    public PlaceRepository(Context context) {
        database = AnimoMapDatabase.getInstance(context);
    }

    /*
     * LOAD PLACES: reads every place from the database and remembers the list for getPlaces().
     */
    public List<MapPlace> loadPlaces() {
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
                        // One fixed sample hotspot for now. Popular Hotspots will replace this check.
                        CampusMapData.SAMPLE_HOTSPOT_ID.equals(id)));
            }
        }
        cachedPlaces = Collections.unmodifiableList(places);
        return cachedPlaces;
    }

    /** The places from the last loadPlaces(), or an empty list if they haven't loaded yet. */
    public static List<MapPlace> getPlaces() {
        return cachedPlaces;
    }

    /** The loaded place with this ID, or null if there is none (or places haven't loaded yet). */
    public static MapPlace findPlace(String id) {
        if (id == null) {
            return null;
        }
        for (MapPlace place : cachedPlaces) {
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
}
