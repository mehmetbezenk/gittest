package com.mehmetbezenk.gununkelimesi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.Calendar;

/**
 * Kilit ekranında duran "günün kelimesi" bildirimi. Sabit (ongoing) gönderilir; kullanıcı yine de
 * kaydırıp silerse (Android 14+ kilit açıkken izin veriyor) hemen yeniden konur. Yalnızca uygulamadaki
 * düğmeyle kapanır.
 */
final class LockNote {
    static final String CHANNEL = "kilit_kelime";
    static final int ID = 1;
    static final String ACTION_DISMISSED = "com.mehmetbezenk.gununkelimesi.NOTE_DISMISSED";
    private static final String PREFS = "settings", KEY = "lock_note";

    private LockNote() {}

    static boolean enabled(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
    }

    static void setEnabled(Context ctx, boolean on) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply();
        if (on) post(ctx);
        else cancel(ctx);
        WordWidget.updateAll(ctx);
    }

    /** Bildirim izni var mı ve kanal kapatılmamış mı */
    static boolean allowed(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null || !nm.areNotificationsEnabled()) return false;
        NotificationChannel ch = nm.getNotificationChannel(CHANNEL);
        return ch == null || ch.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void cancel(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(ID);
    }

    private static void ensureChannel(NotificationManager nm) {
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        // Varsayılan önem (sessiz bölüme düşmesin, kilit ekranında görünsün) ama ses ve titreşim yok
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Kilit ekranında günün kelimesi", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Günün kelimesini kilit ekranında sabit olarak gösterir.");
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.enableLights(false);
        ch.setShowBadge(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    static void post(Context ctx) {
        if (!enabled(ctx)) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;
        try {
            ensureChannel(nm);
            Calendar now = Calendar.getInstance();
            Words.Entry e = Words.forDate(ctx, now);
            String[] ex = e.examples[DayMath.partOfDay(now) % e.examples.length];
            String title = e.word + "  ·  " + e.pron;
            String line = e.meaning;
            CharSequence big = new android.text.SpannableStringBuilder()
                    .append(e.meaning)
                    .append("\n\n")
                    .append(Words.quoted(ex[0]))
                    .append("\n")
                    .append(ex[1]);

            Intent open = new Intent(ctx, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent tap = PendingIntent.getActivity(ctx, 2, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Intent gone = new Intent(ctx, Refresher.class).setAction(ACTION_DISMISSED);
            PendingIntent del = PendingIntent.getBroadcast(ctx, 3, gone, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

            Notification.Builder b = new Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_word)
                    .setColor(ctx.getColor(R.color.w_en))
                    .setContentTitle(title)
                    .setContentText(line)
                    .setSubText("Günün kelimesi")
                    .setStyle(new Notification.BigTextStyle().bigText(big))
                    .setContentIntent(tap)
                    .setDeleteIntent(del)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setCategory(Notification.CATEGORY_STATUS);
            nm.notify(ID, b.build());
        } catch (Exception ex) {
            Log.e(WordWidget.TAG, "lock note failed", ex);
        }
    }
}
