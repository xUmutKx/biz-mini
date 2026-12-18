package tr.umutk.bizmini;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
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
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    static final String API = "https://gsbbizapi.gsb.gov.tr";
    static final int BG = 0xFF000000, FG = 0xFFFFFFFF, DIM = 0xFF8A8A8A, CARD = 0xFF101010, LINE = 0xFF272727, RED = 0xFFFF5A5A;

    interface CB { void r(int code, String body); }

    SharedPreferences sp;
    ExecutorService ex = Executors.newFixedThreadPool(3);
    Handler ui = new Handler(Looper.getMainLooper());
    LinearLayout list, tabs, webBox;
    TextView who, webTitle;
    WebView web;
    int tab = 0;
    boolean loginMode;
    JSONArray evci = new JSONArray();
    TextView[] tabViews = new TextView[4];

    // ---------- util ----------
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    boolean ok(int c) { return c >= 200 && c < 300; }

    Object parse(String s) { try { return new JSONTokener(s).nextValue(); } catch (Exception e) { return null; } }

    String find(Object o, String key, int d) {
        if (d > 4) return null;
        if (o instanceof JSONObject) {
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
        }
        return null;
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

    String pv(Object v) {
        String s = String.valueOf(v);
        if (s.matches("^\\d{4}-\\d\\d-\\d\\d(T.*)?$")) {
            String d = s.substring(8, 10) + "." + s.substring(5, 7) + "." + s.substring(0, 4);
            if (s.length() >= 16 && !s.substring(11, 16).equals("00:00")) d += " " + s.substring(11, 16);
            return d;
        }
        return s;
    }

    void scalars(Object o, StringBuilder sb, int d) {
        if (!(o instanceof JSONObject) || d > 2) return;
        JSONObject j = (JSONObject) o;
        for (Iterator<String> i = j.keys(); i.hasNext(); ) {
            String k = i.next();
            Object v = j.opt(k);
            if (v == null || JSONObject.NULL.equals(v) || v instanceof JSONArray) continue;
            if (v instanceof JSONObject) { scalars(v, sb, d + 1); continue; }
            String s = String.valueOf(v);
            if (s.length() == 0) continue;
            sb.append(k).append(": ").append(pv(v)).append('\n');
        }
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
    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        sp = getSharedPreferences("b", 0);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
        if (tokenValid()) select(0); else login();
    }

    @Override public void onBackPressed() {
        if (webBox.getVisibility() == View.VISIBLE) {
            if (web.canGoBack() && !loginMode) { web.goBack(); return; }
            if (loginMode) { finish(); return; }
            hideWeb();
            return;
        }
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
        head.setPadding(dp(18), dp(12), dp(10), dp(8));
        TextView logo = tv("biz", 26, FG, true);
        head.addView(logo);
        who = tv("", 12, DIM, false);
        who.setPadding(dp(10), dp(6), 0, 0);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1);
        head.addView(who, wl);
        TextView re = tv("yenile", 13, FG, false);
        re.setPadding(dp(10), dp(8), dp(10), dp(8));
        re.setOnClickListener(v -> select(tab));
        head.addView(re);
        TextView out = tv("çıkış", 13, RED, false);
        out.setPadding(dp(10), dp(8), dp(10), dp(8));
        out.setOnClickListener(v -> { logout(true); login(); });
        head.addView(out);
        col.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(14));
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        tabs = new LinearLayout(this);
        tabs.setBackgroundColor(0xFF080808);
        String[] n = {"izin", "adres", "burs", "diğer"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            TextView t = tv(n[i], 15, DIM, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(15), 0, dp(15));
            t.setOnClickListener(v -> select(k));
            tabViews[i] = t;
            tabs.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        col.addView(tabs);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        webBox = new LinearLayout(this);
        webBox.setOrientation(LinearLayout.VERTICAL);
        webBox.setBackgroundColor(BG);
        webBox.setVisibility(View.GONE);
        LinearLayout wh = new LinearLayout(this);
        wh.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = tv("‹ kapat", 15, FG, false);
        close.setPadding(dp(16), dp(12), dp(16), dp(12));
        close.setOnClickListener(v -> { if (loginMode) finish(); else hideWeb(); });
        wh.addView(close);
        webTitle = tv("", 13, DIM, false);
        wh.addView(webTitle);
        webBox.addView(wh);
        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.setBackgroundColor(BG);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return cap(r.getUrl().toString()); }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap b) { cap(u); }
            @Override public void onPageFinished(WebView v, String u) { CookieManager.getInstance().flush(); }
        });
        webBox.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(webBox, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) { t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setLetterSpacing(-0.06f); }
        return t;
    }

    TextView btn(String s, int color, View.OnClickListener l) {
        TextView t = tv(s, 14, color == FG ? BG : FG, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(12));
        if (color != FG) g.setStroke(dp(1), LINE);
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

    int anim = 0;
    void add(View v) {
        list.addView(v);
        v.setAlpha(0);
        v.setTranslationY(dp(14));
        v.animate().alpha(1).translationY(0).setStartDelay(Math.min(anim++, 10) * 35L).setDuration(220).start();
    }

    void clear(String title) {
        list.removeAllViews();
        anim = 0;
        TextView h = tv(title, 20, FG, true);
        h.setPadding(dp(4), dp(4), 0, dp(2));
        add(h);
    }

    void select(int i) {
        tab = i;
        for (int k = 0; k < 4; k++) {
            tabViews[k].setTextColor(k == i ? FG : DIM);
            tabViews[k].setTypeface(k == i ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
        }
        who.setText(sp.getString("n", ""));
        if (i == 0) izin();
        else if (i == 1) adres();
        else if (i == 2) links("burs / kredi", BURS);
        else links("diğer", DIGER);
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
            String u = find(parse(b), "loginUrl", 0);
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
                String t = find(p, "token", 0);
                if (t == null) { toast("token yok: " + b); login(); return; }
                String n = find(p, "fullName", 0);
                sp.edit().putString("t", t).putString("n", n == null ? "" : n).apply();
                CookieManager.getInstance().flush();
                hideWeb();
                select(0);
            });
        } catch (Exception e) { toast(e.toString()); }
    }

    void logout(boolean wipeCookies) {
        sp.edit().remove("t").remove("n").apply();
        if (wipeCookies) { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); }
    }

    // ---------- izin ----------
    void izin() {
        clear("izinler");
        final Object[] r = new Object[2];
        final int[] n = {0};
        Runnable fin = () -> {
            if (++n[0] < 2 || tab != 0) return;
            if (r[0] != null) {
                JSONArray e = keyArr(r[0], "evci", 0);
                if (e != null) evci = e;
                StringBuilder sb = new StringBuilder();
                scalars(r[0], sb, 0);
                if (sb.length() > 0) { LinearLayout c = card(); c.addView(tv(sb.toString().trim(), 14, FG, false)); add(c); }
            }
            add(btn("+ yeni izin talebi", FG, v -> izinForm()));
            JSONArray a = r[1] == null ? null : arr(r[1], 0);
            if (a == null || a.length() == 0) {
                TextView t = tv("kayıtlı izin talebi yok", 14, DIM, false);
                t.setPadding(dp(4), dp(14), 0, 0);
                add(t);
                return;
            }
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject it = a.optJSONObject(i);
                if (it == null) continue;
                LinearLayout c = card();
                StringBuilder sb = new StringBuilder();
                scalars(it, sb, 0);
                c.addView(tv(sb.toString().trim(), 13, FG, false));
                final String id = find(it, "id", 0);
                if (id != null) {
                    LinearLayout row = new LinearLayout(this);
                    TextView x = btn("iptal / sil", CARD, v -> post("/KYK/IzinTalepSil", id));
                    TextView y = btn("izni boz", CARD, v -> post("/KYK/IzinBoz", id));
                    row.addView(x, new LinearLayout.LayoutParams(0, -2, 1));
                    row.addView(y, new LinearLayout.LayoutParams(0, -2, 1));
                    ((LinearLayout.LayoutParams) y.getLayoutParams()).leftMargin = dp(8);
                    c.addView(row);
                }
                add(c);
            }
        };
        api("GET", "/KYK/IzinGunSayisi", null, true, (c, b) -> { if (ok(c)) r[0] = parse(b); fin.run(); });
        api("GET", "/KYK/IzinTalepListesi", null, true, (c, b) -> { if (ok(c)) r[1] = parse(b); fin.run(); });
    }

    void post(String path, String id) {
        try {
            JSONObject o = new JSONObject();
            Object v = id;
            try { v = Long.parseLong(id); } catch (Exception e) { }
            o.put("id", v);
            api("POST", path, o.toString(), true, (c, b) -> {
                if (ok(c)) { String m = find(parse(b), "message", 0); if (m != null) toast(m); izin(); }
            });
        } catch (Exception e) { toast(e.toString()); }
    }

    Calendar[] dt = {null, null};

    void izinForm() {
        clear("yeni izin");
        if (evci.length() == 0) {
            TextView t = tv("kayıtlı evci adresi yok. önce 'adres' sekmesinden ekle.", 14, DIM, false);
            t.setPadding(dp(4), dp(10), 0, 0);
            add(t);
            add(btn("adres ekle", FG, v -> select(1)));
            return;
        }
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < evci.length(); i++) labels.add(find(evci.opt(i), "adres", 0));
        LinearLayout c = card();
        final Spinner sp1 = new Spinner(this);
        sp1.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
        c.addView(tv("evci adresi", 12, DIM, false));
        c.addView(sp1);
        final EditText tel = edit("telefon", InputType.TYPE_CLASS_PHONE);
        c.addView(tel);
        final TextView d1 = btn("başlangıç tarihi seç", CARD, null);
        final TextView d2 = btn("bitiş tarihi seç", CARD, null);
        d1.setOnClickListener(v -> pick(0, d1));
        d2.setOnClickListener(v -> pick(1, d2));
        c.addView(d1);
        c.addView(d2);
        final EditText ac = edit("açıklama", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        c.addView(ac);
        add(c);
        add(btn("gönder", FG, v -> {
            String ph = tel.getText().toString().trim(), a = ac.getText().toString().trim();
            if (ph.length() == 0 || a.length() == 0 || dt[0] == null || dt[1] == null) { toast("tüm alanları doldur"); return; }
            if (!dt[0].before(dt[1])) { toast("başlangıç, bitişten önce olmalı"); return; }
            try {
                JSONObject o = new JSONObject();
                o.put("telefon", ph);
                o.put("baslangic", iso(dt[0]));
                o.put("bitis", iso(dt[1]));
                o.put("aciklama", a);
                String id = find(evci.opt(sp1.getSelectedItemPosition()), "id", 0);
                Object idv = id;
                try { idv = Long.parseLong(id); } catch (Exception e) { }
                o.put("evciId", idv);
                api("POST", "/KYK/IzinTalepKaydet", o.toString(), true, (cc, bb) -> {
                    if (!ok(cc)) return;
                    String m = find(parse(bb), "message", 0);
                    if (m != null) toast(m);
                    String sx = find(parse(bb), "success", 0);
                    if (!"false".equals(sx)) { dt[0] = dt[1] = null; izin(); }
                });
            } catch (Exception e) { toast(e.toString()); }
        }));
        add(btn("vazgeç", CARD, v -> izin()));
    }

    String iso(Calendar c) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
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
            t.setText(String.format("%02d.%02d.%d", d, m + 1, y));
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

    // ---------- adres ----------
    JSONArray iller;

    void adres() {
        clear("evci adresleri");
        api("GET", "/KYK/IzinGunSayisi", null, true, (c, b) -> {
            if (!ok(c) || tab != 1) return;
            JSONArray e = keyArr(parse(b), "evci", 0);
            if (e != null) evci = e;
            if (evci.length() == 0) {
                TextView t = tv("kayıtlı adres yok", 14, DIM, false);
                t.setPadding(dp(4), dp(10), 0, 0);
                add(t);
            }
            for (int i = 0; i < evci.length(); i++) {
                LinearLayout cd = card();
                StringBuilder sb = new StringBuilder();
                scalars(evci.opt(i), sb, 0);
                cd.addView(tv(sb.toString().trim(), 14, FG, false));
                add(cd);
            }
            adresForm();
        });
    }

    void adresForm() {
        api("GET", "/KYK/IlListesiGetir", null, true, (c, b) -> {
            if (!ok(c) || tab != 1) return;
            iller = arr(parse(b), 0);
            if (iller == null) return;
            List<String> L = new ArrayList<>();
            for (int i = 0; i < iller.length(); i++) {
                String s = find(iller.opt(i), "iL_AD", 0);
                L.add(s == null ? String.valueOf(i + 1) : s);
            }
            LinearLayout cd = card();
            cd.addView(tv("yeni adres", 12, DIM, false));
            final Spinner s = new Spinner(this);
            s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, L));
            cd.addView(s);
            final EditText e = edit("açık adres", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            cd.addView(e);
            cd.addView(btn("kaydet", FG, v -> {
                String a = e.getText().toString().trim();
                if (a.length() == 0) { toast("adres yaz"); return; }
                int p = s.getSelectedItemPosition();
                String id = null;
                for (String k : new String[]{"iL_ID", "ilId", "iL_KOD", "il_kod", "plaka", "id"}) { id = find(iller.opt(p), k, 0); if (id != null) break; }
                try {
                    JSONObject o = new JSONObject();
                    long idv = id == null ? p + 1 : Long.parseLong(id);
                    o.put("ilId", idv);
                    o.put("adresMetni", a);
                    api("POST", "/KYK/OgrenciAdresKaydet", o.toString(), true, (cc, bb) -> {
                        if (!ok(cc)) return;
                        String m = find(parse(bb), "message", 0);
                        toast(m == null ? "kaydedildi" : m);
                        adres();
                    });
                } catch (Exception ex2) { toast(ex2.toString()); }
            }));
            add(cd);
        });
    }

    // ---------- link sayfaları ----------
    static final String[][] BURS = {
        {"kredi / burs yattı mı?", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-ve-burs-sorgulama"},
        {"kredi borcu sorgulama", "https://www.turkiye.gov.tr/kyk-ogrenim-katki-kredisi-geri-odeme-sorgulama"},
        {"kredi / burs başvurusu", "https://www.turkiye.gov.tr/kyk-krediburs-basvurusu"},
        {"kredi / burs iptal", "https://www.turkiye.gov.tr/kyk-kredi-burs-iptal-basvurusu"},
        {"kredi / burs nakil", "https://www.turkiye.gov.tr/kyk-kredi-burs-nakil-basvurusu"},
        {"e-ödeme (ziraat)", "https://kyk.ziraatbank.com.tr/"},
        {"burs / kredi sss", "https://kygm.gsb.gov.tr/Sayfalar/3228/3200/kredi-burs-hizmetleri.aspx"},
    };
    static final String[][] DIGER = {
        {"etkinlik yoklama", "https://avmpanel.gsb.gov.tr/#/qr-kay%C4%B1tlar%C4%B1"},
        {"yurt başvurusu", "https://www.turkiye.gov.tr/gsb-yurt-basvurusu"},
        {"yurt başvuru sonucu", "https://www.turkiye.gov.tr/gsb-yurt-basvuru-sonucu-sorgulama"},
        {"yurt asansör takip", "https://biz.gsb.gov.tr/page/yurt/yurtAsansorTakip/"},
        {"yurt sss", "https://kygm.gsb.gov.tr/Sayfalar/2678/3200/sikca-sorulan-sorular-yurt.aspx"},
        {"komşum", "https://komsum.gsb.gov.tr/Security/Login"},
        {"genciz · gm online başvuru", "https://biz.gsb.gov.tr/Genciz/GmOnlineBasvuru/"},
        {"genciz · gm nakil talebi", "https://biz.gsb.gov.tr/Genciz/GmNakilTalebi/"},
        {"genciz · katıldığım etkinlikler", "https://biz.gsb.gov.tr/Genciz/GmKatildigimEtkinlikler/"},
        {"genciz · gençlik kampları", "https://e-genc.gsb.gov.tr/Kurum?kurumTipEnum=GenclikKampi"},
        {"sporcuyuz · his", "https://biz.gsb.gov.tr/Sporcuyuz/HISNedir/"},
        {"sporcuyuz · online his", "https://biz.gsb.gov.tr/Sporcuyuz/OnlineHIS/"},
        {"sporcuyuz · spor bilgi sistemi", "https://www.turkiye.gov.tr/gsb-spor-bilgi-sistemi"},
    };

    void links(String title, String[][] L) {
        clear(title);
        for (String[] l : L) add(btn(l[0], CARD, v -> showWeb(l[1], l[0])));
    }
}
