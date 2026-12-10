package com.stradaos.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URLEncoder;
import java.util.ArrayList;

public final class PriusBrowserActivity extends Activity {
    private static final int MAX_TABS = 3, REQ_DOWNLOAD_PERMISSION = 31;
    private static final int BG = 0xFF1B1D21,
            PANEL = 0xE9343539,
            PANEL2 = 0xEA414247,
            LINE = Color.rgb(47, 58, 71),
            WHITE = Color.rgb(239, 243, 247),
            MUTED = Color.rgb(151, 163, 177),
            AMBER = CarTheme.MERIDIAN_ACCENT;
    private static final String HOME = "", PREF = "prius_browser", BOOKMARKS = "bookmarks";
    private int backgroundColor;
    private LinearLayout root, tabStrip, webHost;
    private EditText address;
    private TextView pageTitle;
    private ProgressBar progress;
    private final ArrayList<BrowserTab> tabs = new ArrayList<>();
    private BrowserTab active;
    private int nextId = 1;
    private String pendingDownload;
    private boolean desktopMode = false;

    private static final class BrowserTab {
        final int id;
        String url = HOME, title = "New tab";
        Bundle state;
        WebView view;

        BrowserTab(int n) {
            id = n;
        }
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        backgroundColor = CarTheme.background(this, false);
        getWindow().setStatusBarColor(backgroundColor);
        getWindow().setNavigationBarColor(backgroundColor);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        setImmersive();
        buildUi();
        try {
            newTab();
        } catch (RuntimeException e) {
            toast("Android WebView is unavailable");
            finish();
        }
    }

