package com.emon.tvstream;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * TVWebStream – Better UI + Strong Adblocker
 *
 * Focus:
 * - Cleaner, more modern home screen
 * - Larger, nicer tiles with better focus states
 * - Strong adblocker kept
 * - Pure WebView (you add your own sites)
 */
public class MainActivity extends Activity {

    private static final String PREFS = "tvstream";
    private static final String KEY_LAST = "last";
    private static final String KEY_SITES = "sites";
    private static final String KEY_ADBLOCK = "adblock";

    // Stronger ad / tracker block list
    private static final String[] BLOCKED_HOSTS = {
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "googletagservices.com", "googletagmanager.com", "google-analytics.com",
            "adservice.google.com", "pagead2.googlesyndication.com",
            "tpc.googlesyndication.com", "googleads.g.doubleclick.net",
            "static.doubleclick.net", "ad.doubleclick.net",
            "adnxs.com", "adsrvr.org", "adform.net", "advertising.com",
            "adsafeprotected.com", "adsymptotic.com", "adtechus.com",
            "adcolony.com", "admob.com", "amazon-adsystem.com",
            "aax.amazon-adsystem.com", "c.amazon-adsystem.com",
            "popads.net", "popcash.net", "propellerads.com", "exoclick.com",
            "adsterra.com", "juicyads.com", "trafficjunky.net", "clickadu.com",
            "hilltopads.net", "adcash.com", "a-ads.com", "admaven.com",
            "ad-maven.com", "richads.com", "onclickads.net", "popmyads.com",
            "pushnative.com", "pushground.com", "monetag.com",
            "profitablecpmrate.com", "adskeeper.com",
            "taboola.com", "outbrain.com", "mgid.com", "revcontent.com",
            "criteo.com", "criteo.net", "rubiconproject.com", "pubmatic.com",
            "openx.net", "smartadserver.com", "casalemedia.com",
            "scorecardresearch.com", "quantserve.com", "hotjar.com",
            "histats.com", "statcounter.com", "mouseflow.com",
            "connect.facebook.net", "facebook.net",
            "moatads.com", "moatpixel.com", "2mdn.net",
            "imasdk.googleapis.com", "pubads.g.doubleclick.net",
            "securepubads.g.doubleclick.net", "tsyndicate.com",
            "trafficstars.com", "adthrive.com"
    };

    private static final String[] BLOCKED_PATH_KEYWORDS = {
            "/ads/", "/ad/", "/advert", "/banner", "/sponsor",
            "/popup", "/popunder", "/click", "/track", "/pixel",
            "/beacon", "/analytics", "/gtm.js", "ads.js", "ad.js"
    };

    private static final String UA_DESKTOP =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/130.0.0.0 Safari/537.36";

    // Tile colors (nice dark palette)
    private static final int[] TILE_COLORS = {
            0xFF1E3A8A, // blue
            0xFF7C2D12, // brown/red
            0xFF14532D, // green
            0xFF581C87, // purple
            0xFF831843, // pink
            0xFF134E4A, // teal
            0xFF3730A3, // indigo
            0xFF9A3412  // orange
    };

    private final Handler handler = new Handler(Looper.getMainLooper());

    private SharedPreferences prefs;
    private FrameLayout root;
    private WebView webView;
    private TextView menuButton;

    private boolean adBlock = true;

