package com.eozgur.telefonsiparis;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Uygulama ayarları ve son aramaların kaydı (SharedPreferences). */
public final class Ayarlar {
    public static final String VARSAYILAN_SUNUCU = "https://noktafastfood.com";
    private static final String DOSYA = "telefon_siparis";
    private static final int SON_ARAMA_SAYISI = 300; // ana ekranda 10ar 10ar sayfalanır

    private final SharedPreferences sp;

    public Ayarlar(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(DOSYA, Context.MODE_PRIVATE);
    }

    public String sunucu() { return sp.getString("sunucu", VARSAYILAN_SUNUCU); }
    public String anahtar() { return sp.getString("anahtar", ""); }
    public String cihazAdi() { return sp.getString("cihaz", Build.MODEL); }
    /** Kullanıcı dinlemeyi açtıysa true; telefon yeniden başlayınca servis buna göre açılır. */
    public boolean aktif() { return sp.getBoolean("aktif", false); }

    public void kaydet(String sunucu, String anahtar, String cihazAdi) {
        sp.edit().putString("sunucu", sunucuDuzelt(sunucu))
                .putString("anahtar", anahtar.trim())
                .putString("cihaz", cihazAdi.trim().isEmpty() ? Build.MODEL : cihazAdi.trim())
                .apply();
    }

    public void aktifYap(boolean aktif) { sp.edit().putBoolean("aktif", aktif).apply(); }

    public boolean hazir() { return !anahtar().isEmpty() && !sunucu().isEmpty(); }

    /** "noktafastfood.com/" → "https://noktafastfood.com" */
    public static String sunucuDuzelt(String adres) {
        String s = adres == null ? "" : adres.trim();
        if (s.isEmpty()) return VARSAYILAN_SUNUCU;
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /* ---------- Son aramalar ---------- */

    public static final class Kayit {
        public final long zaman;
        public final String numara;
        public final String durum;
        public final boolean basarili;

        Kayit(long zaman, String numara, String durum, boolean basarili) {
            this.zaman = zaman; this.numara = numara; this.durum = durum; this.basarili = basarili;
        }
    }

    public synchronized void kayitEkle(String numara, String durum, boolean basarili) {
        JSONArray eski = okuDizi();
        JSONArray yeni = new JSONArray();
        try {
            yeni.put(new JSONObject().put("t", System.currentTimeMillis()).put("n", numara).put("d", durum).put("ok", basarili));
            for (int i = 0; i < eski.length() && yeni.length() < SON_ARAMA_SAYISI; i++) yeni.put(eski.get(i));
        } catch (JSONException ignored) { }
        sp.edit().putString("son_aramalar", yeni.toString()).apply();
    }

    public synchronized List<Kayit> sonAramalar() {
        List<Kayit> liste = new ArrayList<>();
        JSONArray dizi = okuDizi();
        for (int i = 0; i < dizi.length(); i++) {
            JSONObject o = dizi.optJSONObject(i);
            if (o != null) liste.add(new Kayit(o.optLong("t"), o.optString("n"), o.optString("d"), o.optBoolean("ok")));
        }
        return liste;
    }

    public void kayitlariTemizle() { sp.edit().remove("son_aramalar").apply(); }

    private JSONArray okuDizi() {
        try { return new JSONArray(sp.getString("son_aramalar", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    public void kayitDinleyicisi(SharedPreferences.OnSharedPreferenceChangeListener d, boolean ekle) {
        if (ekle) sp.registerOnSharedPreferenceChangeListener(d); else sp.unregisterOnSharedPreferenceChangeListener(d);
    }
}
