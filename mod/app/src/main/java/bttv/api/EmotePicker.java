package bttv.api;

import android.util.Log;

import java.util.List;

import tv.twitch.android.shared.emotes.emotepicker.models.EmoteUiSet;

public class EmotePicker {
    public static void extendList(List<EmoteUiSet> list) {
        try {
            bttv.emote.EmotePicker.extendList(list);
        } catch (Throwable e) {
            Log.e("LBTTVEmotePicker", "extendlist failed: ", e);
        }
    }

    /**
     * Twitch 32.2.0: called at the start of the EmotePickerState constructor
     * (aqf) with its emoteSets; returns the list to store. Must never throw.
     *
     * @noinspection unused
     */
    public static List<EmoteUiSet> extendSets(List<EmoteUiSet> sets) {
        try {
            return bttv.emote.EmotePicker.extendSets(sets);
        } catch (Throwable e) {
            Log.e("LBTTVEmotePicker", "extendSets failed: ", e);
            return sets;
        }
    }
}
