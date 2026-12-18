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
        String t = tt.split(" \\| ")[0].replace("Devletin Kısayolu", "").replace("e-Devlet Kapısı", "e-devlet").trim();
        if (t.length() == 0 || t.equals("-")) t = "e-devlet";
        webTitle.setText(t);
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

    void download(String url, String ua, String cd, String mime) {
        String name = URLUtil.guessFileName(url, cd, mime);
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            web.evaluateJavascript("(function(){fetch(" + JSONObject.quote(url) + ").then(function(r){return r.blob()}).then(function(b){var f=new FileReader();f.onload=function(){BZ.save(f.result.split(',')[1]," + JSONObject.quote(mime == null ? "" : mime) + "," + JSONObject.quote(name) + ")};f.readAsDataURL(b)}).catch(function(e){BZ.err(''+e)})})()", null);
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
            r.addRequestHeader("Referer", web.getUrl());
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
    LinearLayout list, webBox, tilesBox;
    TextView titleTv, webTitle;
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
        ex.execute(() -> {
            int code = -1;
            String out = "";
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API + p).openConnection();
                c.setRequestMethod(m);
                c.setConnectTimeout(20000);
                c.setReadTimeout(30000);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setRequestProperty("Accept", "application/json");
                String t = sp.getString("t", "");
                if (auth && t.length() > 0) c.setRequestProperty("Authorization", "Bearer " + t);
                if (b != null) { c.setDoOutput(true); c.getOutputStream().write(b.getBytes("UTF-8")); }
                code = c.getResponseCode();
                InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (is != null) {
                    ByteArrayOutputStream o = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = is.read(buf)) > 0) o.write(buf, 0, n);
                    out = o.toString("UTF-8");
                }
            } catch (Exception e) { out = String.valueOf(e); }
            final int fc = code;
            final String fo = out;
            ui.post(() -> {
                if (fc == 401 && auth) { logout(false); login(); return; }
                if (!ok(fc)) toast("Hata " + fc + ": " + (fo.length() > 160 ? fo.substring(0, 160) : fo));
                cb.r(fc, fo);
            });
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
        if (!home) { home(); return; }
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
        backIv.setOnClickListener(v -> home());
        head.addView(backIv, new LinearLayout.LayoutParams(dp(44), dp(44)));
        titleTv = tv("devlet mini", 22, FG, true);
        head.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView re = ic("refresh", FG, 22);
        re.setPadding(dp(10), dp(10), dp(10), dp(10));
        re.setOnClickListener(v -> { if (cur != null) { gen++; clearList(); cur.run(); } else home(); });
        head.addView(re, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ImageView st = ic("settings", FG, 22);
        st.setPadding(dp(10), dp(10), dp(10), dp(10));
        st.setOnClickListener(v -> go("ayarlar", this::settings));
        head.addView(st, new LinearLayout.LayoutParams(dp(44), dp(44)));
        col.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(20));
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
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
        web.setDownloadListener((url, ua, cd, mime, len) -> download(url, ua, cd, mime));
        web.setWebChromeClient(new WebChromeClient() {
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
            @Override public void onProgressChanged(WebView v, int p) { prog.setProgress(p); prog.setVisibility(p >= 100 ? View.INVISIBLE : View.VISIBLE); }
            @Override public void onReceivedTitle(WebView v, String t) { setWebTitle(t); }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams fp) {
                if (fcb != null) fcb.onReceiveValue(null);
                fcb = cb;
                try { startActivityForResult(fp.createIntent(), 7); } catch (Exception e) { fcb = null; return false; }
                return true;
            }
        });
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
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap bm) { if (!cap(u)) { v.evaluateJavascript(DARK, null); v.evaluateJavascript(CLEAN, null); } }
            @Override public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                if (!u.startsWith("about:")) {
                    v.evaluateJavascript(DARK, null); v.evaluateJavascript(CLEAN, null); v.evaluateJavascript(BLACK, null);
                    ui.postDelayed(() -> web.evaluateJavascript(BLACK, null), 900);
                    ui.postDelayed(() -> web.evaluateJavascript(BLACK, null), 2500);
                }
                if (u.contains("giris.turkiye.gov.tr") && !edMode && !loginMode) sp.edit().putBoolean("ed", false).apply();
                if (pendNav != null && u.contains("www.turkiye.gov.tr")) {
                    final String nv = pendNav; pendNav = null;
                    v.evaluateJavascript("(function(t){var a=[].slice.call(document.querySelectorAll('a[href]')).filter(function(x){return (x.textContent||'').replace(/\\s+/g,' ').trim().toLocaleLowerCase('tr').indexOf(t)==0&&x.href.indexOf('turkiye.gov.tr')>0})[0];if(a){location.href=a.href;return 'OK'}return 'NO'})(" + JSONObject.quote(nv) + ")",
                            r -> { if (r != null && r.contains("NO")) { if (u.contains("giris") || !sp.getBoolean("ed", false)) edLogin(); else toast(nv + " bulunamadı"); } });
                }
                if (!loginMode && !edMode) svcRec(v.getTitle(), u);
                if (pendQ != null && u.contains("www.turkiye.gov.tr")) { final String q = pendQ; pendQ = null; v.evaluateJavascript(FILL + JSONObject.quote(q) + ")", r -> { if (r != null && r.contains("NOINPUT")) v.loadUrl("https://www.turkiye.gov.tr/arama?aranan=" + Uri.encode(q)); }); }
                String tt = v.getTitle();
                setWebTitle(tt);
                if (edMode && u.startsWith("https://www.turkiye.gov.tr") && !u.contains("giris")) { edMode = false; sp.edit().putBoolean("ed", true).apply(); hideWeb(); toast("e-devlet girişi tamam"); if (home) home(); }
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

    void go(String title, Runnable r) {
        home = false;
        cur = r;
        gen++;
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
    };
    boolean seeded;
    static final java.util.HashSet<String> OPEN = new java.util.HashSet<>();

    void home() {
        home = true;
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
            TextView h = tv(n.toLowerCase(new Locale("tr")), 13, DIM, false);
            h.setPadding(dp(6), 0, 0, dp(4));
            list.addView(h);
        }
        final LinearLayout ic = card();
        ic.addView(row("wait", DIM, "izin durumu…", false));
        ic.setOnClickListener(v -> open(T[0]));
        list.addView(ic);
        homeIzin(ic, g);
        LinearLayout sb = new LinearLayout(this);
        sb.setGravity(Gravity.CENTER_VERTICAL);
        sb.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(CARD);
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), LINE);
        sb.setBackground(gd);
        sb.addView(ic("search", DIM, 20));
        EditText q = new EditText(this);
        q.setHint("ara…");
        q.setHintTextColor(DIM);
        q.setTextColor(FG);
        q.setTextSize(15);
        q.setSingleLine(true);
        q.setBackground(null);
        q.setPadding(dp(10), dp(12), 0, dp(12));
        sb.addView(q, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.topMargin = dp(10);
        list.addView(sb, sl);
        tilesBox = new LinearLayout(this);
        tilesBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(tilesBox);
        tiles("");
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
            public void onTextChanged(CharSequence a, int b, int c, int d) { tiles(a.toString()); }
            public void afterTextChanged(Editable e) { }
        });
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
                h.setPadding(dp(4), dp(16), dp(4), dp(4));
                ImageView si = ic(sec.startsWith("yurt") ? "home" : sec.startsWith("kredi") ? "card" : "person", DIM, 18);
                h.addView(si);
                TextView stv = tv(sec, 13, DIM, true);
                stv.setPadding(dp(8), 0, 0, 0);
                h.addView(stv, new LinearLayout.LayoutParams(0, -2, 1));
                ImageView ch = ic("chev", DIM, 20);
                ch.setRotation(op || q.length() > 0 ? 90 : 0);
                h.addView(ch);
                h.setOnClickListener(v -> { if (!OPEN.remove(sn)) OPEN.add(sn); tiles(currentQuery()); });
                tilesBox.addView(h);
                rw = null;
            }
            shown = true;
            if (q.length() == 0 && !OPEN.contains(t[0])) continue;
            if (rw == null || rw.getChildCount() == 4) {
                rw = new LinearLayout(this);
                tilesBox.addView(rw);
            }
            final String[] ti = t;
            LinearLayout c = card();
            c.setPadding(dp(4), dp(10), dp(4), dp(9));
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.topMargin = dp(6);
            lp.rightMargin = dp(6);
            c.setLayoutParams(lp);
            c.addView(ic(t[2], FG, 20));
            TextView l = tv(t[1], 11, 0xFFDDDDDD, true);
            l.setSingleLine(true);
            l.setEllipsize(android.text.TextUtils.TruncateAt.END);
            l.setGravity(Gravity.CENTER);
            l.setPadding(0, dp(6), 0, 0);
            c.addView(l);
            c.setOnClickListener(v -> open(ti));
            rw.addView(c);
        }
        if (rw != null) while (rw.getChildCount() < 4) { View sp0 = new View(this); LinearLayout.LayoutParams lp0 = new LinearLayout.LayoutParams(0, 1, 1); lp0.rightMargin = dp(6); rw.addView(sp0, lp0); }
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

    // ---------- e-devlet: arkada oku, önde native göster ----------
    WebView hid;
    int scrapeGen = -1, scrapeStep = 0;
    static final String JS = "(function(){var b=[].slice.call(document.querySelectorAll('input[type=submit],button,a.btn')).filter(function(x){return /devam|sorgula/i.test(x.value||x.innerText||'')})[0];if(b&&!window.__bz){window.__bz=1;b.click();return 'CLICK'}var SK=/^(script|style|noscript|nav|header|footer|aside|select|option|svg|iframe)$/i,CL=/(^|[\\s_-])(nav|menu|footer|header|skip|breadcrumb|share|rating|puan|sidebar|cookie|kvkk|accessib|searchBox|aramaKutusu|social|userInfo|favori)/i;function sk(e){if(SK.test(e.tagName))return 1;var c=(e.className&&e.className.baseVal===undefined?e.className:'')+' '+(e.id||'');if(CL.test(c))return 1;var cs=getComputedStyle(e);return cs.display==='none'||cs.visibility==='hidden'}function T(e){return (e.innerText||'').replace(/\\s+/g,' ').trim()}function P(e){var w=document.createTreeWalker(e,4),n,r=[];while(n=w.nextNode()){var x=n.nodeValue.replace(/\\s+/g,' ').trim();if(x)r.push(x)}return r.join(' · ')}var out=[],BL=/^(div|p|ul|ol|li|table|h[1-6]|form|section|article|fieldset|dl|dt|dd|main|tr)$/i;function W(e){if(sk(e))return;var g=e.tagName.toLowerCase();if(g==='table'){[].slice.call(e.rows).forEach(function(r){var c=[].slice.call(r.cells).map(T).filter(Boolean);if(c.length)out.push([r.querySelector('th')&&!r.querySelector('td')?'H':'r',c.join(' · ')])});return}if(/^h[1-6]$/.test(g)){var h=T(e);if(h)out.push(['h',h]);return}if(g==='a'&&e.href&&/^http/.test(e.href)&&e.href.indexOf('#')<0&&!/javascript/.test(e.href)){var a=P(e);if(a)out.push(['l',a,e.href]);return}if(g==='button'||(g==='input'&&/submit|button/.test(e.type))){var b=T(e)||e.value;if(b&&b.length<40)out.push(['b',b]);return}var kids=[].slice.call(e.children),hb=kids.some(function(k){return BL.test(k.tagName)||k.tagName==='A'&&k.children.length||k.tagName==='TABLE'});if(!hb){var t=T(e);if(t)out.push(['p',t]);var an=e.querySelectorAll('a[href]');if(an.length&&an.length<4)[].slice.call(an).forEach(function(a){if(a.href&&/^http/.test(a.href)&&a.href.indexOf('#')<0)out.push(['l',T(a),a.href])});return}for(var n=e.firstChild;n;n=n.nextSibling){if(n.nodeType===3){var x=n.nodeValue.replace(/\\s+/g,' ').trim();if(x)out.push(['p',x])}else if(n.nodeType===1)W(n)}}var root=document.querySelector('#contentStart,main,#mainContent,.mainContent,.contentWrapper,#content')||document.body;W(root);var seen={};out=out.filter(function(o){var k=o[0]+o[1];if(seen[k])return 0;seen[k]=1;return 1});return JSON.stringify(out.slice(0,200))})()";

    void scrape(String url) {
        edMode = false;
        showWeb(url, "e-devlet");
    }

    void scrapeOld(String url) {
        loading();
        ensureHid();
        searchGen = -1;
        scrapeGen = gen;
        scrapeStep = 0;
        hid.loadUrl(url);
        final int g = gen;
        ui.postDelayed(() -> { if (scrapeGen == g && g == gen) scrapeRun(hid, hid.getUrl()); }, 12000);
    }

    void ensureHid() {
        if (hid != null) return;
        hid = new WebView(this);
        WebSettings ws = hid.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        hid.setAlpha(0);
        hid.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                if (searchGen >= 0) searchRun(v, u); else scrapeRun(v, u);
            }
        });
        ((FrameLayout) webBox.getParent()).addView(hid, new FrameLayout.LayoutParams(2, 2));
    }

    // ---- e-devlet arama (giriş gerekmez): arkada ara, önde native listele ----
    int searchGen = -1, searchStep = 0;
    String searchQ = "";
    java.util.HashSet<String> base = new java.util.HashSet<>();
    LinearLayout resBox;
    static final String COLLECT = "(function(){var SK=/^(script|style|noscript|nav|header|footer|aside|select|option|svg|iframe)$/i,CL=/(^|[\\s_-])(nav|menu|footer|header|skip|breadcrumb|share|rating|puan|sidebar|cookie|kvkk|accessib|searchBox|aramaKutusu|social|userInfo|favori)/i;function sk(e){if(SK.test(e.tagName))return 1;var c=(e.className&&e.className.baseVal===undefined?e.className:'')+' '+(e.id||'');if(CL.test(c))return 1;var cs=getComputedStyle(e);return cs.display==='none'||cs.visibility==='hidden'}function T(e){return (e.innerText||'').replace(/\\s+/g,' ').trim()}function P(e){var w=document.createTreeWalker(e,4),n,r=[];while(n=w.nextNode()){var x=n.nodeValue.replace(/\\s+/g,' ').trim();if(x)r.push(x)}return r.join(' · ')}var r=[],s={},BAD=/(erisilebilirlik|benim-sayfam|favori|gelen-kutusu|iletisim|guvenlik|hakkimizda|yasal|ana-sayfa|cikis|logout|giris|javascript|mailto)/i;[].slice.call(document.querySelectorAll('a[href]')).forEach(function(a){var h=a.href,p=a,bad=0;while(p&&p!==document.body){if(sk(p)){bad=1;break}p=p.parentElement}var t=P(a);if(!bad&&t.length>3&&t.length<160&&h.indexOf('turkiye.gov.tr/')>0&&h.indexOf('#')<0&&!BAD.test(h)&&!s[h]){s[h]=1;r.push([t,h])}});return JSON.stringify(r.slice(0,100))})()";
    static final String FILL = "(function(q){var i=document.querySelector('input[type=search],input[name=q],input[name=aranan],input[id*=search],input[placeholder*=yard]');"
            + "if(!i)return 'NOINPUT';i.focus();i.value=q;i.dispatchEvent(new Event('input',{bubbles:true}));var f=i.form;"
            + "if(f){if(f.requestSubmit)f.requestSubmit();else f.submit();return 'SUB'}"
            + "['keydown','keypress','keyup'].forEach(function(k){i.dispatchEvent(new KeyboardEvent(k,{key:'Enter',keyCode:13,which:13,bubbles:true}))});return 'KEY'})(";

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
        edMode = false;
        showWeb("https://www.turkiye.gov.tr/", "e-devlet ara");
    }

    void searchRun(final WebView v, String u) {
        final int g = searchGen;
        if (g < 0 || g != gen || u == null || u.startsWith("about:")) return;
        if (searchStep == 0) {
            searchStep = 1;
            v.evaluateJavascript(COLLECT, r -> {
                if (g != searchGen) return;
                for (String[] x : links(r)) base.add(x[1]);
                v.evaluateJavascript(FILL + JSONObject.quote(searchQ) + ")", r2 -> {
                    if (g == searchGen && r2 != null && r2.contains("NOINPUT")) v.loadUrl("https://www.turkiye.gov.tr/arama?q=" + Uri.encode(searchQ));
                });
            });
        } else if (searchStep == 1) {
            searchCollect(v, g);
        }
    }

    void searchCollect(WebView v, final int g) {
        searchStep = 2;
        v.evaluateJavascript(COLLECT, r -> {
            if (g != searchGen || g != gen) return;
            searchGen = -1;
            List<String[]> out = new ArrayList<>();
            for (String[] x : links(r)) if (!base.contains(x[1])) out.add(x);
            searchShow(out);
        });
    }

    List<String[]> links(String r) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(String.valueOf(new JSONTokener(r).nextValue()));
            for (int i = 0; i < a.length(); i++) out.add(new String[]{a.getJSONArray(i).getString(0), a.getJSONArray(i).getString(1)});
        } catch (Exception e) { }
        return out;
    }

    void searchShow(List<String[]> out) {
        if (resBox == null) return;
        resBox.removeAllViews();
        if (out == null || out.isEmpty()) {
            TextView t = tv("sonuç alınamadı", 14, DIM, false);
            t.setPadding(dp(4), dp(14), 0, 0);
            resBox.addView(t);
            return;
        }
        for (final String[] x : out) {
            String[] p = x[0].split(" · ");
            final String ttl = p[p.length - 1];
            LinearLayout c = card();
            c.addView(row("doc", FG, ttl, true));
            if (p.length > 1) {
                TextView sub = tv(p[0], 12, DIM, false);
                sub.setPadding(dp(30), 0, 0, 0);
                c.addView(sub);
            }
            c.setOnClickListener(v -> scrape(x[1]));
            resBox.addView(c);
        }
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
        TextView t = tv("TC mini 3.6", 12, DIM, false);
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

    void scrapeRun(WebView v, String u) {
        final int g = scrapeGen;
        if (g < 0 || g != gen || u == null || u.startsWith("about:")) return;
        if (u.contains("giris.turkiye.gov.tr") || u.contains("/Giris")) {
            scrapeGen = -1;
            clearList();
            empty("önce e-devlet girişi yap");
            add(btn("e-devlet giriş", true, x -> edLogin()));
            return;
        }
        v.evaluateJavascript(JS, r -> {
            if (g != scrapeGen || g != gen) return;
            String t = "";
            try { t = String.valueOf(new JSONTokener(r).nextValue()); } catch (Exception e) { }
            if (t.equals("CLICK") && scrapeStep++ < 2) return;
            scrapeGen = -1;
            clearList();
            renderBlocks(t);
        });
    }

    static final String JUNK = "(?i)^(içeriğe git.*|ana sayfa|e-devlet kapısı|ana bölümler|aranan terim|favorilere ekle|puanla|paylaş|sayfa sonu bağlantıları|english|hakkımızda|yasal bildirim|işleminiz devam ediyor.*|kullanım kılavuzu|çıkış|geri|yazdır|gönder)$";

    void renderBlocks(String json) {
        try {
            JSONArray a = new JSONArray(json);
            String me = sp.getString("n", "").toLowerCase();
            LinearLayout c = null;
            int n = 0;
            for (int i = 0; i < a.length(); i++) {
                JSONArray o = a.getJSONArray(i);
                String k = o.getString(0), t = o.getString(1);
                if (t.length() < 2 || t.matches(JUNK) || t.toLowerCase().equals(me)) continue;
                if (k.equals("l")) {
                    c = null;
                    final String href = o.getString(2);
                    if (!href.contains("turkiye.gov.tr")) continue;
                    String[] p = t.split(" · ");
                    LinearLayout lc = card();
                    lc.addView(row("chev", DIM, p[p.length - 1], true));
                    if (p.length > 1) {
                        TextView sub = tv(p[0], 12, DIM, false);
                        sub.setPadding(dp(30), 0, 0, 0);
                        lc.addView(sub);
                    }
                    final String ttl = p[p.length - 1];
                    lc.setOnClickListener(v -> scrape(href));
                    add(lc);
                    n++;
                    continue;
                }
                if (c == null) { c = card(); add(c); }
                TextView x;
                if (k.equals("h")) { x = tv(t, 16, FG, true); x.setPadding(0, dp(n == 0 ? 0 : 10), 0, dp(4)); }
                else if (k.equals("H")) { x = tv(t.replace(" · ", "   "), 12, DIM, true); x.setPadding(0, dp(4), 0, dp(2)); }
                else if (k.equals("r")) { x = tv(t.replace(" · ", "  ·  "), 13, 0xFFD8D8D8, false); x.setPadding(0, dp(6), 0, dp(6)); }
                else if (k.equals("b")) continue;
                else { x = tv(t, 14, 0xFFD0D0D0, false); x.setPadding(0, dp(3), 0, dp(3)); }
                c.addView(x);
                n++;
            }
            if (n == 0) empty("sonuç okunamadı");
        } catch (Exception e) { empty("sonuç okunamadı"); }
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
