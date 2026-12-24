package com.mehmetbezenk.gununkelimesi;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;

/** assets/words.json: [kelime, tür, okunuş, Türkçe anlam, [[İngilizce, Türkçe], …]] × 366 */
final class Words {
    static final String[] MONTHS = {"Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"};
    static final String[] MONTHS_UP = {"OCAK", "ŞUBAT", "MART", "NİSAN", "MAYIS", "HAZİRAN", "TEMMUZ", "AĞUSTOS", "EYLÜL", "EKİM", "KASIM", "ARALIK"};
    static final String[] DAYS = {"Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi"};

    static final class Entry {
        String word, pos, pron, meaning;
        String[][] examples;
    }

    private static JSONArray cache;

    private Words() {}

    private static synchronized JSONArray all(Context c) throws Exception {
        if (cache == null) {
            try (InputStream in = c.getAssets().open("words.json")) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                cache = new JSONArray(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
        }
        return cache;
    }

    static int count(Context c) throws Exception {
        return all(c).length();
    }

    static Entry at(Context c, int slot) throws Exception {
        JSONArray a = all(c);
        JSONArray r = a.getJSONArray(((slot % a.length()) + a.length()) % a.length());
        Entry e = new Entry();
        e.word = r.getString(0);
        e.pos = r.getString(1);
        e.pron = r.getString(2);
        e.meaning = r.getString(3);
        JSONArray ex = r.getJSONArray(4);
        e.examples = new String[ex.length()][2];
        for (int i = 0; i < ex.length(); i++) {
            e.examples[i][0] = ex.getJSONArray(i).getString(0);
            e.examples[i][1] = ex.getJSONArray(i).getString(1);
        }
        return e;
    }

    static Entry forDate(Context c, Calendar cal) throws Exception {
        return at(c, DayMath.slot(cal));
    }

    static String posTr(String pos) {
        switch (pos) {
            case "n": return "isim";
            case "v": return "fiil";
            case "adj": return "sıfat";
            case "adv": return "zarf";
            case "phr": return "phrasal verb";
            case "idm": return "deyim";
            default: return pos;
        }
    }

    static String firstMeaning(String s) {
        return s.split("[;,]")[0].trim();
    }

    static String plain(String s) {
        return s.replace("*", "");
    }

    /** “…” içinde, *yıldızlı* kelime kalın. */
    static CharSequence quoted(String en) {
        SpannableStringBuilder b = new SpannableStringBuilder("“");
        int i = 0;
        boolean bold = false;
        int start = 0;
        while (i < en.length()) {
            char ch = en.charAt(i);
            if (ch == '*') {
                if (!bold) {
                    start = b.length();
                    bold = true;
                } else {
                    b.setSpan(new StyleSpan(Typeface.BOLD), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    bold = false;
                }
            } else {
                b.append(ch);
            }
            i++;
        }
        b.append("”");
        return b;
    }

    static String dateLong(Calendar c) {
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)] + " " + DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    static String dateShortUp(Calendar c) {
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS_UP[c.get(Calendar.MONTH)];
    }
}
