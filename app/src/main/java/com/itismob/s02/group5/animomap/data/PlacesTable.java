package com.itismob.s02.group5.animomap.data;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

import com.itismob.s02.group5.animomap.ui.map.CampusMapData;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;

import java.util.HashMap;
import java.util.Map;

/**
 * The places table: every campus place (buildings, rooms, food, restrooms, study and hangout areas).
 * Map, Community, Groups, and Routes all point to places by their ID, for example "henry_sy".
 */
public final class PlacesTable {

    public static final String TABLE_NAME = "places";

    public static final String COLUMN_ID = "_id";                     // text ID, the same as CampusMapData
    public static final String COLUMN_NAME = "name";
    public static final String COLUMN_SHORT_LABEL = "short_label";    // short or alternative name, e.g. "Goks"
    public static final String COLUMN_SUBTITLE = "subtitle";
    public static final String COLUMN_CATEGORY = "category";          // one of the MapPlace.Category names
    public static final String COLUMN_LATITUDE = "latitude";
    public static final String COLUMN_LONGITUDE = "longitude";
    public static final String COLUMN_HAS_MARKER = "has_marker";      // 1 = own marker, 0 = inside a building
    public static final String COLUMN_PARENT_PLACE_ID = "parent_place_id";  // the building it is in or beside, null for none
    public static final String COLUMN_FLOOR = "floor";                // 0 when not inside a building
    public static final String COLUMN_ROOM = "room";                  // e.g. "G301", "" when not a room
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_SOURCE = "source";              // one of the SOURCE_ values below
    public static final String COLUMN_PUBLISHED_AT = "published_at";  // when a community place went on the map, null for built-in

    // Built-in places come with the app. Community places are approved New Place Recommendations.
    public static final String SOURCE_BUILT_IN = "BUILT_IN";
    public static final String SOURCE_COMMUNITY = "COMMUNITY";

    // IDs of the demo community places (approved recommendations in PostsTable)
    public static final String DEMO_LUGAW_STALL = "community_agno_lugaw";
    public static final String DEMO_CONNON_BENCHES = "community_connon_benches";

    // parent_place_id points to another place. If that place is deleted, the link is cleared.
    public static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " ("
            + COLUMN_ID + " TEXT PRIMARY KEY, "
            + COLUMN_NAME + " TEXT NOT NULL, "
            + COLUMN_SHORT_LABEL + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_SUBTITLE + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_CATEGORY + " TEXT NOT NULL CHECK (" + COLUMN_CATEGORY
            + " IN ('BUILDING', 'FOOD', 'RESTROOM', 'STUDY', 'HANGOUT')), "
            + COLUMN_LATITUDE + " REAL NOT NULL, "
            + COLUMN_LONGITUDE + " REAL NOT NULL, "
            + COLUMN_HAS_MARKER + " INTEGER NOT NULL DEFAULT 1 CHECK (" + COLUMN_HAS_MARKER + " IN (0, 1)), "
            + COLUMN_PARENT_PLACE_ID + " TEXT REFERENCES " + TABLE_NAME + "(" + COLUMN_ID + ") ON DELETE SET NULL, "
            + COLUMN_FLOOR + " INTEGER NOT NULL DEFAULT 0, "
            + COLUMN_ROOM + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_DESCRIPTION + " TEXT NOT NULL DEFAULT '', "
            + COLUMN_SOURCE + " TEXT NOT NULL DEFAULT '" + SOURCE_BUILT_IN + "' CHECK ("
            + COLUMN_SOURCE + " IN ('" + SOURCE_BUILT_IN + "', '" + SOURCE_COMMUNITY + "')), "
            + COLUMN_PUBLISHED_AT + " INTEGER)";

    private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

    private PlacesTable() {
    }