    private List<String[]> sites = new ArrayList<>();
    private FrameLayout homeView;
    private GridLayout homeGrid;
    private boolean homeShown = false;
    private float density = 1f;

    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        adBlock = prefs.getBoolean(KEY_ADBLOCK, true);
        density = getResources().getDisplayMetrics().density;

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0B0F);
        setContentView(root);

        webView = new WebView(this);
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setupWebView();

        // Floating menu button
        menuButton = new TextView(this);
        menuButton.setText("☰  Menu");
        menuButton.setTextColor(Color.WHITE);
        menuButton.setTextSize(15);
        menuButton.setTypeface(Typeface.DEFAULT_BOLD);
        menuButton.setPadding(dp(18), dp(10), dp(18), dp(10));
        GradientDrawable menuBg = new GradientDrawable();
        menuBg.setCornerRadius(dp(24));
        menuBg.setColor(0xCC111827);
        menuButton.setBackground(menuBg);
        menuButton.setOnClickListener(v -> showMenu());
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        mlp.setMargins(0, dp(20), dp(20), 0);
        root.addView(menuButton, mlp);

        buildHomeView();
        sites = loadSites();

        if (sites.isEmpty()) {
            promptForSite(-1, true);
        } else {
            // Always start on home so user can choose
            showHome();
        }
    }

    // ── WebView ─────────────────────────────────────────────────────────────

    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setLoadsImagesAutomatically(true);
        s.setRenderPriority(WebSettings.RenderPriority.HIGH);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setGeolocationEnabled(false);
        s.setUserAgentString(UA_DESKTOP);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setBackgroundColor(Color.BLACK);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!adBlock) return null;
                String url = request.getUrl().toString().toLowerCase();
                String host = request.getUrl().getHost();
                if (host == null) return null;
                host = host.toLowerCase();

                if (isBlockedHost(host)) return emptyResponse();
                for (String kw : BLOCKED_PATH_KEYWORDS) {
                    if (url.contains(kw)) return emptyResponse();
                }
                return null;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString().toLowerCase();
                return !(u.startsWith("http://") || u.startsWith("https://"));
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                super.doUpdateVisitedHistory(view, url, isReload);
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    prefs.edit().putString(KEY_LAST, url).apply();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                menuButton.setVisibility(View.GONE);
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView);
                customView = null;
                if (customCallback != null) customCallback.onCustomViewHidden();
                customCallback = null;
                menuButton.setVisibility(View.VISIBLE);
            }
        });
    }

    private WebResourceResponse emptyResponse() {
        return new WebResourceResponse("text/plain", "utf-8",
                new ByteArrayInputStream(new byte[0]));
    }

    private boolean isBlockedHost(String host) {
        for (String b : BLOCKED_HOSTS) {
            if (host.equals(b) || host.endsWith("." + b)) return true;
        }
        return false;
    }

    // ── Better Home Screen ──────────────────────────────────────────────────

    private void buildHomeView() {
        homeView = new FrameLayout(this);
        homeView.setBackgroundColor(0xFF0B0B0F);
        homeView.setVisibility(View.GONE);
        root.addView(homeView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(48), dp(40), dp(48), dp(60));

        // Header
        TextView title = new TextView(this);
        title.setText("TV Stream");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(6));
        container.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Choose a site  ·  Press MENU for options");
        subtitle.setTextColor(0xFF9CA3AF);
        subtitle.setTextSize(15);
        subtitle.setPadding(0, 0, 0, dp(36));
        container.addView(subtitle);

        // Grid of tiles
        homeGrid = new GridLayout(this);
        homeGrid.setColumnCount(4);
        homeGrid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        homeGrid.setUseDefaultMargins(false);
        container.addView(homeGrid);

        scroll.addView(container);
        homeView.addView(scroll);
    }

    private void showHome() {
        refreshHomeGrid();
        webView.setVisibility(View.GONE);
        homeView.setVisibility(View.VISIBLE);
        homeShown = true;
        menuButton.bringToFront();
    }

    private void hideHome() {
        homeView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        homeShown = false;
    }

    private void refreshHomeGrid() {
        homeGrid.removeAllViews();

        int columns = 4;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int horizontalPadding = dp(48) * 2;
        int gap = dp(20);
        int tileWidth = (screenWidth - horizontalPadding - (gap * (columns - 1))) / columns;
        int tileHeight = (int) (tileWidth * 0.62f); // nice wide tile ratio

        for (int i = 0; i < sites.size(); i++) {
            final int index = i;
            String[] site = sites.get(i);
            homeGrid.addView(createSiteTile(site[0], site[1], index, tileWidth, tileHeight, gap));
        }

        // "+ Add Site" tile
        homeGrid.addView(createAddTile(tileWidth, tileHeight, gap));
    }

    private View createSiteTile(String name, String url, int index, int width, int height, int gap) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);

        // Background
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(TILE_COLORS[index % TILE_COLORS.length]);
        tile.setBackground(bg);

        // Content
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));

        // Initial letter circle
        TextView letter = new TextView(this);
        String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        letter.setText(initial);
        letter.setTextColor(Color.WHITE);
        letter.setTextSize(28);
        letter.setTypeface(Typeface.DEFAULT_BOLD);
        letter.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        letter.setBackground(circle);
        LinearLayout.LayoutParams lpLetter = new LinearLayout.LayoutParams(dp(56), dp(56));
        lpLetter.bottomMargin = dp(12);
        letter.setLayoutParams(lpLetter);
        content.addView(letter);

        // Site name
        TextView title = new TextView(this);
        title.setText(name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        content.addView(title);

        tile.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Focus effect
        tile.setOnFocusChangeListener((v, hasFocus) -> {
            GradientDrawable d = (GradientDrawable) v.getBackground();
            if (hasFocus) {
                d.setStroke(dp(4), 0xFF60A5FA);          // bright blue border
                d.setColor(lightenColor(TILE_COLORS[index % TILE_COLORS.length]));
                v.setScaleX(1.06f);
                v.setScaleY(1.06f);
                v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120).start();
            } else {
                d.setStroke(0, Color.TRANSPARENT);
                d.setColor(TILE_COLORS[index % TILE_COLORS.length]);
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
        });

        tile.setOnClickListener(v -> {
            hideHome();
            webView.loadUrl(url);
        });

        // Long press to edit
        tile.setOnLongClickListener(v -> {
            promptForSite(index, false);
            return true;
        });

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = width;
        glp.height = height;
        glp.setMargins(0, 0, gap, gap);
        tile.setLayoutParams(glp);

        return tile;
    }

    private View createAddTile(int width, int height, int gap) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0xFF1F2937);
        bg.setStroke(dp(2), 0xFF374151);
        tile.setBackground(bg);

        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(0xFF9CA3AF);
        plus.setTextSize(42);
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView label = new TextView(this);
        label.setText("Add Site");
        label.setTextColor(0xFF9CA3AF);
        label.setTextSize(14);
        label.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        label.setPadding(0, 0, 0, dp(18));
        tile.addView(label, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tile.setOnFocusChangeListener((v, hasFocus) -> {
            GradientDrawable d = (GradientDrawable) v.getBackground();
            if (hasFocus) {
                d.setStroke(dp(4), 0xFF60A5FA);
                d.setColor(0xFF374151);
                v.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120).start();
            } else {
                d.setStroke(dp(2), 0xFF374151);
                d.setColor(0xFF1F2937);
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
        });

        tile.setOnClickListener(v -> promptForSite(-1, false));

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = width;
        glp.height = height;
        glp.setMargins(0, 0, gap, gap);
        tile.setLayoutParams(glp);

        return tile;
    }

    private int lightenColor(int color) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + 30);
        int g = Math.min(255, ((color >> 8) & 0xFF) + 30);
        int b = Math.min(255, (color & 0xFF) + 30);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ── Add / Edit Site ─────────────────────────────────────────────────────

    private void promptForSite(int editIndex, boolean firstRun) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(28), dp(12), dp(28), dp(8));

        final EditText nameInput = new EditText(this);
        nameInput.setHint("Site name");
        nameInput.setSingleLine(true);
        nameInput.setTextSize(16);
        layout.addView(nameInput);

        final EditText urlInput = new EditText(this);
        urlInput.setHint("https://example.com");
        urlInput.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setSingleLine(true);
        urlInput.setTextSize(16);
        layout.addView(urlInput);

        if (editIndex >= 0 && editIndex < sites.size()) {
            nameInput.setText(sites.get(editIndex)[0]);
            urlInput.setText(sites.get(editIndex)[1]);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(editIndex >= 0 ? "Edit Site" : "Add Site")
                .setView(layout)
                .setCancelable(!firstRun)
                .setPositiveButton("Save", (d, w) -> {
                    String name = nameInput.getText().toString().trim();
                    String url = urlInput.getText().toString().trim();
                    if (name.isEmpty() || url.isEmpty()) {
                        toast("Name and URL required");
                        if (firstRun) promptForSite(-1, true);
                        return;
                    }
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://" + url;
                    }
                    if (editIndex >= 0) {
                        sites.set(editIndex, new String[]{name, url});
                    } else {
                        sites.add(new String[]{name, url});
                    }
                    saveSites();
                    showHome();
                });

        if (editIndex >= 0) {
            builder.setNeutralButton("Delete", (d, w) -> {
                sites.remove(editIndex);
                saveSites();
                showHome();
            });
        }

        if (!firstRun) {
            builder.setNegativeButton("Cancel", null);
        }

        builder.show();
    }

    private List<String[]> loadSites() {
        List<String[]> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_SITES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new String[]{o.getString("name"), o.getString("url")});
            }
        } catch (Exception ignored) {}
        return list;
    }

    private void saveSites() {
        try {
            JSONArray arr = new JSONArray();
            for (String[] s : sites) {
                JSONObject o = new JSONObject();
                o.put("name", s[0]);
                o.put("url", s[1]);
                arr.put(o);
            }
            prefs.edit().putString(KEY_SITES, arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    // ── Menu ────────────────────────────────────────────────────────────────

    private void showMenu() {
        final String[] items = {
                "My Sites",
                "Add Site",
                "Reload Page",
                "Adblock: " + (adBlock ? "ON ✓" : "OFF"),
                "Clear Cache",
                "Exit"
        };

        new AlertDialog.Builder(this)
                .setTitle("Menu")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: showHome(); break;
                        case 1: promptForSite(-1, false); break;
                        case 2: webView.reload(); break;
                        case 3:
                            adBlock = !adBlock;
                            prefs.edit().putBoolean(KEY_ADBLOCK, adBlock).apply();
                            toast("Adblock " + (adBlock ? "ON" : "OFF"));
                            break;
                        case 4:
                            webView.clearCache(true);
                            webView.clearHistory();
                            toast("Cache cleared");
                            break;
                        case 5: finish(); break;
                    }
                })
                .show();
    }

    // ── Keys ────────────────────────────────────────────────────────────────

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                showMenu();
            }
            return true;
        }

        if (homeShown) return super.dispatchKeyEvent(e);

        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v){v.paused?v.play():v.pause();}})();",
                        null);
            }
            return true;
        }

        return super.dispatchKeyEvent(e);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) return;
        if (homeShown) {
            // On home → confirm exit
            new AlertDialog.Builder(this)
                    .setTitle("Exit app?")
                    .setPositiveButton("Yes", (d, w) -> finish())
                    .setNegativeButton("No", null)
                    .show();
            return;
        }
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            showHome();
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private int dp(int v) {
        return Math.round(v * density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
