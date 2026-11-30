package com.vishalta.ytdownloader;

import java.util.Locale;

/**
 * Timestamp parsing and duration formatting utilities.
 *
 * @author Vishal Tavande
 */
public final class TimeUtils {

    private TimeUtils() {
    }

    public static double parseTimestamp(String value) {
        if (value == null || !value.matches("^\\d{2}:\\d{2}:\\d{2}$")) {
            throw new IllegalArgumentException("Timestamp must use HH:MM:SS format: " + value);
        }

        String[] parts = value.split(":");
        int hours = Integer.parseInt(parts[0]);
        int minutes = Integer.parseInt(parts[1]);
        int seconds = Integer.parseInt(parts[2]);

        if (minutes > 59 || seconds > 59) {
            throw new IllegalArgumentException("Invalid timestamp: " + value
                    + " (MM and SS must be between 00 and 59)");
        }
        return hours * 3600.0 + minutes * 60.0 + seconds;
    }

    public static boolean isValidTimestamp(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            parseTimestamp(value.trim());
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static String formatDuration(long totalSeconds) {
        if (totalSeconds < 60) {
            return totalSeconds + (totalSeconds == 1 ? " second" : " seconds");
        }
        if (totalSeconds < 3600) {
            long minutes = totalSeconds / 60;
            long seconds = totalSeconds % 60;
            if (seconds == 0) {
                return minutes + (minutes == 1 ? " minute" : " minutes");
            }
            return minutes + (minutes == 1 ? " minute " : " minutes ")
                    + seconds + (seconds == 1 ? " second" : " seconds");
        }

        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder duration = new StringBuilder()
                .append(hours).append(hours == 1 ? " hour" : " hours");
        if (minutes > 0) {
            duration.append(" ").append(minutes).append(minutes == 1 ? " minute" : " minutes");
        }
        if (seconds > 0) {
            duration.append(" ").append(seconds).append(seconds == 1 ? " second" : " seconds");
        }
        return duration.toString();
    }

    public static String formatCommandTimestamp(double seconds) {
        if (seconds == Math.rint(seconds)) {
            return String.valueOf((long) seconds);
        }
        return String.format(Locale.ROOT, "%.3f", seconds)
                .replaceFirst("0+$", "")
                .replaceFirst("\\.$", "");
    }

    public static String formatTimestamp(double seconds) {
        return formatCommandTimestamp(seconds);
    }
}
