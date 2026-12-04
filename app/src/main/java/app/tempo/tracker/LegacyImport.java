package app.tempo.tracker;

import android.app.Activity;
import android.webkit.*;
import org.json.*;

// Only used on an in-place upgrade, before the native database is initialized.
// Keep the former file origin so Android can expose its existing localStorage.
final class LegacyImport {
  interface Result {
    void done(JSONObject state);

    void failed();
  }

  static void read(Activity activity, Result result) {
    WebView view = new WebView(activity);
    view.getSettings().setJavaScriptEnabled(true);
    view.getSettings().setDomStorageEnabled(true);
    view.setWebViewClient(
        new WebViewClient() {
          public void onPageFinished(WebView v, String url) {
            v.evaluateJavascript(
                "(function(){return JSON.stringify({value:localStorage.getItem('tempo.v1')})})()",
                raw -> {
                  try {
                    Object decoded = new JSONTokener(raw).nextValue();
                    JSONObject envelope = new JSONObject((String) decoded);
                    result.done(
                        envelope.isNull("value")
                            ? null
                            : new JSONObject(envelope.getString("value")));
                  } catch (Exception e) {
                    result.failed();
                  } finally {
                    v.destroy();
                  }
                });
          }
        });
    view.loadUrl("file:///android_asset/index.html");
  }
}
