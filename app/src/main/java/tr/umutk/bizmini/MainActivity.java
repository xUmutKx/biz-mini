package tr.umutk.bizmini;

import android.app.Activity;
import android.app.DatePickerDialog;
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
            if (loginMode) { finish(); return; }
            if (web.canGoBack()) { web.goBack(); return; }
            hideWeb();
            return;
        }
        if (!home) { home(); return; }
        super.onBackPressed();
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
        ImageView out = ic("logout", RED, 22);
        out.setPadding(dp(10), dp(10), dp(10), dp(10));
        out.setOnClickListener(v -> { logout(true); login(); });
        head.addView(out, new LinearLayout.LayoutParams(dp(44), dp(44)));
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
        wb.setOnClickListener(v -> { if (loginMode) finish(); else hideWeb(); });
        wh.addView(wb, new LinearLayout.LayoutParams(dp(60), dp(48)));
        webTitle = tv("", 14, DIM, false);
        wh.addView(webTitle);
        webBox.addView(wh);
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(BG);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return cap(r.getUrl().toString()); }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap bm) { cap(u); }
            @Override public void onPageFinished(WebView v, String u) {
                CookieManager.getInstance().flush();
                if (!loginMode && !u.startsWith("about:")) v.evaluateJavascript(DARK, null);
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
        backIv.setVisibility(View.VISIBLE);
        clearList();
        r.run();
    }

    // ---------- ana sayfa ----------
    // {bölüm, başlık, ikon, tür(n/w), hedef}
    static final String[][] T = {
        {"yurt işlemleri", "yurt izin", "event", "n", "izin"},
        {"yurt işlemleri", "evci adresi", "place", "n", "adres"},
        {"yurt işlemleri", "yurt nakil", "swap", "n", "nakil"},
        {"yurt işlemleri", "kayıt silme", "delete", "n", "kayit"},
        {"yurt işlemleri", "öneri / şikayet / talep", "feedback", "n", "talep"},
        {"yurt işlemleri", "katıldığım etkinlikler", "star", "n", "etkinlik"},
        {"yurt işlemleri", "etkinlik yoklama", "ok", "w", "https://avmpanel.gsb.gov.tr/#/qr-kay%C4%B1tlar%C4%B1"},
        {"yurt işlemleri", "yurt başvurusu", "home", "w", "https://www.turkiye.gov.tr/gsb-yurt-basvurusu"},
        {"yurt işlemleri", "başvuru sonucu", "search", "w", "https://www.turkiye.gov.tr/gsb-yurt-basvuru-sonucu-sorgulama"},
        {"yurt işlemleri", "asansör takip", "apps", "w", "https://biz.gsb.gov.tr/page/yurt/yurtAsansorTakip/"},
        {"yurt işlemleri", "komşum", "person", "w", "https://komsum.gsb.gov.tr/Security/Login"},
        {"kredi / burs", "yattı mı?", "card", "w", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-ve-burs-sorgulama"},
        {"kredi / burs", "borç sorgulama", "card", "w", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-geri-odeme-sorgulama"},
        {"kredi / burs", "başvuru", "doc", "w", "https://www.turkiye.gov.tr/kyk-krediburs-basvurusu"},
        {"kredi / burs", "iptal", "x", "w", "https://www.turkiye.gov.tr/kyk-kredi-burs-iptal-basvurusu"},
        {"kredi / burs", "nakil", "swap", "w", "https://www.turkiye.gov.tr/kyk-kredi-burs-nakil-basvurusu"},
        {"kredi / burs", "e-ödeme", "card", "w", "https://kyk.ziraatbank.com.tr/"},
        {"kredi / burs", "sss", "feedback", "w", "https://kygm.gsb.gov.tr/Sayfalar/3228/3200/kredi-burs-hizmetleri.aspx"},
        {"genciz / sporcuyuz", "gm online başvuru", "school", "w", "https://biz.gsb.gov.tr/Genciz/GmOnlineBasvuru/"},
        {"genciz / sporcuyuz", "gm nakil", "swap", "w", "https://biz.gsb.gov.tr/Genciz/GmNakilTalebi/"},
        {"genciz / sporcuyuz", "gm etkinliklerim", "star", "w", "https://biz.gsb.gov.tr/Genciz/GmKatildigimEtkinlikler/"},
        {"genciz / sporcuyuz", "gençlik kampları", "school", "w", "https://e-genc.gsb.gov.tr/Kurum?kurumTipEnum=GenclikKampi"},
        {"genciz / sporcuyuz", "his", "fit", "w", "https://biz.gsb.gov.tr/Sporcuyuz/HISNedir/"},
        {"genciz / sporcuyuz", "online his", "fit", "w", "https://biz.gsb.gov.tr/Sporcuyuz/OnlineHIS/"},
        {"genciz / sporcuyuz", "spor bilgi sistemi", "fit", "w", "https://www.turkiye.gov.tr/gsb-spor-bilgi-sistemi"},
        {"e-devlet", "e-devlet ana sayfa", "person", "w", "https://www.turkiye.gov.tr/"},
        {"e-devlet", "belge doğrulama", "doc", "w", "https://www.turkiye.gov.tr/belge-dogrulama"},
        {"e-devlet", "mesajlarım", "feedback", "w", "https://www.turkiye.gov.tr/mesajlar"},
    };

    void home() {
        home = true;
        cur = null;
        gen++;
        dt[0] = dt[1] = null;
        titleTv.setText("devlet mini");
        backIv.setVisibility(View.GONE);
        clearList();
        String n = sp.getString("n", "");
        if (n.length() > 0) {
            TextView h = tv(n.toLowerCase(new Locale("tr")), 14, DIM, false);
            h.setPadding(dp(6), 0, 0, dp(4));
            list.addView(h);
        }
        LinearLayout sb = new LinearLayout(this);
        sb.setGravity(Gravity.CENTER_VERTICAL);
        sb.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), LINE);
        sb.setBackground(g);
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
        sl.topMargin = dp(6);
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

    void tiles(String q) {
        tilesBox.removeAllViews();
        q = q.toLowerCase(new Locale("tr")).trim();
        String sec = null;
        LinearLayout rw = null;
        int k = 0;
        for (String[] t : T) {
            if (q.length() > 0 && !(t[1] + " " + t[0]).contains(q)) continue;
            if (!t[0].equals(sec)) {
                sec = t[0];
                TextView h = tv(sec, 13, DIM, true);
                h.setPadding(dp(4), dp(18), 0, dp(2));
                tilesBox.addView(h);
                rw = null;
            }
            if (rw == null || rw.getChildCount() == 2) {
                rw = new LinearLayout(this);
                tilesBox.addView(rw);
            }
            final String[] ti = t;
            LinearLayout c = card();
            c.setPadding(dp(14), dp(16), dp(14), dp(16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.topMargin = dp(8);
            lp.rightMargin = rw.getChildCount() == 0 ? dp(8) : 0;
            c.setLayoutParams(lp);
            c.addView(ic(t[2], FG, 24));
            TextView l = tv(t[1], 14, FG, true);
            l.setPadding(0, dp(10), 0, 0);
            c.addView(l);
            c.setOnClickListener(v -> open(ti));
            rw.addView(c);
            k++;
        }
        if (rw != null && rw.getChildCount() == 1) {
            View sp2 = new View(this);
            rw.addView(sp2, new LinearLayout.LayoutParams(0, 1, 1));
        }
        if (k == 0) {
            TextView e = tv("sonuç yok", 14, DIM, false);
            e.setPadding(dp(4), dp(16), 0, 0);
            tilesBox.addView(e);
        }
    }

    void open(String[] t) {
        if (t[3].equals("w")) { showWeb(t[4], t[1]); return; }
        switch (t[4]) {
            case "izin": go(t[1], this::izin); break;
            case "adres": go(t[1], this::adres); break;
            case "nakil": go(t[1], () -> simple("/KYK/OgrencininNakilTalebiveNakilOlabilecegiYurtListesi", "/KYK/OgrencininNakilTalebiniSil", "nakil talebini iptal et")); break;
            case "kayit": go(t[1], () -> simple("/KYK/GetirOgrencininKayitSilmeTalebini", "/KYK/OgrencininKayitSilmeTalebiniSil", "kayıt silme talebini iptal et")); break;
            case "talep": go(t[1], this::talep); break;
            default: go(t[1], this::etkinlik);
        }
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
                sp.edit().putString("t", t).putString("n", n == null ? "" : n).putString("tc", tc == null ? "" : tc).apply();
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
        new DatePickerDialog(this, android.R.style.Theme_Material_Dialog_Alert, (v, y, m, d) -> {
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
