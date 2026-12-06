package com.emon.tvstream;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * TVWebStream – Final updated version
 *
 * - Loading progress bar at the top
 * - Stronger ad / tracker blocking
 * - Better pop-up window blocking
 * - Original tile navigation (uses assets/tile.js)
 * - My Sites home screen
 * - Remote Menu support
 */
public class MainActivity extends Activity {

    private static final String PREFS = "tvstream";
    private static final String KEY_LAST = "last";
    private static final String KEY_SITES = "sites";
    private static final String KEY_ADBLOCK = "adblock";
    private static final String KEY_NAV = "nav";

    private static final String[] BLOCKED_HOSTS = {
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "googletagservices.com", "googletagmanager.com", "google-analytics.com",
            "adservice.google.com", "pagead2.googlesyndication.com",
            "tpc.googlesyndication.com", "googleads.g.doubleclick.net",
            "static.doubleclick.net", "ad.doubleclick.net",
            "pagead2.googleadservices.com", "partner.googleadservices.com",
            "adnxs.com", "adsrvr.org", "adform.net", "advertising.com",
            "adsafeprotected.com", "adsymptotic.com", "adtechus.com",
            "adcolony.com", "admob.com", "amazon-adsystem.com",
            "aax.amazon-adsystem.com", "c.amazon-adsystem.com",
            "popads.net", "popcash.net", "propellerads.com", "exoclick.com",
            "adsterra.com", "juicyads.com", "trafficjunky.net", "clickadu.com",
            "hilltopads.net", "adcash.com", "a-ads.com", "admaven.com",
            "ad-maven.com", "richads.com", "onclickads.net", "popmyads.com",
            "pushnative.com", "pushground.com", "pushengage.com",
            "monetag.com", "profitablecpmrate.com", "adskeeper.com",
            "propellerclick.com", "bidvertiser.com", "adk2x.com",
            "clickaine.com", "trafficfactory.biz", "adtng.com",
            "popunder.net", "tsyndicate.com", "trafficstars.com",
            "adthrive.com", "exosrv.com", "realsrv.com",
            "taboola.com", "outbrain.com", "mgid.com", "revcontent.com",
            "criteo.com", "criteo.net", "rubiconproject.com", "pubmatic.com",
            "openx.net", "smartadserver.com", "casalemedia.com",
            "scorecardresearch.com", "quantserve.com", "hotjar.com",
            "histats.com", "statcounter.com", "mouseflow.com",
            "connect.facebook.net", "facebook.net",
            "moatads.com", "moatpixel.com", "2mdn.net",
            "imasdk.googleapis.com", "pubads.g.doubleclick.net",
            "securepubads.g.doubleclick.net"
    };

    private static final String[] BLOCKED_PATH_KEYWORDS = {
            "/ads/", "/ad/", "/advert", "/banner", "/sponsor",
            "/popup", "/popunder", "/click", "/track", "/pixel",
            "/beacon", "/analytics", "/gtm.js", "ads.js", "ad.js",
            "pop.js", "popunder", "onclick"
    };

    private static final String UA_DESKTOP =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/130.0.0.0 Safari/537.36";

    private static final int[] TILE_COLORS = {
            0xFF1E3A8A, 0xFF7C2D12, 0xFF14532D, 0xFF581C87,
            0xFF831843, 0xFF134E4A, 0xFF3730A3, 0xFF9A3412
    };

    private final Handler handler = new Handler(Looper.getMainLooper());

    private SharedPreferences prefs;
    private FrameLayout root;
    private WebView webView;
    private ProgressBar progressBar;
    private TextView menuButton;
    private CursorView cursorView;

    private boolean adBlock = true;
    private int navMode = 0;
    private boolean tileBusy = false;
    private String tileJs = "";
    private float cx, cy;
    private float density = 1f;

