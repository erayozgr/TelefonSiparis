package com.eozgur.telefonsiparis;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Durum, izinler, dinlemeyi açıp kapatma ve gelen aramaların sayfalı listesi. Site ayarları sağ üstteki ⚙ ile açılır. */
public class MainActivity extends Activity {
    private static final int IZIN_ISTEK_KODU = 41;
    private static final int SAYFA_BOYUTU = 10;
    private static final Locale TR = Locale.forLanguageTag("tr-TR");

    private Ayarlar ayarlar;
    private final Handler ana = new Handler(Looper.getMainLooper());

    private TextView durumBaslik, durumMetin, aramaOzet, sayfaBilgi;
    private Button dinlemeButonu, ayarAcButonu, izinButonu, pilButonu, oncekiButonu, sonrakiButonu;
    private LinearLayout aramaListesi, sayfalama;
    private int sayfa = 0;

    private final SharedPreferences.OnSharedPreferenceChangeListener kayitDegisti = (sp, anahtar) -> {
        if ("son_aramalar".equals(anahtar)) ana.post(this::aramalariGoster);
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        ayarlar = new Ayarlar(this);

        // Android 15+ uygulamayı kenardan kenara çizer: durum ve gezinme çubuğu için boşluk bırak.
        View kok = findViewById(R.id.kok);
        kok.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsets.CONSUMED;
        });

        durumBaslik = findViewById(R.id.durumBaslik);
        durumMetin = findViewById(R.id.durumMetin);
        dinlemeButonu = findViewById(R.id.dinlemeButonu);
        ayarAcButonu = findViewById(R.id.ayarAcButonu);
        izinButonu = findViewById(R.id.izinButonu);
        pilButonu = findViewById(R.id.pilButonu);
        aramaListesi = findViewById(R.id.aramaListesi);
        aramaOzet = findViewById(R.id.aramaOzet);
        sayfalama = findViewById(R.id.sayfalama);
        sayfaBilgi = findViewById(R.id.sayfaBilgi);
        oncekiButonu = findViewById(R.id.oncekiButonu);
        sonrakiButonu = findViewById(R.id.sonrakiButonu);

        findViewById(R.id.ayarlarButonu).setOnClickListener(v -> ayarlariAc());
        ayarAcButonu.setOnClickListener(v -> ayarlariAc());
        dinlemeButonu.setOnClickListener(v -> dinlemeyiDegistir());
        izinButonu.setOnClickListener(v -> izinIste());
        pilButonu.setOnClickListener(v -> pilKisitlamasiniKaldir());
        findViewById(R.id.temizleButonu).setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setMessage("Bu telefondaki arama listesi temizlensin mi? (Sitedeki kayıtlar silinmez.)")
                .setPositiveButton("Temizle", (d, w) -> { sayfa = 0; ayarlar.kayitlariTemizle(); })
                .setNegativeButton("Vazgeç", null).show());
        oncekiButonu.setOnClickListener(v -> { sayfa--; aramalariGoster(); });
        sonrakiButonu.setOnClickListener(v -> { sayfa++; aramalariGoster(); });

        if (!Izinler.hepsiVar(this)) izinIste();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ayarlar.kayitDinleyicisi(kayitDegisti, true);
        // Kullanıcı dinlemeyi açık bıraktıysa (ve servis bir sebeple kapandıysa) yeniden başlat.
        if (ayarlar.aktif() && ayarlar.hazir() && Izinler.temelIzinlerVar(this) && !AramaDinleyiciServisi.calisiyorMu()) {
            try { AramaDinleyiciServisi.baslat(this); } catch (RuntimeException ignored) { }
        }
        durumuGoster();
        aramalariGoster();
    }

    @Override
    protected void onPause() {
        ayarlar.kayitDinleyicisi(kayitDegisti, false);
        super.onPause();
    }

    private void ayarlariAc() {
        startActivity(new Intent(this, AyarlarActivity.class));
    }

    private void dinlemeyiDegistir() {
        if (ayarlar.aktif()) {
            ayarlar.aktifYap(false);
            AramaDinleyiciServisi.durdur(this);
            ana.postDelayed(this::durumuGoster, 300);
            durumuGoster();
            return;
        }
        if (!ayarlar.hazir()) {
            Toast.makeText(this, "Önce Ayarlar'dan sitedeki arayan numara anahtarını gir.", Toast.LENGTH_LONG).show();
            ayarlariAc();
            return;
        }
        if (!Izinler.temelIzinlerVar(this)) {
            izinIste();
            return;
        }
        ayarlar.aktifYap(true);
        AramaDinleyiciServisi.baslat(this);
        ana.postDelayed(this::durumuGoster, 300);
        durumuGoster();
    }

    private void izinIste() {
        requestPermissions(Izinler.gerekenler(), IZIN_ISTEK_KODU);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != IZIN_ISTEK_KODU) return;
        if (!Izinler.temelIzinlerVar(this)) {
            // "Bir daha sorma" seçildiyse izinler yalnızca ayarlardan verilebilir.
            boolean sorulabilir = shouldShowRequestPermissionRationale(android.Manifest.permission.READ_CALL_LOG)
                    || shouldShowRequestPermissionRationale(android.Manifest.permission.READ_PHONE_STATE);
            if (!sorulabilir) {
                Toast.makeText(this, "İzinleri Ayarlar > Uygulamalar > Telefon Sipariş > İzinler bölümünden ver.", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
            }
        }
        durumuGoster();
    }

    private void pilKisitlamasiniKaldir() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    private void durumuGoster() {
        boolean izinler = Izinler.temelIzinlerVar(this);
        boolean calisiyor = AramaDinleyiciServisi.calisiyorMu();
        izinButonu.setVisibility(Izinler.hepsiVar(this) ? View.GONE : View.VISIBLE);
        pilButonu.setVisibility(Izinler.pilKisitlamasiYok(this) ? View.GONE : View.VISIBLE);
        ayarAcButonu.setVisibility(ayarlar.hazir() ? View.GONE : View.VISIBLE);

        if (!izinler) {
            durumBaslik.setText("İzin gerekiyor");
            durumMetin.setText("Gelen aramanın numarasını okuyabilmek için Telefon ve Arama kayıtları izinleri gerekli.");
            durumBaslik.setTextColor(getColor(R.color.nokta_kirmizi));
        } else if (ayarlar.aktif() && calisiyor) {
            durumBaslik.setText("● Dinleniyor");
            durumMetin.setText("Gelen aramalar " + ayarlar.sunucu().replaceFirst("^https?://", "") + " sitesine iletiliyor. Uygulamayı kapatabilirsin, arka planda çalışmaya devam eder."
                    + (Izinler.pilKisitlamasiYok(this) ? "" : "\n\nTelefonun servisi kapatmaması için pil kısıtlamasını kaldırman önerilir."));
            durumBaslik.setTextColor(getColor(R.color.yesil));
        } else if (ayarlar.aktif()) {
            durumBaslik.setText("Başlatılıyor…");
            durumMetin.setText("Dinleyici servis açılıyor.");
            durumBaslik.setTextColor(getColor(R.color.yazi));
        } else if (!ayarlar.hazir()) {
            durumBaslik.setText("Ayar gerekiyor");
            durumMetin.setText("Sağ üstteki ⚙ Ayarlar'dan site adresini ve arayan numara anahtarını gir.");
            durumBaslik.setTextColor(getColor(R.color.nokta_kirmizi));
        } else {
            durumBaslik.setText("Kapalı");
            durumMetin.setText("Aramalar siteye iletilmiyor. Başlatmak için aşağıdaki düğmeye dokun.");
            durumBaslik.setTextColor(getColor(R.color.yazi));
        }
        dinlemeButonu.setText(ayarlar.aktif() ? "Dinlemeyi durdur" : "Dinlemeyi başlat");
        dinlemeButonu.setBackgroundResource(ayarlar.aktif() ? R.drawable.buton_durdur : R.drawable.buton_ana);
    }

    private void aramalariGoster() {
        aramaListesi.removeAllViews();
        List<Ayarlar.Kayit> kayitlar = ayarlar.sonAramalar();
        if (kayitlar.isEmpty()) {
            sayfa = 0;
            aramaOzet.setText("");
            sayfalama.setVisibility(View.GONE);
            TextView bos = new TextView(this);
            bos.setText("Henüz arama yok.");
            bos.setTextColor(getColor(R.color.yazi_soluk));
            bos.setTextSize(14);
            bos.setPadding(0, dp(10), 0, 0);
            aramaListesi.addView(bos);
            return;
        }
        int sayfaSayisi = (kayitlar.size() + SAYFA_BOYUTU - 1) / SAYFA_BOYUTU;
        sayfa = Math.max(0, Math.min(sayfa, sayfaSayisi - 1));
        int bas = sayfa * SAYFA_BOYUTU, bit = Math.min(bas + SAYFA_BOYUTU, kayitlar.size());
        aramaOzet.setText("Toplam " + kayitlar.size() + " arama · " + (bas + 1) + "–" + bit + " gösteriliyor");

        SimpleDateFormat gunFormat = new SimpleDateFormat("d MMMM yyyy, EEEE", TR);
        SimpleDateFormat saatFormat = new SimpleDateFormat("HH:mm:ss", TR);
        String oncekiGun = null;
        for (Ayarlar.Kayit k : kayitlar.subList(bas, bit)) {
            Date tarih = new Date(k.zaman);
            String gun = gunEtiketi(tarih, gunFormat);
            if (!gun.equals(oncekiGun)) {
                // Gün başlığı: "Bugün · 2 Aralık 2026, Çarşamba"
                TextView baslik = new TextView(this);
                baslik.setText(gun);
                baslik.setTextColor(getColor(R.color.nokta_kirmizi));
                baslik.setTextSize(13);
                baslik.setTypeface(Typeface.DEFAULT_BOLD);
                baslik.setPadding(0, dp(14), 0, dp(2));
                aramaListesi.addView(baslik);
                oncekiGun = gun;
            }
            LinearLayout satir = new LinearLayout(this);
            satir.setOrientation(LinearLayout.VERTICAL);
            satir.setPadding(0, dp(8), 0, dp(10));

            TextView ust = new TextView(this);
            ust.setText((k.basarili ? "✓  " : "✕  ") + k.numara + "   ·   " + saatFormat.format(tarih));
            ust.setTextColor(getColor(k.basarili ? R.color.yazi : R.color.nokta_kirmizi));
            ust.setTextSize(15);
            ust.setTypeface(Typeface.DEFAULT_BOLD);

            TextView alt = new TextView(this);
            alt.setText(k.durum);
            alt.setTextColor(getColor(R.color.yazi_soluk));
            alt.setTextSize(13);

            satir.addView(ust);
            satir.addView(alt);
            aramaListesi.addView(satir);

            View cizgi = new View(this);
            cizgi.setBackgroundColor(getColor(R.color.cizgi));
            aramaListesi.addView(cizgi, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        }

        sayfalama.setVisibility(sayfaSayisi > 1 ? View.VISIBLE : View.GONE);
        sayfaBilgi.setText((sayfa + 1) + " / " + sayfaSayisi);
        oncekiButonu.setEnabled(sayfa > 0);
        oncekiButonu.setAlpha(sayfa > 0 ? 1f : 0.4f);
        sonrakiButonu.setEnabled(sayfa < sayfaSayisi - 1);
        sonrakiButonu.setAlpha(sayfa < sayfaSayisi - 1 ? 1f : 0.4f);
    }

    /** "Bugün · 2 Aralık 2026, Çarşamba", "Dün · …" ya da yalnızca tarih ve gün. */
    private static String gunEtiketi(Date tarih, SimpleDateFormat gunFormat) {
        java.util.Calendar c = java.util.Calendar.getInstance(), bugun = java.util.Calendar.getInstance();
        c.setTime(tarih);
        String metin = gunFormat.format(tarih);
        if (ayniGun(c, bugun)) return "Bugün · " + metin;
        bugun.add(java.util.Calendar.DAY_OF_YEAR, -1);
        if (ayniGun(c, bugun)) return "Dün · " + metin;
        return metin;
    }

    private static boolean ayniGun(java.util.Calendar a, java.util.Calendar b) {
        return a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR);
    }

    private int dp(int deger) {
        return Math.round(deger * getResources().getDisplayMetrics().density);
    }
}
