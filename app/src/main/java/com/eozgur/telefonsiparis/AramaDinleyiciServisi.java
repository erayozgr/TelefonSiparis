package com.eozgur.telefonsiparis;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.Log;

/**
 * Arka planda sürekli çalışan (ön plan) servis: telefona gelen aramaları dinler ve
 * arayan numarayı siteye iletir. Bildirim çubuğunda kalıcı bir bildirim gösterir;
 * bu sayede Android servisi kapatmaz.
 */
public class AramaDinleyiciServisi extends Service {
    private static final String TAG = "AramaDinleyici";
    private static final String KANAL = "arama_dinleyici";
    private static final int BILDIRIM_ID = 1;
    /** Aynı arama için Android PHONE_STATE yayınını birden fazla kez gönderebilir. */
    private static final long TEKRAR_ARALIGI_MS = 15_000;

    private static volatile boolean calisiyor;
    private String sonNumara = "";
    private long sonZaman;

    private final BroadcastReceiver aramaAlicisi = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { aramaDurumu(intent); }
    };

    public static boolean calisiyorMu() { return calisiyor; }

    public static void baslat(Context context) {
        context.startForegroundService(new Intent(context, AramaDinleyiciServisi.class));
    }

    public static void durdur(Context context) {
        context.stopService(new Intent(context, AramaDinleyiciServisi.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        kanalOlustur();
        Notification bildirim = bildirim("Gelen aramalar siteye iletiliyor.");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(BILDIRIM_ID, bildirim, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(BILDIRIM_ID, bildirim);
        }
        IntentFilter filtre = new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            // Sistem yayını (korumalı); başka uygulamalar bu yayını gönderemez.
            registerReceiver(aramaAlicisi, filtre, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(aramaAlicisi, filtre);
        }
        calisiyor = true;
        Log.i(TAG, "Arama dinleyici başladı");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY; // sistem kapatırsa yeniden başlat
    }

    @Override
    public void onDestroy() {
        calisiyor = false;
        try { unregisterReceiver(aramaAlicisi); } catch (IllegalArgumentException ignored) { }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @SuppressWarnings("deprecation") // EXTRA_INCOMING_NUMBER: READ_CALL_LOG izniyle hâlâ doldurulur
    private void aramaDurumu(Intent intent) {
        String durum = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(durum)) return;
        // READ_CALL_LOG izni varken yayın iki kez gelir: biri numarasız, biri numaralı. Numarasız olanı atla.
        if (!intent.hasExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)) return;
        String numara = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        numara = numara == null ? "" : numara.trim();

        long simdi = SystemClock.elapsedRealtime();
        if (numara.equals(sonNumara) && simdi - sonZaman < TEKRAR_ARALIGI_MS) return;
        sonNumara = numara;
        sonZaman = simdi;

        String hat = hatBilgisi(intent);
        Log.i(TAG, "Gelen arama algılandı, hat " + hat);
        final String gosterilen = numara.isEmpty() ? "Gizli numara" : numara;
        bildirimGuncelle("Son arama: " + gosterilen + " · gönderiliyor…");
        AramaGonderici.gonder(this, numara, hat, (basarili, mesaj) ->
                bildirimGuncelle("Son arama: " + gosterilen + " · " + (basarili ? "siteye iletildi" : mesaj)));
    }

    /** Çift SIM'li telefonlarda aramanın geldiği SIM yuvası (1, 2); bilinmiyorsa "1". */
    private static String hatBilgisi(Intent intent) {
        int yuva = intent.getIntExtra("android.telephony.extra.SLOT_INDEX", -1);
        if (yuva < 0) yuva = intent.getIntExtra("slot", -1);
        if (yuva < 0) yuva = intent.getIntExtra("simId", -1);
        return yuva >= 0 ? String.valueOf(yuva + 1) : "1";
    }

    private void kanalOlustur() {
        NotificationChannel kanal = new NotificationChannel(KANAL, "Arama dinleyici", NotificationManager.IMPORTANCE_LOW);
        kanal.setDescription("Gelen aramaları siteye ileten servisin durumu");
        kanal.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(kanal);
    }

    private Notification bildirim(String metin) {
        PendingIntent ac = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, KANAL)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setContentTitle("Telefon Sipariş çalışıyor")
                .setContentText(metin)
                .setStyle(new Notification.BigTextStyle().bigText(metin))
                .setContentIntent(ac)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private void bildirimGuncelle(String metin) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(BILDIRIM_ID, bildirim(metin));
    }
}
