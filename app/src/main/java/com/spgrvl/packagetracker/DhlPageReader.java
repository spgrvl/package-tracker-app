package com.spgrvl.packagetracker;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reads a shipment from DHL's public tracking page. DHL serves its tracking results to browsers
 * only (plain requests get a "tracking attempt has been blocked" page), so the page is opened in
 * an off-screen WebView, as a person would open it, and its result is read once it has rendered.
 */
final class DhlPageReader {
    private static final long TIMEOUT_MS = 40_000;
    private static final long POLL_INTERVAL_MS = 1_000;
    // One page at a time, so that updating every package doesn't open several at once
    private static final Object LOCK = new Object();

    /**
     * Returns the page's result as JSON: {"state":"ok","tracking":..,"events":[{date,time,status,
     * location}..]} newest first, or {"state":"notfound"} / {"state":"blocked"}. Null while the
     * page hasn't rendered a result. Only a single result for exactly the requested number counts:
     * DHL lists other shipments with similar numbers for unknown ones.
     */
    private static final String EXTRACT_SCRIPT = "(function (want) {\n"
            + "  if (/blocked/i.test(document.title)) return JSON.stringify({state: 'blocked'});\n"
            + "  if (document.querySelector('.tt-error-section')) return JSON.stringify({state: 'notfound', reason: 'error'});\n"
            + "  if (document.querySelector('.tt-tracking-group')) return JSON.stringify({state: 'notfound', reason: 'several results'});\n"
            + "  var result = document.querySelector('.tt-single-result-container');\n"
            + "  if (!result) return null;\n"
            + "  var text = function (el) { return el ? el.textContent.replace(/\\s+/g, ' ').trim() : ''; };\n"
            + "  var number = text(result.querySelector('.tt-header-section [aria-hidden=\"true\"]')).replace(/ /g, '');\n"
            + "  if (!number) return null;\n"
            + "  if (number.toUpperCase() !== want.toUpperCase()) return JSON.stringify({state: 'notfound', reason: 'another number'});\n"
            // The page can hold the event log twice (tabs and accordion), so only the first is read
            + "  var log = result.querySelector('.tt-event-log-view');\n"
            + "  var rows = log ? log.querySelectorAll('tbody tr') : [];\n"
            + "  if (!rows.length) return null;\n"
            + "  var events = [];\n"
            + "  for (var i = 0; i < rows.length; i++) {\n"
            + "    var cell = function (name) { return rows[i].querySelector('.tt-event-log-' + name + '-cell'); };\n"
            + "    var times = [];\n"
            + "    var timeCell = cell('time');\n"
            + "    for (var c = timeCell ? timeCell.firstElementChild : null; c; c = c.nextElementSibling) {\n"
            + "      if (text(c)) times.push(text(c));\n"
            + "    }\n"
            + "    var statusCell = cell('status');\n"
            + "    events.push({date: times[0] || '', time: times[1] || '',\n"
            + "        status: text(statusCell ? statusCell.firstElementChild : null), location: text(cell('location'))});\n"
            + "  }\n"
            + "  return JSON.stringify({state: 'ok', tracking: number, events: events});\n"
            + "})(%s)";

    private DhlPageReader() {
    }

    /**
     * Opens the tracking page and waits for its result, as described for EXTRACT_SCRIPT.
     * Returns null if the page shows none in time or no WebView is available. Must not be
     * called on the main thread, which runs the WebView.
     */
    static String read(Context context, String url, String tracking) {
        Looper mainLooper = Looper.getMainLooper();
        if (Looper.myLooper() == mainLooper) {
            Log.e("DhlPageReader", "Called on the main thread, which it would block");
            return null;
        }
        synchronized (LOCK) {
            Handler main = new Handler(mainLooper);
            CountDownLatch done = new CountDownLatch(1);
            AtomicReference<String> result = new AtomicReference<>();
            WebView[] webView = new WebView[1];
            String script = String.format(EXTRACT_SCRIPT, JSONObject.quote(tracking));
            Context appContext = context.getApplicationContext();
            main.post(() -> {
                try {
                    webView[0] = openPage(appContext, url);
                } catch (Exception e) {
                    // e.g. the WebView package is missing or being updated
                    Log.e("DhlPageReader", "Couldn't open a WebView", e);
                    done.countDown();
                    return;
                }
                long deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (done.getCount() == 0) {
                            return;
                        }
                        Runnable poll = this;
                        webView[0].evaluateJavascript(script, value -> {
                            String json = decodeScriptResult(value);
                            if (json != null) {
                                result.set(json);
                                done.countDown();
                            } else if (SystemClock.uptimeMillis() >= deadline) {
                                done.countDown();
                            } else {
                                main.postDelayed(poll, POLL_INTERVAL_MS);
                            }
                        });
                    }
                }, POLL_INTERVAL_MS);
            });
            try {
                done.await(TIMEOUT_MS + 10_000, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            main.post(() -> {
                if (webView[0] != null) {
                    webView[0].stopLoading();
                    webView[0].destroy();
                }
            });
            if (result.get() == null) {
                Log.w("DhlPageReader", "No result from DHL's tracking page in time");
            } else {
                Log.i("DhlPageReader", "DHL's tracking page: " + stateOf(result.get()));
            }
            return result.get();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private static WebView openPage(Context context, String url) {
        // Debug builds can be inspected from chrome://inspect, e.g. when DHL changes its page
        if ((context.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
        WebView webView = new WebView(context);
        // The page is a JavaScript app that keeps its state in web storage
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        // Keep navigation inside this WebView instead of handing it to a browser app
        webView.setWebViewClient(new WebViewClient());
        // Lay it out at a phone's size, as it is never attached to a window
        webView.layout(0, 0, 1080, 2400);
        webView.loadUrl(url);
        return webView;
    }

    private static String stateOf(String json) {
        try {
            JSONObject result = new JSONObject(json);
            String reason = result.optString("reason");
            return result.optString("state") + (reason.isEmpty() ? "" : " (" + reason + ")");
        } catch (Exception e) {
            return "unreadable";
        }
    }

    /** evaluateJavascript() hands back the script's string as a JSON literal, or "null". */
    private static String decodeScriptResult(String value) {
        if (value == null || value.equals("null")) {
            return null;
        }
        try {
            JSONArray wrapped = new JSONArray("[" + value + "]");
            return wrapped.isNull(0) ? null : wrapped.getString(0);
        } catch (Exception e) {
            return null;
        }
    }
}
