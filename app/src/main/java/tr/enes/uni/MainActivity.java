package tr.enes.uni;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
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
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

public class MainActivity extends Activity {
    private static final String BYS = "https://bys.subu.edu.tr/";
    private static final String LMS = "https://student.lms.subu.edu.tr/";
    private static final int PICK = 7;
    private static final int ACCENT = 0xFF5B9BFF, MUTED = 0xFF7D879A;

    private WebView bys, lms;
    private ProgressBar progress;
    private int tab = 0;
    private ValueCallback<Uri[]> pending;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.main);

        View root = findViewById(R.id.root);
        View bar = findViewById(R.id.bar);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = in.getInsets(WindowInsets.Type.ime());
            v.setPadding(s.left, s.top, s.right, 0);
            bar.setPadding(0, 0, 0, s.bottom);
            bar.setVisibility(ime.bottom > 0 ? View.GONE : View.VISIBLE);
            findViewById(R.id.stage).setPadding(0, 0, 0, ime.bottom);
            return WindowInsets.CONSUMED;
        });

        progress = findViewById(R.id.progress);
        bys = findViewById(R.id.web_bys);
        lms = findViewById(R.id.web_lms);
        setup(bys);
        setup(lms);

        SharedPreferences p = getSharedPreferences("uni", MODE_PRIVATE);
        tab = p.getInt("tab", 0);
        bys.loadUrl(BYS);
        lms.loadUrl(LMS);

        findViewById(R.id.tab_bys).setOnClickListener(v -> show(0));
        findViewById(R.id.tab_lms).setOnClickListener(v -> show(1));
        findViewById(R.id.tab_bys).setOnLongClickListener(v -> { show(0); bys.loadUrl(BYS); return true; });
        findViewById(R.id.tab_lms).setOnLongClickListener(v -> { show(1); lms.loadUrl(LMS); return true; });
        show(tab);

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
    }

    private void back() {
        WebView w = cur();
        if (w.canGoBack()) w.goBack();
        else moveTaskToBack(true);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { back(); }

    private WebView cur() { return tab == 0 ? bys : lms; }

    private void show(int t) {
        tab = t;
        bys.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        lms.setVisibility(t == 1 ? View.VISIBLE : View.GONE);
        paint(R.id.icon_bys, R.id.label_bys, R.id.ind_bys, t == 0);
        paint(R.id.icon_lms, R.id.label_lms, R.id.ind_lms, t == 1);
        int pr = cur().getProgress();
        progress.setVisibility(pr < 100 ? View.VISIBLE : View.GONE);
        progress.setProgress(pr);
        getSharedPreferences("uni", MODE_PRIVATE).edit().putInt("tab", t).apply();
    }

    private void paint(int icon, int label, int ind, boolean on) {
        int c = on ? ACCENT : MUTED;
        ((ImageView) findViewById(icon)).setColorFilter(c);
        ((TextView) findViewById(label)).setTextColor(c);
        findViewById(ind).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
    }

    private void setup(WebView w) {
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
                if (v == cur()) progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                CookieManager.getInstance().flush();
                if (v == cur()) progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (!r.isForMainFrame()) return;
                String home = v == bys ? BYS : LMS;
                v.loadDataWithBaseURL(null,
                        "<html><head><meta name=viewport content='width=device-width,initial-scale=1'></head>"
                        + "<body style='margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;"
                        + "background:#0E1420;color:#C9D1E0;font-family:sans-serif;text-align:center'>"
                        + "<div style='font-size:17px;font-weight:600;color:#fff'>Bağlantı yok</div>"
                        + "<div style='font-size:14px;margin:8px 24px 22px;color:#7D879A'>Sayfa açılamadı. İnterneti kontrol et.</div>"
                        + "<a href='" + home + "' style='color:#5B9BFF;font-size:15px;text-decoration:none;font-weight:600'>Tekrar dene</a>"
                        + "</body></html>", "text/html", "utf-8", null);
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                if (v != cur()) return;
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
