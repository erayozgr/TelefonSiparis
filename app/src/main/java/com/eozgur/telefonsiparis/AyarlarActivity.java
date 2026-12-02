package com.eozgur.telefonsiparis;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.TextView;

/** Site adresi, arayan numara anahtarı (token) ve cihaz adı. Ana ekrandaki sağ üst ⚙ düğmesiyle açılır. */
public class AyarlarActivity extends Activity {
    private Ayarlar ayarlar;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private EditText sunucuGirdi, anahtarGirdi, cihazGirdi;
    private TextView ayarMesaj;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ayarlar);
        ayarlar = new Ayarlar(this);

        View kok = findViewById(R.id.kok);
        kok.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsets.CONSUMED;
        });

        sunucuGirdi = findViewById(R.id.sunucuGirdi);
        anahtarGirdi = findViewById(R.id.anahtarGirdi);
        cihazGirdi = findViewById(R.id.cihazGirdi);
        anahtarGirdi.setTypeface(android.graphics.Typeface.DEFAULT); // şifre alanı varsayılan olarak eş aralıklı yazı tipine geçiyor
        ayarMesaj = findViewById(R.id.ayarMesaj);

        sunucuGirdi.setText(ayarlar.sunucu());
        anahtarGirdi.setText(ayarlar.anahtar());
        cihazGirdi.setText(ayarlar.cihazAdi());
        if (ayarlar.anahtar().isEmpty()) anahtarGirdi.requestFocus();

        findViewById(R.id.geriButonu).setOnClickListener(v -> finish());
        findViewById(R.id.kaydetButonu).setOnClickListener(v -> {
            kaydet();
            if (ayarlar.hazir()) {
                mesaj("✓ Kaydedildi.", false);
                ana.postDelayed(this::finish, 600);
            } else {
                mesaj("Arayan numara anahtarını girmeden aramalar siteye iletilemez.", true);
            }
        });
        findViewById(R.id.testButonu).setOnClickListener(v -> testGonder());
    }

    private void kaydet() {
        ayarlar.kaydet(sunucuGirdi.getText().toString(), anahtarGirdi.getText().toString(), cihazGirdi.getText().toString());
        sunucuGirdi.setText(ayarlar.sunucu());
    }

    private void testGonder() {
        kaydet();
        if (!ayarlar.hazir()) {
            mesaj("Önce sitedeki arayan numara anahtarını gir.", true);
            return;
        }
        mesaj("Test araması gönderiliyor…", false);
        AramaGonderici.gonder(this, "05550000000", "test", (basarili, m) ->
                ana.post(() -> mesaj((basarili ? "✓ " : "✕ ") + m, !basarili)));
    }

    private void mesaj(String metin, boolean hata) {
        ayarMesaj.setText(metin);
        ayarMesaj.setTextColor(getColor(hata ? R.color.nokta_kirmizi : R.color.yesil));
    }
}
