package com.mehmetbezenk.gununkelimesi;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.SizeF;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ana ekran widget'ı. Her gün yeni kelime; günün her 8 saatlik diliminde (00, 08, 16) başka örnek cümle.
 * Üç sağlayıcı (küçük, orta, büyük) aynı kodu kullanır. Widget'ın gerçek boyutu için görünümler
 * zenginden sadeye denenir; o günün metniyle ölçülüp sığan ilk görünüm seçilir.
 */
public abstract class WordWidget extends AppWidgetProvider {
    static final int S1 = 0, S2 = 1, SMALL = 2, MEDIUM = 3, LARGE = 4, XL = 5, SMALL_BIG = 6, SMALL_TR = 7, MEDIUM_BIG = 8, XL3 = 9;
    static final String[] NAMES = {"S1", "S2", "SMALL", "MEDIUM", "LARGE", "XL", "SMALL_BIG", "SMALL_TR", "MEDIUM_BIG", "XL3"};
    static final int[] LAYOUT = {R.layout.widget_s1, R.layout.widget_s2, R.layout.widget_small, R.layout.widget_medium,
            R.layout.widget_large, R.layout.widget_xl, R.layout.widget_small_big, R.layout.widget_small_tr,
            R.layout.widget_medium_big, R.layout.widget_xl3};
    // Her görünümde hangi alanlar var
    static final int[] EX_COUNT = {0, 1, 1, 1, 1, 2, 1, 1, 1, 3};
    static final boolean[] EX_TR = {false, false, false, true, true, true, false, true, true, true};
    static final int[] DATE = {0, 0, 1, 2, 2, 2, 1, 1, 2, 2}; // 0 yok, 1 "24 ARALIK", 2 "24 Aralık Perşembe"
    static final boolean[] PRON = {false, true, true, true, true, true, true, true, true, true};
    static final boolean[] POS = {false, false, false, true, true, true, false, false, true, true};
    static final boolean[] YESTERDAY = {false, false, false, false, true, true, false, false, false, true};
    static final int[] EX_IDS = {R.id.example, R.id.example2, R.id.example3};
    static final int[] TR_IDS = {R.id.example_tr, R.id.example2_tr, R.id.example3_tr};

    /** Denenme sırası (zenginden sadeye). Geniş: ≥ 230 dp. */
    static final int[] WIDE_ORDER = {XL3, XL, LARGE, MEDIUM_BIG, MEDIUM, S2, S1};
    static final int[] NARROW_ORDER = {SMALL_TR, SMALL_BIG, SMALL, S2, S1};

    /** Başlatıcı boyut bildirmezse (Android 12+): sistemin seçeceği basamaklar, en kötü metne göre (dp, yazı %100). */
    static final int[] FALLBACK = {S1, S2, SMALL, MEDIUM, LARGE, XL};
    static final float[][] MIN = {{100, 40}, {100, 92}, {100, 162}, {230, 177}, {230, 297}, {230, 398}};

