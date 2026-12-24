package com.mehmetbezenk.gununkelimesi;

import java.util.Calendar;

/** Tarih hesapları: hangi gün hangi kelime, günün hangi diliminde hangi örnek. */
final class DayMath {
    /** Her ayın 366 günlük takvimdeki başlangıç sırası (Şubat 29 gün sayılır). */
    static final int[] MONTH_START = {0, 31, 60, 91, 121, 152, 182, 213, 244, 274, 305, 335};

    private DayMath() {}

    /** 1 Ocak = 0 … 31 Aralık = 365. Artık yıl olmasa da 29 Şubat'ın yeri boş kalır, böylece tarih → kelime hep aynıdır. */
    static int slot(Calendar c) {
        return MONTH_START[c.get(Calendar.MONTH)] + c.get(Calendar.DAY_OF_MONTH) - 1;
    }

    /** Gün üçe bölünür: 00–08, 08–16, 16–24. Widget her dilimde başka bir örnek cümle gösterir. */
    static int partOfDay(Calendar c) {
        return c.get(Calendar.HOUR_OF_DAY) / 8;
    }

    /** Bir sonraki dilimin başlangıcı (+5 sn). 16:00'dan sonra ertesi günün 00:00'ı. */
    static long nextBoundary(Calendar now) {
        Calendar x = (Calendar) now.clone();
        int next = (partOfDay(now) + 1) * 8;
        x.set(Calendar.MINUTE, 0);
        x.set(Calendar.SECOND, 5);
        x.set(Calendar.MILLISECOND, 0);
        if (next >= 24) {
            x.add(Calendar.DAY_OF_MONTH, 1);
            x.set(Calendar.HOUR_OF_DAY, 0);
        } else {
            x.set(Calendar.HOUR_OF_DAY, next);
        }
        return x.getTimeInMillis();
    }
}
