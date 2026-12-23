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
import android.graphics.drawable.GradientDrawable;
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

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable surface(int color, int radius, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private Button actionButton(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(Color.WHITE);
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(surface(color, 16, 0));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(12));
        root.setBackgroundColor(Color.rgb(9, 13, 22));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(20), dp(20), dp(18));
        header.setBackground(surface(Color.rgb(20, 29, 46), 22, Color.rgb(42, 58, 82)));

        TextView eyebrow = new TextView(this);
        eyebrow.setText("NOOBIAN  •  FAMILY SECURITY");
        eyebrow.setTextColor(Color.rgb(111, 177, 255));
        eyebrow.setTextSize(11);
        eyebrow.setTypeface(null, Typeface.BOLD);
        header.addView(eyebrow);

        TextView title = new TextView(this);
        title.setText("Family Guard");
        title.setTextColor(Color.WHITE);
        title.setTextSize(29);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, dp(5), 0, dp(2));
        header.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Защита телефона и контроль приложений");
        subtitle.setTextColor(Color.rgb(174, 188, 210));
        subtitle.setTextSize(13);
        header.addView(subtitle);

        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(-1, -2);
        headerLp.setMargins(0, 0, 0, dp(14));
        root.addView(header, headerLp);

        LinearLayout cloudCard = new LinearLayout(this);
        cloudCard.setOrientation(LinearLayout.VERTICAL);
        cloudCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        cloudCard.setBackground(surface(Color.rgb(17, 25, 39), 16, Color.rgb(39, 55, 77)));

        TextView cloudLabel = new TextView(this);
        cloudLabel.setText("СЕМЕЙНАЯ СИНХРОНИЗАЦИЯ");
        cloudLabel.setTextColor(Color.rgb(130, 151, 180));
        cloudLabel.setTextSize(10);
        cloudLabel.setTypeface(null, Typeface.BOLD);
        cloudCard.addView(cloudLabel);

        cloudStatus = new TextView(this);
        cloudStatus.setTextColor(Color.rgb(142, 194, 255));
        cloudStatus.setTextSize(13);
        cloudStatus.setPadding(0, dp(5), 0, 0);
        cloudCard.addView(cloudStatus);
        LinearLayout.LayoutParams cloudLp = new LinearLayout.LayoutParams(-1, -2);
        cloudLp.setMargins(0, 0, 0, dp(12));
        root.addView(cloudCard, cloudLp);

        Button account = actionButton("Аккаунт и семейная синхронизация", Color.rgb(43, 105, 190));
        account.setOnClickListener(v -> showAccountDialog());
        LinearLayout.LayoutParams accountLp = new LinearLayout.LayoutParams(-1, -2);
        accountLp.setMargins(0, 0, 0, dp(10));
        root.addView(account, accountLp);

        LinearLayout scanCard = new LinearLayout(this);
        scanCard.setOrientation(LinearLayout.VERTICAL);
        scanCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        scanCard.setBackground(surface(Color.rgb(17, 25, 39), 18, Color.rgb(39, 55, 77)));

        TextView scanTitle = new TextView(this);
        scanTitle.setText("Проверка устройства");
        scanTitle.setTextColor(Color.WHITE);
        scanTitle.setTextSize(17);
        scanTitle.setTypeface(null, Typeface.BOLD);
        scanCard.addView(scanTitle);

        summary = new TextView(this);
        summary.setTextColor(Color.rgb(183, 198, 220));
        summary.setTextSize(13);
        summary.setPadding(0, dp(5), 0, dp(10));
        scanCard.addView(summary);

        Button scan = actionButton("Проверить телефон", Color.rgb(24, 155, 111));
        scan.setOnClickListener(v -> scanApps());
        scanCard.addView(scan);

        Button settings = actionButton("Настройки уведомлений", Color.rgb(39, 51, 70));
        settings.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 26) startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        });
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(-1, -2);
        settingsLp.setMargins(0, dp(8), 0, 0);
        scanCard.addView(settings, settingsLp);

        LinearLayout.LayoutParams scanLp = new LinearLayout.LayoutParams(-1, -2);
        scanLp.setMargins(0, 0, 0, dp(12));
        root.addView(scanCard, scanLp);

        TextView note = new TextView(this);
        note.setText("Важно: оценка риска предварительная. Название приложения само по себе не доказывает мошенничество. Не удаляйте системные приложения.");
        note.setTextColor(Color.rgb(143, 157, 179));
        note.setTextSize(11);
        note.setPadding(dp(2), dp(2), dp(2), dp(10));
        root.addView(note);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView owner = new TextView(this);
        owner.setText("Владелец: Марк Цатурьян");
        owner.setTextColor(Color.rgb(126, 145, 171));
        owner.setTextSize(12);
        owner.setGravity(android.view.Gravity.CENTER);
        owner.setPadding(0, dp(12), 0, dp(4));
        root.addView(owner, new LinearLayout.LayoutParams(-1, -2));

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
            card.setPadding(dp(16),dp(14),dp(16),dp(14)); card.setBackground(surface(Color.rgb(23,32,48),18,Color.rgb(43,58,80)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,0,0,dp(10));
            TextView name=row(item.label+"  •  риск "+item.score,Color.WHITE); name.setTypeface(null,Typeface.BOLD);
            card.addView(name); card.addView(row(item.packageName+"\n"+item.reason,Color.LTGRAY));
            Button details=actionButton("Открыть сведения о приложении", Color.rgb(42, 57, 78));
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
