package com.itismob.s02.group5.animomap.ui.map;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.Toast;
import android.widget.TextView;
import android.content.res.ColorStateList;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.data.AnimoMapDatabase;
import com.itismob.s02.group5.animomap.data.Session;
import com.mapbox.bindgen.DataRef;
import com.mapbox.bindgen.Value;
import com.mapbox.common.MapboxOptions;
import com.mapbox.geojson.Point;
import com.mapbox.geojson.Polygon;
import com.mapbox.maps.CameraBoundsOptions;
import com.mapbox.maps.CameraOptions;
import com.mapbox.maps.CameraState;
import com.mapbox.maps.CoordinateBounds;
import com.mapbox.maps.EdgeInsets;
import com.mapbox.maps.Image;
import com.mapbox.maps.MapView;
import com.mapbox.maps.MapboxDelicateApi;
import com.mapbox.maps.MapboxMap;
import com.mapbox.maps.Style;
import com.mapbox.maps.StyleObjectInfo;
import com.mapbox.maps.extension.style.layers.generated.FillLayer;
import com.mapbox.maps.extension.style.layers.generated.RasterLayer;
import com.mapbox.maps.extension.style.layers.properties.generated.TextAnchor;
import com.mapbox.maps.extension.style.sources.generated.GeoJsonSource;
import com.mapbox.maps.extension.style.sources.generated.ImageSource;
import com.mapbox.maps.plugin.animation.CameraAnimationsUtils;
import com.mapbox.maps.plugin.animation.MapAnimationOptions;
import com.mapbox.maps.plugin.gestures.GesturesUtils;
import com.mapbox.maps.plugin.annotation.AnnotationConfig;
import com.mapbox.maps.plugin.annotation.AnnotationsUtils;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotation;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions;
import com.mapbox.maps.extension.style.layers.properties.generated.IconAnchor;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationOptions;
import com.mapbox.maps.plugin.locationcomponent.LocationComponentPlugin;
import com.mapbox.maps.plugin.locationcomponent.LocationComponentUtils;
import com.mapbox.maps.plugin.locationcomponent.OnIndicatorPositionChangedListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Campus map screen: a Mapbox map with place markers, search, filters, and a demo route. */
public class MapFragment extends Fragment {
    private static final String TAG = "MapFragment";
    private static final double FOCUS_ZOOM = 17.5;
    private static final long CAMERA_MS = 600L;
    private static final double MASK_OPACITY = 0.8;
    private static final double MASK_FADE_METERS = 30.0;
    private static final String FADE_SOURCE = "campus-fade-source";
    private static final String PREFS = "animomap_map";
    private static final long PIN_MOVE_MS = 220L;
    // Buildings are numerous, so their badges are smaller than the other categories'.

