package com.mehmetbezenk.gununkelimesi;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Yalnızca test derlemesinde. Widget görünümlerini verilen dp boyutlarında, sistemin seçeceği
 * görünümle çizer (ekran görüntüsü için). "pin" verilirse ana ekrana ekleme penceresini açar.
 *   am start -n …/.WidgetPreviewActivity --es sizes "276x102,130x220" [--ei slot 59] [--ei part 0]
 *   am start -n …/.WidgetPreviewActivity --es pin medium
 */
public class WidgetPreviewActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (getIntent().hasExtra("note")) {
            LockNote.setEnabled(this, getIntent().getBooleanExtra("note", true));
            finish();
            return;
        }
        String pin = getIntent().getStringExtra("pin");
        if (pin != null) {
            Class<?> c = "small".equals(pin) ? WidgetSmall.class : "large".equals(pin) ? WidgetLarge.class : WidgetMedium.class;
            boolean ok = AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, c), null, null);
            Log.i("GununKelimesi", "pin " + pin + " -> " + ok);
            finish();
            return;
        }
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(36), dp(16), dp(16));
        col.setBackgroundColor(dark ? Color.rgb(30, 34, 42) : Color.rgb(178, 198, 222));
        Calendar now = Calendar.getInstance();
        int slot = getIntent().getIntExtra("slot", DayMath.slot(now));
        int part = getIntent().getIntExtra("part", DayMath.partOfDay(now));
        String sizes = getIntent().getStringExtra("sizes");
        if (sizes == null) sizes = "276x102,130x220,276x220";
        float fs = WordWidget.fontScale(this);
        for (String spec : sizes.split(",")) {
            String[] p = spec.trim().split("x");
            int w = Integer.parseInt(p[0]), h = Integer.parseInt(p[1]);
            TextView t = new TextView(this);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            t.setTextColor(dark ? Color.LTGRAY : Color.DKGRAY);
            t.setPadding(0, dp(10), 0, dp(4));
            col.addView(t);
            FrameLayout box = new FrameLayout(this);
            try {
                WordWidget.Chosen c = WordWidget.choose(this, w, h, now, slot, part, false);
                t.setText(w + "×" + h + " dp → " + WordWidget.NAMES[c.type] + (fs != 1f ? "  (yazı ×" + fs + ")" : ""));
                box.addView(c.views.apply(getApplicationContext(), box)); // başlatıcıyla aynı tema
            } catch (Exception e) {
                t.setText(w + "×" + h + " dp → HATA");
                TextView err = new TextView(this);
                err.setText("HATA: " + e);
                box.addView(err);
                Log.e("GununKelimesi", "preview failed", e);
            }
            col.addView(box, new LinearLayout.LayoutParams(dp(w), dp(h)));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