    private List<String[]> sites = new ArrayList<>();
    private int currentSiteIndex = -1;
    private FrameLayout homeView;
    private GridLayout homeGrid;
    private boolean homeShown = false;

    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private WebChromeClient chromeClient;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        adBlock = prefs.getBoolean(KEY_ADBLOCK, true);
        navMode = prefs.getInt(KEY_NAV, 0);
        density = getResources().getDisplayMetrics().density;
        cx = getResources().getDisplayMetrics().widthPixels / 2f;
        cy = getResources().getDisplayMetrics().heightPixels / 2f;

        loadTileJs();

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0B0F);
        setContentView(root);

        webView = new WebView(this);
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setupWebView();

        // Loading progress bar
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(5), Gravity.TOP);
        root.addView(progressBar, pp);

        menuButton = new TextView(this);
        menuButton.setText("Menu");
        menuButton.setTextColor(Color.WHITE);
        menuButton.setTextSize(15);
        menuButton.setTypeface(Typeface.DEFAULT_BOLD);
        menuButton.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable menuBg = new GradientDrawable();
        menuBg.setCornerRadius(dp(22));
        menuBg.setColor(0xCC111827);
        menuButton.setBackground(menuBg);
        menuButton.setOnClickListener(v -> showMenu());
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        mlp.setMargins(0, dp(16), dp(16), 0);
        root.addView(menuButton, mlp);

        cursorView = new CursorView(this);
        root.addView(cursorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refreshCursorVisibility();

        buildHomeView();
        sites = loadSites();

        if (sites.isEmpty()) {
            promptForSite(-1, true);
        } else {
            String last = prefs.getString(KEY_LAST, null);
            if (last != null) {
                currentSiteIndex = indexForUrl(last);
                webView.loadUrl(last);
            } else {
                currentSiteIndex = 0;
                webView.loadUrl(sites.get(0)[1]);
            }
        }
    }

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

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.setBackgroundColor(Color.BLACK);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);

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
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                progressBar.setProgress(0);
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                injectPopupBlocker();
                if (!tileJs.isEmpty() && navMode == 0) {
                    webView.evaluateJavascript(tileJs, null);
                }
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                super.doUpdateVisitedHistory(view, url, isReload);
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    prefs.edit().putString(KEY_LAST, url).apply();
                }
            }
        });

        chromeClient = new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                } else {
                    progressBar.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                                          boolean isUserGesture, android.os.Message resultMsg) {
                return false; // block pop-ups
            }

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
                progressBar.setVisibility(View.GONE);
                refreshCursorVisibility();
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView);
                customView = null;
                if (customCallback != null) customCallback.onCustomViewHidden();
                customCallback = null;
                menuButton.setVisibility(View.VISIBLE);
                refreshCursorVisibility();
            }
        };
        webView.setWebChromeClient(chromeClient);
    }

    private void injectPopupBlocker() {
        String js = "(function(){try{window.open=function(){return null;};window.showModalDialog=function(){return null;};}catch(e){}})();";
        webView.evaluateJavascript(js, null);
    }

    private WebResourceResponse emptyResponse() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }

    private boolean isBlockedHost(String host) {
        for (String b : BLOCKED_HOSTS) {
            if (host.equals(b) || host.endsWith("." + b)) return true;
        }
        return false;
    }

    private void loadTileJs() {
        try (InputStream in = getAssets().open("tile.js")) {
            tileJs = readAll(in);
        } catch (IOException ex) {
            tileJs = "";
        }
    }

    private String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        return bos.toString("UTF-8");
    }

    private void runTile(final String call, final ValueCallback<String> cb) {
        final String guarded = "(window.__tvNav ? " + call + " : 'noinit')";
        webView.evaluateJavascript(guarded, value -> {
            if (value != null && value.contains("noinit") && !tileJs.isEmpty()) {
                webView.evaluateJavascript(tileJs, x -> webView.evaluateJavascript(guarded, cb));
            } else {
                if (cb != null) cb.onReceiveValue(value);
            }
        });
    }

    private void tileMove(int keyCode) {
        if (tileBusy) return;
        String dir;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: dir = "up"; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dir = "down"; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: dir = "left"; break;
            default: dir = "right"; break;
        }
        tileBusy = true;
        handler.postDelayed(() -> tileBusy = false, 1200);
        runTile("window.__tvNav('" + dir + "'," + root.getWidth() + ")", v -> tileBusy = false);
    }

    private void tileSelect() {
        runTile("window.__tvSel(" + root.getWidth() + ")", value -> {
            if (value == null) return;
            String t = value.trim().replace("\"", "");
            if (t.equals("null")) {
                if (customView != null) {
                    togglePlay();
                    return;
                }
                runTile("window.__tvNav('start'," + root.getWidth() + ")", v -> {});
                return;
            }
            if (!t.startsWith("[")) return;
            try {
                String[] p = t.substring(1, t.length() - 1).split(",");
                tapAt(Float.parseFloat(p[0].trim()), Float.parseFloat(p[1].trim()));
            } catch (Exception ignored) {}
        });
    }

    private void refreshCursorVisibility() {
        if (cursorView == null) return;
        cursorView.setVisibility(navMode == 1 ? View.VISIBLE : View.GONE);
        cursorView.invalidate();
    }

    private void moveCursor(int keyCode, int repeat) {
        float step = (14 + Math.min(repeat, 30) * 5) * density;
        int scrollStep = (int) (step * 2);
        float edge = 64 * density;
        int w = root.getWidth();
        int h = root.getHeight();
        if (w == 0 || h == 0) return;
        float dx = 0, dy = 0;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: dy = -step; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = step; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -step; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = step; break;
        }
        float nx = cx + dx, ny = cy + dy;
        cx = Math.max(0, Math.min(w - 1, nx));
        cy = Math.max(0, Math.min(h - 1, ny));
        cursorView.invalidate();
        if (dy < 0 && ny < edge) scrollPage(0, -scrollStep);
        else if (dy > 0 && ny > h - edge) scrollPage(0, scrollStep);
        else if (dx < 0 && nx < edge) scrollPage(-scrollStep, 0);
        else if (dx > 0 && nx > w - edge) scrollPage(scrollStep, 0);
    }

    private void scrollPage(int dxPx, int dyPx) {
        String js = "(function(x,y,dx,dy,nw){var r=nw/window.innerWidth;dx=dx/r;dy=dy/r;"
                + "function can(el){var cs=getComputedStyle(el);"
                + "if(dy>0&&/(auto|scroll)/.test(cs.overflowY)&&el.scrollTop+el.clientHeight<el.scrollHeight-1)return true;"
                + "if(dy<0&&/(auto|scroll)/.test(cs.overflowY)&&el.scrollTop>0)return true;"
                + "if(dx>0&&/(auto|scroll)/.test(cs.overflowX)&&el.scrollLeft+el.clientWidth<el.scrollWidth-1)return true;"
                + "if(dx<0&&/(auto|scroll)/.test(cs.overflowX)&&el.scrollLeft>0)return true;return false;}"
                + "var el=document.elementFromPoint(x/r,y/r);"
                + "while(el&&el!==document.documentElement){if(can(el)){el.scrollBy(dx,dy);return;}el=el.parentElement;}"
                + "window.scrollBy(dx,dy);})(" + (int) cx + "," + (int) cy + "," + dxPx + "," + dyPx + "," + root.getWidth() + ");";
        webView.evaluateJavascript(js, null);
    }

    private void clickAtCursor() { tapAt(cx, cy); }

    private void tapAt(final float x, final float y) {
        final View target = root;
        final long downTime = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        target.dispatchTouchEvent(down);
        down.recycle();
        handler.postDelayed(() -> {
            long upTime = SystemClock.uptimeMillis();
            MotionEvent up = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, x, y, 0);
            up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            target.dispatchTouchEvent(up);
            up.recycle();
        }, 30);
    }

    private void togglePlay() {
        webView.evaluateJavascript(
                "(function(){var v=document.querySelector('video');if(v){v.paused?v.play():v.pause();}})();", null);
    }

    private void buildHomeView() {
        homeView = new FrameLayout(this);
        homeView.setBackgroundColor(0xFF0B0B0F);
        homeView.setVisibility(View.GONE);
        root.addView(homeView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(48), dp(40), dp(48), dp(60));

        TextView title = new TextView(this);
        title.setText("TV Stream");
        title.setTextColor(Color.WHITE);
        title.setTextSize(32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        container.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Choose a site  ·  Press MENU for options");
        sub.setTextColor(0xFF9CA3AF);
        sub.setTextSize(15);
        sub.setPadding(0, dp(6), 0, dp(32));
        container.addView(sub);

        homeGrid = new GridLayout(this);
        homeGrid.setColumnCount(4);
        container.addView(homeGrid);
        scroll.addView(container);
        homeView.addView(scroll);
    }

    private void showHome() {
        refreshHomeGrid();
        webView.setVisibility(View.GONE);
        homeView.setVisibility(View.VISIBLE);
        homeShown = true;
        progressBar.setVisibility(View.GONE);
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
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int pad = dp(48) * 2;
        int gap = dp(18);
        int tileW = (screenW - pad - gap * (columns - 1)) / columns;
        int tileH = (int) (tileW * 0.60f);
        for (int i = 0; i < sites.size(); i++) {
            homeGrid.addView(createSiteTile(sites.get(i)[0], sites.get(i)[1], i, tileW, tileH, gap));
        }
        homeGrid.addView(createAddTile(tileW, tileH, gap));
    }

    private View createSiteTile(String name, String url, int index, int w, int h, int gap) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(TILE_COLORS[index % TILE_COLORS.length]);
        tile.setBackground(bg);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView letter = new TextView(this);
        letter.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
        letter.setTextColor(Color.WHITE);
        letter.setTextSize(26);
        letter.setTypeface(Typeface.DEFAULT_BOLD);
        letter.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        letter.setBackground(circle);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
        lp.bottomMargin = dp(10);
        letter.setLayoutParams(lp);
        content.addView(letter);

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        content.addView(title);
        tile.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tile.setOnFocusChangeListener((v, focused) -> {
            GradientDrawable d = (GradientDrawable) v.getBackground();
            if (focused) {
                d.setStroke(dp(4), 0xFF60A5FA);
                v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(100).start();
            } else {
                d.setStroke(0, Color.TRANSPARENT);
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
        });
        tile.setOnClickListener(v -> {
            currentSiteIndex = index;
            hideHome();
            webView.loadUrl(url);
        });
        tile.setOnLongClickListener(v -> {
            promptForSite(index, false);
            return true;
        });
        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = w;
        glp.height = h;
        glp.setMargins(0, 0, gap, gap);
        tile.setLayoutParams(glp);
        return tile;
    }

    private View createAddTile(int w, int h, int gap) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(0xFF1F2937);
        bg.setStroke(dp(2), 0xFF374151);
        tile.setBackground(bg);
        TextView plus = new TextView(this);
        plus.setText("+  Add Site");
        plus.setTextColor(0xFF9CA3AF);
        plus.setTextSize(16);
        plus.setGravity(Gravity.CENTER);
        tile.addView(plus, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tile.setOnFocusChangeListener((v, focused) -> {
            GradientDrawable d = (GradientDrawable) v.getBackground();
            if (focused) {
                d.setStroke(dp(4), 0xFF60A5FA);
                v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(100).start();
            } else {
                d.setStroke(dp(2), 0xFF374151);
                v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
            }
        });
        tile.setOnClickListener(v -> promptForSite(-1, false));
        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = w;
        glp.height = h;
        glp.setMargins(0, 0, gap, gap);
        tile.setLayoutParams(glp);
        return tile;
    }

    private void promptForSite(int editIndex, boolean firstRun) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(28), dp(12), dp(28), dp(8));
        final EditText nameInput = new EditText(this);
        nameInput.setHint("Site name");
        nameInput.setSingleLine(true);
        layout.addView(nameInput);
        final EditText urlInput = new EditText(this);
        urlInput.setHint("https://example.com");
        urlInput.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setSingleLine(true);
        layout.addView(urlInput);
        if (editIndex >= 0 && editIndex < sites.size()) {
            nameInput.setText(sites.get(editIndex)[0]);
            urlInput.setText(sites.get(editIndex)[1]);
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this)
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
                    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url;
                    if (editIndex >= 0) sites.set(editIndex, new String[]{name, url});
                    else sites.add(new String[]{name, url});
                    saveSites();
                    if (firstRun) {
                        currentSiteIndex = 0;
                        webView.loadUrl(url);
                    } else showHome();
                });
        if (editIndex >= 0) {
            b.setNeutralButton("Delete", (d, w) -> {
                sites.remove(editIndex);
                saveSites();
                showHome();
            });
        }
        if (!firstRun) b.setNegativeButton("Cancel", null);
        b.show();
    }

    private int indexForUrl(String url) {
        for (int i = 0; i < sites.size(); i++) {
            if (sites.get(i)[1].equals(url)) return i;
        }
        return -1;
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

    private String navName(int v) {
        if (v == 1) return "Cursor";
        if (v == 2) return "Off";
        return "Tile";
    }

    private void showMenu() {
        String[] items = {
                "My Sites",
                "Add Site",
                "Reload Page",
                "Remote mode: " + navName(navMode) + " (tap to switch)",
                "Adblock: " + (adBlock ? "ON" : "OFF") + " (tap to toggle)",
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
                            navMode = (navMode + 1) % 3;
                            prefs.edit().putInt(KEY_NAV, navMode).apply();
                            refreshCursorVisibility();
                            toast("Remote mode: " + navName(navMode));
                            break;
                        case 4:
                            adBlock = !adBlock;
                            prefs.edit().putBoolean(KEY_ADBLOCK, adBlock).apply();
                            toast("Adblock " + (adBlock ? "ON" : "OFF"));
                            break;
                        case 5:
                            webView.clearCache(true);
                            webView.clearHistory();
                            toast("Cache cleared");
                            break;
                        case 6: finish(); break;
                    }
                }).show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (code == KeyEvent.KEYCODE_MENU) {
            if (down && e.getRepeatCount() == 0) showMenu();
            return true;
        }
        if (homeShown) return super.dispatchKeyEvent(e);
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || code == KeyEvent.KEYCODE_MEDIA_PLAY
                || code == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (down && e.getRepeatCount() == 0) togglePlay();
            return true;
        }
        boolean isSelect = code == KeyEvent.KEYCODE_DPAD_CENTER
                || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER
                || code == KeyEvent.KEYCODE_BUTTON_A;
        boolean isDpad = code == KeyEvent.KEYCODE_DPAD_UP
                || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_LEFT
                || code == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (navMode == 0) {
            if (isDpad) { if (down) tileMove(code); return true; }
            if (isSelect) { if (down && e.getRepeatCount() == 0) tileSelect(); return true; }
        } else if (navMode == 1) {
            if (isDpad) { if (down) moveCursor(code, e.getRepeatCount()); return true; }
            if (isSelect) { if (down && e.getRepeatCount() == 0) clickAtCursor(); return true; }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            if (chromeClient != null) chromeClient.onHideCustomView();
            return;
        }
        if (homeShown) {
            new AlertDialog.Builder(this)
                    .setTitle("Exit app?")
                    .setPositiveButton("Yes", (d, w) -> finish())
                    .setNegativeButton("No", null)
                    .show();
            return;
        }
        if (webView.canGoBack()) webView.goBack();
        else showHome();
    }

    private class CursorView extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        CursorView(Context c) {
            super(c);
            setFocusable(false);
            setClickable(false);
            fill.setColor(Color.WHITE);
            fill.setStyle(Paint.Style.FILL);
            ring.setColor(Color.BLACK);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(3 * density);
        }
        @Override
        protected void onDraw(Canvas canvas) {
            float r = 10 * density;
            canvas.drawCircle(cx, cy, r, fill);
            canvas.drawCircle(cx, cy, r, ring);
        }
    }

    private int dp(int v) { return Math.round(v * density); }
    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }
}