    private View root, header, controls, pinButton, card;
    private MapView mapView;
    private MapboxMap mapboxMap;
    private CampusMask.Request fadeRequest;
    private PointAnnotationManager markers;
    private PolylineAnnotationManager routeLine;
    private final Map<String, MapPlace> markerPlaces = new HashMap<>();
    private final Map<String, Bitmap> markerIcons = new HashMap<>();
    private EdgeInsets padding = new EdgeInsets(0, 0, 0, 0);
    private EditText search;
    private ImageButton clear, closeSearchButton;
    private LinearLayout searchPanel;
    private TextView searchPrompt, searchHeading, searchEmpty;
    private View recentlyAddedSection;
    private ChipGroup recentlyAddedGroup;
    private MapSearchAdapter searchAdapter;
    // Recently Added: newly approved community places, shown above Recently searched
    private RecentPlaces recentPlaces = new RecentPlaces();
    private boolean suppressSearchChange;
    private OnBackPressedCallback searchBackCallback;
    private TextView title, subtitle, categoryText, hotspotNote;
    private MaterialButton directions, getDirections;
    private PlaceDetailsController details;
    private ChipGroup filters, searchFilters;
    private MapPlace selected;
    // A place to select once the places finish loading (after Android closed the app in the background)
    private String pendingSelectedId;
    private String pendingReviewPlaceId;
    private MapPlace.Category category;
    private boolean demo, routingMode, selectingOrigin, updatingUi, focusRequested;
    private boolean hasSavedState;
    private boolean directionsDisabledForStartingPoint;
    private int selectedRouteIndex = 0;
    private List<RouteOption> currentRouteOptions = new ArrayList<>();
    private int lastMaxCardHeight;
    private float targetPinTranslationY;
    private boolean pinPositionInitialized;
    private boolean gpsRequested, gpsUpdatesRunning, centerOnNextFix;
    private Bitmap userPinIcon;
    private final OnIndicatorPositionChangedListener positionListener = this::onGpsPosition;
    private final ActivityResultLauncher<String[]> locationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (!isAdded() || getView() == null) { return; }
                if (hasLocationPermission()) {
                    startGps();
                } else if (!isHidden()) {
                    Toast.makeText(requireContext(), R.string.map_location_denied, Toast.LENGTH_LONG).show();
                    showLocationPicker();
                }
            });

    private double[] cameraToRestore;
    private OnBackPressedCallback backCallback;
    private ViewTreeObserver.OnGlobalLayoutListener layoutListener;
    private ViewTreeObserver observedTree;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        String token = getString(R.string.mapbox_access_token).trim();
        if (token.isEmpty()) {
            MapboxOptions.setAccessToken("pk.placeholder");
        }
        return inflater.inflate(R.layout.fragment_map, container, false);
    }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        root = view;
        header = view.findViewById(R.id.map_header);
        controls = view.findViewById(R.id.map_controls);
        pinButton = view.findViewById(R.id.btn_map_pin);
        targetPinTranslationY = 0f;
        pinPositionInitialized = false;
        card = view.findViewById(R.id.card_map_place);
        mapView = view.findViewById(R.id.mapbox_map);
        search = view.findViewById(R.id.et_map_search);
        searchPrompt = view.findViewById(R.id.tv_map_search_prompt);
        clear = view.findViewById(R.id.btn_clear_map_search);
        closeSearchButton = view.findViewById(R.id.btn_close_map_search);
        searchPanel = view.findViewById(R.id.map_search_panel);
        searchHeading = view.findViewById(R.id.tv_map_search_results_heading);
        searchEmpty = view.findViewById(R.id.tv_map_search_empty);
        recentlyAddedSection = view.findViewById(R.id.map_recently_added_section);
        recentlyAddedGroup = view.findViewById(R.id.map_recently_added_group);
        title = view.findViewById(R.id.tv_map_place_name);
        ViewCompat.setAccessibilityHeading(title, true);
        subtitle = view.findViewById(R.id.tv_map_place_subtitle);
        categoryText = view.findViewById(R.id.tv_map_place_category);
        hotspotNote = view.findViewById(R.id.tv_map_place_hotspot_note);
        directions = view.findViewById(R.id.btn_map_directions);
        getDirections = view.findViewById(R.id.btn_map_get_directions);
        details = new PlaceDetailsController(view);
        details.setOnContentChangedListener(this::resetCardHeight);
        filters = view.findViewById(R.id.map_filter_group);
        hasSavedState = state != null;
        if (state != null) {
            String savedCategory = state.getString("map.category");
            category = savedCategory == null ? null : MapPlace.Category.valueOf(savedCategory);
            String savedPlaceId = state.getString("map.selected");
            selected = PlaceRepository.findPlace(savedPlaceId);
            // Places may not be loaded yet, so onPlacesLoaded() selects it once they are.
            pendingSelectedId = selected == null ? savedPlaceId : null;
            demo = state.getBoolean("map.demo") && selected != null
                    && CampusMapData.hasDemoRoute(selected.getId());
            routingMode = state.getBoolean("map.routing_mode") && selected != null;
            selectingOrigin = state.getBoolean("map.selecting_origin") && selected != null;
            selectedRouteIndex = state.getInt("map.selected_route_index", 0);
            if (routingMode && selected != null) {
                currentRouteOptions = CampusRoutePlanner.getRouteOptions(getRouteOrigin(), selected);
            }
            cameraToRestore = state.getDoubleArray("map.camera");
            gpsRequested = state.getBoolean("map.gps");
            centerOnNextFix = state.getBoolean("map.center_on_next_fix");
        }
        setupMap();
        setupSearch(view);
        if (state != null && state.getBoolean("map.search_open")) {
            searchPanel.setVisibility(View.VISIBLE);
        }
        updatingUi = true;
        filters.check(filterId());
        updatingUi = false;
        filters.setOnCheckedStateChangeListener((group, ids) -> {
            if (updatingUi || ids.isEmpty()) { return; }
            int id = ids.get(0);
            category = id == R.id.chip_buildings ? MapPlace.Category.BUILDING
                    : id == R.id.chip_food ? MapPlace.Category.FOOD
                    : id == R.id.chip_restrooms ? MapPlace.Category.RESTROOM
                    : id == R.id.chip_study ? MapPlace.Category.STUDY
                    : id == R.id.chip_hangout ? MapPlace.Category.HANGOUT : null;
            syncSearchChips();
            clearSelection();
            showOverview();
        });
        view.findViewById(R.id.btn_map_zoom_in).setOnClickListener(button -> zoomBy(1));
        view.findViewById(R.id.btn_map_zoom_out).setOnClickListener(button -> zoomBy(-1));
        view.findViewById(R.id.btn_map_overview).setOnClickListener(button -> showOverview());
        View myLocation = view.findViewById(R.id.btn_map_my_location);
        myLocation.setOnClickListener(button -> onMyLocationClicked());
        myLocation.setOnLongClickListener(button -> { showLocationPicker(); return true; });
        pinButton.setOnClickListener(button -> {
            clearSelection();
            selectingOrigin = true;
            Toast.makeText(requireContext(), R.string.map_select_starting_point, Toast.LENGTH_SHORT).show();
            render();
            focusRequested = true;
        });
        view.findViewById(R.id.btn_close_map_place).setOnClickListener(button -> clearSelection());
        directions.setOnClickListener(button -> {
            demo = !demo;
            routingMode = false;
            selectingOrigin = false;
            render();
            focusRequested = true;
        });
        getDirections.setOnClickListener(button -> {
            if (selectingOrigin) {
                selectingOrigin = false;
                render();
                focusRequested = true;
            } else if (routingMode) {
                routingMode = false;
                render();
                focusRequested = true;
            } else if (directionsDisabledForStartingPoint) {
                // The button looks disabled; show why instead of computing a route.
                Toast.makeText(requireContext(), R.string.map_route_disabled_starting_point,
                        Toast.LENGTH_SHORT).show();
            } else {
                MapPlace origin = getRouteOrigin();
                // Don't route when the selected place is the starting point itself.
                MapPlace startingPoint = UserLocation.getManualPlace();
                if (origin != null && selected != null && origin.getId().equals(selected.getId())) {
                    return;
                }
                if (startingPoint != null && selected != null
                        && startingPoint.getId().equals(selected.getId())) {
                    Toast.makeText(requireContext(), R.string.map_origin_same_as_destination,
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                routingMode = true;
                demo = false;
                selectedRouteIndex = 0;
                currentRouteOptions = CampusRoutePlanner.getRouteOptions(origin, selected);
                render();
                focusRequested = true;
            }
        });
        backCallback = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
                if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) {
                    hideKeyboard();
                } else if (selectingOrigin) {
                    selectingOrigin = false;
                    render();
                    focusRequested = true;
                } else if (routingMode) {
                    routingMode = false;
                    render();
                    focusRequested = true;
                } else if (demo) {
                    demo = false;
                    render();
                    focusRequested = true;
                } else { clearSelection(); }
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCallback);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), searchBackCallback);
        layoutListener = () -> {
            if (!isAdded() || getView() != root) { return; }
            observedTree = root.getViewTreeObserver();
            if (!updateViewport()) { return; }
            details.revealOwnReviewIfReady();
            if (focusRequested && selected != null) {
                focusRequested = false;
                if (routingMode) { focusOnSelectedRoute(); }
                else if (demo) { focusOnRoute(); }
                else { focusOnPlace(selected); }
            }
        };
        root.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        render();
    }

    @Override public void onResume() {
        super.onResume();
        syncGpsUpdates();
        // Load again every time, so places approved by a moderator appear when the user comes back.
        loadPlaces();
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (getView() == null) { return; }
        updateBackCallbacks();
        syncGpsUpdates();
        if (hidden && search.hasFocus()) { hideKeyboard(); }
    }

    // ---- Places from the database ----

    /** Loads the campus places in the background, then shows them with onPlacesLoaded(). */
    private void loadPlaces() {
        PlaceRepository repository = new PlaceRepository(requireContext());
        View requestedView = root;
        AnimoMapDatabase.runInBackground(() -> {
            repository.loadPlaces();
            Activity activity = getActivity();
            if (activity == null) { return; }
            activity.runOnUiThread(() -> {
                // The screen may have closed or been rebuilt while loading
                if (isAdded() && getView() == requestedView) { onPlacesLoaded(); }
            });
        });
    }

    public void openPlaceReview(String placeId) {
        pendingReviewPlaceId = placeId;
        loadPlaces();
    }

    /**
     * The place list was just rebuilt, so the selected place and recent places are looked up
     * again by ID. Markers and search results are redrawn to include any newly approved places.
     */
    private void onPlacesLoaded() {
        if (pendingReviewPlaceId != null) {
            MapPlace reviewedPlace = PlaceRepository.findPlace(pendingReviewPlaceId);
            pendingReviewPlaceId = null;
            if (reviewedPlace != null) {
                loadRecentPlaces();
                select(reviewedPlace, true);
                details.showOwnReview();
                return;
            }
            Toast.makeText(requireContext(), R.string.profile_review_place_unavailable, Toast.LENGTH_SHORT).show();
        }
        String selectedId = selected != null ? selected.getId() : pendingSelectedId;
        boolean wasSelected = selected != null;
        selected = PlaceRepository.findPlace(selectedId);
        pendingSelectedId = null;
        if (selected == null) {
            demo = false;
            routingMode = false;
            selectingOrigin = false;
        }
        if (!hasSavedState && UserLocation.getManualPlace() == null && selected == null && !selectingOrigin) {
            selectingOrigin = true;
            Toast.makeText(requireContext(), R.string.map_prompt_initial_start, Toast.LENGTH_LONG).show();
        }
        loadRecentPlaces();
        updateSearchResults(search.getText().toString().trim());
        if (wasSelected == (selected != null)) {
            renderMap();   // same place card as before, so only the markers change
        } else {
            render();      // a saved place was restored, or the selected place no longer exists
            focusRequested = selected != null;
        }
    }

    // ---- Mapbox ----

    private void setupMap() {
        String token = getString(R.string.mapbox_access_token).trim();
        if (token.isEmpty() || token.equals("pk.placeholder")) {
            root.findViewById(R.id.tv_map_token_missing).setVisibility(View.VISIBLE);
        }
        mapboxMap = mapView.getMapboxMap();
        // Keep the camera on campus.
        mapboxMap.setBounds(new CameraBoundsOptions.Builder()
                .bounds(new CoordinateBounds(
                        Point.fromLngLat(CampusMapData.WEST, CampusMapData.SOUTH),
                        Point.fromLngLat(CampusMapData.EAST, CampusMapData.NORTH)))
                .minZoom(CampusMapData.MIN_ZOOM)
                .maxZoom(20.0)
                .build());
        if (cameraToRestore != null && cameraToRestore.length == 5) {
            mapboxMap.setCamera(new CameraOptions.Builder()
                    .center(Point.fromLngLat(cameraToRestore[1], cameraToRestore[0]))
                    .zoom(cameraToRestore[2]).bearing(cameraToRestore[3]).pitch(cameraToRestore[4])
                    .build());
            cameraToRestore = null;
        } else {
            mapboxMap.setCamera(overviewCamera());
        }
        // The dark style matches the app's dark design system.
        View requestedView = root;
        MapboxMap requestedMap = mapboxMap;
        requestedMap.loadStyle(Style.DARK, style -> {
            if (getView() != requestedView || mapboxMap != requestedMap || !style.isValid()) return;
            hideBasemapPlaceNames(style);
            addOutsideCampusMask(style, requestedView, requestedMap);
            AnnotationConfig noConfig = null;
            markers = PointAnnotationManagerKt.createPointAnnotationManager(
                    AnnotationsUtils.getAnnotations(mapView), noConfig);
            routeLine = PolylineAnnotationManagerKt.createPolylineAnnotationManager(
                    AnnotationsUtils.getAnnotations(mapView), noConfig);
            markers.setIconAllowOverlap(true);
            markers.setTextOptional(true);
            markers.addClickListener(annotation -> {
                MapPlace place = markerPlaces.get(annotation.getId());
                if (place != null) { onPlaceClicked(place); }
                return true;
            });
            GesturesUtils.getGestures(mapView).addOnMapClickListener(point -> {
                MapPlace place = findNearestPlaceWithMarker(point.latitude(), point.longitude());
                if (place != null) { onPlaceClicked(place); }
                return false;
            });
            renderMap();
        });
    }
    /**
     * The app draws its own markers, so hide the basemap's building, shop and landmark names
     * and keep only street names. Layers are matched by id: every "...label" layer is hidden
     * except the "road" ones.
     */
    private void hideBasemapPlaceNames(Style style) {
        for (StyleObjectInfo layer : style.getStyleLayers()) {
            String id = layer.getId();
            if (id.contains("label") && !id.startsWith("road")) {
                style.setStyleLayerProperty(id, "visibility", Value.valueOf("none"));
            }
        }
    }
    private void addOutsideCampusMask(Style style, View requestedView, MapboxMap requestedMap) {
        int color = ContextCompat.getColor(requireContext(), R.color.bg_primary);
        double w = CampusMapData.WEST, e = CampusMapData.EAST;
        double s = CampusMapData.SOUTH, n = CampusMapData.NORTH;

        List<Point> world = Arrays.asList(
                Point.fromLngLat(-180.0, -85.0), Point.fromLngLat(180.0, -85.0),
                Point.fromLngLat(180.0, 85.0), Point.fromLngLat(-180.0, 85.0),
                Point.fromLngLat(-180.0, -85.0));
        List<Point> bounds = Arrays.asList(
                Point.fromLngLat(w, s), Point.fromLngLat(w, n), Point.fromLngLat(e, n),
                Point.fromLngLat(e, s), Point.fromLngLat(w, s));
        new GeoJsonSource.Builder("campus-mask-source")
                .geometry(Polygon.fromLngLats(Arrays.asList(world, bounds))).build().bindTo(style);
        FillLayer outside = new FillLayer("campus-mask-layer", "campus-mask-source");
        outside.fillColor(color);
        outside.fillOpacity(MASK_OPACITY);
        outside.bindTo(style);

        new ImageSource.Builder(FADE_SOURCE)
                .coordinates(Arrays.asList(
                        Arrays.asList(w, n), Arrays.asList(e, n),
                        Arrays.asList(e, s), Arrays.asList(w, s)))
                .build().bindTo(style);
        // Reserve the same layer position below the markers while the image is prepared.
        RasterLayer layer = new RasterLayer("campus-fade-layer", FADE_SOURCE);
        layer.rasterFadeDuration(0.0);
        layer.bindTo(style);
        cancelFadeRequest();
        fadeRequest = CampusMask.request(color, (int) Math.round(MASK_OPACITY * 255),
                MASK_FADE_METERS, 2.0, fade -> {
                    if (getView() != requestedView || mapboxMap != requestedMap) return;
                    try {
                        if (!style.isValid() || requestedMap.getStyle() != style
                                || !style.styleSourceExists(FADE_SOURCE)) return;
                        String error = style.updateStyleImageSourceImage(FADE_SOURCE,
                                new Image(fade.width, fade.height,
                                        new DataRef(fade.pixelsForUpload()))).getError();
                        if (error == null) {
                            Log.d(TAG, "Campus fade uploaded");
                        } else {
                            Log.w(TAG, "Could not upload the campus fade: " + error);
                        }
                    } catch (RuntimeException | OutOfMemoryError error) {
                        Log.w(TAG, "Could not upload the campus fade", error);
                    }
                });
    }

    private void cancelFadeRequest() {
        if (fadeRequest != null) {
            fadeRequest.cancel();
            fadeRequest = null;
        }
    }
    private CameraOptions overviewCamera() {
        return new CameraOptions.Builder()
                .center(Point.fromLngLat(CampusMapData.CENTER_LNG, CampusMapData.CENTER_LAT))
                .zoom(CampusMapData.OVERVIEW_ZOOM).bearing(0.0).pitch(0.0)
                .build();
    }

    /** Round badge with a symbol per category, so places can be told apart without relying on colour. */
    private Bitmap markerIcon(MapPlace.Category value, boolean isSelected, boolean isHotspot) {
        String key = value.name() + isSelected + isHotspot;
        return markerIcons.computeIfAbsent(key,
                unused -> CampusMarkerIcons.create(requireContext(), value, isSelected, isHotspot));
    }
    private int markerSizeDp(MapPlace.Category value, boolean isSelected) {
        return CampusMarkerIcons.sizeDp(value, isSelected);
    }

    private void renderMap() {
        if (markers == null || routeLine == null) { return; }
        markers.deleteAll();
        routeLine.deleteAll();
        markerPlaces.clear();
        if (demo) {
            List<Point> points = new ArrayList<>();
            for (double[] p : CampusMapData.getDemoRoutePoints()) { points.add(Point.fromLngLat(p[1], p[0])); }
            routeLine.create(new PolylineAnnotationOptions().withPoints(points)
                    .withLineColor(ContextCompat.getColor(requireContext(), R.color.accent_teal))
                    .withLineWidth(6.0));
        } else if (routingMode && !currentRouteOptions.isEmpty() && selectedRouteIndex >= 0 && selectedRouteIndex < currentRouteOptions.size()) {
            RouteOption opt = currentRouteOptions.get(selectedRouteIndex);
            List<Point> points = new ArrayList<>();
            for (double[] p : opt.getPoints()) { points.add(Point.fromLngLat(p[1], p[0])); }
            routeLine.create(new PolylineAnnotationOptions().withPoints(points)
                    .withLineColor(ContextCompat.getColor(requireContext(), R.color.accent_teal))
                    .withLineWidth(6.0));
        }
        List<MapPlace> shown = new ArrayList<>();
        for (MapPlace place : PlaceRepository.getPlaces()) {
            if (CampusMapData.isShownOnMap(place, selected, category, demo)) { shown.add(place); }
        }
        int labelColor = ContextCompat.getColor(requireContext(), R.color.text_primary);
        int haloColor = ContextCompat.getColor(requireContext(), R.color.bg_primary);
        List<PointAnnotationOptions> options = new ArrayList<>();
        for (MapPlace place : shown) {
            boolean isSelected = place == selected;
            options.add(new PointAnnotationOptions()
                    .withPoint(Point.fromLngLat(place.getLongitude(), place.getLatitude()))
                    .withIconImage(markerIcon(place.getCategory(), isSelected, place.isHotspot()))
                    // Hotspots carry a "Hotspot" label so they stand out from ordinary markers.
                    .withTextField(place.isHotspot()
                            ? getString(R.string.place_hotspot_marker_label, place.getShortLabel())
                            : place.getShortLabel())
                    .withTextSize(12.0)
                    .withTextColor(labelColor)
                    .withTextHaloColor(haloColor)
                    .withTextHaloWidth(1.5)
                    .withTextAnchor(TextAnchor.TOP)
                    .withTextOffset(Arrays.asList(0.0,
                            markerSizeDp(place.getCategory(), isSelected) / 2.0 / 12.0 + 0.15))
                    // Lower keys are placed first, so the selected label always wins collisions.
                    .withSymbolSortKey(isSelected ? 0.0 : 1.0));
        }
        List<PointAnnotation> created = markers.create(options);
        for (int i = 0; i < created.size(); i++) {
            markerPlaces.put(created.get(i).getId(), shown.get(i));
        }
        // Manually chosen "I am here" pin, drawn just above the building's marker.
        MapPlace manual = UserLocation.getManualPlace();
        if (manual != null) {
            markers.create(new PointAnnotationOptions()
                    .withPoint(Point.fromLngLat(manual.getLongitude(), manual.getLatitude()))
                    .withIconImage(userPin())
                    .withIconAnchor(IconAnchor.BOTTOM)
                    .withIconOffset(Arrays.asList(0.0, -markerSizeDp(manual.getCategory(), manual == selected) / 2.0))
                    .withSymbolSortKey(-1.0));
        }
    }
    private void moveCamera(CameraOptions camera) {
        MapAnimationOptions options = new MapAnimationOptions.Builder().duration(CAMERA_MS).build();
        CameraAnimationsUtils.getCamera(mapView).easeTo(camera, options, null);
    }
    private void showOverview() {
        moveCamera(new CameraOptions.Builder().center(
                Point.fromLngLat(CampusMapData.CENTER_LNG, CampusMapData.CENTER_LAT))
                .zoom(CampusMapData.OVERVIEW_ZOOM).bearing(0.0).pitch(0.0).build());
    }
    private void zoomBy(double levels) {
        moveCamera(new CameraOptions.Builder()
                .zoom(mapboxMap.getCameraState().getZoom() + levels).build());
    }
    private void focusOnPlace(MapPlace place) {
        moveCamera(new CameraOptions.Builder()
                .center(Point.fromLngLat(place.getLongitude(), place.getLatitude()))
                .zoom(Math.max(mapboxMap.getCameraState().getZoom(), FOCUS_ZOOM))
                .build());
    }

    @OptIn(markerClass = MapboxDelicateApi.class)
    private void focusOnRoute() {
        List<Point> points = new ArrayList<>();
        for (double[] p : CampusMapData.getDemoRoutePoints()) { points.add(Point.fromLngLat(p[1], p[0])); }
        MapPlace origin = PlaceRepository.findPlace(CampusMapData.LASALLE);
        if (origin != null) { points.add(Point.fromLngLat(origin.getLongitude(), origin.getLatitude())); }
        points.add(Point.fromLngLat(selected.getLongitude(), selected.getLatitude()));
        EdgeInsets fit = new EdgeInsets(padding.getTop() + dp(24), padding.getLeft() + dp(24),
                padding.getBottom() + dp(24), padding.getRight() + dp(24));
        CameraOptions camera = mapboxMap.cameraForCoordinates(points, new CameraOptions.Builder().build(),
                fit, 19.0, null);
        moveCamera(camera);
    }

    private MapPlace getRouteOrigin() {
        MapPlace manual = UserLocation.getManualPlace();
        if (manual != null && (selected == null || !manual.getId().equals(selected.getId()))) {
            return manual;
        }
        // No manual starting point, or the selected place is the starting point:
        // fall back to a default so demo routes still work.
        if (selected != null && selected.getId().equals(CampusMapData.LASALLE)) {
            return PlaceRepository.findPlace(CampusMapData.HENRY_SY);
        }
        return PlaceRepository.findPlace(CampusMapData.LASALLE);
    }

    @OptIn(markerClass = MapboxDelicateApi.class)
    private void focusOnSelectedRoute() {
        if (currentRouteOptions.isEmpty() || selectedRouteIndex >= currentRouteOptions.size()) { return; }
        RouteOption opt = currentRouteOptions.get(selectedRouteIndex);
        List<Point> points = new ArrayList<>();
        for (double[] p : opt.getPoints()) { points.add(Point.fromLngLat(p[1], p[0])); }
        MapPlace origin = getRouteOrigin();
        if (origin != null) { points.add(Point.fromLngLat(origin.getLongitude(), origin.getLatitude())); }
        if (selected != null) { points.add(Point.fromLngLat(selected.getLongitude(), selected.getLatitude())); }
        EdgeInsets fit = new EdgeInsets(padding.getTop() + dp(24), padding.getLeft() + dp(24),
                padding.getBottom() + dp(24), padding.getRight() + dp(24));
        CameraOptions camera = mapboxMap.cameraForCoordinates(points, new CameraOptions.Builder().build(),
                fit, 19.0, null);
        moveCamera(camera);
    }

    private void populateRouteOptionsView(LinearLayout container) {
        while (container.getChildCount() > 1) {
            container.removeViewAt(1);
        }
        if (currentRouteOptions.isEmpty()) {
            TextView emptyView = new TextView(requireContext());
            emptyView.setText(R.string.map_route_unavailable);
            emptyView.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            emptyView.setTextSize(14f);
            emptyView.setPadding(0, dp(4), 0, dp(8));
            container.addView(emptyView);
            return;
        }
        for (int i = 0; i < currentRouteOptions.size(); i++) {
            RouteOption opt = currentRouteOptions.get(i);
            boolean isSelected = (i == selectedRouteIndex);

            com.google.android.material.card.MaterialCardView optionCard = new com.google.android.material.card.MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(8);
            optionCard.setLayoutParams(cardParams);
            optionCard.setRadius(dp(12));
            optionCard.setStrokeWidth(isSelected ? dp(2) : dp(1));
            optionCard.setStrokeColor(ContextCompat.getColor(requireContext(),
                    isSelected ? R.color.accent_teal : R.color.surface_elevated));
            optionCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(),
                    isSelected ? R.color.surface_elevated : R.color.bg_primary));
            optionCard.setClickable(true);
            optionCard.setFocusable(true);

            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(12), dp(12), dp(12), dp(12));

            TextView titleView = new TextView(requireContext());
            titleView.setText(opt.getTitle());
            titleView.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
            titleView.setTextSize(14f);
            titleView.setTypeface(null, android.graphics.Typeface.BOLD);
            content.addView(titleView);

            TextView detailsView = new TextView(requireContext());
            String stairsText = opt.getStairCount() == 0 ? getString(R.string.map_route_no_stairs)
                    : getString(R.string.map_route_stairs, opt.getStairCount());
            detailsView.setText(opt.getFormattedDistance() + " · " + opt.getFormattedTime() + " · " + stairsText);
            detailsView.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            detailsView.setTextSize(12f);
            detailsView.setPadding(0, dp(4), 0, 0);
            content.addView(detailsView);

            optionCard.addView(content);

            final int index = i;
            optionCard.setOnClickListener(v -> {
                selectedRouteIndex = index;
                render();
                focusOnSelectedRoute();
            });

            container.addView(optionCard);
        }
    }

    // ---- User location: GPS when permitted, otherwise a manually chosen building ----

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
    private void onMyLocationClicked() {
        if (hasLocationPermission()) {
            startGps();
        } else {
            locationPermission.launch(new String[] {
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION });
        }
    }
    private void startGps() {
        UserLocation.clear();
        renderMap();
        gpsRequested = true;
        centerOnNextFix = true;
        syncGpsUpdates();
    }
    private void stopGps() {
        gpsRequested = false;
        centerOnNextFix = false;
        setGpsUpdatesRunning(false);
    }
    private void syncGpsUpdates() {
        setGpsUpdatesRunning(gpsRequested && !isHidden() && hasLocationPermission());
    }
    private void setGpsUpdatesRunning(boolean running) {
        if (mapView == null || gpsUpdatesRunning == running) { return; }
        // Hiding the Map pauses updates without discarding the user's location preference.
        gpsUpdatesRunning = running;
        LocationComponentPlugin location = LocationComponentUtils.getLocationComponent(mapView);
        if (running) {
            location.setLocationPuck(LocationComponentUtils.createDefault2DPuck(true));
            // The "you are here" pulse is teal, not the default blue.
            location.setPulsingColor(ContextCompat.getColor(requireContext(), R.color.accent_teal));
            location.setEnabled(true);
            location.addOnIndicatorPositionChangedListener(positionListener);
        } else {
            location.removeOnIndicatorPositionChangedListener(positionListener);
            location.setEnabled(false);
        }
    }
    private void onGpsPosition(Point point) {
        if (!gpsUpdatesRunning || !centerOnNextFix || isHidden() || getView() == null) { return; }
        centerOnNextFix = false;
        if (!CampusMapData.isOnCampus(point.latitude(), point.longitude())) {
            // The map is limited to campus, so an off-campus fix cannot be shown.
            stopGps();
            Toast.makeText(requireContext(), R.string.map_location_off_campus, Toast.LENGTH_LONG).show();
            showLocationPicker();
            return;
        }
        moveCamera(new CameraOptions.Builder().center(point)
                .zoom(Math.max(mapboxMap.getCameraState().getZoom(), FOCUS_ZOOM)).build());
    }
    private void showLocationPicker() {
        List<MapPlace> buildings = PlaceRepository.getBuildings();
        String[] names = new String[buildings.size()];
        for (int i = 0; i < names.length; i++) { names[i] = buildings.get(i).getName(); }
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.map_location_picker_title)
                .setItems(names, (d, which) -> setManualLocation(buildings.get(which)))
                .setNegativeButton(android.R.string.cancel, null);
        if (UserLocation.getManualPlaceId() != null) {
            dialog.setNeutralButton(R.string.map_location_clear, (d, which) -> {
                UserLocation.clear();
                renderMap();
            });
        }
        dialog.show();
    }
    private void onPlaceClicked(MapPlace place) {
        if (selectingOrigin) {
            setManualLocation(place);
            selectingOrigin = false;
            select(place, false);
        } else {
            select(place, false);
        }
    }
    private MapPlace findNearestPlaceWithMarker(double lat, double lng) {
        MapPlace nearest = null;
        double minDistanceSq = Double.MAX_VALUE;
        for (MapPlace place : PlaceRepository.getPlaces()) {
            if (!place.hasMapMarker()) continue;
            double dLat = place.getLatitude() - lat;
            double dLng = place.getLongitude() - lng;
            double distSq = dLat * dLat + dLng * dLng;
            if (distSq < minDistanceSq && distSq < 0.0000005) {
                minDistanceSq = distSq;
                nearest = place;
            }
        }
        return nearest;
    }
    private void setManualLocation(MapPlace building) {
        stopGps();
        UserLocation.setManualPlaceId(building.getId());
        renderMap();
        focusOnPlace(building);
        Toast.makeText(requireContext(),
                getString(R.string.map_location_set, building.getName()), Toast.LENGTH_SHORT).show();
    }
    private Bitmap userPin() {
        if (userPinIcon != null) { return userPinIcon; }
        int w = dp(26), h = dp(34);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = w / 2f;
        // White pin with a teal dot: clearly "you", and different from the selected-place ring.
        paint.setColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        Path drop = new Path();
        drop.addCircle(r, r, r, Path.Direction.CW);
        drop.moveTo(r * 0.25f, r * 1.6f);
        drop.lineTo(r, h);
        drop.lineTo(r * 1.75f, r * 1.6f);
        drop.close();
        canvas.drawPath(drop, paint);
        paint.setColor(ContextCompat.getColor(requireContext(), R.color.primary_teal));
        canvas.drawCircle(r, r, r * 0.45f, paint);
        userPinIcon = bitmap;
        return bitmap;
    }

    // ---- Search, selection, and the place card ----

    private void setupSearch(View view) {
        setupSearchFilters(view);
        RecyclerView results = view.findViewById(R.id.rv_map_search_results);
        searchAdapter = new MapSearchAdapter(place -> select(place, true));
        results.setLayoutManager(new LinearLayoutManager(requireContext()));
        results.setAdapter(searchAdapter);
        loadRecentPlaces();
        updateSearchResults("");
        view.findViewById(R.id.map_search_card).setOnClickListener(v -> openSearch());
        searchPrompt.setOnClickListener(v -> openSearch());
        view.findViewById(R.id.btn_map_search_set_location).setOnClickListener(v -> {
            closeSearch();
            showLocationPicker();
        });
        closeSearchButton.setOnClickListener(v -> closeSearch());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!suppressSearchChange) { updateSearchResults(s.toString().trim()); }
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        search.setOnEditorActionListener((textView, action, event) -> {
            hideKeyboard();
            return true;
        });
        clear.setOnClickListener(button -> clearSelection());
        searchBackCallback = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { closeSearch(); }
        };
    }
    /** Category chips inside the search panel. They share the map's filter, so both stay in sync. */
    private void setupSearchFilters(View view) {
        searchFilters = view.findViewById(R.id.map_search_filter_group);
        addSearchChip(R.string.map_filter_all, null);
        addSearchChip(R.string.map_filter_buildings, MapPlace.Category.BUILDING);
        // Same order as the filter row on the map, so both lists read alike.
        addSearchChip(R.string.map_filter_study, MapPlace.Category.STUDY);
        addSearchChip(R.string.map_filter_food, MapPlace.Category.FOOD);
        addSearchChip(R.string.map_filter_restrooms, MapPlace.Category.RESTROOM);
        addSearchChip(R.string.map_filter_hangout, MapPlace.Category.HANGOUT);
        syncSearchChips();
        searchFilters.setOnCheckedStateChangeListener((group, ids) -> {
            if (updatingUi || ids.isEmpty()) { return; }
            Chip chip = group.findViewById(ids.get(0));
            category = (MapPlace.Category) chip.getTag();
            updatingUi = true;
            filters.check(filterId());
            updatingUi = false;
            updateSearchResults(search.getText().toString().trim());
            renderMap();
        });
    }
    private void addSearchChip(int labelRes, MapPlace.Category chipCategory) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_map_filter, searchFilters, false);
        chip.setId(View.generateViewId());
        chip.setText(labelRes);
        chip.setTag(chipCategory);
        searchFilters.addView(chip);
    }
    /** Checks the search chip that matches the current map filter. */
    private void syncSearchChips() {
        boolean wasUpdating = updatingUi;
        updatingUi = true;
        for (int i = 0; i < searchFilters.getChildCount(); i++) {
            Chip chip = (Chip) searchFilters.getChildAt(i);
            if (chip.getTag() == category) { searchFilters.check(chip.getId()); break; }
        }
        updatingUi = wasUpdating;
    }
    /** Loads the logged-in account's last six selected places. Starts empty for a new account. */
    private void loadRecentPlaces() {
        String key = RecentPlaces.prefKey(Session.getCurrentUserId(requireContext()));
        recentPlaces = RecentPlaces.decode(requireContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, ""),
                PlaceRepository.getPlaces());
    }
    private void openSearch() {
        syncSearchChips();
        searchPanel.setVisibility(View.VISIBLE);
        updateBackCallbacks();
        suppressSearchChange = true;
        search.setText("");
        suppressSearchChange = false;
        updateSearchResults("");
        search.requestFocus();
        search.postDelayed(() -> {
            if (!isAdded() || isHidden() || getView() != root
                    || searchPanel.getVisibility() != View.VISIBLE) { return; }
            WindowCompat.getInsetsController(requireActivity().getWindow(), search)
                    .show(WindowInsetsCompat.Type.ime());
        }, 160);
    }
    private void closeSearch() {
        hideKeyboard();
        searchPanel.setVisibility(View.GONE);
        updateBackCallbacks();
        suppressSearchChange = true;
        search.setText("");
        suppressSearchChange = false;
    }
    private void updateBackCallbacks() {
        boolean mapVisible = !isHidden();
        backCallback.setEnabled(mapVisible && (selected != null || selectingOrigin));
        searchBackCallback.setEnabled(mapVisible && searchPanel.getVisibility() == View.VISIBLE);
    }
    private void updateSearchResults(String query) {
        if (query.isEmpty()) {
            showSearchSections();
            return;
        }
        List<MapPlace> matches = new ArrayList<>();
        for (MapPlace place : PlaceRepository.getPlaces()) {
            if (place.matches(query)) { matches.add(place); }
        }
        removeOtherCategories(matches);
        // Best matches first; places that rank the same keep their list order.
        matches.sort(Comparator.comparingInt(place -> place.searchRank(query)));
        searchHeading.setVisibility(View.VISIBLE);
        searchHeading.setText(R.string.map_search_results_heading);
        searchAdapter.setPlaces(matches, false);
        searchEmpty.setText(R.string.map_search_empty);
        searchEmpty.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        showRecentlyAdded(false);
    }
    /**
     * RECENTLY ADDED: places students recommended that a moderator approved, newest first.
     * Shown only while the search box is empty, and it follows the selected filter chip.
     * Tapping one opens it on the map with its marker and details, like a search result.
     */
    private boolean showRecentlyAdded(boolean show) {
        recentlyAddedGroup.removeAllViews();
        if (show) {
            for (MapPlace place : PlaceRepository.getRecentlyAdded()) {
                if (category != null && place.getCategory() != category) { continue; }
                Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_map_recently_added,
                        recentlyAddedGroup, false);
                chip.setText(place.getName());
                chip.setChipIconResource(MapPlace.glyphRes(place));
                chip.setContentDescription(getString(R.string.map_recently_added_description, place.getName()));
                chip.setOnClickListener(v -> select(place, true));
                recentlyAddedGroup.addView(chip);
            }
        }
        boolean hasChips = recentlyAddedGroup.getChildCount() > 0;
        recentlyAddedSection.setVisibility(hasChips ? View.VISIBLE : View.GONE);
        return hasChips;   // true when at least one Recently added chip is showing
    }
    /**
     * The search panel with an empty search box: the student's recent places and the popular
     * hotspots. Recently added places have their own chip row. The lists are separate. The category chips apply to all.
     */
    private void showSearchSections() {
        List<MapPlace> recent = new ArrayList<>(recentPlaces.getPlaces());
        List<MapPlace> hotspots = new ArrayList<>(PlaceRepository.getHotspots());
        removeOtherCategories(recent);
        removeOtherCategories(hotspots);

        searchAdapter.clearSections();
        searchAdapter.addSection(getString(R.string.map_search_recent_heading), recent,
                MapSearchAdapter.Kind.RECENT);
        searchAdapter.addSection(getString(R.string.map_search_hotspots_heading), hotspots,
                MapSearchAdapter.Kind.HOTSPOT);
        searchAdapter.showSections();
        boolean hasRecentlyAdded = showRecentlyAdded(true);

        searchHeading.setVisibility(View.GONE);   // every section has its own heading
        searchEmpty.setText(R.string.map_search_no_recent);
        searchEmpty.setVisibility(recent.isEmpty() && hotspots.isEmpty() && !hasRecentlyAdded
                ? View.VISIBLE : View.GONE);
    }
    /** Keeps only the places of the selected category chip. All places stay when "All" is selected. */
    private void removeOtherCategories(List<MapPlace> places) {
        if (category == null) { return; }
        for (int i = places.size() - 1; i >= 0; i--) {
            if (places.get(i).getCategory() != category) { places.remove(i); }
        }
    }
    private void addRecentPlace(MapPlace place) {
        recentPlaces.add(place);
        String key = RecentPlaces.prefKey(Session.getCurrentUserId(requireContext()));
        requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(key, recentPlaces.encode()).apply();
    }
    private void select(MapPlace place, boolean fromSearch) {
        if (selectingOrigin) {
            closeSearch();
            setManualLocation(place);
            selectingOrigin = false;
        }
        selected = place;
        demo = false;
        routingMode = false;
        selectingOrigin = false;
        updatingUi = true;
        if (fromSearch) {
            // Rooms and indoor places are shown alone, so no category chip applies to them.
            category = place.hasMapMarker() ? place.getCategory() : null;
            filters.check(filterId());
        }
        updatingUi = false;
        addRecentPlace(place);
        closeSearch();
        render();
        focusRequested = true;
        root.requestLayout();
        ViewCompat.setAccessibilityPaneTitle(card, title.getText());
    }
    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (keyboard != null) { keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0); }
        search.clearFocus();
        root.requestFocus();
    }
    private void clearSelection() {
        selected = null;
        demo = false;
        routingMode = false;
        selectingOrigin = false;
        focusRequested = false;
        hideKeyboard();
        render();
    }
    private int filterId() {
        return category == MapPlace.Category.BUILDING ? R.id.chip_buildings
                : category == MapPlace.Category.FOOD ? R.id.chip_food
                : category == MapPlace.Category.RESTROOM ? R.id.chip_restrooms
                : category == MapPlace.Category.STUDY ? R.id.chip_study
                : category == MapPlace.Category.HANGOUT ? R.id.chip_hangout : R.id.chip_all;
    }
    private void render() {
        renderMap();
        clear.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        searchPrompt.setText(selected == null ? getString(R.string.map_search_landing_label)
                : selected.getName());
        card.setVisibility(selected == null ? View.GONE : View.VISIBLE);
        // Filters only matter while browsing; hiding them gives a selected place more map.
        root.findViewById(R.id.map_filter_scroll).setVisibility(selected == null ? View.VISIBLE : View.GONE);
        updateBackCallbacks();
        if (selected != null) {
            if (selectingOrigin) {
                categoryText.setText(R.string.map_select_starting_point_short);
            } else if (demo) {
                categoryText.setText(R.string.map_demo_notice);
            } else if (routingMode) {
                categoryText.setText(getString(R.string.map_directions_subtitle, getRouteOrigin().getName()));
            } else if (selected.isHotspot()) {
                categoryText.setText(getString(R.string.place_hotspot_category,
                        getString(MapPlace.categoryLabelRes(selected.getCategory()))));
            } else {
                categoryText.setText(MapPlace.categoryLabelRes(selected.getCategory()));
            }
            if (routingMode) {
                title.setText(getString(R.string.map_directions_title, getRouteOrigin().getName(), selected.getName()));
                subtitle.setVisibility(View.GONE);
            } else {
                title.setText(demo ? getString(R.string.map_demo_title) : selected.getName());
                String locationLine = selected.getLocationLine();
                subtitle.setText(demo ? getString(R.string.map_demo_subtitle) : locationLine);
                subtitle.setVisibility(!demo && "Building".equals(locationLine) ? View.GONE : View.VISIBLE);
            }
            boolean hasRoute = CampusMapData.hasDemoRoute(selected.getId());
            hotspotNote.setVisibility(selected.isHotspot() && !demo && !routingMode && !selectingOrigin ? View.VISIBLE : View.GONE);
            directions.setVisibility(hasRoute && !routingMode && !selectingOrigin ? View.VISIBLE : View.GONE);
            directions.setText(demo ? R.string.map_back_to_place : R.string.map_preview_demo);
            
            // Gray out Get Directions when the selected place is the starting point:
            // there's nowhere to route to. Other places use the manual location as origin.
            // The button stays clickable so we can show a toast explaining why it's disabled.
            MapPlace startingPoint = UserLocation.getManualPlace();
            boolean isStartingPoint = startingPoint != null
                    && startingPoint.getId().equals(selected.getId());
            directionsDisabledForStartingPoint = isStartingPoint;
            getDirections.setVisibility(demo ? View.GONE : View.VISIBLE);
            // Keep enabled so the click listener can show a toast; gray the tint to look disabled.
            getDirections.setBackgroundTintList(
                    ContextCompat.getColorStateList(requireContext(),
                            (isStartingPoint || selectingOrigin)
                                    ? R.color.surface_elevated : R.color.primary_teal_button));
            getDirections.setText(selectingOrigin ? R.string.map_cancel_origin_selection
                    : (routingMode ? R.string.map_back_to_place_details : R.string.map_get_directions));

            LinearLayout routeOptionsContainer = root.findViewById(R.id.map_route_options_container);
            routeOptionsContainer.setVisibility(routingMode ? View.VISIBLE : View.GONE);

            if (routingMode) {
                details.bind(selected, false);
                populateRouteOptionsView(routeOptionsContainer);
            } else {
                details.bind(selected, !demo);
            }
            resetCardHeight();
            ScrollView body = card.findViewById(R.id.map_place_scroll);
            body.scrollTo(0, 0);
        }
        root.requestLayout();
    }

    /** Lets the place card measure itself again, so it grows or shrinks with its content. */
    private void resetCardHeight() {
        ViewGroup.LayoutParams params = card.getLayoutParams();
        params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        card.setLayoutParams(params);
        root.requestLayout();
    }

    private boolean updateViewport() {
        if (root.getWidth() == 0 || root.getHeight() == 0 || header.getHeight() == 0) { return false; }
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        boolean sideCard = selected != null && landscape;
        LinearLayout headerLayout = (LinearLayout) header;
        int orientation = landscape ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL;
        if (headerLayout.getOrientation() != orientation) {
            headerLayout.setOrientation(orientation);
            headerLayout.setPadding(dp(16), dp(landscape ? 4 : 8),
                    dp(16), dp(landscape ? 4 : 8));
            LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                    landscape ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, dp(52), landscape ? .55f : 0);
            LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(
                    landscape ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, landscape ? .45f : 0);
            filterParams.topMargin = landscape ? 0 : dp(4);
            filterParams.setMarginStart(landscape ? dp(8) : 0);
            root.findViewById(R.id.map_search_card).setLayoutParams(searchParams);
            root.findViewById(R.id.map_filter_scroll).setLayoutParams(filterParams);
            return false;
        }
        LinearLayout controlLayout = (LinearLayout) controls;
        boolean compact = root.getHeight() < dp(200);
        boolean spacesChanged = false;
        for (int i = 0; i < controlLayout.getChildCount(); i++) {
            View child = controlLayout.getChildAt(i);
            if (child instanceof Space) {
                int visibility = compact ? View.GONE : View.VISIBLE;
                if (child.getVisibility() != visibility) {
                    child.setVisibility(visibility);
                    spacesChanged = true;
                }
            }
        }
        if (spacesChanged) { return false; }
        int cardWidth = sideCard ? Math.min(dp(280), (int) (root.getWidth() * .42f))
                : root.getWidth() - dp(32);
        FrameLayout.LayoutParams cardParams = (FrameLayout.LayoutParams) card.getLayoutParams();
        FrameLayout.LayoutParams headerParams = (FrameLayout.LayoutParams) header.getLayoutParams();
        int headerWidth = root.getWidth() - (sideCard ? cardWidth + dp(32) : 0)
                - (landscape ? dp(80) : 0);
        if (cardParams.width != cardWidth || headerParams.width != headerWidth) {
            cardParams.width = cardWidth;
            cardParams.topMargin = dp(sideCard ? 8 : 16);
            cardParams.bottomMargin = dp(sideCard ? 8 : 16);
            cardParams.gravity = Gravity.BOTTOM | (sideCard ? Gravity.END : Gravity.CENTER_HORIZONTAL);
            card.setLayoutParams(cardParams);
            headerParams.width = headerWidth;
            header.setLayoutParams(headerParams);
            return false;
        }
        if (selected != null && card.getHeight() == 0) { return false; }
        int maxCardHeight = sideCard ? root.getHeight() - dp(16)
                : Math.max(dp(64), Math.min((int) (root.getHeight() * .42f),
                root.getHeight() - header.getBottom() - dp(100)));
        // The available height changed (for example the keyboard closed): measure the card freshly.
        if (maxCardHeight != lastMaxCardHeight) {
            lastMaxCardHeight = maxCardHeight;
            if (cardParams.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                cardParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                card.setLayoutParams(cardParams);
                return false;
            }
        }
        if (selected != null && card.getHeight() > maxCardHeight) {
            cardParams.height = maxCardHeight;
            card.setLayoutParams(cardParams);
            return false;
        }
        int right = sideCard ? cardWidth + dp(16) : 0;
        // Controls stay vertically centered and never shift when the place card appears.
        int bottom = 0;
        // Zoom buttons sit at the end edge, beside a landscape card or above a portrait card.
        FrameLayout.LayoutParams controlParams = (FrameLayout.LayoutParams) controls.getLayoutParams();
        int controlsEnd = dp(12) + right;
        if (controlParams.getMarginEnd() != controlsEnd || controlParams.bottomMargin != bottom) {
            controlParams.setMarginEnd(controlsEnd);
            controlParams.bottomMargin = bottom;
            controls.setLayoutParams(controlParams);
        }
        updatePinButtonPosition(sideCard);
        // Camera padding still adjusts so map content stays visible above the card.
        int cameraBottom = selected != null && !sideCard ? card.getHeight() + dp(32) : 0;
        EdgeInsets insets = new EdgeInsets(header.getBottom() + dp(4), dp(16), cameraBottom, right + dp(64));
        if (!insets.equals(padding)) {
            padding = insets;
            mapboxMap.setCamera(new CameraOptions.Builder().padding(padding).build());
        }
        return true;
    }

    /** Moves the bottom-left starting point button up above the portrait place card, or back down when closed. */
    private void updatePinButtonPosition(boolean sideCard) {
        if (pinButton == null || pinButton.getHeight() == 0) { return; }
        float nextTranslationY = 0f;
        if (selected != null && !sideCard) {
            float desiredRise = card.getHeight() + dp(16);
            float maxRise = Math.max(0f, pinButton.getTop() - (header.getBottom() + dp(8)));
            nextTranslationY = -Math.min(desiredRise, maxRise);
        }
        if (!pinPositionInitialized) {
            pinPositionInitialized = true;
            targetPinTranslationY = nextTranslationY;
            pinButton.setTranslationY(nextTranslationY);
            return;
        }
        if (Float.compare(targetPinTranslationY, nextTranslationY) != 0) {
            targetPinTranslationY = nextTranslationY;
            pinButton.animate().cancel();
            pinButton.animate()
                    .translationY(nextTranslationY)
                    .setDuration(PIN_MOVE_MS)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }
    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("map.category", category == null ? null : category.name());
        state.putString("map.selected", selected == null ? null : selected.getId());
        state.putBoolean("map.demo", demo);
        state.putBoolean("map.routing_mode", routingMode);
        state.putBoolean("map.selecting_origin", selectingOrigin);
        state.putInt("map.selected_route_index", selectedRouteIndex);
        state.putBoolean("map.gps", gpsRequested);
        state.putBoolean("map.center_on_next_fix", centerOnNextFix);
        state.putBoolean("map.search_open", searchPanel != null
                && searchPanel.getVisibility() == View.VISIBLE);
        if (mapboxMap != null) {
            CameraState camera = mapboxMap.getCameraState();
            state.putDoubleArray("map.camera", new double[] {camera.getCenter().latitude(),
                    camera.getCenter().longitude(), camera.getZoom(), camera.getBearing(),
                    camera.getPitch()});
        }
    }
    @Override public void onDestroyView() {
        cancelFadeRequest();
        if (observedTree != null && observedTree.isAlive()) {
            observedTree.removeOnGlobalLayoutListener(layoutListener);
        }
        if (root.getViewTreeObserver().isAlive()) {
            root.getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
        }
        setGpsUpdatesRunning(false);
        if (pinButton != null) {
            pinButton.animate().cancel();
            pinButton = null;
        }
        targetPinTranslationY = 0f;
        pinPositionInitialized = false;
        markers = null;
        routeLine = null;
        markerIcons.clear();
        userPinIcon = null;
        markerPlaces.clear();
        super.onDestroyView();
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
