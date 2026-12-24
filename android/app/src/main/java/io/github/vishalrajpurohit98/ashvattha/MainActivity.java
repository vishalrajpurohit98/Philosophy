package io.github.vishalrajpurohit98.ashvattha;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Shows the bundled page, and gives it what a WebView lacks: saving a file, choosing a file and a voice. */
public class MainActivity extends Activity {
    // A name Google reserves for bundled pages. It gives the page a secure origin with lasting storage.
    private static final String HOST = "appassets.androidplatform.net";
    private static final String HOME = "https://" + HOST + "/index.html";
    private static final int SAVE = 1, CHOOSE = 2;

    private WebView web;
    private FrameLayout root;
    private TextToSpeech voice;
    private volatile boolean voiceReady;
    private ValueCallback<Uri[]> chosen;
    private String pendingText;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) pendingText = state.getString("pending");
        root = new FrameLayout(this);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#FAF7FB")); // opaque, so the window is not painted twice
        root.addView(web);
        setContentView(root);
        // Keep the page clear of the status bar, the navigation bar and the keyboard.
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> result, FileChooserParams p) {
                if (chosen != null) chosen.onReceiveValue(null);
                chosen = result;
                Intent open = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try {
                    startActivityForResult(open, CHOOSE);
                } catch (ActivityNotFoundException e) {
                    chosen = null;
                    return false;
                }
                return true;
            }
        });
        voice = new TextToSpeech(getApplicationContext(), status -> voiceReady = status == TextToSpeech.SUCCESS);
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }

    private class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            if (!HOST.equals(r.getUrl().getHost())) return null;
            if ("/index.html".equals(r.getUrl().getPath())) {
                try {
                    return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
                } catch (IOException e) { /* answered as not found */ }
            }
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
        }

        // Only the bundled page opens here, because the page can reach the bridge below.
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) return false;
            if ("https".equals(u.getScheme()) && r.hasGesture()) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (ActivityNotFoundException e) { /* no browser installed */ }
            }
            return true;
        }
    }

    /** Called by the page as window.AndroidApp. */
    private class Bridge {
        @JavascriptInterface
        public void save(String name, String text) {
            runOnUiThread(() -> {
                pendingText = text;
                Intent make = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(make, SAVE);
                } catch (ActivityNotFoundException e) {
                    saved("error");
                }
            });
        }

        /** Returns false if the device has no voice for the language. */
        @JavascriptInterface
        public boolean speak(String text, String lang) {
            if (!voiceReady || voice.setLanguage(Locale.forLanguageTag(lang)) < TextToSpeech.LANG_AVAILABLE) return false;
            voice.setSpeechRate(0.7f);
            return voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "verse") == TextToSpeech.SUCCESS;
        }

        @JavascriptInterface
        public void hush() {
            if (voiceReady) voice.stop();
        }

        @JavascriptInterface
        public void theme(boolean dark) {
            runOnUiThread(() -> {
                root.setBackgroundColor(Color.parseColor(dark ? "#1D0F26" : "#FAF7FB"));
                web.setBackgroundColor(Color.parseColor(dark ? "#1D0F26" : "#FAF7FB"));
                View d = getWindow().getDecorView();
                int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                d.setSystemUiVisibility(dark ? d.getSystemUiVisibility() & ~light : d.getSystemUiVisibility() | light);
                if (Build.VERSION.SDK_INT < 35) {
                    getWindow().setStatusBarColor(Color.parseColor(dark ? "#1D0F26" : "#FAF7FB"));
                    getWindow().setNavigationBarColor(Color.parseColor(dark ? "#2D1A39" : "#FFFFFF"));
                }
            });
        }
    }

    private void saved(String result) {
        web.evaluateJavascript("window.androidSaved&&androidSaved('" + result + "')", null);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (request == CHOOSE && chosen != null) {
            chosen.onReceiveValue(uri == null ? null : new Uri[]{uri});
            chosen = null;
        }
        if (request == SAVE) {
            String text = pendingText;
            pendingText = null;
            if (uri == null || text == null) {
                saved("declined");
                return;
            }
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                saved("error");
                return;
            }
            saved("saved");
        }
    }

    /** Back closes an open card first, then returns to Today, then leaves the app. */
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        web.evaluateJavascript("!!(window.androidBack&&androidBack())", handled -> {
            if (!"true".equals(handled)) moveTaskToBack(true);
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
        // Very large backups do not fit in the saved state.
        if (pendingText != null && pendingText.length() < 200_000) out.putString("pending", pendingText);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (voiceReady) voice.stop();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        voice.shutdown();
        root.removeAllViews();
        web.destroy();
        super.onDestroy();
    }
}
