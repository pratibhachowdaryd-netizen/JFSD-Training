package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * In-memory audit log of all notifications sent across channels.
 */
public final class NotificationLog {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static final class Entry {
        private final LocalDateTime timestamp;
        private final String channel;
        private final String userId;
        private final String userName;
        private final RideEvent event;
        private final String message;

        public Entry(LocalDateTime timestamp, String channel, String userId,
                     String userName, RideEvent event, String message) {
            this.timestamp = timestamp;
            this.channel = channel;
            this.userId = userId;
            this.userName = userName;
            this.event = event;
            this.message = message;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }

        public String getChannel() {
            return channel;
        }

        public String getUserId() {
            return userId;
        }

        public String getUserName() {
            return userName;
        }

        public RideEvent getEvent() {
            return event;
        }

        public String getMessage() {
            return message;
        }

        @Override
        public String toString() {
            return String.format("[%s][%-8s] -> %s (%s) [%s]: %s",
                    timestamp.format(FMT), channel, userId, userName, event.name(), message);
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public void record(LocalDateTime timestamp, String channel, User recipient, RideEvent event, String message) {
        Objects.requireNonNull(timestamp, "Timestamp cannot be null");
        Objects.requireNonNull(recipient, "Recipient cannot be null");
        Objects.requireNonNull(event, "Event cannot be null");
        entries.add(new Entry(timestamp, channel, recipient.getId(), recipient.getName(), event, message));
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(entries);
    }

    public List<Entry> getForUser(String userId) {
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.getUserId().equals(userId)) {
                result.add(entry);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public String formatForUser(User user) {
        Objects.requireNonNull(user, "User cannot be null");
        List<Entry> userEntries = getForUser(user.getId());
        if (userEntries.isEmpty()) {
            return "  (No notifications for " + user.getName() + ")";
        }
        StringBuilder sb = new StringBuilder();
        for (Entry entry : userEntries) {
            sb.append("  ").append(entry).append(System.lineSeparator());
        }
        return sb.toString();
    }
}
