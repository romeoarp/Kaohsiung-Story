package id.kaohsiung.story;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;
import java.util.Set;

/**
 * 高雄物語 Kaohsiung Story — full-screen landscape game.
 * The game runs from assets/www through WebViewAssetLoader (a real https origin, so
 * localStorage saves work) and speaks through Android TTS (window.AndroidTTS).
 */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/assets/www/index.html";

    private WebView web;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        web = new WebView(this);
        web.setBackgroundColor(0xFF14213D);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentView(web);
        hideBars();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pushVoices();
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        web.addJavascriptInterface(new AppBridge(), "AndroidApp");

        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (!ttsReady) return;
            tts.setLanguage(Locale.TAIWAN);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) { done(id, true); }
                @Override public void onError(String id) { done(id, false); }
                @Override public void onStop(String id, boolean interrupted) { done(id, false); }
            });
            runOnUiThread(this::pushVoices);
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl(START);

        Updater.check(this, false);
    }

    /** Immersive full screen: status and navigation bars hidden, swipe from the edge to show them briefly. */
    @SuppressWarnings("deprecation")
    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onPause() {
        web.evaluateJavascript("window.__pause&&__pause()", null);
        if (ttsReady) tts.stop();
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.evaluateJavascript("window.__resume&&__resume()", null);
        hideBars();
        Updater.resumePendingInstall(this);
    }

    /** Back closes the dialog, phone, menu or word popup inside the game first; only then leaves. */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){try{return window.__back?__back():0}catch(e){return 0}})()",
                v -> { if ("0".equals(v)) MainActivity.super.onBackPressed(); });
    }

    @Override
    protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        web.destroy();
        super.onDestroy();
    }

    private void done(String id, boolean ok) {
        runOnUiThread(() -> web.evaluateJavascript(
                "window.__ttsDone&&__ttsDone(" + JSONObject.quote(id) + "," + ok + ")", null));
    }

    private String voicesJson() {
        JSONArray arr = new JSONArray();
        if (!ttsReady) return "[]";
        try {
            Set<Voice> vs = tts.getVoices();
            if (vs == null) return "[]";
            for (Voice v : vs) {
                Locale l = v.getLocale();
                if (!"zh".equals(l.getLanguage())) continue;
                String c = l.getCountry();
                if ("HK".equals(c) || "MO".equals(c)) continue; // Cantonese
                JSONObject o = new JSONObject();
                o.put("name", v.getName());
                o.put("lang", "zh-" + (c.isEmpty() ? "CN" : c));
                o.put("localService", !v.isNetworkConnectionRequired());
                arr.put(o);
            }
        } catch (Exception ignored) { }
        return arr.toString();
    }

    private void pushVoices() {
        web.evaluateJavascript("window.__ttsVoices&&__ttsVoices(" + voicesJson() + ")", null);
    }

    /** window.AndroidTTS — used by speak() in the game. */
    private class TtsBridge {
        @JavascriptInterface
        public String voices() { return voicesJson(); }

        @JavascriptInterface
        public void speak(String id, String text, String lang, float rate, float pitch, String voiceName) {
            if (!ttsReady) { done(id, false); return; }
            Voice chosen = null;
            if (voiceName != null && !voiceName.isEmpty() && tts.getVoices() != null) {
                for (Voice v : tts.getVoices()) if (v.getName().equals(voiceName)) { chosen = v; break; }
            }
            if (chosen != null) tts.setVoice(chosen);
            else tts.setLanguage(Locale.forLanguageTag(lang == null || lang.isEmpty() ? "zh-TW" : lang));
            tts.setSpeechRate(rate > 0 ? rate : 1f);
            tts.setPitch(pitch > 0 ? pitch : 1f);
            Bundle b = new Bundle();
            b.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, id);
            int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, b, id);
            if (r != TextToSpeech.SUCCESS) done(id, false);
        }

        @JavascriptInterface
        public void stop() { if (ttsReady) tts.stop(); }
    }

    /** window.AndroidApp — version and manual update check, shown in the game menu. */
    private class AppBridge {
        @JavascriptInterface
        public String version() { return BuildConfig.VERSION_NAME; }

        @JavascriptInterface
        public void checkUpdate() { runOnUiThread(() -> Updater.check(MainActivity.this, true)); }
    }
}
