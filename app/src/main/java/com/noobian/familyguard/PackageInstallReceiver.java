package com.noobian.familyguard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

public class PackageInstallReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "new_app_alerts";
    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction())) return;
        String pkg = intent.getData() != null ? intent.getData().getSchemeSpecificPart() : null;
        if (pkg == null || pkg.equals(context.getPackageName())) return;
        String lower = pkg.toLowerCase();
        boolean suspiciousName = lower.contains("cleaner") || lower.contains("booster") || lower.contains("optimizer");
        if (!suspiciousName) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Предупреждения об установках", NotificationManager.IMPORTANCE_HIGH));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        b.setSmallIcon(android.R.drawable.ic_dialog_alert)
         .setContentTitle("Проверьте новое приложение")
         .setContentText("Данное приложение может быть нежелательным. Позовите Марка.")
         .setAutoCancel(true);
        nm.notify(pkg.hashCode(), b.build());
    }
}
