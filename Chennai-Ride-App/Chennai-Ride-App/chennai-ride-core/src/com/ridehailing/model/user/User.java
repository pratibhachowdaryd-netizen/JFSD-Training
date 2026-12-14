package com.ridehailing.model.user;

import com.ridehailing.model.common.Location;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Abstract base class for platform users (Customers and Captains).
 * Entity equality is strictly based on the unique user id.
 */
public abstract class User {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+91 \\d{5} \\d{5}$");

    private final String id;
    private final String name;
    private final String phone;
    private Location location;
    private int ratingCount;
    private int ratingTotal;

    protected User(String id, String name, String phone, Location initialLocation) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name cannot be blank");
        }
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Phone must match format '+91 98401 23456': " + phone);
        }
        this.id = id.trim();
        this.name = name.trim();
        this.phone = phone.trim();
        this.location = Objects.requireNonNull(initialLocation, "Initial location cannot be null");
        this.ratingCount = 0;
        this.ratingTotal = 0;
    }

    public abstract String getRole();

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public Location getLocation() {
        return location;
    }

    protected final void moveTo(Location newLocation) {
        this.location = Objects.requireNonNull(newLocation, "New location cannot be null");
    }

    protected final void seedPastRatings(int count, int total) {
        if (count < 0 || total < 0 || (count == 0 && total > 0) || total < count || total > count * 5) {
            throw new IllegalArgumentException("Invalid past rating totals: count=" + count + ", total=" + total);
        }
        this.ratingCount = count;
        this.ratingTotal = total;
    }

    public void receiveRating(int stars) {
        if (stars < 1 || stars > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5 stars: " + stars);
        }
        this.ratingCount++;
        this.ratingTotal += stars;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public int getRatingTotal() {
        return ratingTotal;
    }

    public double getAverageRating() {
        return ratingCount == 0 ? 0.0 : (double) ratingTotal / ratingCount;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User other)) return false;
        return this.id.equals(other.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("%s[%s, %s, rating=%.2f (%d)]",
                getRole(), id, name, getAverageRating(), ratingCount);
    }
}
