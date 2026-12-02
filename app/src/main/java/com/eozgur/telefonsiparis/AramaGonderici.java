package com.eozgur.telefonsiparis;

import android.content.Context;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gelen aramayı sitenin Caller ID adresine (POST /api/callerid) gönderir.
 * Site, aramayı açık olan yönetici paneline anlık iletir ve müşterinin geçmiş siparişlerini gösterir.
 * Gönderim ana iş parçacığını bloklamaz; ağ hatasında birkaç kez yeniden denenir.
 */
public final class AramaGonderici {
    private static final String TAG = "AramaGonderici";
    private static final int DENEME_SAYISI = 4;
    private static final ExecutorService ISCI = Executors.newSingleThreadExecutor();

    public interface Sonuc { void bitti(boolean basarili, String mesaj); }

    private AramaGonderici() { }

    public static void gonder(Context context, String numara, String hat, Sonuc sonuc) {
        Context app = context.getApplicationContext();
        ISCI.execute(() -> {
            Ayarlar ayarlar = new Ayarlar(app);
            String mesaj;
            boolean basarili = false;
            if (!ayarlar.hazir()) {
                mesaj = "Gönderilmedi: site anahtarı girilmemiş.";
            } else {
                mesaj = "Gönderilemedi.";
                for (int deneme = 1; deneme <= DENEME_SAYISI; deneme++) {
                    try {
                        mesaj = istekGonder(ayarlar, numara, hat);
                        basarili = true;
                        break;
                    } catch (KaliciHata e) {
                        mesaj = e.getMessage();
                        break; // yanlış anahtar vb. tekrar denemekle düzelmez
                    } catch (IOException e) {
                        mesaj = "Siteye ulaşılamadı (" + e.getClass().getSimpleName() + ")";
                        Log.w(TAG, "Deneme " + deneme + " başarısız", e);
                        try { Thread.sleep(1500L * deneme); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
                    }
                }
            }
            ayarlar.kayitEkle(numara.isEmpty() ? "Gizli numara" : numara, mesaj, basarili);
            if (sonuc != null) sonuc.bitti(basarili, mesaj);
        });
    }

    private static String istekGonder(Ayarlar ayarlar, String numara, String hat) throws IOException {
        URL url = new URL(ayarlar.sunucu() + "/api/callerid");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("X-CallerId-Token", ayarlar.anahtar());

            JSONObject govde = new JSONObject();
            try {
                govde.put("phone", numara);
                govde.put("line", hat);
                govde.put("device", ayarlar.cihazAdi());
                govde.put("deviceTime", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(new Date()));
                govde.put("other", "android");
            } catch (org.json.JSONException e) { throw new IOException(e); }

            try (OutputStream out = c.getOutputStream()) {
                out.write(govde.toString().getBytes(StandardCharsets.UTF_8));
            }
            int kod = c.getResponseCode();
            String yanit = oku(kod >= 400 ? c.getErrorStream() : c.getInputStream());
            if (kod == 401) throw new KaliciHata("Site anahtarı hatalı (401).");
            if (kod == 503) throw new KaliciHata("Sitede arayan numara özelliği kapalı (anahtar tanımlı değil).");
            if (kod == 404) throw new KaliciHata("Site adresi hatalı (404).");
            if (kod >= 500) throw new IOException("Sunucu hatası " + kod);
            if (kod >= 400) throw new KaliciHata("Site isteği reddetti (" + kod + ").");

            int panel = -1;
            try { panel = new JSONObject(yanit).optInt("listeners", -1); } catch (org.json.JSONException ignored) { }
            if (panel == 0) return "Siteye iletildi, ama açık sipariş paneli yok.";
            return panel > 0 ? "Siteye iletildi · " + panel + " panelde gösterildi" : "Siteye iletildi.";
        } finally {
            c.disconnect();
        }
    }

    private static String oku(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream i = in; ByteArrayOutputStream b = new ByteArrayOutputStream()) {
            byte[] tampon = new byte[2048];
            int n;
            while ((n = i.read(tampon)) > 0 && b.size() < 64 * 1024) b.write(tampon, 0, n);
            return b.toString("UTF-8");
        }
    }

    /** Yeniden denemenin işe yaramayacağı hatalar. */
    private static final class KaliciHata extends IOException {
        KaliciHata(String mesaj) { super(mesaj); }
    }
}
