package com.itismob.s02.group5.animomap.ui.map;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.itismob.s02.group5.animomap.data.PlacesTable;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * Checks that PlaceRepository reads the campus places from the database.
 * It only reads, so the app's demo data on the emulator is never changed.
 */
@RunWith(AndroidJUnit4.class)
public class PlaceRepositoryTest {

    private List<MapPlace> places;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        places = new PlaceRepository(context).loadPlaces();
    }

    @Test
    public void loadsEveryBuiltInPlaceWithAMarker() {
        for (MapPlace seed : CampusMapData.getPlaces()) {
            MapPlace loaded = PlaceRepository.findPlace(seed.getId());
            if (!seed.hasMapMarker()) {
                assertNull(seed.getId() + " is a room, which is not in the database", loaded);
                continue;
            }
            assertNotNull(seed.getId(), loaded);
            assertEquals(seed.getName(), loaded.getName());
            assertEquals(seed.getShortLabel(), loaded.getShortLabel());
            assertEquals(seed.getCategory(), loaded.getCategory());
            assertEquals(seed.getLatitude(), loaded.getLatitude(), 0.0000001);
            assertEquals(seed.getLongitude(), loaded.getLongitude(), 0.0000001);
            // The building name comes from the parent place, so search and the place card still show it
            assertEquals(seed.getBuilding(), loaded.getBuilding());
        }
    }

    @Test
    public void loadsTheApprovedCommunityPlaces() {
        MapPlace benches = PlaceRepository.findPlace(PlacesTable.DEMO_CONNON_BENCHES);
        assertNotNull(benches);
        assertEquals(MapPlace.Category.HANGOUT, benches.getCategory());
        assertEquals("Br. Connon Hall", benches.getBuilding());
        assertTrue(benches.matches("connon benches"));
        assertNotNull(PlaceRepository.findPlace(PlacesTable.DEMO_LUGAW_STALL));
    }

    @Test
    public void hotspotsAreTheComputedPopularPlaces() {
        List<MapPlace> hotspots = PlaceRepository.getHotspots();
        assertTrue(hotspots.size() <= PlacePopularityRepository.MAX_HOTSPOTS);
        // A place is flagged as a hotspot exactly when it is in the computed hotspot list
        for (MapPlace place : places) {
            assertEquals(place.getId(), hotspots.contains(place), place.isHotspot());
        }
        // The old fixed sample hotspot is just an ordinary place now
        assertNotNull(PlaceRepository.findPlace(CampusMapData.SAMPLE_HOTSPOT_ID));
    }

    @Test
    public void cacheMatchesTheLastLoad() {
        assertSame(places, PlaceRepository.getPlaces());
        assertNull(PlaceRepository.findPlace(null));
        assertNull(PlaceRepository.findPlace("no_such_place"));
    }

    @Test
    public void buildingsAreOnlyBuildingsWithMarkers() {
        List<MapPlace> buildings = PlaceRepository.getBuildings();
        assertFalse(buildings.isEmpty());
        for (MapPlace building : buildings) {
            assertEquals(MapPlace.Category.BUILDING, building.getCategory());
            assertTrue(building.hasMapMarker());
        }
    }

    @Test
    public void manualLocationAndRecentPlacesUseTheLoadedPlaces() {
        UserLocation.setManualPlaceId(CampusMapData.HENRY_SY);
        assertSame(PlaceRepository.findPlace(CampusMapData.HENRY_SY), UserLocation.getManualPlace());
        UserLocation.clear();

        RecentPlaces recent = RecentPlaces.decode("henry_sy,st_lasalle", places);
        assertEquals(2, recent.getPlaces().size());
        assertSame(PlaceRepository.findPlace("henry_sy"), recent.getPlaces().get(0));
    }
}
