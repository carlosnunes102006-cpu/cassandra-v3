package com.lembrete.remedios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.TimeZone;

public class MedicineTest {
    private static final long HOUR = 60 * Medicine.MINUTE;

    private static Medicine every(int hours, long nextAt) {
        Medicine m = new Medicine();
        m.intervalMin = hours * 60;
        m.scheduleDose(nextAt);
        return m;
    }

    @Test
    public void takingLateCountsFromRealIntake() {
        Medicine m = every(6, 10 * HOUR);
        m.take(12 * HOUR);
        assertEquals(18 * HOUR, m.nextAt);
        assertEquals(m.nextAt, m.ringAt);
        assertEquals(12 * HOUR, m.lastTakenAt);
    }

    @Test
    public void unansweredDoseStaysPendingAndRepeats() {
        Medicine m = every(8, HOUR);
        m.markRinging(HOUR);
        assertEquals(HOUR, m.nextAt);
        assertEquals(HOUR + Medicine.REPEAT_MS, m.ringAt);
        assertTrue(m.isDue(2 * HOUR));
    }

    @Test
    public void snoozeMovesOnlyTheRing() {
        Medicine m = every(8, HOUR);
        m.snooze(HOUR);
        assertEquals(HOUR, m.nextAt);
        assertEquals(HOUR + Medicine.SNOOZE_MS, m.ringAt);
    }

    @Test
    public void pausedIsNeverDue() {
        Medicine m = every(6, HOUR);
        m.paused = true;
        assertFalse(m.isDue(100 * HOUR));
    }

    @Test
    public void clockTimeRollsToTomorrow() {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        assertEquals(9 * HOUR, Medicine.nextClockTime(8 * HOUR, 9, 0, utc));
        assertEquals(33 * HOUR, Medicine.nextClockTime(9 * HOUR, 9, 0, utc));
        assertEquals(31 * HOUR, Medicine.nextClockTime(8 * HOUR, 7, 0, utc));
    }

    @Test
    public void intervalParsing() {
        assertEquals(360, Medicine.parseInterval("6", ""));
        assertEquals(90, Medicine.parseInterval("1", "30"));
        assertEquals(-1, Medicine.parseInterval("", ""));
        assertEquals(-1, Medicine.parseInterval("6", "60"));
        assertEquals(-1, Medicine.parseInterval("999999999999", "0"));
        assertEquals(-1, Medicine.parseInterval("x", "0"));
    }
}
