package bttv.updater;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import bttv.Data;
import bttv.Network;
import bttv.Res;
import bttv.ResUtil;
import bttv.settings.Settings;

public class Updater {
    private static final String GH_API_HOST = "https://api.github.com";
    /** GitHub repository whose latest (non-draft, non-prerelease) release is offered */
    public static final String GH_REPO = "Sateshi/bttv";

    public static void manuallyCheckForUpdates(final Activity activity) {
        ManualUpdateListener listener = new ManualUpdateListener(activity);
        listener.onStart();
        checkForUpdates(activity, listener, true);
    }

    public static void checkForUpdates(@NonNull final Context context, @NonNull final UpdateCallbackListener listener, boolean manual) {
        if (!ResUtil.getBooleanFromSettings(Settings.AutoUpdateChecksEnabled) && !manual) {
            listener.onNoUpdate();
            return;
        }
        Log.d("LBTTVUpdated", "Checking for updates...");
        Network.get(GH_API_HOST + "/repos/" + GH_REPO + "/releases/latest", new Network.Callback() {
            @Override
            public void onFailure(@NonNull IOException e) {
                Log.e("LBTTVNetworkFail", "Update Call failed", e);
                listener.onError(e);
            }

            @Override
            public void onResponse(@NonNull Network.Response response) throws IOException {
                try (Network.Response responseBody = response.body()) {
                    if (response.code == 404) {
                        // the repository has no published release yet
                        Log.d("LBTTVUpdate", "no release in " + GH_REPO);
                        listener.onNoUpdate();
                        return;
                    }
                    if (!response.isSuccessful())
                        throw new IOException("Unexpected code " + response);

                    String str = responseBody.string();
                    JSONObject json = new JSONObject(str);
                    String tagName = json.getString("tag_name");
                    if (!isNewer(tagName, Data.getBttvVersion(context))) {
                        Log.d("LBTTVUpdate",
                                "app up-to-date (version: , " + Data.getBttvVersion(context) + " gh: " + tagName + ")");
                        listener.onNoUpdate();
                        return;
                    }
                    String body = json.getString("body");
                    String apkUrl = extractApkUrl(json);
                    if (apkUrl == null) {
                        Log.w("LBTTVUpdate", "Update found, but no apk file attached, won't ask user");
                        listener.onNoUpdate();
                        return;
                    }

                    Log.d("LBTTVUpdater", "Update available " + Data.getBttvVersion(context) + " -> " + tagName);

                    listener.onUpdate(tagName, body, apkUrl, json.getString("html_url"));

                } catch (Exception e) {
                    // Network only logs what a callback throws: the listener must hear about it
                    Log.e("LBTTVUpdate", "update check failed", e);
                    listener.onError(e);
                }
            }

        });
    }

    /**
     * true when release tag {@code remote} (e.g. "v0.51.0-beta") is a newer version than
     * {@code local}. Numbers are compared component by component; on equal numbers a
     * release without suffix is newer than one with a suffix ("-beta").
     */
    static boolean isNewer(String remote, String local) {
        if (remote == null) return false;
        if (local == null) return true;
        String[] r = remote.replaceFirst("^v", "").split("-", 2);
        String[] l = local.replaceFirst("^v", "").split("-", 2);
        String[] rn = r[0].split("\\.");
        String[] ln = l[0].split("\\.");
        for (int i = 0; i < Math.max(rn.length, ln.length); i++) {
            int a = i < rn.length ? parse(rn[i]) : 0;
            int b = i < ln.length ? parse(ln[i]) : 0;
            if (a != b) return a > b;
        }
        return r.length == 1 && l.length == 2;
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String extractApkUrl(JSONObject json) throws JSONException {
        JSONArray assets = json.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String mime = asset.optString("content_type");
            String name = asset.optString("name");
            // the content type depends on the uploader: also accept a .apk name
            if (mime.equals("application/vnd.android.package-archive") || name.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) {
                return asset.getString("browser_download_url");
            }
        }
        return null;
    }

    public static Intent updateActivityIndent(@NonNull Context context, @NonNull String newVersion, @NonNull String body, @NonNull String apkUrl) {
        Intent intent = new Intent(context, UpdaterActivity.class);
        intent.putExtra("new_version", newVersion);
        intent.putExtra("body", body);
        intent.putExtra("url", apkUrl);
        return intent;
    }

    public interface UpdateCallbackListener {
        void onNoUpdate();

        void onUpdate(final String newVersion, final String body, final String apkUrl, final String htmlUrl);

        void onError(final Throwable error);
    }

    private static class ManualUpdateListener implements UpdateCallbackListener {
        private final Activity activity;
        private final Context appContext;

        private ManualUpdateListener(Activity activity) {
            this.activity = activity;
            this.appContext = activity.getApplicationContext();
        }

        private void showToast(@NonNull final Res.strings stringResource, final int duration) {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    CharSequence text = ResUtil.getLocaleString(ManualUpdateListener.this.activity, stringResource);
                    Toast.makeText(ManualUpdateListener.this.appContext, text, duration).show();
                }
            });
        }

        private void onStart() {
            showToast(Res.strings.bttv_updater_manual_update_start_toast, Toast.LENGTH_SHORT);
        }

        @Override
        public void onNoUpdate() {
            showToast(Res.strings.bttv_updater_manual_update_no_update_toast, Toast.LENGTH_LONG);
        }

        @Override
        public void onUpdate(String newVersion, String body, String apkUrl, String htmlUrl) {
            showToast(Res.strings.bttv_updater_manual_update_update_toast, Toast.LENGTH_SHORT);
            activity.startActivity(updateActivityIndent(activity, newVersion, body, apkUrl));
        }

        @Override
        public void onError(Throwable error) {
            showToast(Res.strings.bttv_updater_manual_update_error_toast, Toast.LENGTH_SHORT);
        }
    }
}