    private void setImmersive() {
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) setImmersive();
    }

    private ImageView iconAction(int resource, int color) {
        ImageView i = new ImageView(this);
        i.setImageResource(resource);
        i.setColorFilter(color);
        i.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        i.setPadding(dp(7), dp(7), dp(7), dp(7));
        i.setBackground(bg(PANEL2, 10, LINE));
        i.setFocusable(true);
        return i;
    }

    private int dp(float x) {
        return (int) (x * getResources().getDisplayMetrics().density + .5f);
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private android.graphics.drawable.Drawable bg(int color, int radius, int stroke) {
        GradientDrawable surface = new GradientDrawable();
        int tinted = color == BG ? backgroundColor : CarTheme.mix(backgroundColor, color, 0.32f);
        surface.setColor(color == AMBER ? color : (color & 0xFF000000) | (tinted & 0xFFFFFF));
        surface.setCornerRadius(dp(radius));
        if (stroke == AMBER) surface.setStroke(dp(1), stroke);
        return CarTheme.withGrain(surface, dp(radius));
    }

    private LinearLayout row() {
        LinearLayout x = new LinearLayout(this);
        x.setOrientation(LinearLayout.HORIZONTAL);
        x.setGravity(Gravity.CENTER_VERTICAL);
        return x;
    }

    private LinearLayout col() {
        LinearLayout x = new LinearLayout(this);
        x.setOrientation(LinearLayout.VERTICAL);
        return x;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private TextView action(String value, int size, int color) {
        TextView t = text(value, size, color, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(bg(PANEL2, 10, LINE));
        t.setFocusable(true);
        return t;
    }

    private void buildUi() {
        root = col();
        root.setBackground(bg(BG, 0, 0));
        root.setPadding(dp(12), dp(8), dp(12), dp(7));
        setContentView(root);
        LinearLayout bar = row();
        root.addView(bar, lp(-1, 43));
        ImageView launcherHome = iconAction(R.drawable.prius_ic_home, AMBER);
        bar.addView(launcherHome, lp(34, 36));
        launcherHome.setContentDescription("Launcher home");
        launcherHome.setOnClickListener(v -> goLauncherHome());
        TextView brand = text("PRIUS", 16, WHITE, true);
        brand.setLetterSpacing(.12f);
        LinearLayout.LayoutParams brandLp = lp(56, -1);
        brandLp.leftMargin = dp(5);
        bar.addView(brand, brandLp);
        TextView sub = text("BROWSER", 9, AMBER, true);
        sub.setLetterSpacing(.14f);
        bar.addView(sub, lp(54, -1));
        ImageView back = iconAction(R.drawable.prius_ic_back, WHITE);
        LinearLayout.LayoutParams bp = lp(34, 36);
        bp.leftMargin = dp(7);
        bar.addView(back, bp);
        back.setOnClickListener(v -> goBack());
        ImageView forward = iconAction(R.drawable.prius_ic_forward, WHITE);
        LinearLayout.LayoutParams fp = lp(34, 36);
        fp.leftMargin = dp(4);
        bar.addView(forward, fp);
        forward.setOnClickListener(
                v -> {
                    if (active != null && active.view != null && active.view.canGoForward())
                        active.view.goForward();
                });
        ImageView reload = iconAction(R.drawable.prius_ic_refresh, WHITE);
        LinearLayout.LayoutParams rp = lp(34, 36);
        rp.leftMargin = dp(4);
        bar.addView(reload, rp);
        reload.setOnClickListener(v -> reloadPage());
        ImageView home = iconAction(R.drawable.prius_ic_home, WHITE);
        LinearLayout.LayoutParams hp = lp(34, 36);
        hp.leftMargin = dp(4);
        bar.addView(home, hp);
        home.setOnClickListener(v -> loadHome());
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextSize(13);
        address.setTextColor(WHITE);
        address.setHintTextColor(MUTED);
        address.setHint("Search or enter website");
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(12), 0, dp(8), 0);
        address.setBackground(bg(PANEL, 10, LINE));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(0, dp(36), 1);
        ap.leftMargin = dp(7);
        bar.addView(address, ap);
        address.setOnEditorActionListener(
                (v, id, event) -> {
                    if (id == EditorInfo.IME_ACTION_GO
                            || id == EditorInfo.IME_ACTION_DONE
                            || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                        navigate(address.getText().toString());
                        return true;
                    }
                    return false;
                });
        TextView go = action("GO", 11, AMBER);
        LinearLayout.LayoutParams gp = lp(40, 36);
        gp.leftMargin = dp(4);
        bar.addView(go, gp);
        go.setOnClickListener(v -> navigate(address.getText().toString()));
        ImageView bookmark = iconAction(R.drawable.prius_ic_bookmark, AMBER);
        LinearLayout.LayoutParams sp = lp(34, 36);
        sp.leftMargin = dp(4);
        bar.addView(bookmark, sp);
        bookmark.setOnClickListener(v -> bookmarkCurrent());
        ImageView newtab = iconAction(R.drawable.prius_ic_add, AMBER);
        LinearLayout.LayoutParams ntp = lp(36, 36);
        ntp.leftMargin = dp(4);
        bar.addView(newtab, ntp);
        newtab.setOnClickListener(v -> newTab());
        ImageView menu = iconAction(R.drawable.prius_ic_more, WHITE);
        LinearLayout.LayoutParams mp = lp(32, 36);
        mp.leftMargin = dp(4);
        bar.addView(menu, mp);
        menu.setOnClickListener(v -> showMenu());
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams tvp = lp(-1, 36);
        tvp.topMargin = dp(6);
        root.addView(hsv, tvp);
        tabStrip = row();
        tabStrip.setPadding(dp(1), 0, dp(2), 0);
        hsv.addView(tabStrip);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(AMBER));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(BG));
        root.addView(progress, lp(-1, 2));
        webHost = col();
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, 0, 1);
        wlp.topMargin = dp(3);
        root.addView(webHost, wlp);
        pageTitle = text("Ready for the road", 10, MUTED, false);
        pageTitle.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(pageTitle, lp(-1, 20));
    }

    private void newTab() {
        if (tabs.size() >= MAX_TABS) {
            toast("Up to 3 tabs keeps browsing light");
            return;
        }
        BrowserTab t = new BrowserTab(nextId++);
        tabs.add(t);
        activate(t);
    }

    private void activate(BrowserTab next) {
        if (active != null && active != next && active.view != null) {
            active.view.onPause();
            active.view.setVisibility(View.GONE);
        }
        active = next;
        ensureView(next);
        renderTabs();
        address.setText(next.url.isEmpty() ? "" : next.url);
        pageTitle.setText(next.title);
    }

    private void ensureView(BrowserTab tab) {
        if (tab.view != null) {
            tab.view.setVisibility(View.VISIBLE);
            tab.view.onResume();
            tab.view.bringToFront();
            return;
        }
        WebView w = new WebView(this);
        tab.view = w;
        w.setBackgroundColor(BG);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        if (Build.VERSION.SDK_INT >= 26) {
            s.setSafeBrowsingEnabled(true);
        }
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false);
        if (desktopMode)
            s.setUserAgentString(
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko)"
                            + " Chrome/120.0.0.0 Safari/537.36");
        else s.setUserAgentString(null);
        w.setWebViewClient(
                new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                        return route(view, req.getUrl().toString());
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, String url) {
                        return route(view, url);
                    }

                    @Override
                    public void onPageStarted(
                            WebView view, String url, android.graphics.Bitmap icon) {
                        view.setBackgroundColor(
                                url != null && url.startsWith("https://prius.local/")
                                        ? Color.TRANSPARENT
                                        : Color.WHITE);
                        if (tab == active) {
                            progress.setVisibility(View.VISIBLE);
                            progress.setProgress(8);
                            if (url != null
                                    && url.startsWith("http")
                                    && !url.contains("prius.local")) {
                                tab.url = url;
                                address.setText(url);
                            }
                        }
                    }

                    @Override
                    public void onPageFinished(WebView view, String url) {
                        tab.url = url == null ? tab.url : url;
                        if (tab == active) {
                            progress.setVisibility(View.GONE);
                            if (url != null
                                    && url.startsWith("http")
                                    && !url.contains("prius.local")) {
                                address.setText(url);
                            }
                        }
                    }

                    @Override
                    public void onReceivedError(
                            WebView view, WebResourceRequest request, WebResourceError error) {
                        if (request.isForMainFrame() && tab == active) {
                            progress.setVisibility(View.GONE);
                            pageTitle.setText("Page unavailable · check connection");
                        }
                    }

                    @Override
                    public boolean onRenderProcessGone(
                            WebView view, android.webkit.RenderProcessGoneDetail detail) {
                        webHost.removeView(view);
                        tab.view = null;
                        if (tab == active) {
                            pageTitle.setText("Page closed to free memory · reload to continue");
                        }
                        view.destroy();
                        return true;
                    }
                });
        w.setWebChromeClient(
                new WebChromeClient() {
                    @Override
                    public void onProgressChanged(WebView view, int p) {
                        if (tab == active) {
                            progress.setProgress(p);
                            progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                        }
                    }

                    @Override
                    public void onReceivedTitle(WebView view, String title) {
                        if (title != null && !title.trim().isEmpty()) {
                            tab.title =
                                    (title.equalsIgnoreCase("about:blank")
                                            ? "Start page"
                                            : title.trim());
                            if (tab == active) {
                                pageTitle.setText(tab.title);
                                renderTabs();
                            }
                        }
                    }
                });
        w.setDownloadListener(
                (url, ua, contentDisposition, mime, size) ->
                        startDownload(url, ua, contentDisposition, mime));
        webHost.addView(w, new LinearLayout.LayoutParams(-1, -1));
        loadHomeIn(w);
        w.onResume();
    }

    private boolean route(WebView view, String raw) {
        if (raw == null) return true;
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            return false;
        }
        if (raw.startsWith("about:") || raw.startsWith("data:")) return false;
        try {
            Uri u = Uri.parse(raw);
            String scheme = u.getScheme();
            if ("mailto".equals(scheme) || "tel".equals(scheme) || "geo".equals(scheme)) {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
                return true;
            }
        } catch (Exception ignored) {
        }
        return true;
    }

    private void loadHomeIn(WebView w) {
        w.setBackgroundColor(Color.TRANSPARENT);
        String html =
                "<!doctype html><html><head><title>Prius Browser</title><meta name='viewport'"
                    + " content='width=device-width,"
                    + " initial-scale=1'><style>*{box-sizing:border-box}body{margin:0;background:transparent;color:#eff3f7;font-family:Arial,sans-serif;min-height:100vh;display:flex;align-items:center;justify-content:center}.wrap{width:min(760px,92vw);padding:30px"
                    + " 24px}.tag{color:#ffbd79;font-size:12px;letter-spacing:3px;font-weight:bold}.title{font-size:32px;font-weight:700;margin:12px"
                    + " 0 8px}.desc{color:#97a3b1;font-size:15px;margin-bottom:28px}.grid{display:grid;grid-template-columns:repeat(3,1fr);gap:12px}.card{display:block;text-decoration:none;color:#eff3f7;background:#343539;border-radius:16px;padding:18px"
                    + " 16px}.icon{height:25px;color:#ffbd79}.icon"
                    + " svg{width:24px;height:24px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}.name{font-weight:bold;margin-top:12px}.hint{font-size:12px;color:#97a3b1;margin-top:5px}@media(max-width:560px){.grid{grid-template-columns:1fr}.title{font-size:25px}}</style></head><body><div"
                    + " class='wrap'><div class='tag'>PRIUS BROWSER</div><div class='title'>Ready"
                    + " for the road.</div><div class='desc'>Lightweight browsing, built for your"
                    + " head unit.</div><div class='grid'><a class='card'"
                    + " href='https://duckduckgo.com'><div class='icon'><svg viewBox='0 0 24 24'"
                    + " aria-hidden='true'><circle cx='10.8' cy='10.8' r='6.4'/><path d='m16 16 5"
                    + " 5'/></svg></div><div class='name'>DuckDuckGo</div><div class='hint'>Search"
                    + " privately</div></a><a class='card' href='https://wikipedia.org'><div"
                    + " class='icon'><svg viewBox='0 0 24 24' aria-hidden='true'><circle cx='12'"
                    + " cy='12' r='9'/><path d='M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0"
                    + " 18'/></svg></div><div class='name'>Wikipedia</div><div class='hint'>Browse"
                    + " knowledge</div></a><a class='card' href='https://openstreetmap.org'><div"
                    + " class='icon'><svg viewBox='0 0 24 24' aria-hidden='true'><path d='m12 2 9"
                    + " 5v10l-9 5-9-5V7zM3 7l9 5 9-5M12 12v10'/></svg></div><div"
                    + " class='name'>OpenStreetMap</div><div class='hint'>Open"
                    + " maps</div></a></div></div></body></html>";
        w.loadDataWithBaseURL("https://prius.local/", html, "text/html", "UTF-8", null);
    }

    private void navigate(String input) {
        if (active != null && active.view == null) ensureView(active);
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) return;
        hideKeyboard();
        String url;
        if (q.matches("(?i)^https?://.*")) url = q;
        else if (q.matches("(?i)^[a-z0-9.-]+\\.[a-z]{2,}(:[0-9]+)?(/.*)?$")) url = "https://" + q;
        else if (q.startsWith("localhost") || q.matches("^[0-9.]+(:[0-9]+)?(/.*)?$"))
            url = "http://" + q;
        else
            try {
                url = "https://duckduckgo.com/?q=" + URLEncoder.encode(q, "UTF-8");
            } catch (Exception e) {
                url = "https://duckduckgo.com";
            }
        if (active == null) return;
        active.url = url;
        active.title = q;
        address.setText(url);
        active.view.loadUrl(url);
        renderTabs();
    }

    private void loadHome() {
        if (active == null) return;
        if (active.view == null) ensureView(active);
        active.url = HOME;
        active.title = "New tab";
        address.setText("");
        loadHomeIn(active.view);
        pageTitle.setText("Ready for the road");
        renderTabs();
    }

    private void goLauncherHome() {
        finish();
    }

    private void reloadPage() {
        if (active != null && active.view == null) {
            ensureView(active);
            return;
        }
        if (active != null && active.view != null) {
            if (active.url.isEmpty()) loadHome();
            else active.view.reload();
        }
    }

    private void goBack() {
        if (active != null && active.view != null && active.view.canGoBack()) active.view.goBack();
        else if (tabs.size() > 1) closeTab(active);
        else loadHome();
    }

    private void renderTabs() {
        if (tabStrip == null) return;
        tabStrip.removeAllViews();
        for (BrowserTab t : tabs) {
            LinearLayout chip = row();
            chip.setPadding(dp(9), 0, dp(4), 0);
            chip.setBackground(bg(t == active ? PANEL2 : PANEL, 9, t == active ? AMBER : LINE));
            LinearLayout.LayoutParams cp = lp(150, 30);
            cp.rightMargin = dp(5);
            tabStrip.addView(chip, cp);
            TextView name =
                    text(truncate(t.title, 17), 11, t == active ? WHITE : MUTED, t == active);
            chip.addView(name, new LinearLayout.LayoutParams(0, -1, 1));
            ImageView close = new ImageView(this);
            close.setImageResource(R.drawable.prius_ic_close);
            close.setColorFilter(MUTED);
            close.setPadding(dp(5), dp(5), dp(5), dp(5));
            chip.addView(close, lp(24, 24));
            chip.setOnClickListener(
                    v -> {
                        if (active != t) activate(t);
                    });
            close.setOnClickListener(v -> closeTab(t));
        }
    }

    private void closeTab(BrowserTab t) {
        if (tabs.size() == 1) {
            loadHome();
            return;
        }
        int idx = tabs.indexOf(t);
        tabs.remove(t);
        if (t.view != null) {
            webHost.removeView(t.view);
            t.view.stopLoading();
            t.view.destroy();
            t.view = null;
        }
        if (t == active) {
            BrowserTab pick = tabs.get(Math.min(idx, tabs.size() - 1));
            active = null;
            activate(pick);
        } else renderTabs();
    }

    private String truncate(String s, int n) {
        if (s == null || s.trim().isEmpty()) return "New tab";
        s = s.trim();
        return s.length() > n ? s.substring(0, n - 1) + "…" : s;
    }

    private void bookmarkCurrent() {
        if (active == null || active.url.isEmpty() || !active.url.startsWith("http")) {
            toast("Open a website to bookmark it");
            return;
        }
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString(BOOKMARKS, "[]"));
            boolean exists = false;
            for (int i = 0; i < a.length(); i++)
                if (a.getJSONObject(i).optString("url").equals(active.url)) exists = true;
            if (!exists) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("title", active.title);
                o.put("url", active.url);
                a.put(o);
                prefs().edit().putString(BOOKMARKS, a.toString()).apply();
            }
            toast("Bookmark saved");
        } catch (Exception e) {
            toast("Could not save bookmark");
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREF, MODE_PRIVATE);
    }

    private void showBookmarks() {
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs().getString(BOOKMARKS, "[]"));
            if (a.length() == 0) {
                toast("No bookmarks yet");
                return;
            }
            String[] labels = new String[a.length()];
            for (int i = 0; i < a.length(); i++)
                labels[i] =
                        a.getJSONObject(i).optString("title", a.getJSONObject(i).optString("url"));
            new AlertDialog.Builder(this)
                    .setTitle("Bookmarks")
                    .setItems(
                            labels,
                            (d, n) -> {
                                String url = a.optJSONObject(n).optString("url");
                                if (active != null) {
                                    active.url = url;
                                    active.view.loadUrl(url);
                                }
                            })
                    .setNeutralButton(
                            "Clear all", (d, w) -> prefs().edit().remove(BOOKMARKS).apply())
                    .setNegativeButton("Close", null)
                    .show();
        } catch (Exception e) {
            toast("Could not open bookmarks");
        }
    }

    private void showMenu() {
        String[] items = {
            "Bookmarks",
            "New tab",
            "Desktop site: " + (desktopMode ? "On" : "Off"),
            "Clear browsing data",
            "Downloads"
        };
        new AlertDialog.Builder(this)
                .setItems(
                        items,
                        (d, n) -> {
                            if (n == 0) showBookmarks();
                            if (n == 1) newTab();
                            if (n == 2) toggleDesktop();
                            if (n == 3) confirmClear();
                            if (n == 4) openDownloads();
                        })
                .show();
    }

    private void toggleDesktop() {
        desktopMode = !desktopMode;
        for (BrowserTab t : tabs)
            if (t.view != null) {
                WebSettings s = t.view.getSettings();
                if (desktopMode)
                    s.setUserAgentString(
                            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko)"
                                    + " Chrome/120.0.0.0 Safari/537.36");
                else s.setUserAgentString(null);
                t.view.reload();
            }
        toast(desktopMode ? "Desktop mode on" : "Desktop mode off");
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Clear browsing data?")
                .setMessage("This clears history, cookies, cached pages and site storage.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Clear",
                        (d, w) -> {
                            CookieManager.getInstance().removeAllCookies(null);
                            CookieManager.getInstance().flush();
                            WebStorage.getInstance().deleteAllData();
                            for (BrowserTab t : tabs) if (t.view != null) t.view.clearCache(true);
                            toast("Browsing data cleared");
                        })
                .show();
    }

    private void startDownload(String url, String ua, String disposition, String mime) {
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
            pendingDownload = url;
            requestPermissions(
                    new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQ_DOWNLOAD_PERMISSION);
            return;
        }
        enqueueDownload(url, ua, disposition, mime);
    }

    private void enqueueDownload(String url, String ua, String disposition, String mime) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            r.addRequestHeader("User-Agent", ua);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            r.setTitle(fileName(url));
            r.setDescription("Downloading with Prius Browser");
            r.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName(url));
            ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
            toast("Download started");
        } catch (Exception e) {
            toast("Could not start download");
        }
    }

    private String fileName(String url) {
        try {
            String p = Uri.parse(url).getLastPathSegment();
            return p == null || p.isEmpty() ? "download" : p;
        } catch (Exception e) {
            return "download";
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req == REQ_DOWNLOAD_PERMISSION
                && grants.length > 0
                && grants[0] == PackageManager.PERMISSION_GRANTED
                && pendingDownload != null) {
            enqueueDownload(pendingDownload, "", "", "application/octet-stream");
            pendingDownload = null;
        } else if (req == REQ_DOWNLOAD_PERMISSION) {
            pendingDownload = null;
            toast("Storage permission is needed for downloads");
        }
    }

    private void openDownloads() {
        startActivity(
                new Intent(this, PriusFilesActivity.class)
                        .putExtra(PriusFilesActivity.EXTRA_DOWNLOADS, true));
    }

    private void hideKeyboard() {
        try {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(address.getWindowToken(), 0);
            address.clearFocus();
        } catch (Exception ignored) {
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (tabs.size() > 1 || (active != null && active.view != null && active.view.canGoBack())) {
            goBack();
        } else {
            finish();
        }
    }

    @Override
    protected void onPause() {
        if (active != null && active.view != null) active.view.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (active != null && active.view != null) active.view.onResume();
    }

    @Override
    protected void onDestroy() {
        for (BrowserTab t : tabs)
            if (t.view != null) {
                t.view.stopLoading();
                t.view.destroy();
                t.view = null;
            }
        tabs.clear();
        super.onDestroy();
    }
}
