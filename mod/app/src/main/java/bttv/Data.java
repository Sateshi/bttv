package bttv;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;

import java.util.HashMap;

import bttv.emote.Emotes;
import bttv.updater.UpdaterJobService;
import tv.twitch.android.models.Tuid;
import tv.twitch.android.models.channel.ChannelInfo;
import tv.twitch.android.models.channel.ChannelModel;
import tv.twitch.android.models.streams.StreamModel;

public class Data {
    public static int currentBroadcasterId = -1;
    public static Context ctx;

    public static final HashMap<String, Integer> backgrounds = new HashMap<>(3);

    public static String currentBroadcasterName = null;

    public static String getBttvVersion(Context context) {
        if (context == null) {
            if (ctx != null) {
                context = ctx;
                Log.w("LBTTVData", "getBttvVersion: had to call back to ctx as context was null", new Exception());
            } else {
                Log.e("LBTTVData", "getVersion called, but context is null", new Exception());
                return null;
            }
        }
        String vN = null;
        try {
            vN = "v" + context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
        }
        return vN;
    }

    public static void setCurrentBroadcasterId(int id) {
        Log.i("LBTTVSetBroadcasterId", currentBroadcasterId + " -> " + id);
        Data.currentBroadcasterId = id;
        Emotes.ensureChannelEmotes(ctx, id);
    }

    public static void setCurrentBroadcasterName(CharSequence name) {
        Log.i("LBTTVSetBroadcasterName", currentBroadcasterName + " -> " + name);
        Data.currentBroadcasterName = name.toString();
    }

    public static void setCurrentBroadcasterId(ChannelModel channel) {
        setCurrentBroadcasterId(channel.component1());
    }

    public static void setCurrentBroadcasterId(StreamModel stream) {
        setCurrentBroadcasterId(stream.getChannelId());
    }

    /** Called when the chat binds to a channel (ChatViewPresenter.setChannel). */
    public static void setCurrentBroadcasterId(ChannelInfo channel) {
        try {
            if (channel == null) {
                return;
            }
            setCurrentBroadcasterId(channel.getTuid());
            if (channel.getDisplayName() != null) {
                setCurrentBroadcasterName(channel.getDisplayName());
            }
        } catch (Throwable t) {
            Log.e("LBTTVSetBroadcasterId", "setCurrentBroadcasterId(ChannelInfo) failed", t);
        }
    }

    /**
     * Twitch 32.2.0: channel of the message being built (o86.b, live and VOD
     * chat). Switches the current channel only when it changed. Never throws.
     *
     * @noinspection unused
     */
    public static void ensureBroadcaster(Tuid tuid) {
        try {
            if (tuid == null) {
                return;
            }
            int id = Integer.parseInt(tuid.toString());
            if (id > 0 && id != currentBroadcasterId) {
                setCurrentBroadcasterId(id);
            }
        } catch (Throwable ignored) {
            // not a numeric id (unset/missing Tuid)
        }
    }

    public static void setCurrentBroadcasterId(Tuid tuid) {
        if (tuid == null) {
            return;
        }
        try {
            setCurrentBroadcasterId(Integer.parseInt(tuid.toString()));
        } catch (NumberFormatException e) {
            Log.w("LBTTVSetBroadcasterId", "not a numeric channel id: " + tuid);
        }
    }

    public static void setContext(Context ctx) {
        Data.ctx = ctx;
        Log.i("LBTTVDataSetContext", "context now is " + ((Data.ctx == null) ? "null" : "not null"));
        try {
            // checks the releases of bttv.updater.Updater.GH_REPO every 2 days
            UpdaterJobService.schedule(ctx);
        } catch (Throwable t) {
            Log.e("LBTTVDataSetContext", "could not schedule the update checks", t);
        }
        Badges.getBadges();
        try {
            bttv.emote.Emotes.preloadGlobalEmotes();
        } catch (Throwable t) {
            Log.e("LBTTVDataSetContext", "could not preload the global emotes", t);
        }
    }
}
