package com.ridehailing.notification;

/**
 * Domain events emitted during the ride lifecycle.
 */
public enum RideEvent {
    RIDE_REQUESTED,
    CAPTAIN_ASSIGNED,
    CAPTAIN_ARRIVED,
    RIDE_STARTED,
    DESTINATION_CHANGED,
    RIDE_ENDED_EARLY,
    RIDE_COMPLETED,
    PAYMENT_SUCCESS,
    PAYMENT_FAILED,
    RIDE_CANCELLED
}
