package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manages captain registration, KYC verification, online/offline state, and cash dues settlement.
 */
public class CaptainService {
    private final Map<String, Captain> captains = new LinkedHashMap<>();

    public Captain registerCaptain(String name, String phone, Vehicle vehicle) {
        Captain captain = new Captain(name, phone, vehicle);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain registerCaptain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain registerCaptain(String name, String phone, Vehicle vehicle, double maxPreferredTripKm,
                                   int pastRatingCount, int pastRatingTotal, Money openingDues) {
        Captain captain = new Captain(name, phone, vehicle, maxPreferredTripKm,
                pastRatingCount, pastRatingTotal, openingDues);
        captains.put(captain.getId(), captain);
        return captain;
    }

    public Captain findById(String captainId) {
        Objects.requireNonNull(captainId, "Captain ID cannot be null");
        Captain captain = captains.get(captainId);
        if (captain == null) {
            throw new IllegalArgumentException("Captain not found: " + captainId);
        }
        return captain;
    }

    public void verifyKyc(String captainId) {
        findById(captainId).verifyKyc();
    }

    public void goOnline(String captainId, Location location, LocalDateTime time)
            throws CaptainNotEligibleException {
        findById(captainId).goOnline(location, time);
    }

    public void goOffline(String captainId) throws CaptainBusyException {
        findById(captainId).goOffline();
    }

    public Money settleDues(String captainId) {
        return findById(captainId).settleDues();
    }

    public List<Captain> getAllCaptains() {
        return Collections.unmodifiableList(new ArrayList<>(captains.values()));
    }
}
