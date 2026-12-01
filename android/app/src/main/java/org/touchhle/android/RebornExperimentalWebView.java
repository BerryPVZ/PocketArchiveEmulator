/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Parts of this file are derived from SDL 2's Android project template, which
 * has a different license. Please see vendor/SDL/LICENSE.txt for details.
 */
package org.touchhle.android;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.json.JSONException;
import org.json.JSONObject;

/** Pinned Reborn-Experimental WebView bridge; isolated from the legacy JNI ABI. */
final class RebornExperimentalWebView {
    private static final String TAG = "RebornExperimental";
    private static final java.util.HashMap<Integer, android.webkit.WebView> webOverlays =
            new java.util.HashMap<Integer, android.webkit.WebView>();
    private static final ConcurrentHashMap<Integer, Integer> webOverlayLoadIds =
            new ConcurrentHashMap<Integer, Integer>();
    private static final ConcurrentHashMap<Integer, java.util.concurrent.atomic.AtomicInteger>
            webOverlayPageIds = new ConcurrentHashMap<Integer, java.util.concurrent.atomic.AtomicInteger>();
    private static final ConcurrentLinkedQueue<String> webOverlayEvents =
            new ConcurrentLinkedQueue<String>();
    private static int nextWebOverlayId = 1;

    // Open a URL in the system browser (or the app that owns the scheme,
    // e.g. a mailto: handler). Called from Rust via JNI (see
    // src/android_web_view.rs) when the emulated app opens a URL link
    // (UIApplication openURL: / OpenAL-style URL launching).
    public static int openExternalUrl(final String url) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null || url == null || url.isEmpty()) {
            return -1;
        }
        try {
            android.content.Intent i = new android.content.Intent(
                    android.content.Intent.ACTION_VIEW);
            i.setData(android.net.Uri.parse(url));
            // For content:// URIs from our DocumentsProvider the receiving
            // file manager needs read/write permission granted explicitly.
            if (url != null && url.startsWith("content://")) {
                i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                // Try to give a MIME type so the system can find a handler.
                // DocumentsProvider directories use vnd.android.document/directory.
                // Using setDataAndType instead of setData alone helps the
                // chooser on some OEMs.
                try {
                    i.setDataAndType(android.net.Uri.parse(url), "vnd.android.document/directory");
                    i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (Throwable ignore) {
                    i.setData(android.net.Uri.parse(url));
                }
            }
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Throwable t) {
            Log.e(TAG, "openExternalUrl failed for " + url, t);
            return -1;
        }
        return 0;
    }

    // Open a content:// URI from our DocumentsProvider in the system file
    // manager. This is used for the "File manager" button on Android.
    // Unlike openExternalUrl it always grants URI permissions and uses a
    // chooser so the user can pick a file manager if there are multiple.
    public static int openContentUri(final String uriStr) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null || uriStr == null || uriStr.isEmpty()) {
            return -1;
        }
        // ACTION_VIEW with a directory MIME type is not consistently handled
        // by Android file managers (many devices have no matching activity).
        // Use the Storage Access Framework's tree picker instead; it is backed
        // by DocumentsProvider and works even when no third-party file manager
        // is installed. EXTRA_INITIAL_URI asks Android 8+ to start in the
        // touchHLE apps directory.
        try {
            final android.net.Uri uri = android.net.Uri.parse(uriStr);
            final android.content.Intent intent = new android.content.Intent(
                    android.content.Intent.ACTION_OPEN_DOCUMENT_TREE);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, uri);
            }
            // ACTION_OPEN_DOCUMENT_TREE is an activity-for-result contract.
            // Start it on the UI thread and use startActivityForResult rather
            // than a fire-and-forget startActivity; some Android versions do
            // not present the picker reliably without the result contract.
            act.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        act.startActivityForResult(intent, 42);
                    } catch (Throwable t) {
                        Log.e(TAG, "Couldn't launch apps folder picker for " + uri, t);
                    }
                }
            });
            return 0;
        } catch (Throwable t) {
            Log.e(TAG, "openContentUri tree picker setup failed for " + uriStr, t);
            return -1;
        }
    }

    // Create a blank overlay WebView. x/y/w/h are in window pixels; w or h <= 0
    // means "match the window" on that axis. Returns the overlay id (always > 0).
    public static int showWebOverlay(final int x, final int y, final int w, final int h,
                                     final boolean networkAccess) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) return -1;
        final int id = nextWebOverlayId++;
        act.runOnUiThread(new Runnable() {
            public void run() {
                createWebOverlay(id, x, y, w, h, networkAccess);
            }
        });
        return id;
    }

    private static void createWebOverlay(int id, int x, int y, int w, int h,
                                         boolean networkAccess) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) return;
        try {
            android.webkit.WebView wv = new android.webkit.WebView(act);
            webOverlayLoadIds.put(id, 0);
            webOverlayPageIds.put(id, new java.util.concurrent.atomic.AtomicInteger(0));
            android.webkit.WebSettings ws = wv.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setLoadWithOverviewMode(true);
            ws.setUseWideViewPort(true);
            ws.setBuiltInZoomControls(true);
            ws.setDisplayZoomControls(false);
            ws.setSupportZoom(true);
            ws.setMediaPlaybackRequiresUserGesture(false);
            ws.setBlockNetworkLoads(!networkAccess);
            wv.setWebChromeClient(new android.webkit.WebChromeClient());
            wv.setWebViewClient(new android.webkit.WebViewClient() {
                @Override
                public void onPageStarted(android.webkit.WebView view, String url,
                                          android.graphics.Bitmap favicon) {
                    int loadId = currentWebOverlayLoadId(id);
                    int pageId = currentWebOverlayPageId(id);
                    Log.i(TAG, "WebView page started overlay=" + id + " load=" + loadId
                            + " page=" + pageId + " url=" + url);
                    queueWebViewEvent(id, loadId, pageId, "started", url, 0, "");
                }

                @Override
                public void onPageFinished(android.webkit.WebView view, String url) {
                    int loadId = currentWebOverlayLoadId(id);
                    int pageId = currentWebOverlayPageId(id);
                    Log.i(TAG, "WebView page finished overlay=" + id + " load=" + loadId
                            + " page=" + pageId + " url=" + url);
                    queueWebViewEvent(id, loadId, pageId, "finished", url, 0, "");
                }

                @Override
                public boolean shouldOverrideUrlLoading(
                        android.webkit.WebView view,
                        android.webkit.WebResourceRequest request) {
                    if (request.isForMainFrame()) advanceWebOverlayPageId(id);
                    return false;
                }

                @SuppressWarnings("deprecation")
                @Override
                public boolean shouldOverrideUrlLoading(android.webkit.WebView view, String url) {
                    advanceWebOverlayPageId(id);
                    return false;
                }

                @Override
                public void onReceivedHttpError(android.webkit.WebView view,
                                                android.webkit.WebResourceRequest request,
                                                android.webkit.WebResourceResponse response) {
                    Log.w(TAG, "WebView HTTP response overlay=" + id + " load="
                            + currentWebOverlayLoadId(id) + " status=" + response.getStatusCode()
                            + " url=" + request.getUrl());
                }

                @SuppressWarnings("deprecation")
                @Override
                public void onReceivedError(android.webkit.WebView view, int errorCode,
                                            String description, String failingUrl) {
                    boolean mainFrame = failingUrl != null && failingUrl.equals(view.getUrl());
                    int loadId = currentWebOverlayLoadId(id);
                    int pageId = currentWebOverlayPageId(id);
                    reportWebViewError(id, loadId, pageId, failingUrl, errorCode,
                            description, mainFrame);
                }

                @Override
                public void onReceivedSslError(android.webkit.WebView view,
                                               android.webkit.SslErrorHandler handler,
                                               android.net.http.SslError error) {
                    String url = error.getUrl();
                    String description = "TLS certificate error: " + error.getPrimaryError();
                    reportWebViewError(id, currentWebOverlayLoadId(id),
                            currentWebOverlayPageId(id), url, error.getPrimaryError(),
                            description, url != null && url.equals(view.getUrl()));
                    handler.cancel();
                }

                @Override
                public android.webkit.WebResourceResponse shouldInterceptRequest(
                        android.webkit.WebView view,
                        android.webkit.WebResourceRequest request) {
                    android.net.Uri uri = request.getUrl();
                    String scheme = uri.getScheme();
                    if (!networkAccess && scheme != null
                            && ("http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme))) {
                        String url = uri.toString();
                        String description = "Network access is disabled for this app";
                        int loadId = currentWebOverlayLoadId(id);
                        Log.w(TAG, "WebView blocked network request overlay=" + id + " load="
                                + loadId + " url=" + url);
                        if (request.isForMainFrame()) {
                            queueWebViewEvent(id, loadId, currentWebOverlayPageId(id),
                                    "error", url, android.webkit.WebViewClient.ERROR_UNKNOWN,
                                    description);
                        }
                        return new android.webkit.WebResourceResponse(
                                "text/plain", "utf-8", 403, "Forbidden",
                                Collections.<String, String>emptyMap(),
                                new java.io.ByteArrayInputStream(new byte[0]));
                    }
                    return super.shouldInterceptRequest(view, request);
                }
            });
            // Transparent background so the emulated app shows through before
            // the page paints.
            wv.setBackgroundColor(android.graphics.Color.TRANSPARENT);

            android.view.ViewGroup content =
                    (android.view.ViewGroup) act.findViewById(android.R.id.content);
            int width = w > 0 ? w : android.view.ViewGroup.LayoutParams.MATCH_PARENT;
            int height = h > 0 ? h : android.view.ViewGroup.LayoutParams.MATCH_PARENT;
            android.widget.FrameLayout.LayoutParams lp =
                    new android.widget.FrameLayout.LayoutParams(width, height);
            content.addView(wv, lp);
            wv.setTranslationX(x);
            wv.setTranslationY(y);
            content.bringChildToFront(wv);

            webOverlays.put(id, wv);
        } catch (Throwable t) {
            Log.e(TAG, "createWebOverlay failed", t);
        }
    }

    // Navigate an existing overlay to a new URL.
    public static void navigateWebOverlay(final int id, final String url, final int loadId) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) {
            reportMissingWebOverlay(id, loadId, url);
            return;
        }
        act.runOnUiThread(new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.get(id);
                if (wv == null) {
                    reportMissingWebOverlay(id, loadId, url);
                    return;
                }
                beginWebOverlayLoad(id, loadId);
                wv.loadUrl(url);
            }
        });
    }

    // Load raw data (e.g. loadHTMLString:) into an existing overlay.
    public static void loadDataWebOverlay(final int id, final String data,
                                          final String mime, final String baseUrl,
                                          final int loadId) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) {
            reportMissingWebOverlay(id, loadId, baseUrl);
            return;
        }
        act.runOnUiThread(new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.get(id);
                if (wv == null) {
                    reportMissingWebOverlay(id, loadId, baseUrl);
                    return;
                }
                beginWebOverlayLoad(id, loadId);
                wv.loadDataWithBaseURL(
                        baseUrl != null && !baseUrl.isEmpty() ? baseUrl : null, data,
                        mime != null ? mime : "text/html", "utf-8", null);
            }
        });
    }

    // Move/resize an existing overlay (window pixels).
    public static void setWebOverlayBounds(final int id, final int x, final int y,
                                           final int w, final int h) {
        withWebOverlay(id, new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.get(id);
                android.view.ViewGroup.LayoutParams lp0 = wv.getLayoutParams();
                int width = w > 0 ? w : lp0.width;
                int height = h > 0 ? h : lp0.height;
                android.widget.FrameLayout.LayoutParams lp;
                if (lp0 instanceof android.widget.FrameLayout.LayoutParams) {
                    lp = (android.widget.FrameLayout.LayoutParams) lp0;
                    lp.width = width;
                    lp.height = height;
                } else {
                    lp = new android.widget.FrameLayout.LayoutParams(width, height);
                    wv.setLayoutParams(lp);
                }
                wv.setTranslationX(x);
                wv.setTranslationY(y);
                wv.requestLayout();
            }
        });
    }

    // Remove and destroy an overlay.
    public static void hideWebOverlay(final int id) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) return;
        act.runOnUiThread(new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.remove(id);
                webOverlayLoadIds.remove(id);
                webOverlayPageIds.remove(id);
                if (wv == null) return;
                try {
                    android.view.ViewGroup parent = (android.view.ViewGroup) wv.getParent();
                    if (parent != null) parent.removeView(wv);
                    wv.stopLoading();
                    wv.destroy();
                } catch (Throwable t) {
                    Log.e(TAG, "hideWebOverlay failed", t);
                }
            }
        });
    }

    public static void goBackWebOverlay(final int id, final int loadId) {
        withWebOverlay(id, new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.get(id);
                webOverlayLoadIds.put(id, loadId);
                if (wv.canGoBack()) {
                    advanceWebOverlayPageId(id);
                    wv.goBack();
                }
            }
        });
    }

    public static void goForwardWebOverlay(final int id, final int loadId) {
        withWebOverlay(id, new Runnable() {
            public void run() {
                android.webkit.WebView wv = webOverlays.get(id);
                webOverlayLoadIds.put(id, loadId);
                if (wv.canGoForward()) {
                    advanceWebOverlayPageId(id);
                    wv.goForward();
                }
            }
        });
    }

    public static String pollWebViewEvent() {
        String event = webOverlayEvents.poll();
        return event != null ? event : "";
    }

    private static int currentWebOverlayLoadId(int id) {
        Integer loadId = webOverlayLoadIds.get(id);
        return loadId != null ? loadId : 0;
    }

    private static java.util.concurrent.atomic.AtomicInteger currentWebOverlayPageIds(int id) {
        return webOverlayPageIds.get(id);
    }

    private static int currentWebOverlayPageId(int id) {
        java.util.concurrent.atomic.AtomicInteger pageIds = currentWebOverlayPageIds(id);
        return pageIds != null ? pageIds.get() : 0;
    }

    private static int advanceWebOverlayPageId(int id) {
        java.util.concurrent.atomic.AtomicInteger pageIds = currentWebOverlayPageIds(id);
        return pageIds != null ? pageIds.incrementAndGet() : 0;
    }

    private static int beginWebOverlayLoad(int id, int loadId) {
        webOverlayLoadIds.put(id, loadId);
        java.util.concurrent.atomic.AtomicInteger pageIds = webOverlayPageIds.get(id);
        if (pageIds == null) {
            java.util.concurrent.atomic.AtomicInteger created =
                    new java.util.concurrent.atomic.AtomicInteger(0);
            java.util.concurrent.atomic.AtomicInteger previous =
                    webOverlayPageIds.putIfAbsent(id, created);
            pageIds = previous != null ? previous : created;
        }
        return pageIds.incrementAndGet();
    }

    private static void reportMissingWebOverlay(int id, int loadId, String url) {
        int pageId = beginWebOverlayLoad(id, loadId);
        String eventUrl = url != null && !url.isEmpty() ? url : "about:blank";
        String description = "The native Android WebView overlay is unavailable";
        Log.e(TAG, "WebView load failed overlay=" + id + " load=" + loadId + " page="
                + pageId + " url=" + eventUrl + " description=" + description);
        queueWebViewEvent(id, loadId, pageId, "error", eventUrl, -1, description);
    }

    private static void reportWebViewError(int id, int loadId, int pageId, String url, int code,
                                           String description, boolean mainFrame) {
        Log.e(TAG, "WebView error overlay=" + id + " load=" + loadId + " page=" + pageId
                + " code=" + code + " mainFrame=" + mainFrame + " url=" + url
                + " description=" + description);
        if (mainFrame) {
            queueWebViewEvent(id, loadId, pageId, "error", url, code, description);
        }
    }

    private static void queueWebViewEvent(int id, int loadId, int pageId, String type, String url,
                                          int errorCode, String description) {
        if (loadId <= 0 || pageId <= 0) return;
        try {
            JSONObject event = new JSONObject();
            event.put("overlayId", id);
            event.put("loadId", loadId);
            event.put("pageId", pageId);
            event.put("type", type);
            event.put("url", url != null && !url.isEmpty() ? url : "about:blank");
            if ("error".equals(type)) {
                event.put("errorCode", errorCode);
                event.put("description", description != null ? description : "WebView load failed");
            }
            webOverlayEvents.add(event.toString());
        } catch (JSONException e) {
            Log.e(TAG, "Couldn't queue WebView event for " + url, e);
        }
    }

    public static boolean canGoBackWebOverlay(final int id) {
        return withWebOverlayResult(id, new java.util.concurrent.Callable<Boolean>() {
            public Boolean call() {
                return webOverlays.get(id).canGoBack();
            }
        }, Boolean.FALSE);
    }

    public static boolean canGoForwardWebOverlay(final int id) {
        return withWebOverlayResult(id, new java.util.concurrent.Callable<Boolean>() {
            public Boolean call() {
                return webOverlays.get(id).canGoForward();
            }
        }, Boolean.FALSE);
    }

    // Evaluate JavaScript synchronously (called from the SDL thread; blocks
    // the caller for up to ~5s until the UI thread produces the result).
    public static String evalJsWebOverlay(final int id, final String script) {
        return withWebOverlayResult(id, new java.util.concurrent.Callable<String>() {
            public String call() {
                final java.util.concurrent.CountDownLatch latch =
                        new java.util.concurrent.CountDownLatch(1);
                final String[] result = new String[]{""};
                webOverlays.get(id).evaluateJavascript(script,
                        new android.webkit.ValueCallback<String>() {
                            public void onReceiveValue(String value) {
                                result[0] = value != null ? value : "";
                                latch.countDown();
                            }
                        });
                try {
                    latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return result[0];
            }
        }, "");
    }

    public static void stopLoadingWebOverlay(final int id) {
        withWebOverlay(id, new Runnable() {
            public void run() {
                webOverlayLoadIds.put(id, 0);
                webOverlays.get(id).stopLoading();
            }
        });
    }

    private static void withWebOverlay(final int id, final Runnable r) {
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) return;
        act.runOnUiThread(new Runnable() {
            public void run() {
                if (webOverlays.containsKey(id)) r.run();
            }
        });
    }

    // Run a Callable that touches a WebView on the UI thread and block the
    // SDL thread until the result is available (or timeout).
    @SuppressWarnings("unchecked")
    private static <T> T withWebOverlayResult(final int id,
                                              final java.util.concurrent.Callable<T> c,
                                              T fallback) {
        final java.util.concurrent.CountDownLatch latch =
                new java.util.concurrent.CountDownLatch(1);
        final Object[] out = new Object[1];
        final Throwable[] err = new Throwable[1];
        Runnable body = new Runnable() {
            public void run() {
                try {
                    if (webOverlays.containsKey(id)) out[0] = c.call();
                } catch (Throwable t) {
                    err[0] = t;
                } finally {
                    latch.countDown();
                }
            }
        };
        android.app.Activity act = MainActivity.getActivity();
        if (act == null) return fallback;
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            body.run();
        } else {
            act.runOnUiThread(body);
        }
        try {
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (err[0] != null) {
            Log.e(TAG, "webOverlay call failed", err[0]);
            return fallback;
        }
        if (out[0] == null) return fallback;
        return (T) out[0];
    }

}
