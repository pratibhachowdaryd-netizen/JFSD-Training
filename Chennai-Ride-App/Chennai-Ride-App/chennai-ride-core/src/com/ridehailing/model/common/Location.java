package com.ridehailing.model.common;

import java.util.Objects;

/**
 * Immutable geographic coordinate with a descriptive label.
 * Value equality is strictly based on latitude and longitude coordinates.
 */
public final class Location {
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final String name;
    private final double latitude;
    private final double longitude;

    public Location(String name, double latitude, double longitude) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Location name cannot be blank");
        }
        if (Double.isNaN(latitude) || Double.isInfinite(latitude)
                || Double.isNaN(longitude) || Double.isInfinite(longitude)) {
            throw new IllegalArgumentException("Coordinates must be finite numbers");
        }
        this.name = name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    /**
     * Straight-line distance in kilometres using the Haversine formula.
     */
    public double distanceTo(Location other) {
        Objects.requireNonNull(other, "Target location cannot be null");
        double dLat = Math.toRadians(other.latitude - this.latitude);
        double dLon = Math.toRadians(other.longitude - this.longitude);
        double lat1 = Math.toRadians(this.latitude);
        double lat2 = Math.toRadians(other.latitude);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public boolean isWithinKm(Location other, double km) {
        if (km < 0) {
            throw new IllegalArgumentException("Distance threshold cannot be negative");
        }
        return distanceTo(other) <= km + 1e-9;
    }

    public boolean isWithinMeters(Location other, double meters) {
        if (meters < 0) {
            throw new IllegalArgumentException("Distance threshold cannot be negative");
        }
        return distanceTo(other) * 1000.0 <= meters + 1e-6;
    }

    /**
     * Returns an intermediate Location interpolated between this point and dest.
     */
    public Location pointTowards(Location dest, double fraction, String pointName) {
        Objects.requireNonNull(dest, "Destination location cannot be null");
        if (fraction < 0.0 || fraction > 1.0) {
            throw new IllegalArgumentException("Fraction must be between 0.0 and 1.0: " + fraction);
        }
        double lat = this.latitude + (dest.latitude - this.latitude) * fraction;
        double lon = this.longitude + (dest.longitude - this.longitude) * fraction;
        return new Location(pointName, lat, lon);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Location other)) return false;
        return Double.compare(this.latitude, other.latitude) == 0
                && Double.compare(this.longitude, other.longitude) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude);
    }

    @Override
    public String toString() {
        return String.format("%s (%.4f, %.4f)", name, latitude, longitude);
    }
}
