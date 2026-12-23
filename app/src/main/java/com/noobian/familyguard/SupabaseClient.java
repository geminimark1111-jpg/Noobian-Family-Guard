package com.noobian.familyguard;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class SupabaseClient {
    public static final String URL = "https://xaqpnzaempdonubgrynd.supabase.co";
    public static final String KEY = "sb_publishable_1HFKHVypC4V8JCi0Ukoe1g_IfN5lpcY";
    private static final String PREF = "family_guard_auth";
    private final SharedPreferences prefs;

    public SupabaseClient(Context c) { prefs=c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    public boolean isSignedIn() { return prefs.getString("access_token", null)!=null && prefs.getString("user_id", null)!=null; }
    public String userId() { return prefs.getString("user_id", null); }
    public String getRole() { return prefs.getString("device_role", ""); }
    public void setRole(String role) { prefs.edit().putString("device_role", role).apply(); }

    public JSONObject signInAnonymously() throws Exception {
        JSONObject body = new JSONObject();
        body.put("data", new JSONObject());
        JSONObject result = (JSONObject) request("POST", "/auth/v1/signup", body, null, null);
        JSONObject user = result.optJSONObject("user");
        if (user == null && result.has("id")) user = result;
        if (user == null || !result.has("access_token")) {
            throw new IOException("Supabase не вернул анонимную сессию. Проверь настройку Anonymous Sign-Ins.");
        }
        prefs.edit().putString("access_token", result.getString("access_token"))
            .putString("refresh_token", result.optString("refresh_token", ""))
            .putString("user_id", user.getString("id")).apply();
        return result;
    }
    public void signOut() { prefs.edit().clear().apply(); }

    public JSONObject authenticate(String email, String password, boolean signup) throws Exception {
        JSONObject body=new JSONObject(); body.put("email",email.trim()); body.put("password",password);
        JSONObject result=(JSONObject)request("POST", signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password",body,null,null);
        JSONObject user=result.optJSONObject("user");
        if(user==null && result.has("id")) user=result;
        if(user!=null && result.has("access_token")) {
            prefs.edit().putString("access_token",result.getString("access_token"))
                .putString("refresh_token",result.optString("refresh_token",""))
                .putString("user_id",user.getString("id")).apply();
        }
        return result;
    }

    public String ensureDevice(String name) throws Exception {
        String owner=userId();
        String device=prefs.getString("device_id",null);
        String savedOwner=prefs.getString("device_owner",null);
        if(device!=null && owner.equals(savedOwner)) return device;
        JSONObject row=new JSONObject(); row.put("owner_id",owner); row.put("device_name",name); row.put("platform","android");
        row.put("last_seen_at",now());
        JSONArray created=(JSONArray)request("POST","/rest/v1/guard_devices",row,"return=representation",null);
        String id=created.getJSONObject(0).getString("id");
        prefs.edit().putString("device_id",id).putString("device_owner",owner).apply();
        return id;
    }

    public void uploadFindings(String deviceId, java.util.List<MainActivity.AppRisk> findings) throws Exception {
        if(findings.isEmpty()) return;
        JSONArray rows=new JSONArray();
        for(MainActivity.AppRisk f:findings) {
            JSONObject row=new JSONObject();
            row.put("device_id",deviceId); row.put("owner_id",userId());
            row.put("package_name",f.packageName); row.put("app_label",f.label);
            row.put("risk_score",Math.min(100,f.score*10));
            JSONArray reasons=new JSONArray();
            for(String part:f.reason.split(" • ")) reasons.put(part);
            row.put("reasons",reasons); row.put("event_type","scan"); rows.put(row);
        }
        request("POST","/rest/v1/guard_events",rows,"return=minimal",null);
    }

    private Object request(String method,String path,Object body,String prefer,String retry) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(URL+path).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("apikey",KEY); c.setRequestProperty("Content-Type","application/json");
        c.setRequestProperty("Accept","application/json");
        String token=retry!=null?retry:prefs.getString("access_token",null);
        c.setRequestProperty("Authorization","Bearer "+(token==null?KEY:token));
        if(prefer!=null)c.setRequestProperty("Prefer",prefer);
        if(body!=null){c.setDoOutput(true); try(OutputStream o=c.getOutputStream()){o.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
        int code=c.getResponseCode(); InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
        String response=read(in); c.disconnect();
        if(code<200||code>=300) throw new IOException("Supabase HTTP "+code+": "+response);
        if(response==null||response.isEmpty())return new JSONObject();
        if(response.startsWith("["))return new JSONArray(response);
        return new JSONObject(response);
    }
    private String now(){ SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"); f.setTimeZone(TimeZone.getTimeZone("UTC")); return f.format(new Date()); }
    private String read(InputStream in)throws Exception {
        if(in==null)return ""; ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n;
        while((n=in.read(buf))!=-1)b.write(buf,0,n); return b.toString("UTF-8");
    }
}
