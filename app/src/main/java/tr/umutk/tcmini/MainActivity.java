package tr.umutk.tcmini;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.DownloadManager;
import android.content.ContentValues;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.widget.ProgressBar;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final String API = "https://gsbbizapi.gsb.gov.tr";
    static final int BG = 0xFF000000, FG = 0xFFFFFFFF, DIM = 0xFF8A8A8A, CARD = 0xFF0E0E0E, LINE = 0xFF242424,
            RED = 0xFFFF5A5A, GREEN = 0xFF4ADE80, AMBER = 0xFFFBBF24;
    static final String DARK = "(function(){if(document.getElementById('bzd'))return;var s=document.createElement('style');s.id='bzd';"
            + "s.textContent='html{background:#fff!important;filter:invert(1) hue-rotate(180deg)!important}"
            + "img,video,picture,canvas{filter:invert(1) hue-rotate(180deg)!important}';document.documentElement.appendChild(s);})()";

    static final String CLEAN = "(function(){if(location.host.indexOf('turkiye.gov.tr')<0||document.getElementById('bzc'))return;var s=document.createElement('style');s.id='bzc';"
            + "s.textContent='#skipLinks,.skipLinks,footer,#footer,.footer,#pageFooter,.pageFooter,.breadcrumb,#breadcrumb,.breadcrumbs,.share,.socialShare,.shareBox,.rating,.ratingArea,.serviceRating,#feedback,.cookieBar,.kvkk{display:none!important}"
            + "body{background:#fff!important;-webkit-text-size-adjust:100%!important}';document.documentElement.appendChild(s);"
            + "if(!document.querySelector('meta[name=viewport]')){var m=document.createElement('meta');m.name='viewport';m.content='width=device-width,initial-scale=1';document.head&&document.head.appendChild(m)}})()";
    String pendQ, pendNav;
    ProgressBar prog;
    ValueCallback<Uri[]> fcb;
    static final String BLACK = "(function(){if(location.host.indexOf('turkiye.gov.tr')<0)return;var W=innerWidth;[].forEach.call(document.querySelectorAll('video'),function(v){v.style.setProperty('display','none','important')});"
            + "[].forEach.call(document.querySelectorAll('body,body *'),function(e){var g=e.tagName;if(g=='IMG'||g=='svg'||g=='path'||g=='INPUT'||g=='BUTTON'||g=='SELECT'||g=='I')return;var r=e.getBoundingClientRect();if(r.width<W*0.6||r.height<30)return;"
            + "var cs=getComputedStyle(e);if(cs.backgroundImage!='none')e.style.setProperty('background-image','none','important');var m=cs.backgroundColor.match(/[\\d.]+/g);"
            + "if(m&&(m.length<4||+m[3]>0)&&(+m[0]+ +m[1]+ +m[2])<735)e.style.setProperty('background-color','#fff','important')})})()";

    void setWebTitle(String tt) {
        if (loginMode || edMode || tt == null || tt.length() == 0 || tt.startsWith("http") || tt.contains("turkiye.gov.tr/")) return;
        webTitle.setText(cleanTitle(tt));
    }

    void dlg(String m, boolean cancel, final JsResult r) {
        AlertDialog.Builder b = new AlertDialog.Builder(this, R.style.D).setMessage(m).setPositiveButton("tamam", (a, x) -> r.confirm());
        if (cancel) b.setNegativeButton("vazgeç", (a, x) -> r.cancel());
        b.setOnCancelListener(a -> r.cancel()).show();
    }

    void ext(String u) {
        try {
            Intent i = u.startsWith("intent:") ? Intent.parseUri(u, Intent.URI_INTENT_SCHEME) : new Intent(Intent.ACTION_VIEW, Uri.parse(u));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setComponent(null);
            try { startActivity(i); }
            catch (Exception e) {
                String fb = i.getStringExtra("browser_fallback_url");
                if (fb != null) web.loadUrl(fb);
                else if (i.getPackage() != null) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + i.getPackage())));
            }
        } catch (Exception e) { toast("açılamadı"); }
    }

    @Override protected void onActivityResult(int rq, int rc, Intent d) {
        if (rq == 7 && fcb != null) { fcb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(rc, d)); fcb = null; return; }
        super.onActivityResult(rq, rc, d);
    }

    void download(WebView wv, String url, String ua, String cd, String mime) {
        String name = URLUtil.guessFileName(url, cd, mime);
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            wv.evaluateJavascript("(function(){fetch(" + JSONObject.quote(url) + ").then(function(r){return r.blob()}).then(function(b){var f=new FileReader();f.onload=function(){BZ.save(f.result.split(',')[1]," + JSONObject.quote(mime == null ? "" : mime) + "," + JSONObject.quote(name) + ")};f.readAsDataURL(b)}).catch(function(e){BZ.err(''+e)})})()", null);
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != 0) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 9);
            toast("izin ver, sonra tekrar indir");
            return;
        }
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            String ck = CookieManager.getInstance().getCookie(url);
            if (ck != null) r.addRequestHeader("Cookie", ck);
            r.addRequestHeader("User-Agent", ua);
            r.addRequestHeader("Referer", wv.getUrl());
            if (mime != null) r.setMimeType(mime);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
            toast("indiriliyor: " + name);
        } catch (Exception e) { toast("indirilemedi: " + e.getMessage()); }
    }

    class Bridge {
        @JavascriptInterface public void save(String b64, String mime, String name) {
            try {
                byte[] d = Base64.decode(b64, 0);
                if (mime == null || mime.length() == 0) mime = "application/pdf";
                if (!name.contains(".") && mime.contains("pdf")) name += ".pdf";
                Uri out;
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    out = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    java.io.OutputStream os = getContentResolver().openOutputStream(out);
                    os.write(d); os.close();
                } else {
                    java.io.File f = new java.io.File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), name);
                    java.io.FileOutputStream os = new java.io.FileOutputStream(f);
                    os.write(d); os.close();
                    out = null;
                }
                final Uri o = out; final String m = mime, n = name;
                ui.post(() -> {
                    toast("indirildi: " + n);
                    if (o != null) try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(o, m).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); } catch (Exception e) { }
                });
            } catch (Exception e) { final String er = e.toString(); ui.post(() -> toast("indirilemedi: " + er)); }
        }
        @JavascriptInterface public void err(String e) { ui.post(() -> toast("indirilemedi: " + e)); }
    }

    // sık kullanılan e-devlet hizmetleri
    void svcRec(String title, String u) {
        if (title == null || u == null || !u.startsWith("https://www.turkiye.gov.tr/")) return;
        String path = Uri.parse(u).getPath();
        if (path == null || path.length() < 4 || path.matches("(?i)/(arama|giris|cikis|mesaj|kurumlar|hizmetler|belediyeler|firmalar|universiteler|404).*")) return;
        String t = title.split(" \\| ")[0].replace("Devletin Kısayolu", "").trim();
        if (t.length() < 3 || t.contains("404") || t.toLowerCase().contains("bulunamad")) return;
        String key = "https://www.turkiye.gov.tr" + path;
        try {
            JSONArray a = new JSONArray(sp.getString("svc", "[]")), b = new JSONArray();
            int c = 0;
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (o.optString("u").equals(key)) c = o.optInt("c"); else b.put(o); }
            JSONObject n = new JSONObject().put("t", t).put("u", key).put("c", c + 1).put("l", System.currentTimeMillis());
            JSONArray r = new JSONArray().put(n);
            for (int i = 0; i < b.length() && i < 40; i++) r.put(b.get(i));
            sp.edit().putString("svc", r.toString()).apply();
        } catch (Exception e) { }
    }

    JSONArray svcTop(int n, String q) {
        JSONArray out = new JSONArray();
        try {
            JSONArray a = new JSONArray(sp.getString("svc", "[]"));
            List<JSONObject> l = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (q.length() == 0 || o.optString("t").toLowerCase(new Locale("tr")).contains(q)) l.add(o); }
            Collections.sort(l, (x, y) -> y.optInt("c") != x.optInt("c") ? y.optInt("c") - x.optInt("c") : Long.compare(y.optLong("l"), x.optLong("l")));
            for (int i = 0; i < l.size() && i < n; i++) out.put(l.get(i));
        } catch (Exception e) { }
        return out;
    }

    List<String> hist() {
        List<String> l = new ArrayList<>();
        try { JSONArray a = new JSONArray(sp.getString("hist", "[]")); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); } catch (Exception e) { }
        return l;
    }

    void histAdd(String q) {
        List<String> l = hist();
        l.remove(q);
        l.add(0, q);
        JSONArray a = new JSONArray();
        for (int i = 0; i < l.size() && i < 12; i++) a.put(l.get(i));
        sp.edit().putString("hist", a.toString()).apply();
    }

    interface CB { void r(int code, String body); }

    SharedPreferences sp;
    ExecutorService ex = Executors.newFixedThreadPool(3);
    Handler ui = new Handler(Looper.getMainLooper());
    LinearLayout list, webBox, tilesBox, navHome, navSearch, navProfile;
    TextView titleTv, webTitle;
    ImageView dbg;
    ImageView backIv;
    WebView web;
    boolean loginMode, home = true;
    Runnable cur;
    int gen = 0, anim = 0;
    JSONArray evci = new JSONArray();
    Calendar[] dt = {null, null};

    // ---------- util ----------
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    boolean ok(int c) { return c >= 200 && c < 300; }
    Object parse(String s) { try { return new JSONTokener(s).nextValue(); } catch (Exception e) { return null; } }

    String find(Object o, String key, int d) {
        if (d > 4 || !(o instanceof JSONObject)) return null;
        JSONObject j = (JSONObject) o;
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String k = i.next();
            Object v = j.opt(k);
            if (k.equalsIgnoreCase(key) && v != null && !(v instanceof JSONObject) && !(v instanceof JSONArray) && !JSONObject.NULL.equals(v)) return String.valueOf(v);
        }
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String r = find(j.opt(i.next()), key, d + 1);
            if (r != null) return r;
        }
        return null;
    }

    String s(Object o, String k) { return find(o, k, 0); }

    int num(Object o, String k) {
        String v = s(o, k);
        try { return (int) Double.parseDouble(v); } catch (Exception e) { return -1; }
    }

    JSONArray arr(Object o, int d) {
        if (o instanceof JSONArray) return (JSONArray) o;
        if (o instanceof JSONObject && d < 4) {
            JSONObject j = (JSONObject) o;
            Object x = j.opt("data");
            if (x != null) { JSONArray a = arr(x, d + 1); if (a != null) return a; }
            for (Iterator<String> i = j.keys(); i.hasNext(); ) {
                Object y = j.opt(i.next());
                if (y instanceof JSONArray) return (JSONArray) y;
            }
        }
        return null;
    }

    JSONArray keyArr(Object o, String sub, int d) {
        if (d > 4 || !(o instanceof JSONObject)) return null;
        JSONObject j = (JSONObject) o;
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String k = i.next();
            if (k.toLowerCase().contains(sub) && j.opt(k) instanceof JSONArray) return (JSONArray) j.opt(k);
        }
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            JSONArray a = keyArr(j.opt(i.next()), sub, d + 1);
            if (a != null) return a;
        }
        return null;
    }

    String dmy(String s) {
        if (s == null || !s.matches("^\\d{4}-\\d\\d-\\d\\d.*")) return s == null ? "" : s;
        return s.substring(8, 10) + "." + s.substring(5, 7) + "." + s.substring(0, 4);
    }

    List<String[]> fields(Object o) {
        List<String[]> out = new ArrayList<>();
        if (!(o instanceof JSONObject)) return out;
        JSONObject j = (JSONObject) o;
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String k = i.next();
            Object v = j.opt(k);
            if (v == null || JSONObject.NULL.equals(v) || v instanceof JSONArray) continue;
            if (v instanceof JSONObject) { out.addAll(fields(v)); continue; }
            String t = String.valueOf(v).trim();
            String kl = k.toLowerCase();
            if (t.length() == 0 || t.equals("0") || t.equals("0.0") || t.matches("^[0-9a-fA-F]{8}-[0-9a-fA-F-]{27}$")) continue;
            if (kl.equals("id") || kl.endsWith("id") || kl.endsWith("pk") || kl.contains("kod") || kl.contains("silindi") || kl.contains("kullanici")
                    || kl.contains("donem") || kl.contains("batch") || kl.contains("zaman") || kl.contains("resulttype") || kl.contains("success")
                    || kl.contains("ip") && kl.length() < 8) continue;
            if (t.matches("^\\d{4}-\\d\\d-\\d\\d.*")) t = dmy(t);
            out.add(new String[]{k, t});
        }
        return out;
    }

    // ---------- http ----------
    void api(String m, String p, String b, boolean auth, CB cb) {
        http(API + p, m, b, auth ? "Bearer " + sp.getString("t", "") : null, (code, out) -> {
            if (code == 401 && auth) { logout(false); login(); return; }
            if (!ok(code)) toast("Hata " + code + ": " + (out.length() > 160 ? out.substring(0, 160) : out));
            cb.r(code, out);
        });
    }

    void http(String url, String m, String b, String authHeader, CB cb) { http(url, m, b, authHeader, null, cb); }

    void http(String url, String m, String b, String authHeader, Map<String, String> extra, CB cb) {
        ex.execute(() -> {
            Object[] rr = httpOnce(url, m, b, authHeader, extra, 0);
            final int fc = (Integer) rr[0];
            final String fo = (String) rr[1];
            ui.post(() -> cb.r(fc, fo));
        });
    }

    // returns {code, body}; redirect-follows manually (keeping method/body) since
    // HttpURLConnection silently turns POST into GET on 301/302/303 redirects
    Object[] httpOnce(String url, String m, String b, String authHeader, Map<String, String> extra, int depth) {
        int code = -1;
        String out = "";
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod(m);
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) MuzeKart/2.1.4");
            c.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9");
            if (authHeader != null) c.setRequestProperty("Authorization", authHeader);
            if (extra != null) for (Map.Entry<String, String> e : extra.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
            if (b != null) { c.setDoOutput(true); c.getOutputStream().write(b.getBytes("UTF-8")); }
            code = c.getResponseCode();
            if ((code == 301 || code == 302 || code == 307 || code == 308) && depth < 3) {
                String loc = c.getHeaderField("Location");
                if (loc != null) {
                    if (!loc.startsWith("http")) { URL base = new URL(url); loc = new URL(base, loc).toString(); }
                    return httpOnce(loc, m, b, authHeader, extra, depth + 1);
                }
            }
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (is != null) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) o.write(buf, 0, n);
                out = o.toString("UTF-8");
            }
        } catch (Exception e) { out = String.valueOf(e); }
        return new Object[]{code, out};
    }

    // ---------- müzekart ----------
    static final String MK_API = "https://mysapi.muze.gov.tr/api/";

    // authTok: raw token (mysapi uses no "Bearer " prefix) or null; mfa=true adds _mfaStepToken header
    void mkApi(String m, String p, String b, String authTok, boolean mfa, CB cb) {
        Map<String, String> ex0 = null;
        if (mfa) { ex0 = new HashMap<>(); ex0.put("_mfaStepToken", "true"); }
        String ah = (authTok != null && authTok.length() > 0) ? authTok : null;
        final boolean isSession = authTok != null && authTok.equals(sp.getString("mkT", ""));
        http(MK_API + p, m, b, ah, ex0, (code, out) -> {
            if (code == 401 && isSession) { sp.edit().remove("mkT").remove("mkPid").apply(); toast("müzekart oturumu kapandı"); go("müzekart", this::mkLoginScreen); return; }
            cb.r(code, out);
        });
    }

    String jwtClaim(String tok, String key) {
        try {
            String[] p = tok.split("\\.");
            String j = new String(Base64.decode(p[1], Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP), "UTF-8");
            return new JSONObject(j).optString(key, "");
        } catch (Exception e) { return ""; }
    }

    boolean mkLoggedIn() { return sp.getString("mkT", "").length() > 0; }

    void mkScreen() {
        if (mkLoggedIn()) mkCards(); else mkLoginScreen();
    }

    void mkLoginScreen() {
        clearList();
        LinearLayout c = card();
        c.addView(row("card", FG, "müzekart'a giriş yap", true));
        add(c);
        final EditText em = edit("e-posta", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        final EditText pw = edit("şifre", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout fc = card();
        fc.addView(em);
        View sp0 = new View(this);
        fc.addView(sp0, new LinearLayout.LayoutParams(-1, dp(8)));
        fc.addView(pw);
        add(fc);
        add(btn("giriş yap", true, v -> mkLogin(em.getText().toString().trim(), pw.getText().toString())));
    }

    void mkLogin(String email, String pass) {
        loading();
        try {
            JSONObject b = new JSONObject().put("email", email).put("password", pass);
            mkApi("POST", "User/CheckLogin", b.toString(), null, false, (code, out) -> {
                try {
                    JSONObject o = new JSONObject(out);
                    JSONObject d = o.optJSONObject("data");
                    if (d == null) d = o.has("personId") || o.has("token") ? o : null;
                    if (d == null) { mkErr("[" + MK_API + "User/CheckLogin] " + out, code, this::mkLoginScreen); return; }
                    Object mfaRaw = d.opt("mfaVerification");
                    boolean needMfa = mfaRaw != null && !(mfaRaw instanceof Boolean && !((Boolean) mfaRaw)) && !"false".equals(String.valueOf(mfaRaw));
                    String tok = d.optString("token", "");
                    // on MFA the token field is a temporaryToken, not a session token
                    if (needMfa) { mkOtpScreen(tok); return; }
                    boolean ack = d.optBoolean("acknowledge", true);
                    if (ack && tok.length() > 0) {
                        String pid = d.optString("personId", "");
                        if (pid.length() == 0) pid = jwtClaim(tok, "personId");
                        sp.edit().putString("mkT", tok).putString("mkPid", pid).putString("mkLastLogin", out).apply();
                        mkCards();
                        return;
                    }
                    String msg = d.optString("message", d.optString("title", ""));
                    clearList();
                    LinearLayout c = card();
                    c.addView(row("person", RED, msg.length() > 0 ? msg : "giriş başarısız (kod " + code + ")", false));
                    add(c);
                    add(btn("tekrar dene", false, v -> mkLoginScreen()));
                } catch (Exception e) { mkErr(out, code, this::mkLoginScreen); }
            });
        } catch (Exception e) { empty("hata"); }
    }

    void mkErr(String out, int code, Runnable retry) {
        clearList();
        empty("yanıt (kod " + code + "): " + (out.length() > 220 ? out.substring(0, 220) : out));
        add(btn("tekrar dene", false, v -> retry.run()));
    }

    void mkSendOtp(String tmpTok) {
        loading();
        mkApi("POST", "user/SendOTPCode", "{}", tmpTok, true, (code, out) -> {
            String tok2 = tmpTok;
            try {
                JSONObject o = new JSONObject(out);
                JSONObject d = o.optJSONObject("data");
                if (d != null && d.optString("token", "").length() > 0) tok2 = d.optString("token", "");
            } catch (Exception ignored) {}
            mkOtpScreen(tok2);
        });
    }

    void mkOtpScreen(String tmpTok) {
        clearList();
        LinearLayout c = card();
        c.addView(row("card", FG, "e-postana gelen kodu gir", true));
        add(c);
        final EditText code0 = edit("doğrulama kodu", InputType.TYPE_CLASS_NUMBER);
        LinearLayout fc = card();
        fc.addView(code0);
        add(fc);
        add(btn("doğrula", true, v -> mkValidateOtp(tmpTok, code0.getText().toString().trim())));
        add(btn("kodu tekrar gönder", false, v -> mkSendOtp(tmpTok)));
        add(btn("vazgeç", false, v -> mkLoginScreen()));
    }

    void mkValidateOtp(String tmpTok, String code0) {
        loading();
        try {
            JSONObject b = new JSONObject().put("otpCode", code0);
            mkApi("POST", "user/ValidateOTPCode", b.toString(), tmpTok, true, (code, out) -> {
                try {
                    JSONObject o = new JSONObject(out);
                    JSONObject d = o.optJSONObject("data");
                    String tok = d != null ? d.optString("token", "") : "";
                    if (tok.length() > 0) {
                        String pid = d != null ? d.optString("personId", "") : "";
                        if (pid.length() == 0) pid = jwtClaim(tok, "personId");
                        sp.edit().putString("mkT", tok).putString("mkPid", pid).putString("mkLastLogin", out).apply();
                        mkCards();
                        return;
                    }
                    String msg = d != null ? d.optString("message", d.optString("title", "")) : "";
                    clearList();
                    empty(msg.length() > 0 ? msg : "doğrulama başarısız (kod " + code + ")");
                    add(btn("tekrar dene", false, v -> mkOtpScreen(tmpTok)));
                } catch (Exception e) { mkErr(out, code, () -> mkOtpScreen(tmpTok)); }
            });
        } catch (Exception e) { empty("hata"); }
    }

    void mkCards() {
        String pid = sp.getString("mkPid", "");
        if (pid.length() == 0) {
            clearList();
            String raw = sp.getString("mkLastLogin", "");
            empty("kullanıcı kimliği bulunamadı, giriş yanıtı: " + (raw.length() > 300 ? raw.substring(0, 300) : raw));
            add(btn("çıkış yap", false, v -> { sp.edit().remove("mkT").remove("mkPid").apply(); mkLoginScreen(); }));
            return;
        }
        loading();
        String tok = sp.getString("mkT", "");
        String body = null;
        try { body = new JSONObject().put("personId", pid).toString(); } catch (Exception ignored) {}
        mkApi("POST", "User/GetPersonCatalogList", body, tok, false, (code, out) -> {
            clearList();
            LinearLayout h = card();
            h.addView(row("card", FG, "müzekart", true));
            h.addView(btn("profil bilgilerim", false, v -> mkProfile()));
            add(h);
            if (!ok(code)) { empty("kartlar alınamadı (kod " + code + "): " + (out.length() > 160 ? out.substring(0, 160) : out)); add(btn("çıkış yap", false, v -> { sp.edit().remove("mkT").remove("mkPid").apply(); mkLoginScreen(); })); return; }
            try {
                JSONObject o = new JSONObject(out);
                JSONArray arr = o.optJSONArray("data");
                if (arr == null) arr = o.optJSONArray("Data");
                if (arr == null || arr.length() == 0) { add(tvPad("kayıtlı kart bulunamadı")); }
                else for (int i = 0; i < arr.length(); i++) {
                    JSONObject it = arr.getJSONObject(i);
                    String name = it.optString("catalogDesc", it.optString("catalogBriefDesc", "müzekart"));
                    String serial = it.optString("fullSerialNo", it.optString("serialNo", ""));
                    String catNo = it.optString("catalogNo", "");
                    String serialNo = it.optString("serialNo", serial);
                    String exp = it.optString("expireDate", "");
                    if (exp.matches("^\\d{4}-\\d\\d-\\d\\d.*")) exp = dmy(exp);
                    LinearLayout c = card();
                    c.addView(row("card", FG, name, true));
                    if (serial.length() > 0) { TextView s1 = tv("kart no: " + serial, 13, 0xFFD8D8D8, false); s1.setPadding(dp(28), dp(4), 0, 0); c.addView(s1); }
                    if (exp.length() > 0) { TextView s2 = tv("geçerlilik: " + exp, 13, 0xFFD8D8D8, false); s2.setPadding(dp(28), dp(2), 0, 0); c.addView(s2); }
                    final String fcat = catNo, fser = serialNo, fname = name;
                    c.addView(btn("qr göster", false, v -> mkQr(fcat, fser, fname)));
                    add(c);
                }
            } catch (Exception e) { add(tvPad("kartlar okunamadı: " + (out.length() > 160 ? out.substring(0, 160) : out))); }
            add(btn("çıkış yap", false, v -> { sp.edit().remove("mkT").remove("mkPid").apply(); mkLoginScreen(); }));
        });
    }

    TextView tvPad(String s) { TextView t = tv(s, 14, DIM, false); t.setPadding(dp(4), dp(10), dp(4), dp(4)); return t; }

    // some login responses omit personId; GetPersonInfo works with just the token
    // and returns it, so fetch that first and cache it for the catalog/qr calls
    void mkFetchPersonId(Runnable then) {
        loading();
        String tok = sp.getString("mkT", "");
        mkApi("POST", "User/GetPersonInfo", "{}", tok, false, (code, out) -> {
            try {
                JSONObject o = new JSONObject(out);
                JSONObject d = o.optJSONObject("data");
                if (d == null) d = o;
                String pid = d.optString("personId", d.optString("id", ""));
                if (pid.length() > 0) { sp.edit().putString("mkPid", pid).apply(); then.run(); return; }
                clearList();
                empty("kullanıcı kimliği alınamadı (kod " + code + "): " + (out.length() > 160 ? out.substring(0, 160) : out));
                add(btn("tekrar dene", false, v -> mkFetchPersonId(then)));
            } catch (Exception e) {
                clearList();
                empty("yanıt (kod " + code + "): " + (out.length() > 160 ? out.substring(0, 160) : out));
                add(btn("tekrar dene", false, v -> mkFetchPersonId(then)));
            }
        });
    }

    void mkProfile() {
        String pid = sp.getString("mkPid", "");
        if (pid.length() == 0) { mkFetchPersonId(this::mkProfile); return; }
        loading();
        String tok = sp.getString("mkT", "");
        String body = null;
        try { body = new JSONObject().put("personId", pid).toString(); } catch (Exception ignored) {}
        mkApi("POST", "User/GetPersonInfo", body, tok, false, (code, out) -> {
            clearList();
            add(btn("← kartlarım", false, v -> mkCards()));
            if (!ok(code)) { empty("profil alınamadı (kod " + code + "): " + (out.length() > 160 ? out.substring(0, 160) : out)); return; }
            try {
                JSONObject o = new JSONObject(out);
                JSONObject d = o.optJSONObject("data");
                if (d == null) d = o;
                String nm = (d.optString("name", "") + " " + d.optString("lastName", d.optString("surname", ""))).trim();
                LinearLayout c = card();
                c.addView(row("person", FG, nm.length() > 0 ? nm : "profil", true));
                String em0 = d.optString("email", "");
                String ph = d.optString("phone", d.optString("gsm", ""));
                if (em0.length() > 0) { TextView e1 = tv("e-posta: " + em0, 13, 0xFFD8D8D8, false); e1.setPadding(dp(28), dp(4), 0, 0); c.addView(e1); }
                if (ph.length() > 0) { TextView e2 = tv("telefon: " + ph, 13, 0xFFD8D8D8, false); e2.setPadding(dp(28), dp(2), 0, 0); c.addView(e2); }
                add(c);
            } catch (Exception e) { empty("profil okunamadı"); }
        });
    }

    void mkQr(String catalogNo, String serialNo, String name) {
        loading();
        String tok = sp.getString("mkT", "");
        String body = null;
        try {
            body = new JSONObject().put("catalogNo", catalogNo).put("serialNo", serialNo)
                    .put("platform", "android").put("appVersion", "2.1.4").toString();
        } catch (Exception ignored) {}
        mkApi("POST", "User/GenerateDigitalMzkCode", body, tok, false, (code, out) -> {
            String qr = "";
            try {
                JSONObject o = new JSONObject(out);
                JSONObject d = o.optJSONObject("data");
                qr = d != null ? d.optString("digitalMzkCode", "") : o.optString("digitalMzkCode", "");
            } catch (Exception ignored) {}
            if (qr.length() == 0) qr = serialNo; // fallback
            mkShowQr(qr, name, code, out);
        });
    }

    void mkShowQr(String data, String name, int code, String rawOut) {
        clearList();
        add(btn("← kartlarım", false, v -> mkCards()));
        try {
            android.graphics.Bitmap bmp = qrBitmap(data, 280);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setBackgroundColor(0xFFFFFFFF);
            iv.setPadding(dp(16), dp(16), dp(16), dp(16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(280 + 32), dp(280 + 32));
            lp.topMargin = dp(16);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            list.addView(iv, lp);
            TextView s = tv(name, 14, FG, true);
            s.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
            sl.topMargin = dp(12);
            list.addView(s, sl);
            if (!ok(code)) {
                TextView w = tv("(qr sunucudan alınamadı kod " + code + ", kart no gösteriliyor)", 11, DIM, false);
                w.setGravity(Gravity.CENTER);
                w.setPadding(dp(8), dp(8), dp(8), 0);
                list.addView(w);
            }
        } catch (Exception e) { empty("qr oluşturulamadı"); }
    }

    android.graphics.Bitmap qrBitmap(String data, int size) throws Exception {
        com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter().encode(data, com.google.zxing.BarcodeFormat.QR_CODE, size, size);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.RGB_565);
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) bmp.setPixel(x, y, m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
        return bmp;
    }

    // ---------- e-nabız ----------
    static final String EN_API = "https://enabizservis.saglik.gov.tr/api/";

    void enApi(String m, String p, String b, boolean auth, CB cb) {
        String ah = auth ? sp.getString("enT", "") : null;
        http(EN_API + p, m, b, ah, (code, out) -> {
            if (code == 401 && auth) { sp.edit().remove("enT").apply(); toast("e-nabız oturumu kapandı"); go("e-nabız", this::enLoginScreen); return; }
            cb.r(code, out);
        });
    }

    boolean enLoggedIn() { return sp.getString("enT", "").length() > 0; }

    void enScreen() {
        if (enLoggedIn()) enHome(); else enLoginScreen();
    }

    void enLoginScreen() {
        clearList();
        LinearLayout c = card();
        c.addView(row("card", FG, "e-nabız'a giriş yap", true));
        add(c);
        final EditText tc = edit("T.C. kimlik no", InputType.TYPE_CLASS_NUMBER);
        final EditText pw = edit("e-devlet şifresi", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout fc = card();
        fc.addView(tc);
        View sp0 = new View(this);
        fc.addView(sp0, new LinearLayout.LayoutParams(-1, dp(8)));
        fc.addView(pw);
        add(fc);
        add(btn("giriş yap", true, v -> enLogin(tc.getText().toString().trim(), pw.getText().toString())));
    }

    String md5(String s) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte bb : d) sb.append(String.format("%02x", bb));
            return sb.toString();
        } catch (Exception e) { return s; }
    }

    void enLogin(String tcNo, String pass) {
        loading();
        try {
            JSONObject b = new JSONObject().put("tcKimlikNo", tcNo).put("sifre", pass)
                    .put("sifreMD5", md5(pass)).put("platform", "android").put("cihazTipi", "android")
                    .put("deviceId", android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.ANDROID_ID))
                    .put("appVersion", "1.0");
            enApi("POST", "Account/LoginMobile", b.toString(), false, (code, out) -> {
                try {
                    JSONObject o = new JSONObject(out);
                    JSONObject d = o.optJSONObject("data");
                    if (d == null) d = o;
                    String tok = d.optString("token", "");
                    Object otpNeed = d.opt("smsOnay");
                    boolean needSms = (otpNeed instanceof Boolean && (Boolean) otpNeed) || d.has("smsOnayHataKodu") && d.optInt("smsOnayHataKodu", 0) != 0;
                    if (tok.length() == 0 && (needSms || d.optBoolean("smsApproval", false))) { enOtpScreen(tcNo, d.optString("profilID", "")); return; }
                    if (tok.length() > 0) {
                        sp.edit().putString("enT", tok).putString("enPid", d.optString("profilID", "")).apply();
                        enHome();
                        return;
                    }
                    String msg = d.optString("message", d.optString("mesaj", ""));
                    clearList();
                    empty(msg.length() > 0 ? msg : "giriş başarısız (kod " + code + "): " + (out.length() > 200 ? out.substring(0, 200) : out));
                    add(btn("tekrar dene", false, v -> enLoginScreen()));
                } catch (Exception e) {
                    clearList();
                    empty("yanıt (kod " + code + "): " + (out.length() > 220 ? out.substring(0, 220) : out));
                    add(btn("tekrar dene", false, v -> enLoginScreen()));
                }
            });
        } catch (Exception e) { empty("hata"); }
    }

    void enOtpScreen(String tcNo, String profilId) {
        clearList();
        LinearLayout c = card();
        c.addView(row("card", FG, "telefonuna gelen sms kodunu gir", true));
        add(c);
        final EditText code0 = edit("sms kodu", InputType.TYPE_CLASS_NUMBER);
        LinearLayout fc = card();
        fc.addView(code0);
        add(fc);
        add(btn("doğrula", true, v -> enValidateOtp(tcNo, profilId, code0.getText().toString().trim())));
        add(btn("vazgeç", false, v -> enLoginScreen()));
    }

    void enValidateOtp(String tcNo, String profilId, String code0) {
        loading();
        try {
            JSONObject b = new JSONObject().put("tcKimlikNo", tcNo).put("profilID", profilId).put("smsOTPCode", code0).put("otp_tckimlik", tcNo);
            enApi("POST", "Account/SmsOnayKontrolMobil", b.toString(), false, (code, out) -> {
                try {
                    JSONObject o = new JSONObject(out);
                    JSONObject d = o.optJSONObject("data");
                    if (d == null) d = o;
                    String tok = d.optString("token", "");
                    if (tok.length() > 0) {
                        sp.edit().putString("enT", tok).putString("enPid", d.optString("profilID", profilId)).apply();
                        enHome();
                        return;
                    }
                    String msg = d.optString("message", d.optString("mesaj", ""));
                    clearList();
                    empty(msg.length() > 0 ? msg : "doğrulama başarısız (kod " + code + "): " + (out.length() > 200 ? out.substring(0, 200) : out));
                    add(btn("tekrar dene", false, v -> enOtpScreen(tcNo, profilId)));
                } catch (Exception e) {
                    clearList();
                    empty("yanıt (kod " + code + "): " + (out.length() > 220 ? out.substring(0, 220) : out));
                    add(btn("tekrar dene", false, v -> enOtpScreen(tcNo, profilId)));
                }
            });
        } catch (Exception e) { empty("hata"); }
    }

    void enHome() {
        clearList();
        LinearLayout h = card();
        h.addView(row("card", FG, "e-nabız", true));
        add(h);
        add(btn("tahlil sonuçlarım", false, v -> enList("HastaBilgileri/GetTahlilBilgileriV3", "test")));
        add(btn("raporlarım", false, v -> enList("HastaBilgileri/GetRaporBilgileriV3", "rapor")));
        add(btn("ilaçlarım", false, v -> enList("HastaBilgileri/GetIlacBilgileri", "ilac")));
        add(btn("randevularım", false, v -> enList("Randevular/GetRandevularV2", "randevu")));
        add(btn("aşı takvimim", false, v -> enList("AsiTakvimi/GetAsilar", "asi")));
        add(btn("çıkış yap", false, v -> { sp.edit().remove("enT").remove("enPid").apply(); enLoginScreen(); }));
    }

    void enList(String path, String kind) {
        loading();
        enApi("GET", path, null, true, (code, out) -> {
            clearList();
            add(btn("← e-nabız", false, v -> enHome()));
            if (!ok(code)) { empty("alınamadı (kod " + code + "): " + (out.length() > 200 ? out.substring(0, 200) : out)); return; }
            try {
                JSONObject o = new JSONObject(out);
                JSONArray arr = o.optJSONArray("data");
                if (arr == null) arr = o.optJSONArray("Data");
                if (arr == null) { empty("liste alınamadı: " + (out.length() > 200 ? out.substring(0, 200) : out)); return; }
                if (arr.length() == 0) { add(tvPad("kayıt bulunamadı")); return; }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject it = arr.getJSONObject(i);
                    String title = it.optString("ad", it.optString("adi", it.optString("tetkikAdi", it.optString("ilacAdi", it.optString("name", "kayıt")))));
                    String sub = it.optString("tarih", it.optString("islemTarihi", it.optString("date", "")));
                    LinearLayout c = card();
                    c.addView(row("card", FG, title, true));
                    if (sub.length() > 0) { TextView s1 = tv(sub, 13, 0xFFD8D8D8, false); s1.setPadding(dp(28), dp(4), 0, 0); c.addView(s1); }
                    add(c);
                }
            } catch (Exception e) { empty("okunamadı: " + (out.length() > 200 ? out.substring(0, 200) : out)); }
        });
    }

    boolean tokenValid() {
        String t = sp.getString("t", "");
        try {
            String[] p = t.split("\\.");
            String j = new String(Base64.decode(p[1], Base64.URL_SAFE), "UTF-8");
            long e = new JSONObject(j).optLong("exp", 0);
            return e == 0 || e > System.currentTimeMillis() / 1000 + 30;
        } catch (Exception e) { return t.length() > 0; }
    }

    // ---------- lifecycle ----------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("b", 0);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        if (tokenValid()) { home(); detail(null); } else login();
    }

    @Override public void onBackPressed() {
        if (edVerify) { if (hid.canGoBack()) { hid.goBack(); return; } edUnreveal(); return; }
        if (webBox.getVisibility() == View.VISIBLE) {
            if (web.canGoBack()) { web.goBack(); return; }
            if (loginMode) {
                if (sp.getString("t", null) != null) { loginMode = false; hideWeb(); } else moveTaskToBack(true);
                return;
            }
            edMode = false;
            hideWeb();
            return;
        }
        if (!home) {
            if (edScreen && hid != null && hid.canGoBack()) { edGen = gen; edTry = 0; loading(); hid.goBack(); return; }
            home();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null && webBox.getVisibility() == View.VISIBLE) {
            web.onResume();
            web.resumeTimers();
            web.evaluateJavascript("(function(){try{window.dispatchEvent(new Event('focus'));document.dispatchEvent(new Event('visibilitychange'))}catch(e){}})()", null);
        }
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (web != null && webBox.getVisibility() == View.VISIBLE) { web.onResume(); web.resumeTimers(); }
    }

    // ---------- ui ----------
    void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), dp(6), dp(8), dp(6));
        backIv = ic("back", FG, 24);
        backIv.setPadding(dp(10), dp(10), dp(10), dp(10));
        backIv.setOnClickListener(v -> { if (!home) onBackPressed(); });
        head.addView(backIv, new LinearLayout.LayoutParams(dp(44), dp(44)));
        titleTv = tv("devlet mini", 22, FG, true);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView re = ic("refresh", FG, 22);
        re.setPadding(dp(10), dp(10), dp(10), dp(10));
        re.setOnClickListener(v -> { if (cur != null) { gen++; clearList(); cur.run(); } else home(); });
        head.addView(re, new LinearLayout.LayoutParams(dp(44), dp(44)));
        col.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(20));
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(0xFF070707);
        navHome = navTab("home", "ana sayfa", v -> home());
        navSearch = navTab("search", "ara", v -> go("e-devlet ara", () -> edSearchScreen(null)));
        navProfile = navTab("person", "profil", v -> go("profil", this::settings));
        nav.addView(navHome, new LinearLayout.LayoutParams(0, dp(58), 1));
        nav.addView(navSearch, new LinearLayout.LayoutParams(0, dp(58), 1));
        nav.addView(navProfile, new LinearLayout.LayoutParams(0, dp(58), 1));
        View navLine = new View(this);
        navLine.setBackgroundColor(LINE);
        LinearLayout navWrap = new LinearLayout(this);
        navWrap.setOrientation(LinearLayout.VERTICAL);
        navWrap.addView(navLine, new LinearLayout.LayoutParams(-1, dp(1)));
        navWrap.addView(nav);
        col.addView(navWrap);
        col.setOnApplyWindowInsetsListener((v, insets) -> {
            int bot = Build.VERSION.SDK_INT >= 28 ? insets.getSystemWindowInsetBottom() : 0;
            navWrap.setPadding(0, 0, 0, Math.max(bot, 0));
            return insets;
        });
        setNav("home");
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        webBox = new LinearLayout(this);
        webBox.setOrientation(LinearLayout.VERTICAL);
        webBox.setBackgroundColor(BG);
        webBox.setVisibility(View.GONE);
        LinearLayout wh = new LinearLayout(this);
        wh.setGravity(Gravity.CENTER_VERTICAL);
        ImageView wb = ic("back", FG, 24);
        wb.setPadding(dp(18), dp(12), dp(12), dp(12));
        wb.setOnClickListener(v -> onBackPressed());
        wh.addView(wb, new LinearLayout.LayoutParams(dp(60), dp(48)));
        webTitle = tv("", 16, FG, true);
        webTitle.setSingleLine(true);
        webTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        wh.addView(webTitle, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView wr = ic("refresh", FG, 22);
        wr.setPadding(dp(10), dp(10), dp(10), dp(10));
        wr.setOnClickListener(v -> web.reload());
        wh.addView(wr, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ImageView wx = ic("home", FG, 22);
        wx.setPadding(dp(10), dp(10), dp(10), dp(10));
        wx.setOnClickListener(v -> { if (!loginMode) hideWeb(); });
        wh.addView(wx, new LinearLayout.LayoutParams(dp(52), dp(44)));
        dbg = ic("doc", AMBER, 20);
        dbg.setPadding(dp(10), dp(10), dp(10), dp(10));
        dbg.setVisibility(View.GONE);
        dbg.setOnClickListener(v -> {
            WebView t = edVerify ? hid : web;
            t.evaluateJavascript("(function(){function V(e){var r=e.getBoundingClientRect();return r.width>0&&r.height>0&&getComputedStyle(e).display!=='none'}var out=[];[].forEach.call(document.querySelectorAll('button,a,input[type=submit],input[type=button],[onclick],[role=button]'),function(e){if(!V(e))return;var t=(e.innerText||e.value||e.getAttribute('aria-label')||'').trim();out.push(t)});return JSON.stringify({url:location.href,btns:out.slice(0,40),html:document.body.innerHTML.slice(0,6000)})})()", r -> {
                try {
                    String j = new org.json.JSONTokener(r).nextValue().toString();
                    JSONObject o = new JSONObject(j);
                    android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("debug", o.toString(2)));
                    toast("kopyalandı: " + o.getJSONArray("btns").toString());
                } catch (Exception e) { toast("alınamadı"); }
            });
        });
        wh.addView(dbg, new LinearLayout.LayoutParams(dp(44), dp(44)));
        webBox.addView(wh);
        prog = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        prog.setMax(100);
        prog.setProgressTintList(android.content.res.ColorStateList.valueOf(FG));
        prog.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(BG));
        webBox.addView(prog, new LinearLayout.LayoutParams(-1, dp(2)));
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUserAgentString(ws.getUserAgentString().replace("; wv", ""));
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        web.addJavascriptInterface(new Bridge(), "BZ");
        web.setDownloadListener((url, ua, cd, mime, len) -> download(web, url, ua, cd, mime));
        web.setWebChromeClient(new Chrome(true));
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(BG);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (!u.startsWith("http") && !u.startsWith("about:") && !u.startsWith("blob:") && !u.startsWith("data:")) { ext(u); return true; }
                return cap(u);
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap bm) { if (!cap(u)) v.evaluateJavascript(DARK, null); }
            @Override public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                if (!u.startsWith("about:")) v.evaluateJavascript(DARK, null);
                setWebTitle(v.getTitle());
                if (edMode && u.startsWith("https://www.turkiye.gov.tr") && !u.contains("giris")) {
                    edMode = false;
                    sp.edit().putBoolean("ed", true).apply();
                    hideWeb();
                    toast("e-devlet girişi tamam");
                    if (home) home(); else edReload();
                }
            }
        });
        webBox.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(webBox, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    ImageView ic(String n, int color, int size) {
        ImageView v = new ImageView(this);
        v.setImageResource(icon(n));
        v.setColorFilter(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return v;
    }

    int icon(String n) {
        switch (n) {
            case "home": return R.drawable.ic_home;
            case "event": return R.drawable.ic_event;
            case "place": return R.drawable.ic_place;
            case "search": return R.drawable.ic_search;
            case "school": return R.drawable.ic_school;
            case "feedback": return R.drawable.ic_feedback;
            case "swap": return R.drawable.ic_swap;
            case "delete": return R.drawable.ic_delete;
            case "star": return R.drawable.ic_star;
            case "card": return R.drawable.ic_card;
            case "apps": return R.drawable.ic_apps;
            case "logout": return R.drawable.ic_logout;
            case "refresh": return R.drawable.ic_refresh;
            case "back": return R.drawable.ic_back;
            case "add": return R.drawable.ic_add;
            case "ok": return R.drawable.ic_ok;
            case "x": return R.drawable.ic_x;
            case "wait": return R.drawable.ic_wait;
            case "fit": return R.drawable.ic_fit;
            case "chev": return R.drawable.ic_chev;
            case "settings": return R.drawable.ic_settings;
            case "doc": return R.drawable.ic_doc;
            default: return R.drawable.ic_person;
        }
    }

    TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) { t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); }
        return t;
    }

    TextView btn(String s, boolean primary, View.OnClickListener l) {
        TextView t = tv(s, 14, primary ? BG : FG, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? FG : CARD);
        g.setCornerRadius(dp(12));
        if (!primary) g.setStroke(dp(1), LINE);
        t.setBackground(g);
        t.setOnClickListener(l);
        String ik = s.startsWith("+") ? "add" : s.contains("iptal") || s.contains("boz") ? "x" : s.equals("sil") ? "delete"
                : s.equals("gönder") || s.equals("kaydet") ? "ok" : s.equals("vazgeç") ? "back" : s.contains("adres") ? "place" : s.contains("tarih") ? "event" : null;
        if (ik != null) {
            android.graphics.drawable.Drawable d = getResources().getDrawable(icon(ik)).mutate();
            d.setTint(primary ? BG : FG);
            d.setBounds(0, 0, dp(18), dp(18));
            t.setCompoundDrawables(d, null, null, null);
            t.setCompoundDrawablePadding(dp(8));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        t.setLayoutParams(lp);
        return t;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), LINE);
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    LinearLayout row(String icon, int color, String text, boolean bold) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(3), 0, dp(3));
        ImageView i = ic(icon, color, 18);
        r.addView(i);
        TextView t = tv(text, bold ? 16 : 14, bold ? FG : 0xFFCFCFCF, bold);
        t.setPadding(dp(10), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return r;
    }

    void add(View v) {
        list.addView(v);
        v.setAlpha(0);
        v.setTranslationY(dp(14));
        v.animate().alpha(1).translationY(0).setStartDelay(Math.min(anim++, 10) * 35L).setDuration(220).start();
    }

    void clearList() { list.removeAllViews(); anim = 0; }

    void loading() {
        TextView t = tv("yükleniyor…", 14, DIM, false);
        t.setPadding(dp(4), dp(14), 0, 0);
        list.addView(t);
    }

    void empty(String s) {
        TextView t = tv(s, 14, DIM, false);
        t.setPadding(dp(4), dp(14), 0, 0);
        add(t);
    }

    LinearLayout navTab(String icon, String label, View.OnClickListener l) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = ic(icon, DIM, 22);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(22), dp(22));
        ip.gravity = Gravity.CENTER_HORIZONTAL;
        t.addView(iv, ip);
        TextView tv = tv(label, 11, DIM, false);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.topMargin = dp(3);
        tp.gravity = Gravity.CENTER_HORIZONTAL;
        t.addView(tv, tp);
        t.setOnClickListener(l);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    void setNav(String which) {
        for (LinearLayout n : new LinearLayout[]{navHome, navSearch, navProfile}) {
            boolean on = (n == navHome && which.equals("home")) || (n == navSearch && which.equals("search")) || (n == navProfile && which.equals("profile"));
            ImageView iv = (ImageView) n.getChildAt(0);
            TextView t = (TextView) n.getChildAt(1);
            iv.setColorFilter(on ? FG : DIM);
            t.setTextColor(on ? FG : DIM);
        }
    }

    void go(String title, Runnable r) {
        home = false;
        edScreen = false;
        cur = r;
        gen++;
        setNav(title.equals("e-devlet ara") ? "search" : title.equals("profil") ? "profile" : "");
        titleTv.setText(title);
        backIv.setImageResource(icon("back"));
        backIv.setColorFilter(FG);
        backIv.setPadding(dp(10), dp(10), dp(10), dp(10));
        backIv.setVisibility(View.VISIBLE);
        clearList();
        r.run();
    }

    // ---------- ana sayfa ----------
    // {bölüm, başlık, ikon, tür(n=native, s=e-devlet metin, l=e-devlet giriş), hedef}
    static final String[][] T = {
        {"yurt işlemleri", "izin", "event", "n", "izin"},
        {"yurt işlemleri", "evci adresi", "place", "n", "adres"},
        {"yurt işlemleri", "nakil", "swap", "n", "nakil"},
        {"yurt işlemleri", "kayıt silme", "delete", "n", "kayit"},
        {"yurt işlemleri", "talep", "feedback", "n", "talep"},
        {"yurt işlemleri", "etkinlik", "star", "n", "etkinlik"},
        {"yurt işlemleri", "burs", "card", "s", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-ve-burs-sorgulama"},
        {"yurt işlemleri", "kredi borcu", "card", "s", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-geri-odeme-sorgulama"},
        {"e-devlet", "giriş", "person", "l", ""},
        {"e-devlet", "ara", "search", "e", ""},
        {"e-devlet", "ana sayfa", "home", "s", "https://www.turkiye.gov.tr/"},
        {"e-devlet", "gelen kutusu", "doc", "x", "gelen kutusu"},
        {"e-devlet", "bilgilerim", "person", "x", "bilgilerim"},
        {"e-devlet", "belgelerim", "doc", "x", "belgelerim"},
        {"müzekart", "müzekart", "card", "m", ""},
        {"e-nabız", "e-nabız", "person", "n2", ""},
    };
    boolean seeded;
    static final java.util.HashSet<String> OPEN = new java.util.HashSet<>();

    void home() {
        setNav("home");
        home = true;
        edScreen = false;
        edGen = -1;
        cur = null;
        gen++;
        final int g = gen;
        dt[0] = dt[1] = null;
        titleTv.setText("TC mini");
        backIv.setImageResource(R.mipmap.ic_launcher);
        backIv.clearColorFilter();
        backIv.setPadding(dp(6), dp(6), dp(6), dp(6));
        backIv.setVisibility(View.VISIBLE);
        if (sp.getBoolean("open", false) && !seeded) { seeded = true; for (String[] t : T) OPEN.add(t[0]); }
        clearList();
        String n = sp.getString("n", "");
        if (n.length() > 0) {
            TextView h = tv(n.toUpperCase(new Locale("tr")), 17, FG, true);
            h.setLetterSpacing(0.02f);
            h.setPadding(dp(6), dp(2), 0, dp(10));
            list.addView(h);
        }
        final LinearLayout ic = card();
        ic.addView(row("wait", DIM, "izin durumu…", false));
        ic.setOnClickListener(v -> open(T[0]));
        list.addView(ic);
        homeIzin(ic, g);
        tilesBox = new LinearLayout(this);
        tilesBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(tilesBox);
        tiles("");
    }

    void homeIzin(final LinearLayout holder, final int g) {
        api("GET", "/KYK/IzinTalepListesi", null, true, (c, b) -> {
            if (g != gen || !ok(c)) return;
            JSONArray a = arr(parse(b), 0);
            JSONObject best = null;
            String bs = null, today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject it = a.optJSONObject(i);
                if (it == null) continue;
                String e = s(it, "bitistarihi");
                if (num(it, "durum") == 4 || e == null || e.length() < 10 || e.substring(0, 10).compareTo(today) < 0) continue;
                String st = String.valueOf(s(it, "baslangictarihi"));
                if (bs == null || st.compareTo(bs) < 0) { best = it; bs = st; }
            }
            holder.removeAllViews();
            if (best == null) { holder.addView(row("event", DIM, "yaklaşan izin yok", false)); return; }
            int du = num(best, "durum");
            holder.addView(row(du == 2 ? "ok" : "wait", du == 2 ? GREEN : AMBER, dmy(s(best, "baslangictarihi")) + "  →  " + dmy(s(best, "bitistarihi")), true));
            holder.addView(row("event", DIM, du == 2 ? "izin onaylandı" : "onay bekliyor", false));
        });
    }

    void tiles(String q) {
        tilesBox.removeAllViews();
        q = q.toLowerCase(new Locale("tr")).trim();
        String sec = null;
        LinearLayout rw = null;
        boolean shown = false;
        for (String[] t : T) {
            if (q.length() > 0 && !(t[1] + " " + t[0]).contains(q)) continue;
            if (t[3].equals("l") && sp.getBoolean("ed", false)) continue;
            if (!t[0].equals(sec)) {
                sec = t[0];
                final String sn = sec;
                final boolean op = OPEN.contains(sn);
                LinearLayout h = new LinearLayout(this);
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.setPadding(dp(6), dp(20), dp(6), dp(8));
                ImageView si = ic(sec.startsWith("yurt") ? "home" : sec.startsWith("kredi") ? "card" : "person", FG, 20);
                h.addView(si);
                TextView stv = tv(sec.toUpperCase(new Locale("tr")), 14, FG, true);
                stv.setLetterSpacing(0.03f);
                stv.setPadding(dp(10), 0, 0, 0);
                h.addView(stv, new LinearLayout.LayoutParams(0, -2, 1));
                ImageView ch = ic("chev", FG, 20);
                ch.setRotation(op || q.length() > 0 ? 90 : 0);
                h.addView(ch);
                h.setOnClickListener(v -> { if (!OPEN.remove(sn)) OPEN.add(sn); tiles(currentQuery()); });
                tilesBox.addView(h);
                View hLine = new View(this);
                hLine.setBackgroundColor(LINE);
                LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, dp(1));
                hlp.topMargin = dp(2);
                hlp.leftMargin = dp(6);
                hlp.rightMargin = dp(6);
                tilesBox.addView(hLine, hlp);
                rw = null;
            }
            shown = true;
            if (q.length() == 0 && !OPEN.contains(t[0])) continue;
            if (rw == null || rw.getChildCount() == 3) {
                rw = new LinearLayout(this);
                tilesBox.addView(rw);
            }
            final String[] ti = t;
            LinearLayout c = card();
            c.setPadding(dp(6), dp(13), dp(6), dp(12));
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.topMargin = dp(6);
            lp.rightMargin = dp(6);
            c.setLayoutParams(lp);
            c.addView(ic(t[2], FG, 24));
            TextView l = tv(t[1], 12, 0xFFEAEAEA, true);
            l.setSingleLine(true);
            l.setEllipsize(android.text.TextUtils.TruncateAt.END);
            l.setGravity(Gravity.CENTER);
            l.setPadding(0, dp(6), 0, 0);
            c.addView(l);
            c.setOnClickListener(v -> open(ti));
            rw.addView(c);
        }
        if (rw != null) while (rw.getChildCount() < 3) { View sp0 = new View(this); LinearLayout.LayoutParams lp0 = new LinearLayout.LayoutParams(0, 1, 1); lp0.rightMargin = dp(6); rw.addView(sp0, lp0); }
        JSONArray sv = svcTop(q.length() > 0 ? 8 : 5, q);
        if (sv.length() > 0) {
            TextView h = tv(q.length() > 0 ? "hizmetler" : "sık kullanılan", 13, DIM, true);
            h.setPadding(dp(4), dp(16), 0, dp(2));
            tilesBox.addView(h);
            for (int i = 0; i < sv.length(); i++) {
                final JSONObject o = sv.optJSONObject(i);
                LinearLayout c = card();
                c.setPadding(dp(14), dp(10), dp(14), dp(10));
                c.addView(row("doc", FG, o.optString("t"), false));
                c.setOnClickListener(v -> scrape(o.optString("u")));
                ((LinearLayout.LayoutParams) c.getLayoutParams()).topMargin = dp(6);
                tilesBox.addView(c);
            }
        }
        if (q.length() > 0) {
            final String qq = q;
            LinearLayout c = card();
            c.addView(row("search", FG, "e-devlet'te ara: " + q, true));
            c.setOnClickListener(v -> go("e-devlet ara", () -> edSearchScreen(qq)));
            tilesBox.addView(c);
        }
    }

    String currentQuery() { return ""; }

    void open(String[] t) {
        if (t[3].equals("s")) { scrape(t[4]); return; }
        if (t[3].equals("l")) { edLogin(); return; }
        if (t[3].equals("x")) { pendNav = t[4]; scrape("https://www.turkiye.gov.tr/"); return; }
        if (t[3].equals("m")) { go("müzekart", this::mkScreen); return; }
        if (t[3].equals("n2")) { go("e-nabız", this::enScreen); return; }
        if (t[3].equals("e")) { go("e-devlet ara", () -> edSearchScreen(null)); return; }
        switch (t[4]) {
            case "izin": go(t[1], this::izin); break;
            case "adres": go(t[1], this::adres); break;
            case "nakil": go(t[1], () -> simple("/KYK/OgrencininNakilTalebiveNakilOlabilecegiYurtListesi", "/KYK/OgrencininNakilTalebiniSil", "nakil talebini iptal et")); break;
            case "kayit": go(t[1], () -> simple("/KYK/GetirOgrencininKayitSilmeTalebini", "/KYK/OgrencininKayitSilmeTalebiniSil", "kayıt silme talebini iptal et")); break;
            case "talep": go(t[1], this::talep); break;
            default: go(t[1], this::etkinlik);
        }
    }

    int scrapeGen = -1, scrapeStep = 0;




    // ---- e-devlet arama (giriş gerekmez): arkada ara, önde native listele ----
    int searchGen = -1, searchStep = 0;
    String searchQ = "";
    java.util.HashSet<String> base = new java.util.HashSet<>();
    LinearLayout resBox;
    static final String FILL = "(function(q){var i=document.querySelector('input[type=search],input[name=q],input[name=aranan],input[id*=search],input[placeholder*=yard]');"
            + "if(!i)return 'NOINPUT';i.focus();i.value=q;i.dispatchEvent(new Event('input',{bubbles:true}));var f=i.form;"
            + "if(f){if(f.requestSubmit)f.requestSubmit();else f.submit();return 'SUB'}"
            + "['keydown','keypress','keyup'].forEach(function(k){i.dispatchEvent(new KeyboardEvent(k,{key:'Enter',keyCode:13,which:13,bubbles:true}))});return 'KEY'})(";

    // ---------- e-devlet: gizli WebView sadece motor, görünüm tamamen native ----------
    WebView hid;
    int edGen = -1, edNav = 0, edTry = 0;
    boolean edScreen, edClear, edVerify;
    String edUrl;
    static final String EXT = "(function(){window.__bzEls=[];function R(e){__bzEls.push(e);return __bzEls.length-1}var SK=/^(script|style|noscript|nav|header|footer|aside|svg|iframe|option)$/i,CL=/(^|[\\s_-])(nav|menu|footer|skip|breadcrumb|share|rating|puan|sidebar|cookie|kvkk|accessib|social|userinfo|favori|topbar|siteheader|headerbar|dropdown|notification|mesaj|inbox|account|profilmenu|usermenu)/i;function sk(e){if(SK.test(e.tagName))return 1;var c=(e.className&&e.className.baseVal===undefined?e.className:'')+' '+(e.id||'');if(CL.test(c))return 1;var cs=getComputedStyle(e);return cs.display==='none'||cs.visibility==='hidden'}function T(e){return (e.innerText||e.textContent||'').replace(/\\s+/g,' ').trim()}function P(e){var w=document.createTreeWalker(e,4),n,r=[];while(n=w.nextNode()){var x=n.nodeValue.replace(/\\s+/g,' ').trim();if(x)r.push(x)}return r.join(' · ')}function lab(e){var t='';if(e.id){var l=document.querySelector('label[for=\"'+e.id+'\"]');if(l)t=T(l)}if(!t){var p=e.closest('label');if(p)t=T(p)}if(!t)t=e.getAttribute('aria-label')||e.placeholder||e.title||'';if(!t){var q=e.previousElementSibling;if(q&&!/^(INPUT|SELECT|TEXTAREA)$/.test(q.tagName))t=T(q)}return t.slice(0,90)}var out=[];function W(e){if(sk(e))return;var g=e.tagName;if(g==='TABLE'){[].forEach.call(e.rows,function(r){var cells=[],acts=[];[].forEach.call(r.cells,function(c){[].forEach.call(c.querySelectorAll('a,button,input[type=submit],input[type=button]'),function(a){var t=a.tagName==='INPUT'?a.value:T(a);if(t&&!sk(a))acts.push([t.slice(0,30),R(a)])});var t=T(c);acts.forEach(function(a){t=t.split(a[0]).join('')});t=t.trim();if(t)cells.push(t)});if(cells.length||acts.length)out.push([r.querySelector('th')&&!r.querySelector('td')?'H':'r',cells.join(' · '),acts])});return}if(/^H[1-6]$/.test(g)){var h=T(e);if(h)out.push(['h',h]);return}if(g==='A'){var t=T(e),hr=e.getAttribute('href')||'';if(t&&t.length<90&&!/^(mailto|tel):/.test(hr))out.push(['l',t,R(e)]);return}if(g==='BUTTON'||(g==='INPUT'&&/submit|button|image/.test(e.type))){var b=T(e)||e.value||e.title||'';if(b)out.push(['b',b.slice(0,40),R(e)]);return}if(g==='INPUT'){var ty=(e.type||'text').toLowerCase();if(ty==='hidden')return;if(ty==='checkbox'||ty==='radio')out.push(['c',lab(e),R(e),e.checked?1:0,ty,e.name||'']);else out.push(['i',lab(e),R(e),e.value||'',ty]);return}if(g==='TEXTAREA'){out.push(['i',lab(e),R(e),e.value||'','area']);return}if(g==='SELECT'){out.push(['s',lab(e),R(e),e.selectedIndex,[].map.call(e.options,function(o){return [o.value,o.text.trim()]})]);return}if(g==='LABEL'&&e.querySelector('input,select,textarea')){[].forEach.call(e.children,W);return}if(!e.querySelector('a,button,input,select,textarea,table,h1,h2,h3,h4,h5,h6')){var x=T(e);if(x)out.push(['p',x]);return}for(var n=e.firstChild;n;n=n.nextSibling){if(n.nodeType===3){var y=n.nodeValue.replace(/\\s+/g,' ').trim();if(y)out.push(['p',y])}else if(n.nodeType===1)W(n)}}var root=document.querySelector('#contentStart,main,#mainContent,.mainContent,.contentWrapper,#content')||document.body;W(root);var seen={},res=[];out.forEach(function(o,i){var k=o[0]+o[1]+(o[2]||'');if(o[0]=='p'||o[0]=='h'){if(seen[k])return;seen[k]=1}if(o[0]=='p'&&out[i+1]&&/^[isc]$/.test(out[i+1][0])&&out[i+1][1]===o[1])return;res.push(o)});return JSON.stringify(res.slice(0,400))})()";
    static final String FIND = "(function(t){var a=[].slice.call(document.querySelectorAll('a[href]')).filter(function(x){return (x.textContent||'').replace(/\\s+/g,' ').trim().toLocaleLowerCase('tr').indexOf(t)==0&&x.href.indexOf('turkiye.gov.tr')>0})[0];return a?a.href:'NO'})(";
    static final String JUNK = "(?i)^(içeriğe git.*|ana sayfa|e-devlet kapısı|ana bölümler|aranan terim|favorilere ekle|puanla|paylaş|sayfa sonu bağlantıları|english|hakkımızda|yasal bildirim|işleminiz devam ediyor.*|kullanım kılavuzu|yazdır)$";

    class Chrome extends WebChromeClient {
        boolean main;
        Chrome(boolean m) { main = m; }
        @Override public boolean onJsAlert(WebView v, String u, String m, JsResult r) { dlg(m, false, r); return true; }
        @Override public boolean onJsConfirm(WebView v, String u, String m, JsResult r) { dlg(m, true, r); return true; }
        @Override public boolean onJsPrompt(WebView v, String u, String m, String d, JsPromptResult r) {
            final EditText e = edit(m, InputType.TYPE_CLASS_TEXT);
            e.setText(d);
            new AlertDialog.Builder(MainActivity.this, R.style.D).setView(e)
                    .setPositiveButton("tamam", (a, b) -> r.confirm(e.getText().toString()))
                    .setNegativeButton("vazgeç", (a, b) -> r.cancel()).setOnCancelListener(a -> r.cancel()).show();
            return true;
        }
        @Override public void onProgressChanged(WebView v, int p) { if (main) { prog.setProgress(p); prog.setVisibility(p >= 100 ? View.INVISIBLE : View.VISIBLE); } }
        @Override public void onReceivedTitle(WebView v, String t) { if (main) setWebTitle(t); }
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams fp) {
            if (fcb != null) fcb.onReceiveValue(null);
            fcb = cb;
            try { startActivityForResult(fp.createIntent(), 7); } catch (Exception e) { fcb = null; return false; }
            return true;
        }
    }

    void ensureHid() {
        if (hid != null) return;
        hid = new WebView(this);
        WebSettings ws = hid.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUserAgentString(ws.getUserAgentString().replace("; wv", ""));
        hid.setAlpha(0);
        hid.addJavascriptInterface(new Bridge(), "BZ");
        hid.setWebChromeClient(new Chrome(false));
        hid.setDownloadListener((url, ua, cd, mime, len) -> download(hid, url, ua, cd, mime));
        hid.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (!u.startsWith("http") && !u.startsWith("about:") && !u.startsWith("blob:") && !u.startsWith("data:")) { ext(u); return true; }
                return false;
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap bm) {
                edNav++;
                if (edGen >= 0 && edGen == gen) { clearList(); loading(); }
            }
            @Override public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                if (edVerify && u != null && (u.contains("www.turkiye.gov.tr") || u.contains("gsbbizapi"))
                        && !u.contains("kimlikdogrulama") && !u.contains("KimlikDogrulama") && !u.contains("mobilonay") && !u.contains("MobilOnay") && !u.contains("otp") && !u.contains("OtpDogrula")) {
                    edUnreveal();
                }
                if (edGen >= 0 && edGen == gen) edPage(v, u);
            }
        });
        ((FrameLayout) webBox.getParent()).addView(hid, 0, new FrameLayout.LayoutParams(dp(360), dp(780)));
    }

    void scrape(final String url) {
        go("e-devlet", () -> edLoad(url));
        edScreen = true;
    }

    void edReveal(final String u) {
        edVerify = true;
        edMode = false;
        loginMode = false;
        FrameLayout parent = (FrameLayout) hid.getParent();
        parent.removeView(hid);
        hid.setAlpha(1);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -1);
        webBox.addView(hid, 1, lp);
        web.setVisibility(View.GONE);
        webBox.setVisibility(View.VISIBLE);
        webTitle.setText("kimlik doğrulama");
        dbg.setVisibility(View.VISIBLE);
    }

    void edUnreveal() {
        if (!edVerify) return;
        edVerify = false;
        dbg.setVisibility(View.GONE);
        hid.setAlpha(0);
        ((LinearLayout) hid.getParent()).removeView(hid);
        web.setVisibility(View.VISIBLE);
        hideWeb();
        ((FrameLayout) webBox.getParent()).addView(hid, 0, new FrameLayout.LayoutParams(dp(360), dp(780)));
    }

    void edLoad(String url) {
        ensureHid();
        edUrl = url;
        edGen = gen;
        edTry = 0;
        edClear = true;
        loading();
        hid.loadUrl(url);
    }

    void edReload() { if (edUrl != null) scrape(edUrl); }

    void edPage(final WebView v, final String u) {
        if (u == null || u.startsWith("about:")) return;
        if (edClear) { edClear = false; v.clearHistory(); }
        if (u.contains("giris.turkiye.gov.tr") || u.contains("/Giris")) {
            sp.edit().putBoolean("ed", false).apply();
            pendNav = null;
            pendQ = null;
            clearList();
            LinearLayout c = card();
            c.addView(row("person", FG, "e-devlet girişi gerekli", true));
            add(c);
            add(btn("giriş yap", true, x -> edLogin()));
            return;
        }
        if (u.contains("kimlikdogrulama") || u.contains("KimlikDogrulama") || u.contains("mobilonay") || u.contains("MobilOnay") || u.contains("otp") || u.contains("OtpDogrula")) {
            edReveal(u);
            return;
        }
        final int seq = edNav;
        if (pendQ != null && u.contains("www.turkiye.gov.tr")) {
            final String q = pendQ;
            pendQ = null;
            v.evaluateJavascript(FILL + JSONObject.quote(q) + ")", r -> {
                if (r != null && r.contains("NOINPUT")) v.loadUrl("https://www.turkiye.gov.tr/arama?aranan=" + Uri.encode(q));
                else ui.postDelayed(() -> { if (seq == edNav) edExtract(false); }, 3500);
            });
            return;
        }
        if (pendNav != null && u.contains("www.turkiye.gov.tr")) {
            final String nv = pendNav;
            pendNav = null;
            v.evaluateJavascript(FIND + JSONObject.quote(nv) + ")", r -> {
                String h = "";
                try { h = String.valueOf(new JSONTokener(r).nextValue()); } catch (Exception e) { }
                if (h.startsWith("http")) v.loadUrl(h);
                else { toast(nv + " bulunamadı"); edExtract(false); }
            });
            return;
        }
        ui.postDelayed(() -> { if (seq == edNav) edExtract(false); }, 1400);
    }

    void edExtract(final boolean keep) {
        if (hid == null || edGen < 0 || edGen != gen) return;
        final int g = edGen;
        final ScrollView sv = list.getParent() instanceof ScrollView ? (ScrollView) list.getParent() : null;
        final int y = keep && sv != null ? sv.getScrollY() : 0;
        hid.evaluateJavascript(EXT, r -> {
            if (g != edGen || g != gen) return;
            JSONArray a = null;
            try { a = new JSONArray(String.valueOf(new JSONTokener(r).nextValue())); } catch (Exception e) { }
            int linkN = 0;
            if (a != null) for (int i = 0; i < a.length(); i++) { try { if (a.getJSONArray(i).getString(0).equals("l")) linkN++; } catch (Exception e) { } }
            if ((a == null || a.length() == 0 || linkN == 0) && edTry++ < 5) { ui.postDelayed(() -> edExtract(keep), 1200); return; }
            edRender(a, hid.getUrl(), hid.getTitle());
            if (sv != null) sv.post(() -> sv.scrollTo(0, y));
        });
    }

    void edClick(int idx) {
        final int seq = edNav;
        final String u0 = hid.getUrl();
        hid.evaluateJavascript("(function(){var e=window.__bzEls&&__bzEls[" + idx + "];if(e)e.click()})()", null);
        ui.postDelayed(() -> {
            if (edGen != gen) return;
            if (seq != edNav) return;
            String u1 = hid.getUrl();
            if (u1 != null && !u1.equals(u0)) return;
            edTry = 0;
            edExtract(true);
        }, 900);
    }

    void edSet(int idx, String v) {
        hid.evaluateJavascript("(function(v){var e=window.__bzEls&&__bzEls[" + idx + "];if(!e)return;e.value=v;['input','change'].forEach(function(n){e.dispatchEvent(new Event(n,{bubbles:true}))})})(" + JSONObject.quote(v) + ")", null);
    }

    void edRender(JSONArray a, String url, String title) {
        clearList();
        titleTv.setText(cleanTitle(title));
        svcRec(title, url);
        if (a == null || a.length() == 0) { empty("sayfa okunamadı"); add(btn("yenile", false, x -> edLoad(edUrl))); return; }
        String me = sp.getString("n", "").toLowerCase();
        LinearLayout c = null;
        java.util.HashMap<String, List<LinearLayout>> radios = new java.util.HashMap<>();
        int n = 0;
        try {
            for (int i = 0; i < a.length(); i++) {
                JSONArray o = a.getJSONArray(i);
                String k = o.getString(0), t = o.optString(1);
                if ((k.equals("p") || k.equals("h") || k.equals("r") || k.equals("H"))
                        && (t.length() < 2 || t.matches(JUNK) || t.toLowerCase().equals(me) || t.startsWith("http"))) { if (!(k.equals("r") && o.optJSONArray(2) != null && o.optJSONArray(2).length() > 0)) continue; }
                if (k.equals("h") || k.equals("p") || k.equals("H") || k.equals("r")) {
                    if (c == null) { c = card(); add(c); }
                    TextView x;
                    if (k.equals("h")) { x = tv(t, 16, FG, true); x.setPadding(0, dp(n == 0 ? 0 : 8), 0, dp(3)); }
                    else if (k.equals("H")) { x = tv(t.replace(" · ", "   "), 12, DIM, true); x.setPadding(0, dp(4), 0, dp(2)); }
                    else if (k.equals("r")) { x = tv(t.replace(" · ", "  ·  "), 13, 0xFFD8D8D8, false); x.setPadding(0, dp(6), 0, dp(4)); }
                    else { x = tv(t, 14, 0xFFD0D0D0, false); x.setPadding(0, dp(3), 0, dp(3)); }
                    if (t.length() > 0) c.addView(x);
                    JSONArray ac = k.equals("r") ? o.optJSONArray(2) : null;
                    if (ac != null && ac.length() > 0) {
                        LinearLayout h = new LinearLayout(this);
                        for (int j = 0; j < ac.length(); j++) {
                            final int ix = ac.getJSONArray(j).getInt(1);
                            TextView b = btn(ac.getJSONArray(j).getString(0), false, v -> edClick(ix));
                            b.setTextSize(12);
                            b.setPadding(dp(8), dp(7), dp(8), dp(7));
                            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
                            lp.rightMargin = dp(6);
                            lp.bottomMargin = dp(4);
                            h.addView(b, lp);
                        }
                        c.addView(h);
                    }
                    n++;
                    continue;
                }
                c = null;
                final int idx = o.getInt(2);
                if (k.equals("l")) {
                    add(btn(t, false, v -> edClick(idx)));
                } else if (k.equals("b")) {
                    boolean pr = t.toLowerCase(new Locale("tr")).matches(".*(sorgula|devam|kaydet|gönder|onay|ara|başvur|indir|tamam|oluştur).*");
                    add(btn(t, pr, v -> edClick(idx)));
                } else if (k.equals("i")) {
                    String ty = o.optString(4);
                    int it = ty.equals("password") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                            : ty.equals("number") || ty.equals("tel") ? InputType.TYPE_CLASS_PHONE
                            : ty.equals("email") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                            : ty.equals("area") ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_CLASS_TEXT;
                    LinearLayout ic = card();
                    if (t.length() > 0) { TextView lb = tv(t, 12, DIM, true); lb.setPadding(0, 0, 0, dp(2)); ic.addView(lb); }
                    EditText e = edit(t, it);
                    e.setText(o.optString(3));
                    e.addTextChangedListener(new TextWatcher() {
                        public void beforeTextChanged(CharSequence x, int b, int cc, int d) { }
                        public void onTextChanged(CharSequence x, int b, int cc, int d) { edSet(idx, x.toString()); }
                        public void afterTextChanged(Editable x) { }
                    });
                    ic.addView(e);
                    add(ic);
                } else if (k.equals("s")) {
                    final JSONArray os = o.getJSONArray(4);
                    final String[] names = new String[os.length()];
                    for (int j = 0; j < names.length; j++) names[j] = os.getJSONArray(j).getString(1);
                    int si = o.optInt(3, 0);
                    final String lbl = t.length() > 0 ? t + ": " : "";
                    final TextView sb = btn(lbl + (si >= 0 && si < names.length ? names[si] : "seç"), false, null);
                    sb.setOnClickListener(v -> new AlertDialog.Builder(this, R.style.D).setItems(names, (d, w) -> {
                        sb.setText(lbl + names[w]);
                        hid.evaluateJavascript("(function(){var e=window.__bzEls&&__bzEls[" + idx + "];if(e){e.selectedIndex=" + w + ";e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}))}})()", null);
                    }).show());
                    add(sb);
                } else if (k.equals("c")) {
                    final boolean on = o.optInt(3) == 1;
                    final String grp = o.optString(5);
                    final boolean radio = o.optString(4).equals("radio");
                    final LinearLayout cc = card();
                    final LinearLayout rw = row(on ? "ok" : "x", on ? GREEN : DIM, t.length() > 0 ? t : "seçenek", false);
                    rw.setTag(on);
                    cc.addView(rw);
                    if (radio) { if (!radios.containsKey(grp)) radios.put(grp, new ArrayList<>()); radios.get(grp).add(rw); }
                    final List<LinearLayout> gl = radio ? radios.get(grp) : null;
                    cc.setOnClickListener(v -> {
                        edClickNoRefresh(idx);
                        boolean nv = radio || !((Boolean) rw.getTag());
                        if (gl != null) for (LinearLayout r2 : gl) setChk(r2, false);
                        setChk(rw, nv);
                    });
                    add(cc);
                }
                n++;
            }
        } catch (Exception e) { empty("sayfa okunamadı"); }
        if (n == 0) empty("sayfa boş");
    }

    void setChk(LinearLayout r, boolean on) {
        r.setTag(on);
        ImageView iv = (ImageView) r.getChildAt(0);
        iv.setImageResource(icon(on ? "ok" : "x"));
        iv.setColorFilter(on ? GREEN : DIM);
    }

    void edClickNoRefresh(int idx) {
        hid.evaluateJavascript("(function(){var e=window.__bzEls&&__bzEls[" + idx + "];if(e)e.click()})()", null);
    }

    String cleanTitle(String tt) {
        if (tt == null) return "e-devlet";
        String t = tt.split(" \\| ")[0].replace("Devletin Kısayolu", "").replace("e-Devlet Kapısı", "e-devlet").trim();
        return t.length() == 0 || t.startsWith("http") || t.equals("-") ? "e-devlet" : t;
    }

    void edSearchScreen(final String q0) {
        clearList();
        final EditText e = edit("e-devlet'te ara", InputType.TYPE_CLASS_TEXT);
        if (q0 != null) e.setText(q0);
        LinearLayout c = card();
        c.addView(e);
        c.addView(btn("ara", true, v -> { String q = e.getText().toString().trim(); if (q.length() > 0) edSearch(q); }));
        add(c);
        List<String> hs = hist();
        boolean ex0 = hs.isEmpty();
        if (ex0) hs = Arrays.asList("ikametgah", "ehliyet", "öğrenci belgesi", "sgk hizmet dökümü", "trafik cezası");
        TextView h = tv(ex0 ? "örnekler" : "geçmiş", 13, DIM, true);
        h.setPadding(dp(4), dp(14), 0, dp(2));
        add(h);
        LinearLayout row = null;
        for (int i = 0; i < hs.size(); i++) {
            final String x = hs.get(i);
            if (i % 2 == 0) { row = new LinearLayout(this); add(row); }
            TextView b = btn(x, false, v -> { e.setText(x); edSearch(x); });
            b.setTextSize(13);
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.setPadding(dp(10), dp(9), dp(10), dp(9));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1);
            bl.topMargin = dp(6);
            bl.rightMargin = dp(6);
            row.addView(b, bl);
        }
        if (row != null && row.getChildCount() == 1) { LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, 1, 1); bl.rightMargin = dp(6); row.addView(new View(this), bl); }
        if (!ex0) add(btn("geçmişi temizle", false, v -> { sp.edit().remove("hist").apply(); go("e-devlet ara", () -> edSearchScreen(null)); }));
        JSONArray sv = svcTop(6, "");
        if (sv.length() > 0) {
            TextView h2 = tv("sık kullanılan", 13, DIM, true);
            h2.setPadding(dp(4), dp(16), 0, dp(2));
            add(h2);
            for (int i = 0; i < sv.length(); i++) {
                final JSONObject o = sv.optJSONObject(i);
                LinearLayout sc = card();
                sc.setPadding(dp(14), dp(10), dp(14), dp(10));
                sc.addView(row("doc", FG, o.optString("t"), false));
                sc.setOnClickListener(v -> scrape(o.optString("u")));
                add(sc);
            }
        }
        resBox = new LinearLayout(this);
        resBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(resBox);
        if (q0 != null) edSearch(q0);
    }

    void edSearch(String q) {
        histAdd(q);
        pendQ = q;
        scrape("https://www.turkiye.gov.tr/");
    }





    // ---------- ayarlar ----------
    void settings() {
        TextView h = tv("hesaplar", 13, DIM, true);
        h.setPadding(dp(4), dp(4), 0, dp(2));
        add(h);
        JSONArray ac = accs();
        String cur = sp.getString("tc", "");
        for (int i = 0; i < ac.length(); i++) {
            final JSONObject o = ac.optJSONObject(i);
            final boolean me = o.optString("tc").equals(cur);
            LinearLayout c = card();
            LinearLayout r = row(me ? "ok" : "person", me ? GREEN : FG, o.optString("n").toLowerCase(new Locale("tr")), true);
            ImageView del = ic("x", DIM, 20);
            del.setPadding(dp(4), 0, 0, 0);
            del.setOnClickListener(v -> new AlertDialog.Builder(this, R.style.D).setMessage(o.optString("n") + " kaldırılsın mı?")
                    .setPositiveButton("kaldır", (d, x) -> accDel(o.optString("tc"))).setNegativeButton("vazgeç", null).show());
            r.addView(del);
            c.addView(r);
            if (!me) c.setOnClickListener(v -> accUse(o));
            add(c);
        }
        add(btn("+ hesap ekle", true, v -> { accSave(); CookieManager.getInstance().removeAllCookies(null); sp.edit().putBoolean("ed", false).apply(); login(); }));
        TextView h2 = tv("uygulama", 13, DIM, true);
        h2.setPadding(dp(4), dp(18), 0, dp(2));
        add(h2);
        add(toggle("bölümler açık başlasın", "open"));
        add(btn("e-devlet oturumunu kapat", false, v -> { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); sp.edit().putBoolean("ed", false).apply(); toast("kapatıldı"); }));
        add(btn("geçmişi ve sık kullanılanları sil", false, v -> { sp.edit().remove("hist").remove("svc").apply(); toast("silindi"); }));
        TextView t = tv("TC mini 4.6", 12, DIM, false);
        t.setPadding(dp(4), dp(16), 0, 0);
        add(t);
    }

    JSONArray accs() { try { return new JSONArray(sp.getString("accs", "[]")); } catch (Exception e) { return new JSONArray(); } }

    void accSave() {
        String t = sp.getString("t", null), tc = sp.getString("tc", "");
        if (t == null) return;
        JSONArray a = accs(), b = new JSONArray();
        try {
            for (int i = 0; i < a.length(); i++) if (!a.getJSONObject(i).optString("tc").equals(tc)) b.put(a.get(i));
            b.put(new JSONObject().put("t", t).put("n", sp.getString("n", "")).put("tc", tc));
        } catch (Exception e) { }
        sp.edit().putString("accs", b.toString()).apply();
    }

    void accUse(JSONObject o) {
        accSave();
        sp.edit().putString("t", o.optString("t")).putString("n", o.optString("n")).putString("tc", o.optString("tc")).putBoolean("ed", false).apply();
        CookieManager.getInstance().removeAllCookies(null);
        evci = new JSONArray();
        home();
        detail(null);
    }

    void accDel(String tc) {
        JSONArray a = accs(), b = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (!a.optJSONObject(i).optString("tc").equals(tc)) b.put(a.opt(i));
        sp.edit().putString("accs", b.toString()).apply();
        if (tc.equals(sp.getString("tc", ""))) {
            logout(true);
            if (b.length() > 0) accUse(b.optJSONObject(0)); else login();
        } else go("ayarlar", this::settings);
    }

    View toggle(final String label, final String key) {
        boolean on = sp.getBoolean(key, false);
        LinearLayout c = card();
        c.addView(row(on ? "ok" : "x", on ? GREEN : DIM, label, true));
        c.setOnClickListener(v -> { sp.edit().putBoolean(key, !sp.getBoolean(key, false)).apply(); seeded = false; if (!sp.getBoolean(key, false)) OPEN.clear(); go("ayarlar", this::settings); });
        return c;
    }




    boolean edMode;

    void edLogin() {
        edMode = true;
        showWeb("https://giris.turkiye.gov.tr/Giris/gir", "e-Devlet girişi");
    }

    // ---------- web ----------
    void showWeb(String url, String title) {
        webBox.setVisibility(View.VISIBLE);
        webTitle.setText(title);
        if (url != null) web.loadUrl(url);
    }

    void hideWeb() { webBox.setVisibility(View.GONE); web.loadUrl("about:blank"); }

    boolean cap(String u) {
        if (!loginMode) return false;
        if (u.contains("edevlet/?token") || u.contains("edevlet?token")) {
            String tk = Uri.parse(u).getQueryParameter("token");
            if (tk == null) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("token=([^&#]+)").matcher(u);
                if (m.find()) { try { tk = java.net.URLDecoder.decode(m.group(1), "UTF-8"); } catch (Exception e) { tk = m.group(1); } }
            }
            if (tk != null) { loginMode = false; verify(tk); return true; }
        }
        return false;
    }

    // ---------- auth ----------
    void login() {
        loginMode = true;
        showWeb(null, "e-Devlet girişi");
        web.loadUrl("about:blank");
        api("GET", "/Account/GetLoginData", null, false, (c, b) -> {
            if (!ok(c)) return;
            String u = s(parse(b), "loginUrl");
            if (u == null) { toast("loginUrl alınamadı"); return; }
            web.loadUrl(u);
        });
    }

    void verify(String tk) {
        webTitle.setText("doğrulanıyor…");
        try {
            JSONObject o = new JSONObject();
            o.put("token", tk);
            api("POST", "/Account/VerifyToken", o.toString(), false, (c, b) -> {
                if (!ok(c)) { login(); return; }
                Object p = parse(b);
                String t = s(p, "token");
                if (t == null) { toast("token yok: " + b); login(); return; }
                String n = s(p, "fullName"), tc = s(p, "identityNumber");
                sp.edit().putString("t", t).putString("n", n == null ? "" : n).putString("tc", tc == null ? "" : tc).putBoolean("ed", true).apply();
                accSave();
                CookieManager.getInstance().flush();
                hideWeb();
                home();
                detail(null);
            });
        } catch (Exception e) { toast(e.toString()); }
    }

    void logout(boolean wipeCookies) {
        sp.edit().remove("t").remove("n").remove("tc").apply();
        evci = new JSONArray();
        if (wipeCookies) { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); }
    }

    void detail(Runnable then) {
        api("GET", "/KYK/OgrenciDetay", null, true, (c, b) -> {
            if (ok(c)) {
                JSONArray e = keyArr(parse(b), "evci", 0);
                if (e != null) evci = e;
            }
            if (then != null) then.run();
        });
    }

    String adresOf(String id) {
        for (int i = 0; i < evci.length(); i++) {
            Object o = evci.opt(i);
            if (id != null && id.equalsIgnoreCase(s(o, "id"))) return s(o, "adres");
        }
        return null;
    }

    // ---------- izin ----------
    void izin() {
        final int g = gen;
        loading();
        final Object[] r = new Object[2];
        final int[] n = {0};
        Runnable fin = () -> {
            if (++n[0] < 3 || g != gen) return;
            clearList();
            if (r[0] != null) {
                String d = s(r[0], "data");
                if (d != null) { LinearLayout c = card(); c.addView(row("event", DIM, "izin hakkı  " + d, true)); add(c); }
            }
            add(btn("+ yeni izin talebi", true, v -> izinForm()));
            JSONArray a = r[1] == null ? null : arr(r[1], 0);
            if (a == null || a.length() == 0) { empty("izin talebi yok"); return; }
            List<JSONObject> L = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i) != null) L.add(a.optJSONObject(i));
            Collections.sort(L, (x, y) -> String.valueOf(s(y, "baslangictarihi")).compareTo(String.valueOf(s(x, "baslangictarihi"))));
            for (JSONObject it : L) {
                int du = num(it, "durum");
                String st = du == 2 ? "ok" : du == 4 ? "x" : "wait";
                int sc = du == 2 ? GREEN : du == 4 ? RED : AMBER;
                LinearLayout c = card();
                String t = dmy(s(it, "baslangictarihi")) + "  →  " + dmy(s(it, "bitistarihi"));
                c.addView(row(st, sc, t, true));
                int gun = num(it, "toplamgunsayisi");
                if (gun > 0) c.addView(row("event", DIM, gun + " gün", false));
                String ac = s(it, "aciklama");
                if (ac != null) c.addView(row("feedback", DIM, ac, false));
                String ad = adresOf(s(it, "evciid"));
                if (ad != null) c.addView(row("place", DIM, ad, false));
                final String id = s(it, "id");
                if (id != null && du == 1) c.addView(btn("iptal et", false, v -> post("/KYK/IzinTalepSil", id)));
                else if (id != null && du == 2) c.addView(btn("izni boz", false, v -> post("/KYK/IzinBoz", id)));
                add(c);
            }
        };
        api("GET", "/KYK/IzinGunSayisi", null, true, (c, b) -> { if (ok(c)) r[0] = parse(b); fin.run(); });
        api("GET", "/KYK/IzinTalepListesi", null, true, (c, b) -> { if (ok(c)) r[1] = parse(b); fin.run(); });
        detail(fin);
    }

    void post(String path, String id) {
        try {
            JSONObject o = new JSONObject();
            Object v = id;
            try { v = Long.parseLong(id); } catch (Exception e) { }
            o.put("id", v);
            api("POST", path, o.toString(), true, (c, b) -> {
                if (!ok(c)) return;
                String m = s(parse(b), "message");
                if (m != null) toast(m);
                go("yurt izin", this::izin);
            });
        } catch (Exception e) { toast(e.toString()); }
    }

    void izinForm() {
        clearList();
        if (evci.length() == 0) {
            empty("kayıtlı evci adresi yok. önce evci adresi ekle.");
            add(btn("adres ekle", true, v -> go("evci adresi", this::adres)));
            return;
        }
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < evci.length(); i++) labels.add(s(evci.opt(i), "adres"));
        LinearLayout c = card();
        final Spinner sp1 = new Spinner(this);
        sp1.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        c.addView(row("place", DIM, "adres", true));
        c.addView(sp1);
        final EditText tel = edit("telefon", InputType.TYPE_CLASS_PHONE);
        c.addView(tel);
        final TextView d1 = btn("başlangıç tarihi", false, null);
        final TextView d2 = btn("bitiş tarihi", false, null);
        d1.setOnClickListener(v -> pick(0, d1));
        d2.setOnClickListener(v -> pick(1, d2));
        c.addView(d1);
        c.addView(d2);
        final EditText ac = edit("açıklama", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        c.addView(ac);
        add(c);
        add(btn("gönder", true, v -> {
            String ph = tel.getText().toString().trim(), a = ac.getText().toString().trim();
            if (ph.length() == 0 || a.length() == 0 || dt[0] == null || dt[1] == null) { toast("tüm alanları doldur"); return; }
            if (!dt[0].before(dt[1])) { toast("başlangıç, bitişten önce olmalı"); return; }
            try {
                JSONObject o = new JSONObject();
                o.put("telefon", ph);
                o.put("baslangic", iso(dt[0]));
                o.put("bitis", iso(dt[1]));
                o.put("aciklama", a);
                String id = s(evci.opt(sp1.getSelectedItemPosition()), "id");
                Object idv = id;
                try { idv = Long.parseLong(id); } catch (Exception e) { }
                o.put("evciId", idv);
                api("POST", "/KYK/IzinTalepKaydet", o.toString(), true, (cc, bb) -> {
                    if (!ok(cc)) return;
                    String m = s(parse(bb), "message");
                    if (m != null) toast(m);
                    if (!"false".equals(s(parse(bb), "success"))) { dt[0] = dt[1] = null; go("yurt izin", this::izin); }
                });
            } catch (Exception e) { toast(e.toString()); }
        }));
        add(btn("vazgeç", false, v -> go("yurt izin", this::izin)));
    }

    String iso(Calendar c) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(c.getTime());
    }

    void pick(final int i, final TextView t) {
        Calendar n = Calendar.getInstance();
        new DatePickerDialog(this, R.style.D, (v, y, m, d) -> {
            Calendar c = Calendar.getInstance();
            c.set(y, m, d, 12, 0, 0);
            c.set(Calendar.MILLISECOND, 0);
            dt[i] = c;
            t.setText(String.format(Locale.US, "%02d.%02d.%d", d, m + 1, y));
        }, n.get(Calendar.YEAR), n.get(Calendar.MONTH), n.get(Calendar.DAY_OF_MONTH)).show();
    }

    EditText edit(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(DIM);
        e.setTextColor(FG);
        e.setInputType(type);
        e.setTextSize(15);
        return e;
    }

    // ---------- evci adresi ----------
    JSONArray iller;

    void adres() {
        final int g = gen;
        loading();
        detail(() -> {
            if (g != gen) return;
            clearList();
            if (evci.length() == 0) empty("kayıtlı adres yok");
            for (int i = 0; i < evci.length(); i++) {
                LinearLayout c = card();
                c.addView(row("place", FG, s(evci.opt(i), "adres"), true));
                add(c);
            }
            adresForm(g);
        });
    }

    void adresForm(final int g) {
        api("GET", "/KYK/IlListesiGetir", null, true, (c, b) -> {
            if (!ok(c) || g != gen) return;
            iller = arr(parse(b), 0);
            if (iller == null) return;
            List<String> L = new ArrayList<>();
            for (int i = 0; i < iller.length(); i++) {
                String x = s(iller.opt(i), "iL_AD");
                L.add(x == null ? String.valueOf(i + 1) : x);
            }
            LinearLayout cd = card();
            cd.addView(row("add", DIM, "yeni adres", true));
            final Spinner sp1 = new Spinner(this);
            sp1.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, L));
            cd.addView(sp1);
            final EditText e = edit("açık adres", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            cd.addView(e);
            cd.addView(btn("kaydet", true, v -> {
                String a = e.getText().toString().trim();
                if (a.length() == 0) { toast("adres yaz"); return; }
                int p = sp1.getSelectedItemPosition();
                String id = null;
                for (String k : new String[]{"iL_ID", "ilId", "iL_KOD", "il_kod", "plaka", "id"}) { id = s(iller.opt(p), k); if (id != null) break; }
                try {
                    JSONObject o = new JSONObject();
                    o.put("ilId", id == null ? p + 1 : Long.parseLong(id));
                    o.put("adresMetni", a);
                    api("POST", "/KYK/OgrenciAdresKaydet", o.toString(), true, (cc, bb) -> {
                        if (!ok(cc)) return;
                        String m = s(parse(bb), "message");
                        toast(m == null ? "kaydedildi" : m);
                        go("evci adresi", this::adres);
                    });
                } catch (Exception ex2) { toast(ex2.toString()); }
            }));
            add(cd);
        });
    }

    // ---------- talep / şikayet ----------
    void talep() {
        final int g = gen;
        loading();
        api("GET", "/KYK/OgrencininTalepSikayetListesi", null, true, (c, b) -> {
            if (g != gen) return;
            clearList();
            LinearLayout f = card();
            final EditText e = edit("öneri / şikayet / talep yaz", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            f.addView(e);
            f.addView(btn("gönder", true, v -> {
                String a = e.getText().toString().trim();
                if (a.length() == 0) { toast("bir şey yaz"); return; }
                try {
                    JSONObject o = new JSONObject();
                    o.put("aciklama", a);
                    api("POST", "/KYK/OgrencininTalepSikayetKaydet", o.toString(), true, (cc, bb) -> {
                        if (!ok(cc)) return;
                        String m = s(parse(bb), "sonucMesaji");
                        if (m != null) toast(m);
                        go("öneri / şikayet / talep", this::talep);
                    });
                } catch (Exception ex2) { toast(ex2.toString()); }
            }));
            add(f);
            if (!ok(c)) return;
            Object p = parse(b);
            JSONArray a = keyArr(p, "talep", 0);
            if (a == null) a = arr(p, 0);
            if (a == null || a.length() == 0) { empty("kayıt yok"); return; }
            for (int i = a.length() - 1; i >= 0; i--) {
                Object it = a.opt(i);
                LinearLayout cd = card();
                fill(cd, it);
                String id = s(it, "talepId");
                if (id == null) id = s(it, "id");
                final String fid = id;
                if (fid != null) cd.addView(btn("sil", false, v -> {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("TalepId", fid);
                        api("POST", "/KYK/OgrencininSikayetTalebiniSil", o.toString(), true, (cc, bb) -> {
                            if (ok(cc)) go("öneri / şikayet / talep", this::talep);
                        });
                    } catch (Exception ex2) { toast(ex2.toString()); }
                }));
                add(cd);
            }
        });
    }

    void fill(LinearLayout c, Object it) {
        for (String[] f : fields(it)) {
            TextView k = tv(f[0].toLowerCase(), 11, DIM, true);
            k.setPadding(0, dp(6), 0, 0);
            c.addView(k);
            c.addView(tv(f[1], 14, FG, false));
        }
    }

    // ---------- nakil / kayıt silme (görüntüle + iptal) ----------
    void simple(final String get, final String del, final String delLabel) {
        final int g = gen;
        loading();
        api("GET", get, null, true, (c, b) -> {
            if (!ok(c) || g != gen) return;
            clearList();
            Object p = parse(b);
            LinearLayout cd = card();
            fill(cd, p);
            if (cd.getChildCount() == 0) { empty("aktif talep yok"); return; }
            cd.addView(btn(delLabel, false, v -> api("POST", del, "{}", true, (cc, bb) -> {
                if (!ok(cc)) return;
                String m = s(parse(bb), "sonucMesaji");
                toast(m == null ? "tamam" : m);
                gen++;
                clearList();
                simple(get, del, delLabel);
            })));
            add(cd);
        });
    }

    // ---------- etkinlikler ----------
    void etkinlik() {
        final int g = gen;
        loading();
        String tc = sp.getString("tc", "");
        api("GET", "/KYK/FaaliyetListByOgrenciTcNo?TcNo=" + Uri.encode(tc), null, true, (c, b) -> {
            if (!ok(c) || g != gen) return;
            clearList();
            JSONArray a = arr(parse(b), 0);
            if (a == null || a.length() == 0) { empty("etkinlik yok"); return; }
            for (int i = a.length() - 1; i >= 0; i--) {
                LinearLayout cd = card();
                fill(cd, a.opt(i));
                add(cd);
            }
        });
    }
}
