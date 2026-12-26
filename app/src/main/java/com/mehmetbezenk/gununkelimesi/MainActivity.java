package com.mehmetbezenk.gununkelimesi;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Kelime kartı (assets/index.html, iPhone sürümündeki kartın aynısı) + İngilizce sesli okuma + widget ekleme. */
public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private WebView web;
    private TextToSpeech tts;
    private volatile int ttsState = 0; // 0 hazırlanıyor, 1 hazır, -1 İngilizce ses yok
    private boolean askedInstall = false;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.page_bg));
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setTextZoom(100);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true; // sayfa dışına çıkma
            }
        });
        web.loadUrl("file:///android_asset/index.html");
        tts = new TextToSpeech(this, this);
        // Widget'ları tazele (sayfa çizildikten sonra; ilk ölçüm biraz sürebilir)
        web.postDelayed(() -> WordWidget.updateAll(getApplicationContext()), 1500);
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || tts == null) {
            ttsState = -1;
            return;
        }
        int r = tts.setLanguage(Locale.US);
        ttsState = (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) ? -1 : 1;
    }

    /** Sayfadaki JavaScript'in çağırdığı köprü (window.Android). */
    final class Bridge {
        @JavascriptInterface
        public String words() {
            try (InputStream in = getAssets().open("words.json")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public void speak(String text, double rate) {
            if (ttsState == 1 && tts != null) {
                tts.setSpeechRate((float) rate);
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gk");
                return;
            }
            runOnUiThread(() -> {
                if (ttsState == 0) {
                    Toast.makeText(MainActivity.this, R.string.tts_wait, Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(MainActivity.this, R.string.tts_missing, Toast.LENGTH_LONG).show();
                if (!askedInstall) {
                    askedInstall = true;
                    try {
                        startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));
                    } catch (Exception ignored) {
                        // ses paketi ekranı yoksa yalnızca uyarı kalır
                    }
                }
            });
        }

        /** "on" açık ve görünüyor, "blocked" açık ama telefon bildirimi engelliyor, "off" kapalı */
        @JavascriptInterface
        public String noteState() {
            if (!LockNote.enabled(MainActivity.this)) return "off";
            return LockNote.allowed(MainActivity.this) ? "on" : "blocked";
        }

        @JavascriptInterface
        public void setNote(boolean on) {
            runOnUiThread(() -> {
                if (on && Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    LockNote.setEnabled(MainActivity.this, true);
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
                    return;
                }
                LockNote.setEnabled(MainActivity.this, on);
                if (on && !LockNote.allowed(MainActivity.this)) openNoteSettings();
                refreshNote();
            });
        }

        @JavascriptInterface
        public void openSettings() {
            runOnUiThread(MainActivity.this::openNoteSettings);
        }

        @JavascriptInterface
        public boolean canPin() {
            return AppWidgetManager.getInstance(MainActivity.this).isRequestPinAppWidgetSupported();
        }

        @JavascriptInterface
        public int widgetCount() {
            return WordWidget.allIds(MainActivity.this).size();
        }

        /** Telefonun "ana ekrana ekle" penceresini açar. which: small | medium | large */
        @JavascriptInterface
        public boolean pinWidget(String which) {
            Class<?> c = "small".equals(which) ? WidgetSmall.class : "large".equals(which) ? WidgetLarge.class : WidgetMedium.class;
            try {
                return AppWidgetManager.getInstance(MainActivity.this)
                        .requestPinAppWidget(new ComponentName(MainActivity.this, c), null, null);
            } catch (Exception e) {
                return false;
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 7) {
            LockNote.post(this);
            refreshNote();
        }
    }

    private void openNoteSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (Exception ignored) {
            // ayar ekranı yoksa sayfadaki uyarı kalır
        }
    }

    private void refreshNote() {
        if (web != null) web.evaluateJavascript("window.gkNote && gkNote()", null);
    }

    /** Uygulama açıkken widget'a dokunulursa bugünün kelimesine dön. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (web != null) web.evaluateJavascript("window.gkToday && gkToday()", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.gkResume && gkResume()", null);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
