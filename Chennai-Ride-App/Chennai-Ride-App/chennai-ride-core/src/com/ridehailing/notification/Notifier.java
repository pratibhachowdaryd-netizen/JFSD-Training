package com.ridehailing.notification;

import com.ridehailing.model.user.User;

/**
 * Notification channel contract. Implementations declare which events they handle
 * so RideService never checks concrete notifier types.
 */
public interface Notifier {
    void notify(User recipient, RideEvent event, String message);

    default boolean handles(RideEvent event) {
        return true;
    }
}
