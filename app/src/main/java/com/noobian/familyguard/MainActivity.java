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
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.EditText;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private LinearLayout list;
    private TextView summary, cloudStatus;
    private final List<AppRisk> findings = new ArrayList<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SupabaseClient supabase;

    public static class AppRisk {
        public String label, packageName, reason;
        public int score;
        AppRisk(String l, String p, int s, String r) { label=l; packageName=p; score=s; reason=r; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        supabase = new SupabaseClient(this);
        buildUi();
        requestNotificationPermission();
        scanApps();
        updateCloudStatus();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 32, 28, 24);
        root.setBackgroundColor(Color.rgb(12, 16, 25));

        TextView title = new TextView(this);
        title.setText("NOOBIAN FAMILY GUARD");
        title.setTextColor(Color.WHITE); title.setTextSize(21); title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Защита от подозрительных приложений");
        subtitle.setTextColor(Color.LTGRAY); subtitle.setTextSize(14); root.addView(subtitle);

        cloudStatus = new TextView(this);
        cloudStatus.setTextColor(Color.rgb(140,190,255)); cloudStatus.setTextSize(13);
        cloudStatus.setPadding(0,12,0,4); root.addView(cloudStatus);

        Button account = new Button(this);
        account.setText("Аккаунт и семейная синхронизация");
        account.setOnClickListener(v -> showAccountDialog()); root.addView(account);

        summary = new TextView(this);
        summary.setTextColor(Color.WHITE); summary.setTextSize(16);
        summary.setPadding(0, 18, 0, 14); root.addView(summary);

        Button scan = new Button(this);
        scan.setText("Проверить телефон");
        scan.setOnClickListener(v -> scanApps()); root.addView(scan);

        Button settings = new Button(this);
        settings.setText("Настройки уведомлений");
        settings.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 26) startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        });
        root.addView(settings);

        TextView note = new TextView(this);
        note.setText("Оценка риска предварительная. Название приложения само по себе не доказывает мошенничество. Не удаляйте системные приложения.");
        note.setTextColor(Color.rgb(180, 190, 205)); note.setTextSize(12); note.setPadding(0, 12, 0, 12); root.addView(note);

        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void showAccountDialog() {
        LinearLayout box = new LinearLayout(this); box.setPadding(24,12,24,4); box.setOrientation(LinearLayout.VERTICAL);
        EditText email = new EditText(this); email.setSingleLine(true); email.setHint("Email"); box.addView(email);
        EditText password = new EditText(this); password.setSingleLine(true); password.setHint("Пароль (минимум 6 символов)"); password.setInputType(129); box.addView(password);
        new AlertDialog.Builder(this).setTitle("Supabase — семейный аккаунт").setMessage("Создай аккаунт на своём телефоне, затем войди в тот же аккаунт на защищаемом телефоне. Используй один аккаунт на обоих устройствах.")
            .setView(box)
            .setPositiveButton("Войти", (d,w) -> authenticate(email.getText().toString(),password.getText().toString(),false))
            .setNeutralButton("Создать аккаунт", (d,w) -> authenticate(email.getText().toString(),password.getText().toString(),true))
            .setNegativeButton(supabase.isSignedIn()?"Выйти":"Закрыть",(d,w)->{ if(supabase.isSignedIn()){supabase.signOut();updateCloudStatus();} }).show();
    }

    private void authenticate(String email,String password,boolean signup) {
        if(email.trim().isEmpty() || password.length()<6){ message("Укажи корректный email и пароль от 6 символов."); return; }
        cloudStatus.setText("Подключение к Supabase…");
        io.execute(() -> {
            try {
                org.json.JSONObject result=supabase.authenticate(email,password,signup);
                runOnUiThread(() -> {
                    if(supabase.isSignedIn()){ message("Аккаунт подключён. Выполняю синхронизацию."); updateCloudStatus(); syncFindings(); }
                    else message("Запрос принят. Если включено подтверждение email, подтверди адрес, затем войди через кнопку «Войти».");
                });
            } catch(Exception e){ runOnUiThread(() -> { cloudStatus.setText("Ошибка подключения к облаку"); message("Supabase: "+e.getMessage()); }); }
        });
    }

    private void updateCloudStatus() {
        cloudStatus.setText(supabase.isSignedIn() ? "☁ Семейный аккаунт подключён" : "☁ Облако не подключено — войди в аккаунт");
    }

    private void syncFindings() {
        if(!supabase.isSignedIn()) return;
        cloudStatus.setText("☁ Отправка результатов проверки…");
        io.execute(() -> {
            try {
                String device=supabase.ensureDevice(Build.MANUFACTURER+" "+Build.MODEL);
                supabase.uploadFindings(device,new ArrayList<>(findings));
                runOnUiThread(() -> cloudStatus.setText("☁ Синхронизация завершена"));
            } catch(Exception e) {
                runOnUiThread(() -> cloudStatus.setText("☁ Ошибка синхронизации: "+e.getMessage()));
            }
        });
    }

    private void message(String s) { new AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK",null).show(); }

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
            String[] bait = {"cleaner", "phone cleaner", "speed booster", "ram booster", "battery saver", "очиститель", "ускоритель", "чистка телефона"};
            for (String word : bait) if (identity.contains(word)) { score += 2; reasons.add("Название связано с очисткой/ускорением"); break; }

            String installer = null;
            try { installer = pm.getInstallSourceInfo(p.packageName).getInstallingPackageName(); }
            catch (Exception ignored) { try { installer = pm.getInstallerPackageName(p.packageName); } catch (Exception ignored2) {} }
            if (installer == null) { score++; reasons.add("Источник установки не определён"); }

            if (p.requestedPermissions != null) {
                boolean sms = false, overlay = false;
                for (String perm : p.requestedPermissions) {
                    if ("android.permission.SYSTEM_ALERT_WINDOW".equals(perm)) overlay = true;
                    if (perm.contains("READ_SMS") || perm.contains("RECEIVE_SMS") || perm.contains("SEND_SMS")) sms = true;
                }
                if (sms) { score += 2; reasons.add("Запрошен доступ к SMS"); }
                if (overlay) { score++; reasons.add("Запрошено отображение поверх других окон"); }
            }
            if (score >= 2) findings.add(new AppRisk(label, p.packageName, score, android.text.TextUtils.join(" • ", reasons)));
        }
        Collections.sort(findings, (a,b) -> Integer.compare(b.score, a.score));
        summary.setText("Проверено приложений: " + packages.size() + "\nТребуют внимания: " + findings.size());
        list.removeAllViews();
        if (findings.isEmpty()) list.addView(row("Подозрительных признаков не найдено. Это не гарантирует безопасность всех приложений.", Color.rgb(150,220,170)));
        for (AppRisk item : findings) {
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(16,14,16,14); card.setBackgroundColor(Color.rgb(28,36,50));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,0,0,12);
            TextView name=row(item.label+"  •  риск "+item.score,Color.WHITE); name.setTypeface(null,Typeface.BOLD);
            card.addView(name); card.addView(row(item.packageName+"\n"+item.reason,Color.LTGRAY));
            Button details=new Button(this); details.setText("Открыть сведения о приложении");
            details.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+item.packageName))));
            card.addView(details); list.addView(card,lp);
        }
        syncFindings();
    }

    private TextView row(String text,int color) {
        TextView v=new TextView(this); v.setText(text); v.setTextColor(color); v.setTextSize(14); v.setPadding(0,6,0,6); return v;
    }

    @Override protected void onDestroy(){ super.onDestroy(); io.shutdown(); }
}
