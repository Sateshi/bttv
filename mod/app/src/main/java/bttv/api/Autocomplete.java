package bttv.api;

import android.util.Log;

import java.util.ArrayList;
import java.util.List;

import tv.twitch.android.models.emotes.EmoteSet;

public class Autocomplete {
    final static String TAG = "LBTTVAutocomplete";

    public static void addOurEmotes(List<EmoteSet> list) {
        try {
            bttv.Autocomplete.addOurEmotes(list);
        } catch (Throwable e) {
            Log.e(TAG, "addOurEmotes: failed", e);
        }
    }

    /**
     * Twitch 32.2.0: called with the emote sets the autocomplete map is built
     * from (tce, case 3); returns a copy with the BTTV/FFZ/7TV set. Must never throw.
     *
     * @noinspection unused
     */
    public static List<EmoteSet> withOurEmotes(List<EmoteSet> list) {
        try {
            if (list == null || bttv.Data.currentBroadcasterId == -1) {
                return list;
            }
            List<EmoteSet> copy = new ArrayList<>(list);
            bttv.Autocomplete.addOurEmotes(copy);
            return copy;
        } catch (Throwable e) {
            Log.e(TAG, "withOurEmotes: failed", e);
            return list;
        }
    }
}