    static final Class<?>[] PROVIDERS = {WidgetSmall.class, WidgetMedium.class, WidgetLarge.class};
    static final String ACTION_REFRESH = "com.mehmetbezenk.gununkelimesi.REFRESH";
    static final String TAG = "GununKelimesi";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        Calendar now = Calendar.getInstance();
        for (int id : ids) update(ctx, mgr, id, now);
        schedule(ctx);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        update(ctx, mgr, id, Calendar.getInstance());
    }

    @Override
    public void onDisabled(Context ctx) {
        if (allIds(ctx).isEmpty() && !LockNote.enabled(ctx)) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(refreshIntent(ctx));
        }
    }

    static List<Integer> allIds(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        List<Integer> out = new ArrayList<>();
        for (Class<?> c : PROVIDERS) for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, c))) out.add(id);
        return out;
    }

    /** Tüm widget'ları yeniler ve bir sonraki dilim için alarm kurar. */
    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        Calendar now = Calendar.getInstance();
        List<Integer> ids = allIds(ctx);
        for (int id : ids) update(ctx, mgr, id, now);
        boolean note = LockNote.enabled(ctx);
        if (note) LockNote.post(ctx);
        if (!ids.isEmpty() || note) schedule(ctx);
    }

    static float fontScale(Context ctx) {
        float fs = ctx.getResources().getConfiguration().fontScale;
        return fs > 0 ? fs : 1f;
    }

    @SuppressWarnings("deprecation")
    static void update(Context ctx, AppWidgetManager mgr, int id, Calendar now) {
        try {
            int slot = DayMath.slot(now), part = DayMath.partOfDay(now);
            Bundle o = mgr.getAppWidgetOptions(id);
            RemoteViews rv;
            if (Build.VERSION.SDK_INT >= 31) {
                ArrayList<SizeF> sizes = o == null ? null : o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
                Map<SizeF, RemoteViews> map = new LinkedHashMap<>();
                if (sizes != null && !sizes.isEmpty()) {
                    // Başlatıcının bildirdiği her gerçek boyut (dikey, yatay…) için ölçülüp seçilmiş görünüm
                    for (SizeF s : sizes) {
                        if (map.size() >= 16 || map.containsKey(s)) continue;
                        Chosen c = choose(ctx, s.getWidth(), s.getHeight(), now, slot, part);
                        map.put(s, c.views);
                        Log.i(TAG, "widget " + id + " " + s + " -> " + NAMES[c.type]);
                    }
                } else {
                    float fs = fontScale(ctx);
                    for (int i = 0; i < FALLBACK.length; i++) {
                        map.put(new SizeF(MIN[i][0], MIN[i][1] * fs), build(ctx, FALLBACK[i], now, slot, part));
                    }
                    Log.i(TAG, "widget " + id + " no sizes, fallback map");
                }
                rv = new RemoteViews(map);
            } else {
                // Android 8–11: dikey konumdaki boyut
                int w = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
                if (w <= 0 || h <= 0) {
                    w = 250;
                    h = 180;
                }
                Chosen c = choose(ctx, w, h, now, slot, part);
                rv = c.views;
                Log.i(TAG, "widget " + id + " " + w + "x" + h + " -> " + NAMES[c.type]);
            }
            mgr.updateAppWidget(id, rv);
        } catch (Exception e) {
            Log.e(TAG, "widget update failed", e);
        }
    }

    static final class Chosen {
        final int type;
        final RemoteViews views;

        Chosen(int type, RemoteViews views) {
            this.type = type;
            this.views = views;
        }
    }

    /**
     * Ölçüm için "uzunca bir gün": metinlerin %90'ı bundan kısa. Görünüm hem buna hem günün üç örneğine
     * göre seçilir; böylece aynı boyuttaki widget hep aynı düzende kalır, gün içinde de değişmez.
     */
    static final Words.Entry REF = new Words.Entry();

    static {
        REF.word = "cut corners";
        REF.pos = "idm";
        REF.pron = "kat KOR-nırz";
        REF.meaning = "pazarlık etmek, müzakere etmek";
        String[] ex = {"Saving a little every month pays off *in the long run*.", "Araba kullanmayı öğrenmek benim için gerçek bir zorluktu."};
        REF.examples = new String[][]{ex, ex, ex};
    }

    /** w×h dp alana sığan en zengin görünüm (sonuç gün ve boyut başına saklanır). */
    static Chosen choose(Context ctx, float wDp, float hDp, Calendar date, int slot, int part) throws Exception {
        return choose(ctx, wDp, hDp, date, slot, part, true);
    }

    static Chosen choose(Context ctx, float wDp, float hDp, Calendar date, int slot, int part, boolean useCache) throws Exception {
        Words.Entry e = Words.at(ctx, slot);
        int total = Words.count(ctx);
        Words.Entry y = Words.at(ctx, (slot - 1 + total) % total);
        int idx = part % e.examples.length;
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        String key = String.format(java.util.Locale.ROOT, "%.0fx%.0f@%.2f/%.3f", wDp, hDp, fontScale(ctx), dm.density);
        android.content.SharedPreferences sp = ctx.getSharedPreferences("widget_layout", Context.MODE_PRIVATE);
        long installed = 0;
        try {
            installed = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime;
        } catch (Exception ignored) {
            // yoksa yalnızca güne göre
        }
        String day = slot + ":" + installed; // yeni gün ya da yeni sürüm → yeniden ölç
        int type = -1;
        if (useCache) {
            if (!day.equals(sp.getString("day", ""))) sp.edit().clear().putString("day", day).apply();
            type = sp.getInt(key, -1);
        }
        if (type < 0 || type >= LAYOUT.length) {
            type = pick(ctx, wDp, hDp, date, e, y);
            if (useCache) sp.edit().putInt(key, type).apply();
        }
        return new Chosen(type, build(ctx, type, date, e, idx, y));
    }

    static int pick(Context ctx, float wDp, float hDp, Calendar date, Words.Entry e, Words.Entry y) {
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int wPx = Math.max(1, Math.round(wDp * dm.density));
        int hPx = Math.round((hDp - 2) * dm.density); // 2 dp pay
        int[] order = wDp >= 230 ? WIDE_ORDER : NARROW_ORDER;
        for (int t : order) {
            try {
                if (naturalHeight(ctx, build(ctx, t, date, REF, 0, y), wPx) > hPx) continue;
                int n = e.examples.length;
                int starts = (EX_COUNT[t] == 0 || EX_COUNT[t] >= n) ? 1 : n;
                boolean ok = true;
                for (int k = 0; k < starts && ok; k++) ok = naturalHeight(ctx, build(ctx, t, date, e, k, y), wPx) <= hPx;
                if (ok) return t;
            } catch (Exception ex) {
                // ölçülemezse en kötü metne göre hesaplanmış eşiklerle karar ver
                for (int i = 0; i < FALLBACK.length; i++) {
                    if (FALLBACK[i] == t && wDp >= MIN[i][0] && hDp >= MIN[i][1] * fontScale(ctx)) return t;
                }
            }
        }
        return order[order.length - 1];
    }

    /** Görünümü bu süreçte kurup verilen genişlikte ölçer: içeriğin gerçekte istediği yükseklik (px). */
    static int naturalHeight(Context ctx, RemoteViews rv, int wPx) {
        // Uygulama bağlamı: başlatıcının widget'ı çizerken kullandığı varsayılan temayla aynı
        Context app = ctx.getApplicationContext();
        FrameLayout parent = new FrameLayout(app);
        View v = rv.apply(app, parent);
        v.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return v.getMeasuredHeight();
    }

    static RemoteViews build(Context ctx, int type, Calendar date, int slot, int part) throws Exception {
        Words.Entry e = Words.at(ctx, slot);
        int total = Words.count(ctx);
        return build(ctx, type, date, e, part % e.examples.length, Words.at(ctx, (slot - 1 + total) % total));
    }

    static RemoteViews build(Context ctx, int type, Calendar date, Words.Entry e, int idx, Words.Entry y) {
        int n = e.examples.length;
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), LAYOUT[type]);
        rv.setTextViewText(R.id.word, e.word);
        // Dar widget'ta deyimler ("once in a blue moon") çok küçülmesin: iki satıra inebilsin
        if ((type == SMALL || type == SMALL_BIG || type == SMALL_TR) && e.word.indexOf(' ') > 0) {
            rv.setInt(R.id.word, "setMaxLines", 2);
        }
        rv.setTextViewText(R.id.meaning, e.meaning);
        if (DATE[type] == 1) rv.setTextViewText(R.id.date, Words.dateShortUp(date));
        if (DATE[type] == 2) rv.setTextViewText(R.id.date, Words.dateLong(date));
        if (PRON[type]) rv.setTextViewText(R.id.pron, e.pron);
        if (POS[type]) rv.setTextViewText(R.id.pos, Words.posTr(e.pos));
        for (int k = 0; k < EX_COUNT[type] && k < n; k++) {
            String[] x = e.examples[(idx + k) % n];
            rv.setTextViewText(EX_IDS[k], Words.quoted(x[0]));
            if (EX_TR[type]) rv.setTextViewText(TR_IDS[k], x[1]);
        }
        if (YESTERDAY[type]) {
            SpannableStringBuilder foot = new SpannableStringBuilder("Dün:  ");
            foot.setSpan(new StyleSpan(Typeface.BOLD), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            foot.append(y.word).append(" — ").append(Words.firstMeaning(y.meaning));
            rv.setTextViewText(R.id.yesterday, foot);
        }
        Intent open = new Intent(ctx, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 1, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(android.R.id.background, pi);
        return rv;
    }

    private static PendingIntent refreshIntent(Context ctx) {
        Intent i = new Intent(ctx, Refresher.class).setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Bir sonraki dilimin başında (00:00, 08:00, 16:00) yenile. Telefon uykudaysa ekran açılınca çalışır; pili yormaz. */
    static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setWindow(AlarmManager.RTC, DayMath.nextBoundary(Calendar.getInstance()), 10 * 60 * 1000L, refreshIntent(ctx));
    }
}
