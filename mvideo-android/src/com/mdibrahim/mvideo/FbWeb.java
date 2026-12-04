package com.mdibrahim.mvideo;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Loads a link in the real browser engine only to read the address it finally lands on, then
 * throws the WebView away and clears its cookies. Nothing is signed in, nothing is typed, nothing
 * is kept: Facebook's own redirect is the only thing we are after.
 */
class FbWeb {
    static String finalUrl(final Context ctx, final String url, final long waitMs) {
        final CountDownLatch done = new CountDownLatch(1);
        final String[] seen = new String[1];
        final WebView[] holder = new WebView[1];
        Handler ui = new Handler(Looper.getMainLooper());
        ui.post(() -> {
            try {
                WebView wv = new WebView(ctx);
                holder[0] = wv;
                wv.getSettings().setJavaScriptEnabled(true);
                wv.getSettings().setDomStorageEnabled(true);
                wv.getSettings().setUserAgentString(Net.UA_DESKTOP);
                wv.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageStarted(WebView v, String u, Bitmap f) {
                        note(u);
                    }

                    @Override
                    public void onPageFinished(WebView v, String u) {
                        note(u);
                    }

                    void note(String u) {
                        if (u == null || u.isEmpty()) return;
                        seen[0] = u;
                        if (u.matches(".*/(reel|videos)/\\d{6,}.*") || u.contains("video_id=")) done.countDown();
                    }
                });
                wv.loadUrl(url);
            } catch (Throwable t) {
                done.countDown();
            }
        });
        ui.postDelayed(done::countDown, waitMs);
        try {
            done.await(waitMs + 3000, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {}
        final String out = seen[0];
        ui.post(() -> {
            WebView wv = holder[0];
            if (wv != null) {
                try {
                    wv.stopLoading();
                    wv.destroy();
                } catch (Throwable ignored) {}
            }
            try {
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
            } catch (Throwable ignored) {}
        });
        return out;
    }
}
