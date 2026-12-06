package com.itismob.s02.group5.animomap.ui.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Plans walking routes between campus locations in the Philippines (DLSU Manila and nearby area up to 10km),
 * computes distances, estimated walking times, shortest routes, alternative routes, and validates range.
 */
public final class CampusRoutePlanner {
    private static final double EARTH_RADIUS_METERS = 6371000.0;
    // Average walking speed on campus: ~80 meters per minute
    private static final double METERS_PER_MINUTE = 80.0;

    // DLSU Manila Campus Center coordinates
    public static final double CAMPUS_CENTER_LAT = 14.564794;
    public static final double CAMPUS_CENTER_LNG = 120.993346;
    // Maximum area outside campus in meters (10 km)
    public static final double MAX_NEARBY_RADIUS_METERS = 10000.0;

    private CampusRoutePlanner() { }

    /**
     * Calculates the great-circle distance between two points in meters using the Haversine formula.
     */
    public static double calculateDistanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    /**
     * Calculates the total distance along a multi-point polyline route in meters.
     */
    public static double calculatePolylineDistanceMeters(List<double[]> points) {
        if (points == null || points.size() < 2) { return 0.0; }
        double total = 0.0;
        for (int i = 0; i < points.size() - 1; i++) {
            double[] p1 = points.get(i);
            double[] p2 = points.get(i + 1);
            total += calculateDistanceMeters(p1[0], p1[1], p2[0], p2[1]);
        }
        return total;
    }

    /**
     * Checks whether given coordinates are within the university campus or the 10km nearby area in the Philippines.
     */
    public static boolean isWithinCampusOrNearby(double lat, double lng) {
        double dist = calculateDistanceMeters(CAMPUS_CENTER_LAT, CAMPUS_CENTER_LNG, lat, lng);
        return dist <= MAX_NEARBY_RADIUS_METERS;
    }

    /**
     * Estimates walking time in minutes based on distance in meters.
     */
    public static int estimateWalkingMinutes(double distanceMeters) {
        int minutes = (int) Math.ceil(distanceMeters / METERS_PER_MINUTE);
        return Math.max(1, minutes);
    }

    /**
     * Generates available route options between a starting place and a destination place:
     * 1. Shortest Route: skirts around building pinpoints along main campus walkways.
     * 2. Alternative Route: takes a longer path in a different direction (e.g. outer covered courtyard) ending at the same destination.
     */
    public static List<RouteOption> getRouteOptions(MapPlace from, MapPlace to) {
        Objects.requireNonNull(from, "Starting place cannot be null");
        Objects.requireNonNull(to, "Destination place cannot be null");

        List<RouteOption> options = new ArrayList<>();

        // No route when origin and destination are the same place.
        if (from.getId().equals(to.getId())) {
            return options;
        }

        // No route when the destination is outside the campus or nearby area (10 km).
        if (!isWithinCampusOrNearby(to.getLatitude(), to.getLongitude())) {
            return options;
        }

        double lat1 = from.getLatitude();
        double lng1 = from.getLongitude();
        double lat2 = to.getLatitude();
        double lng2 = to.getLongitude();

        double dLat = lat2 - lat1;
        double dLng = lng2 - lng1;
        double directDist = calculateDistanceMeters(lat1, lng1, lat2, lng2);

        if (directDist < 1.0) {
            List<double[]> samePoints = new ArrayList<>();
            samePoints.add(new double[]{lat1, lng1});
            samePoints.add(new double[]{lat2, lng2});
            options.add(new RouteOption("shortest", "Shortest Route (Main Walkway)", directDist, 1, 0, samePoints));
            return options;
        }

        // Calculate perpendicular unit vector to offset route lines away from direct building center pins
        double norm = Math.sqrt(dLat * dLat + dLng * dLng);
        double pLat = -dLng / norm;
        double pLng = dLat / norm;

        // Main Route: slight offset (~8-10m) to skirt around building pinpoints along main campus walkways
        double mainOffset = 0.00008;
        List<double[]> mainPoints = new ArrayList<>();
        mainPoints.add(new double[]{lat1, lng1});
        mainPoints.add(new double[]{lat1 + 0.3 * dLat + mainOffset * pLat, lng1 + 0.3 * dLng + mainOffset * pLng});
        mainPoints.add(new double[]{lat1 + 0.7 * dLat + mainOffset * pLat, lng1 + 0.7 * dLng + mainOffset * pLng});
        mainPoints.add(new double[]{lat2, lng2});

        double mainDist = calculatePolylineDistanceMeters(mainPoints);
        int mainTime = estimateWalkingMinutes(mainDist);

        options.add(new RouteOption(
                "shortest",
                "Shortest Route (Main Walkway)",
                mainDist,
                mainTime,
                2,
                mainPoints
        ));

        // Alternative Route: wider detour in the opposite direction via outer covered courtyard / ramp path
        if (directDist > 20.0) {
            double altOffset = -0.00035; // ~35-40 meters offset in opposite direction
            List<double[]> altPoints = new ArrayList<>();
            altPoints.add(new double[]{lat1, lng1});
            altPoints.add(new double[]{lat1 + 0.25 * dLat + altOffset * pLat, lng1 + 0.25 * dLng + altOffset * pLng});
            altPoints.add(new double[]{lat1 + 0.75 * dLat + altOffset * pLat, lng1 + 0.75 * dLng + altOffset * pLng});
            altPoints.add(new double[]{lat2, lng2});

            double altDist = calculatePolylineDistanceMeters(altPoints);
            int altTime = estimateWalkingMinutes(altDist);

            options.add(new RouteOption(
                    "fewer_stairs",
                    "Alternative Route (Covered Courtyard / Ramp)",
                    altDist,
                    altTime,
                    0,
                    altPoints
            ));
        }

        return options;
    }
}
