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
import android.util.Log;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ana ekran widget'ı. Her gün yeni kelime; günün her 8 saatlik diliminde (00, 08, 16) başka örnek cümle.
 * Üç sağlayıcı (küçük, orta, büyük) aynı kodu kullanır; görünüm widget'ın gerçek boyutuna göre seçilir.
 */
public abstract class WordWidget extends AppWidgetProvider {
    static final int S1 = 0, S2 = 1, SMALL = 2, MEDIUM = 3, LARGE = 4, XL = 5;
    static final String[] NAMES = {"S1", "S2", "SMALL", "MEDIUM", "LARGE", "XL"};
    /** Her görünümün taşmadan sığdığı en küçük boyut (dp genişlik, dp yükseklik; yazı boyutu %100 iken). */
    static final float[][] MIN = {{100, 40}, {100, 92}, {100, 162}, {230, 177}, {230, 297}, {230, 398}};
    static final Class<?>[] PROVIDERS = {WidgetSmall.class, WidgetMedium.class, WidgetLarge.class};
    static final String ACTION_REFRESH = "com.mehmetbezenk.gununkelimesi.REFRESH";
    private static final String TAG = "GununKelimesi";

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
        if (allIds(ctx).isEmpty()) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(refreshIntent(ctx));
        }
    }

    static List<int[]> idsByProvider(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        List<int[]> out = new ArrayList<>();
        for (Class<?> c : PROVIDERS) out.add(mgr.getAppWidgetIds(new ComponentName(ctx, c)));
        return out;
    }

    static List<Integer> allIds(Context ctx) {
        List<Integer> out = new ArrayList<>();
        for (int[] ids : idsByProvider(ctx)) for (int id : ids) out.add(id);
        return out;
    }

    /** Tüm widget'ları yeniler ve bir sonraki dilim için alarm kurar. */
    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        Calendar now = Calendar.getInstance();
        List<Integer> ids = allIds(ctx);
        for (int id : ids) update(ctx, mgr, id, now);
        if (!ids.isEmpty()) schedule(ctx);
    }

    static float fontScale(Context ctx) {
        float fs = ctx.getResources().getConfiguration().fontScale;
        return fs > 0 ? fs : 1f;
    }

    static void update(Context ctx, AppWidgetManager mgr, int id, Calendar now) {
        try {
            float fs = fontScale(ctx);
            RemoteViews rv;
            if (Build.VERSION.SDK_INT >= 31) {
                // Android 12+: sistem, widget'ın o anki boyutuna en uygun görünümü kendisi seçer.
                Map<SizeF, RemoteViews> map = new LinkedHashMap<>();
                for (int t = 0; t < MIN.length; t++) map.put(new SizeF(MIN[t][0], MIN[t][1] * fs), build(ctx, t, now));
                rv = new RemoteViews(map);
            } else {
                Bundle o = mgr.getAppWidgetOptions(id);
                int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
                rv = build(ctx, (w > 0 && h > 0) ? pickType(w, h, fs) : MEDIUM, now);
            }
            mgr.updateAppWidget(id, rv);
        } catch (Exception e) {
            Log.e(TAG, "widget update failed", e);
        }
    }

    /** Android 12'nin seçim kuralının aynısı: sığanlar içinde boyuta en yakın olan; hiçbiri sığmazsa en küçüğü. */
    static int pickType(float w, float h, float fs) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int t = 0; t < MIN.length; t++) {
            float mw = MIN[t][0], mh = MIN[t][1] * fs;
            if (Math.ceil(w + 0.01) >= mw && Math.ceil(h + 0.01) >= mh) {
                double d = (w - mw) * (w - mw) + (h - mh) * (h - mh);
                if (d < bestD) {
                    bestD = d;
                    best = t;
                }
            }
        }
        return best < 0 ? S1 : best;
    }

    static RemoteViews build(Context ctx, int type, Calendar now) throws Exception {
        return build(ctx, type, now, DayMath.slot(now), DayMath.partOfDay(now));
    }

    static RemoteViews build(Context ctx, int type, Calendar date, int slot, int part) throws Exception {
        Words.Entry e = Words.at(ctx, slot);
        int n = e.examples.length;
        int idx = part % n;
        String[] ex = e.examples[idx];
        String pkg = ctx.getPackageName();
        RemoteViews rv;
        switch (type) {
            case S1:
                rv = new RemoteViews(pkg, R.layout.widget_s1);
                break;
            case S2:
                rv = new RemoteViews(pkg, R.layout.widget_s2);
                rv.setTextViewText(R.id.pron, e.pron);
                rv.setTextViewText(R.id.example, Words.quoted(ex[0]));
                break;
            case SMALL:
                rv = new RemoteViews(pkg, R.layout.widget_small);
                rv.setTextViewText(R.id.date, Words.dateShortUp(date));
                rv.setTextViewText(R.id.pron, e.pron);
                rv.setTextViewText(R.id.example, Words.quoted(ex[0]));
                break;
            case MEDIUM:
                rv = new RemoteViews(pkg, R.layout.widget_medium);
                rv.setTextViewText(R.id.date, Words.dateLong(date));
                rv.setTextViewText(R.id.pron, e.pron);
                rv.setTextViewText(R.id.pos, Words.posTr(e.pos));
                rv.setTextViewText(R.id.example, Words.quoted(ex[0]));
                rv.setTextViewText(R.id.example_tr, ex[1]);
                break;
            default: {
                rv = new RemoteViews(pkg, type == XL ? R.layout.widget_xl : R.layout.widget_large);
                rv.setTextViewText(R.id.date, Words.dateLong(date));
                rv.setTextViewText(R.id.pron, e.pron);
                rv.setTextViewText(R.id.pos, Words.posTr(e.pos));
                rv.setTextViewText(R.id.example, Words.quoted(ex[0]));
                rv.setTextViewText(R.id.example_tr, ex[1]);
                if (type == XL) {
                    String[] ex2 = e.examples[(idx + 1) % n];
                    rv.setTextViewText(R.id.example2, Words.quoted(ex2[0]));
                    rv.setTextViewText(R.id.example2_tr, ex2[1]);
                }
                int total = Words.count(ctx);
                Words.Entry y = Words.at(ctx, (slot - 1 + total) % total);
                SpannableStringBuilder foot = new SpannableStringBuilder("Dün:  ");
                foot.setSpan(new StyleSpan(Typeface.BOLD), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                foot.append(y.word).append(" — ").append(Words.firstMeaning(y.meaning));
                rv.setTextViewText(R.id.yesterday, foot);
                break;
            }
        }
        rv.setTextViewText(R.id.word, e.word);
        rv.setTextViewText(R.id.meaning, e.meaning);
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
