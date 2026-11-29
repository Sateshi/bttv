package bttv.updater;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import bttv.Res;
import bttv.ResUtil;
import bttv.Util;

import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

/**
 * Downloads the apk of a release and hands it to the package installer.
 *
 * Twitch 32.2.0 obfuscates OkHttp, AppCompat and Markwon, so this is a plain
 * framework Activity using HttpURLConnection, and the release notes are shown
 * as text.
 */
public class UpdaterActivity extends Activity {
    private static final String TAG = "LBTTVUpdaterActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);

        Resources res = getResources();
        int layout = res.getIdentifier("bttv_updater_activity", "layout", getPackageName());
        int titleId = res.getIdentifier("bttv_updater_activity_title", "id", getPackageName());
        int bodyId = res.getIdentifier("bttv_updater_activity_body", "id", getPackageName());
        int pbId = res.getIdentifier("bttv_updater_activity_pb", "id", getPackageName());

        setContentView(layout);

        Intent intent = getIntent();
        String newVersion = intent.getStringExtra("new_version");
        String body = intent.getStringExtra("body");
        String url = intent.getStringExtra("url");

        TextView titleView = findViewById(titleId);
        String titleTemplate = ResUtil.getLocaleString(this, Res.strings.bttv_updater_downloading_version);
        titleView.setText(String.format(titleTemplate, newVersion));

        TextView bodyView = findViewById(bodyId);
        bodyView.setText(body == null ? "" : body);
        bodyView.setMovementMethod(new ScrollingMovementMethod());

        ProgressBar bar = findViewById(pbId);
        bar.setMax(100);

        startDownload(url, bar);
    }

    private void startDownload(final String url, final ProgressBar bar) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(30_000);
                conn.setReadTimeout(30_000);
                conn.setInstanceFollowRedirects(true); // GitHub assets redirect to their CDN
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new IOException("Unexpected code " + code + " for " + url);
                }
                long total = conn.getContentLengthLong();

                File file = new File(getCacheDir(), "bttv.apk");
                try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(file)) {
                    byte[] buf = new byte[64 * 1024];
                    long read = 0;
                    int lastPercent = -1;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        read += n;
                        if (total > 0) {
                            final int percent = (int) (100 * read / total);
                            if (percent != lastPercent) {
                                lastPercent = percent;
                                runOnUiThread(() -> bar.setProgress(percent));
                            }
                        }
                    }
                }
                Log.d(TAG, "download done: " + file.length() + " bytes");

                Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".provider", file);
                Intent install = new Intent(Intent.ACTION_VIEW);
                install.setDataAndType(uri, "application/vnd.android.package-archive");
                install.setFlags(FLAG_ACTIVITY_NEW_TASK | FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(install);
                finish();
            } catch (Throwable e) {
                Log.e(TAG, "Update failed", e);
                final Exception ex = e instanceof Exception ? (Exception) e : new Exception(e);
                runOnUiThread(() -> Util.showError(UpdaterActivity.this, ex));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }, "bttv-updater").start();
    }
}
