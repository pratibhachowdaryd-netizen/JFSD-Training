package com.ridehailing.time;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Deterministic simulated clock driving all timestamps in the Chennai Ride App.
 */
public final class SimulatedClock {
    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime startTime) {
        this.currentTime = Objects.requireNonNull(startTime, "Start time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot advance clock backwards by " + minutes + " minutes");
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void advanceSeconds(long seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("Cannot advance clock backwards by " + seconds + " seconds");
        }
        this.currentTime = this.currentTime.plusSeconds(seconds);
    }

    public void advanceTo(LocalDateTime targetTime) {
        Objects.requireNonNull(targetTime, "Target time cannot be null");
        if (targetTime.isBefore(this.currentTime)) {
            throw new IllegalArgumentException(
                    "Target time " + targetTime + " cannot be before current time " + this.currentTime);
        }
        this.currentTime = targetTime;
    }

    public void reset(LocalDateTime newTime) {
        this.currentTime = Objects.requireNonNull(newTime, "Time cannot be null");
    }
}
