package com.eozgur.telefonsiparis;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;

import java.util.ArrayList;
import java.util.List;

/** Uygulamanın çalışması için gereken çalışma zamanı izinleri. */
public final class Izinler {
    private Izinler() { }

    /** Arama algılama için zorunlu izinler (+ Android 13 ve sonrası için bildirim izni). */
    public static String[] gerekenler() {
        List<String> l = new ArrayList<>();
        l.add(Manifest.permission.READ_PHONE_STATE);
        l.add(Manifest.permission.READ_CALL_LOG);
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS);
        return l.toArray(new String[0]);
    }

    public static boolean var(Context c, String izin) {
        return c.checkSelfPermission(izin) == PackageManager.PERMISSION_GRANTED;
    }

    /** Numara okumak için gereken iki izin. */
    public static boolean temelIzinlerVar(Context c) {
        return var(c, Manifest.permission.READ_PHONE_STATE) && var(c, Manifest.permission.READ_CALL_LOG);
    }

    public static boolean hepsiVar(Context c) {
        for (String izin : gerekenler()) if (!var(c, izin)) return false;
        return true;
    }

    public static boolean pilKisitlamasiYok(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }
}
