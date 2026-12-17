package tr.enes.uni;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

public class MainActivity extends Activity {
    private static final String[] URLS = {
            "https://bys.subu.edu.tr/",
            "https://student.lms.subu.edu.tr/",
            "https://rehber.subu.edu.tr/",
            "https://unikart.subu.edu.tr/authentication/login",
    };
    private static final String[] NAMES = {"BYS", "LMS", "Rehber", "Kart"};
    private static final int[] ICONS = {R.drawable.ic_bys, R.drawable.ic_lms, R.drawable.ic_rehber, R.drawable.ic_kart};
    private static final int PICK = 7;
    private static final int ACCENT = 0xFF5B9BFF, MUTED = 0xFF7D879A;

    private final WebView[] webs = new WebView[URLS.length];
    private final ImageView[] icons = new ImageView[URLS.length];
    private final TextView[] labels = new TextView[URLS.length];
    private final View[] inds = new View[URLS.length];
    private FrameLayout stage;
    private ProgressBar progress;
    private int tab = 0;
    private ValueCallback<Uri[]> pending;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.main);

        View root = findViewById(R.id.root);
        View barwrap = findViewById(R.id.barwrap);
        stage = findViewById(R.id.stage);
        progress = findViewById(R.id.progress);

        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = in.getInsets(WindowInsets.Type.ime());
            v.setPadding(s.left, s.top, s.right, 0);
            barwrap.setPadding(0, 0, 0, s.bottom);
            stage.setPadding(0, 0, 0, ime.bottom);
            return WindowInsets.CONSUMED;
        });

        // Klavye açıkken sekme çubuğunu gizle (pencere yeniden boyutlansa da boyutlanmasa da çalışır).
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            Rect r = new Rect();
            root.getWindowVisibleDisplayFrame(r);
            int h = root.getRootView().getHeight();
            boolean kb = h - r.bottom > h * 0.18f;
            int vis = kb ? View.GONE : View.VISIBLE;
            if (barwrap.getVisibility() != vis) barwrap.setVisibility(vis);
        });

        LinearLayout bar = findViewById(R.id.bar);
        for (int i = 0; i < URLS.length; i++) bar.addView(makeTab(i));

        tab = Math.min(getSharedPreferences("uni", MODE_PRIVATE).getInt("tab", 0), URLS.length - 1);
        // BYS ve LMS hemen yüklenir, diğerleri ilk açılışta.
        web(0);
        web(1);
        show(tab);

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private View makeTab(int i) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        t.setBackgroundResource(tv.resourceId);

        View ind = new View(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(3));
        ilp.bottomMargin = dp(7);
        ind.setLayoutParams(ilp);
        ind.setBackgroundColor(ACCENT);

        ImageView ic = new ImageView(this);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        ic.setImageResource(ICONS[i]);

        TextView lb = new TextView(this);
        lb.setText(NAMES[i]);
        lb.setTextSize(12);
        lb.setTypeface(lb.getTypeface(), android.graphics.Typeface.BOLD);
        lb.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = dp(3);
        lb.setLayoutParams(llp);

        t.addView(ind);
        t.addView(ic);
        t.addView(lb);
        icons[i] = ic;
        labels[i] = lb;
        inds[i] = ind;
        t.setOnClickListener(v -> show(i));
        t.setOnLongClickListener(v -> { show(i); web(i).loadUrl(URLS[i]); return true; });
        return t;
    }

    private WebView web(int i) {
        if (webs[i] == null) {
            WebView w = new WebView(this);
            w.setVisibility(View.GONE);
            stage.addView(w, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            setup(w, i);
            webs[i] = w;
            w.loadUrl(URLS[i]);
        }
        return webs[i];
    }

    private void back() {
        WebView w = web(tab);
        if (w.canGoBack()) w.goBack();
        else moveTaskToBack(true);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { back(); }

    private void show(int t) {
        tab = t;
        web(t);
        for (int i = 0; i < URLS.length; i++) {
            boolean on = i == t;
            if (webs[i] != null) webs[i].setVisibility(on ? View.VISIBLE : View.GONE);
            int c = on ? ACCENT : MUTED;
            icons[i].setColorFilter(c);
            labels[i].setTextColor(c);
            inds[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
        int pr = webs[t].getProgress();
        progress.setVisibility(pr < 100 ? View.VISIBLE : View.GONE);
        progress.setProgress(pr);
        getSharedPreferences("uni", MODE_PRIVATE).edit().putInt("tab", t).apply();
    }

    private void setup(WebView w, int idx) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));
        w.setBackgroundColor(0xFFFFFFFF);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, true);

        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String sc = u.getScheme();
                if ("http".equals(sc) || "https".equals(sc)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException ignored) {}
                return true;
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap f) {
                if (v == webs[tab]) progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                CookieManager.getInstance().flush();
                if (v == webs[tab]) progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (!r.isForMainFrame()) return;
                v.loadDataWithBaseURL(null,
                        "<html><head><meta name=viewport content='width=device-width,initial-scale=1'></head>"
                        + "<body style='margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;"
                        + "background:#0E1420;color:#C9D1E0;font-family:sans-serif;text-align:center'>"
                        + "<div style='font-size:17px;font-weight:600;color:#fff'>Bağlantı yok</div>"
                        + "<div style='font-size:14px;margin:8px 24px 22px;color:#7D879A'>Sayfa açılamadı. İnterneti kontrol et.</div>"
                        + "<a href='" + URLS[idx] + "' style='color:#5B9BFF;font-size:15px;text-decoration:none;font-weight:600'>Tekrar dene</a>"
                        + "</body></html>", "text/html", "utf-8", null);
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                if (v != webs[tab]) return;
                progress.setProgress(p);
                progress.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams fp) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                try {
                    Intent i = fp.createIntent();
                    if (fp.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE)
                        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    startActivityForResult(i, PICK);
                } catch (ActivityNotFoundException e) {
                    pending = null;
                    return false;
                }
                return true;
            }
        });

        w.setDownloadListener((url, ua, cd, mime, len) -> {
            try {
                String name = URLUtil.guessFileName(url, cd, mime);
                DownloadManager.Request rq = new DownloadManager.Request(Uri.parse(url));
                rq.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
                rq.addRequestHeader("User-Agent", ua);
                rq.setMimeType(mime);
                rq.setTitle(name);
                rq.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                rq.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(rq);
                Toast.makeText(this, "İndiriliyor: " + name, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
            }
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || pending == null) return;
        Uri[] out = null;
        if (res == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                int n = data.getClipData().getItemCount();
                out = new Uri[n];
                for (int i = 0; i < n; i++) out[i] = data.getClipData().getItemAt(i).getUri();
            } else if (data.getData() != null) {
                out = new Uri[]{data.getData()};
            }
        }
        pending.onReceiveValue(out);
        pending = null;
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }
}
