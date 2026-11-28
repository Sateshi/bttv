package bttv.emote;

import android.util.Log;

import tv.twitch.android.shared.emotes.utils.AnimatedEmotesUrlUtil;

public class EmoteUrlUtil {
    private static final String TAG = "LBTTVEmoteurlUtil";

    public static String getEmoteUrl(String id, AnimatedEmotesUrlUtil.EmoteUrlAnimationSetting setting) {
        String url = getEmoteUrl(id);
        if (url == null) {
            return null;
        }
        if (setting == AnimatedEmotesUrlUtil.EmoteUrlAnimationSetting.STATIC) {
            return url + "?static=true";
        }
        return url;
    }

    public static String getEmoteUrl(String id) {
        String realId = extractBTTVId(id);
        if (realId == null) {
            return null;
        }
        return realIdToUrl(realId);
    }

    /** True for urls of BTTV/FFZ/7TV emotes (called from the chat image target, must not throw). */
    public static boolean isBttvEmoteUrl(String url) {
        if (url == null) {
            return false;
        }
        return url.contains("betterttv.net") || url.contains("7tv.app") || url.contains("frankerfacez.com");
    }

    public static String extractBTTVId(String id) {
        if (!id.startsWith("BTTV-")) {
            return null;
        }
        return id.split("BTTV-")[1];
    }

    public static String realIdToUrl(String realId) {
        Emote emote = Emotes.getEmoteById(realId);
        if (emote == null) {
            Log.w("LBTTVEmoteUrlUtil", "emote is null, fall back to bttv url, realId was " + realId);
            return "https://cdn.betterttv.net/emote/" + realId + "/2x"; // gamble
        }
        return emote.url;
    }

}
