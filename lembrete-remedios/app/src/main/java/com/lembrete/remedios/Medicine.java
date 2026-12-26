package com.lembrete.remedios;

import java.util.Calendar;
import java.util.TimeZone;

/** One medicine and its schedule. No Android types, so the rules are testable on a PC. */
final class Medicine {
    static final long MINUTE = 60_000L;
    static final long SNOOZE_MS = 10 * MINUTE;
    static final long RING_MS = 5 * MINUTE;
    /** An unanswered dose rings again this long after it started ringing. */
    static final long REPEAT_MS = 10 * MINUTE;
    static final int MAX_INTERVAL_MIN = 30 * 24 * 60;

    int id;
    String name = "";
    int intervalMin;
    /** Epoch ms of the pending dose. It only advances when the user confirms. */
    long nextAt;
    /** Epoch ms of the next time the phone must ring for the pending dose. */
    long ringAt;
    /** Epoch ms of the last confirmed dose, 0 if none yet. */
    long lastTakenAt;
    boolean paused;

    void scheduleDose(long at) {
        nextAt = at;
        ringAt = at;
        paused = false;
    }

    /** Counts from the real intake time, so a late dose never shortens the next gap. */
    void take(long now) {
        lastTakenAt = now;
        scheduleDose(now + intervalMin * MINUTE);
    }

    void snooze(long now) {
        ringAt = now + SNOOZE_MS;
    }

    void markRinging(long now) {
        ringAt = now + REPEAT_MS;
    }

    boolean isDue(long now) {
        return !paused && nextAt <= now + 1000;
    }

    /** Next occurrence of hour:minute strictly after now. */
    static long nextClockTime(long now, int hour, int minute, TimeZone zone) {
        Calendar c = Calendar.getInstance(zone);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= now) {
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        return c.getTimeInMillis();
    }

    /** Returns total minutes, or -1 if the text is not a valid interval. */
    static int parseInterval(String hours, String minutes) {
        try {
            long h = hours.trim().isEmpty() ? 0 : Long.parseLong(hours.trim());
            long m = minutes.trim().isEmpty() ? 0 : Long.parseLong(minutes.trim());
            if (h < 0 || h > 720 || m < 0 || m > 59) {
                return -1;
            }
            long total = h * 60 + m;
            return total >= 1 && total <= MAX_INTERVAL_MIN ? (int) total : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
