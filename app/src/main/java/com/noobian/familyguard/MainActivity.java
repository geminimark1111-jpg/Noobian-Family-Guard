package com.noobian.familyguard;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.graphics.Typeface;
import android.graphics.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {
    private LinearLayout list;
    private TextView summary;
    private final List<AppRisk> findings = new ArrayList<>();

    static class AppRisk {
        String label, packageName, reason;
        int score;
        AppRisk(String l, String p, int s, String r) { label=l; packageName=p; score=s; reason=r; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        requestNotificationPermission();
        scanApps();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 32, 28, 24);
        root.setBackgroundColor(Color.rgb(12, 16, 25));

        TextView title = new TextView(this);
        title.setText("NOOBIAN FAMILY GUARD");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Защита от подозрительных приложений");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setTextSize(14);
        root.addView(subtitle);

        summary = new TextView(this);
        summary.setTextColor(Color.WHITE);
        summary.setTextSize(16);
        summary.setPadding(0, 24, 0, 18);
        root.addView(summary);

        Button scan = new Button(this);
        scan.setText("Проверить телефон");
        scan.setOnClickListener(v -> scanApps());
        root.addView(scan);

        Button settings = new Button(this);
        settings.setText("Настройки уведомлений");
        settings.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 26) startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        });
        root.addView(settings);

        TextView note = new TextView(this);
        note.setText("Важно: оценка риска предварительная. Название приложения само по себе не доказывает мошенничество. Не удаляйте системные приложения.");
        note.setTextColor(Color.rgb(180, 190, 205));
        note.setTextSize(12);
        note.setPadding(0, 12, 0, 12);
        root.addView(note);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 44);
    }

    private void scanApps() {
        findings.clear();
        PackageManager pm = getPackageManager();
        List<PackageInfo> packages;
        try {
            packages = Build.VERSION.SDK_INT >= 33
                ? pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS))
                : pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
        } catch (Exception e) { packages = Collections.emptyList(); }

        for (PackageInfo p : packages) {
            if (p.applicationInfo == null || (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            String label;
            try { label = pm.getApplicationLabel(p.applicationInfo).toString(); }
            catch (Exception e) { label = p.packageName; }
            int score = 0;
            List<String> reasons = new ArrayList<>();
            String identity = (label + " " + p.packageName).toLowerCase();
            String[] bait = {"cleaner", "phone cleaner", "speed booster", "ram booster", "battery saver", " супер очист", "очиститель", "ускоритель", "чистка телефона"};
            for (String word : bait) if (identity.contains(word)) { score += 2; reasons.add("Название связано с очисткой/ускорением"); break; }

            String installer = null;
            try { installer = pm.getInstallSourceInfo(p.packageName).getInstallingPackageName(); }
            catch (Exception ignored) {
                try { installer = pm.getInstallerPackageName(p.packageName); } catch (Exception ignored2) {}
            }
            if (installer == null) { score++; reasons.add("Источник установки не определён"); }

            if (p.requestedPermissions != null) {
                boolean accessibility = false, sms = false, overlay = false;
                for (String perm : p.requestedPermissions) {
                    if ("android.permission.SYSTEM_ALERT_WINDOW".equals(perm)) overlay = true;
                    if (perm.contains("READ_SMS") || perm.contains("RECEIVE_SMS") || perm.contains("SEND_SMS")) sms = true;
                    if (perm.contains("BIND_ACCESSIBILITY_SERVICE")) accessibility = true;
                }
                if (sms) { score += 2; reasons.add("Запрошен доступ к SMS"); }
                if (overlay) { score++; reasons.add("Запрошено отображение поверх других окон"); }
                if (accessibility) { score += 2; reasons.add("Есть запрос специальных возможностей"); }
            }
            if (score >= 2) findings.add(new AppRisk(label, p.packageName, score, android.text.TextUtils.join(" • ", reasons)));
        }
        Collections.sort(findings, (a,b) -> Integer.compare(b.score, a.score));
        summary.setText("Проверено приложений: " + packages.size() + "\nТребуют внимания: " + findings.size());
        list.removeAllViews();
        if (findings.isEmpty()) {
            TextView empty = row("Подозрительных признаков не найдено. Это не гарантирует безопасность всех приложений.", Color.rgb(150, 220, 170));
            list.addView(empty);
            return;
        }
        for (AppRisk item : findings) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(16, 14, 16, 14);
            card.setBackgroundColor(Color.rgb(28, 36, 50));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, 12);
            TextView name = row(item.label + "  •  риск " + item.score, Color.WHITE);
            name.setTypeface(null, Typeface.BOLD);
            TextView detail = row(item.packageName + "\n" + item.reason, Color.LTGRAY);
            card.addView(name); card.addView(detail);
            Button details = new Button(this);
            details.setText("Открыть сведения о приложении");
            details.setOnClickListener(v -> {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + item.packageName));
                startActivity(i);
            });
            card.addView(details);
            list.addView(card, lp);
        }
    }

    private TextView row(String text, int color) {
        TextView v = new TextView(this);
        v.setText(text); v.setTextColor(color); v.setTextSize(14); v.setPadding(0, 6, 0, 6);
        return v;
    }
}
