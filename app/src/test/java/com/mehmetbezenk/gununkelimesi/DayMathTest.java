package com.mehmetbezenk.gununkelimesi;

import static org.junit.Assert.assertEquals;

import java.util.Calendar;
import java.util.GregorianCalendar;

import org.junit.Test;

public class DayMathTest {
    private static Calendar at(int y, int m, int d, int h, int min) {
        return new GregorianCalendar(y, m - 1, d, h, min, 0);
    }

    @Test
    public void slotsMatchIphoneVersion() {
        assertEquals(0, DayMath.slot(at(2026, 1, 1, 9, 0)));
        assertEquals(59, DayMath.slot(at(2028, 2, 29, 9, 0)));
        assertEquals(60, DayMath.slot(at(2026, 3, 1, 9, 0)));
        assertEquals(60, DayMath.slot(at(2028, 3, 1, 9, 0)));
        assertEquals(358, DayMath.slot(at(2026, 12, 24, 20, 0)));
        assertEquals(365, DayMath.slot(at(2026, 12, 31, 23, 59)));
    }

    @Test
    public void partsOfDay() {
        assertEquals(0, DayMath.partOfDay(at(2026, 12, 24, 0, 0)));
        assertEquals(0, DayMath.partOfDay(at(2026, 12, 24, 7, 59)));
        assertEquals(1, DayMath.partOfDay(at(2026, 12, 24, 8, 0)));
        assertEquals(2, DayMath.partOfDay(at(2026, 12, 24, 23, 59)));
    }

    @Test
    public void nextBoundary() {
        assertEquals(at(2026, 12, 24, 16, 0).getTimeInMillis() + 5000, DayMath.nextBoundary(at(2026, 12, 24, 9, 30)));
        assertEquals(at(2026, 12, 25, 0, 0).getTimeInMillis() + 5000, DayMath.nextBoundary(at(2026, 12, 24, 20, 52)));
        assertEquals(at(2027, 1, 1, 0, 0).getTimeInMillis() + 5000, DayMath.nextBoundary(at(2026, 12, 31, 16, 0)));
    }
}
