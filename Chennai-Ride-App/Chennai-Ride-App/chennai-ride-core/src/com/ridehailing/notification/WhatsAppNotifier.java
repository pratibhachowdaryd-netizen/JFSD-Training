package com.ridehailing.notification;

import com.ridehailing.model.user.User;
import com.ridehailing.time.SimulatedClock;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * WhatsApp notification channel demonstrating Open/Closed Principle:
 * can be registered in RideService without modifying RideService.
 */
public final class WhatsAppNotifier implements Notifier {
    private static final Set<RideEvent> WHATSAPP_EVENTS = EnumSet.of(
            RideEvent.CAPTAIN_ASSIGNED,
            RideEvent.CAPTAIN_ARRIVED,
            RideEvent.RIDE_COMPLETED,
            RideEvent.PAYMENT_SUCCESS,
            RideEvent.RIDE_CANCELLED
    );

    private final NotificationLog log;
    private final SimulatedClock clock;

    public WhatsAppNotifier(NotificationLog log, SimulatedClock clock) {
        this.log = Objects.requireNonNull(log, "NotificationLog cannot be null");
        this.clock = Objects.requireNonNull(clock, "SimulatedClock cannot be null");
    }

    @Override
    public boolean handles(RideEvent event) {
        return WHATSAPP_EVENTS.contains(event);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        if (handles(event)) {
            log.record(clock.now(), "WHATSAPP", recipient, event, message);
        }
    }
}
