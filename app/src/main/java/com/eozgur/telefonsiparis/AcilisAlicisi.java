package com.eozgur.telefonsiparis;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Telefon yeniden başlayınca veya uygulama güncellenince, dinleme açıksa servisi yeniden başlatır. */
public class AcilisAlicisi extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String eylem = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(eylem) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(eylem)) return;
        Ayarlar ayarlar = new Ayarlar(context);
        if (!ayarlar.aktif() || !Izinler.temelIzinlerVar(context)) return;
        try {
            AramaDinleyiciServisi.baslat(context);
        } catch (RuntimeException e) {
            Log.w("AcilisAlicisi", "Servis başlatılamadı", e);
        }
    }
}
