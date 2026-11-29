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
            return staticUrl(url);
        }
        return url;
    }

    private static final java.util.regex.Pattern STV_URL =
            java.util.regex.Pattern.compile("^(https://cdn\\.7tv\\.app/emote/[^/]+/\\dx)\\.(webp|gif|png|avif)$");
    private static final java.util.regex.Pattern BTTV_URL =
            java.util.regex.Pattern.compile("^(https://cdn\\.betterttv\\.net/emote/[^/]+)/(\\dx)(\\.\\w+)?$");

    /**
     * First frame of an animated emote. The CDNs ignore "?static=true", so the
     * picker (which asks for STATIC images) got the full animation, which it
     * could not draw. 7TV: 2x_static.webp, BTTV: static/2x.webp. The
     * "?static=true" suffix is kept: Glide.shouldAnimateEmotes looks for it.
     */
    public static String staticUrl(String url) {
        java.util.regex.Matcher m = STV_URL.matcher(url);
        if (m.matches()) {
            return m.group(1) + "_static.webp?static=true";
        }
        m = BTTV_URL.matcher(url);
        if (m.matches()) {
            return m.group(1) + "/static/" + m.group(2) + ".webp?static=true";
        }
        return url + "?static=true";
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