    /*
     * DEMO PLACES: the places in CampusMapData that have a map marker, plus two approved community places.
     * Copying from CampusMapData keeps the IDs exactly the same as the ones the map already uses.
     * Map styling, camera settings, and the campus outline stay in CampusMapData.
     */
    static void insertDemoPlaces(SQLiteDatabase db) {
        // Rooms and indoor places only know their building's name, so look up the building's ID by name
        Map<String, String> buildingIdsByName = new HashMap<>();
        for (MapPlace place : CampusMapData.getPlaces()) {
            if (place.getCategory() == MapPlace.Category.BUILDING && place.getBuilding().isEmpty()) {
                buildingIdsByName.put(place.getName(), place.getId());
            }
        }

        for (MapPlace place : CampusMapData.getPlaces()) {
            // Indoor rooms are no longer in scope, so CampusMapData's placeholder classrooms and
            // indoor facilities (the places without their own marker) are not added.
            if (!place.hasMapMarker()) {
                continue;
            }
            ContentValues values = new ContentValues();
            values.put(COLUMN_ID, place.getId());
            values.put(COLUMN_NAME, place.getName());
            values.put(COLUMN_SHORT_LABEL, place.getShortLabel());
            values.put(COLUMN_SUBTITLE, place.getSubtitle());
            values.put(COLUMN_CATEGORY, place.getCategory().name());
            values.put(COLUMN_LATITUDE, place.getLatitude());
            values.put(COLUMN_LONGITUDE, place.getLongitude());
            values.put(COLUMN_HAS_MARKER, place.hasMapMarker() ? 1 : 0);
            values.put(COLUMN_PARENT_PLACE_ID, buildingIdsByName.get(place.getBuilding()));  // null if none
            values.put(COLUMN_FLOOR, place.getFloor());
            values.put(COLUMN_ROOM, place.getRoom());
            values.put(COLUMN_DESCRIPTION, place.getDescription());
            values.put(COLUMN_SOURCE, SOURCE_BUILT_IN);
            db.insertOrThrow(TABLE_NAME, null, values);
        }

        // Approved New Place Recommendations (PostsTable posts 3 and 11). Coordinates are approximate.
        long now = System.currentTimeMillis();
        insertCommunityPlace(db, DEMO_LUGAW_STALL, "Lugaw stall on Agno St.", "Lugaw", "Agno St.",
                MapPlace.Category.FOOD, 14.56585, 120.99220, null,
                "Cheap, filling lugaw near the Agno gate.", now - 6 * DAY_MILLIS);
        insertCommunityPlace(db, DEMO_CONNON_BENCHES, "Garden benches by Br. Connon Hall", "Connon Benches",
                "Br. Connon Hall", MapPlace.Category.HANGOUT, 14.56392, 120.99320, "connon",
                "Shaded benches beside the garden. A good place to wait for friends.", now - 2 * DAY_MILLIS);
    }

    // ---------- Helpers ----------

    private static void insertCommunityPlace(SQLiteDatabase db, String id, String name, String shortLabel,
                                             String subtitle, MapPlace.Category category,
                                             double latitude, double longitude, String parentPlaceId,
                                             String description, long publishedAt) {
        ContentValues values = new ContentValues();
        values.put(COLUMN_ID, id);
        values.put(COLUMN_NAME, name);
        values.put(COLUMN_SHORT_LABEL, shortLabel);
        values.put(COLUMN_SUBTITLE, subtitle);
        values.put(COLUMN_CATEGORY, category.name());
        values.put(COLUMN_LATITUDE, latitude);
        values.put(COLUMN_LONGITUDE, longitude);
        values.put(COLUMN_HAS_MARKER, 1);
        values.put(COLUMN_PARENT_PLACE_ID, parentPlaceId);
        values.put(COLUMN_DESCRIPTION, description);
        values.put(COLUMN_SOURCE, SOURCE_COMMUNITY);
        values.put(COLUMN_PUBLISHED_AT, publishedAt);
        db.insertOrThrow(TABLE_NAME, null, values);
    }
}
