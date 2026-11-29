package bttv.api;

import android.util.Log;
import android.view.View;

public class ChatSettingsSheet {
    /**
     * Twitch 32.2.0: end of the chat settings bottom sheet view delegate
     * constructor (eo6), with its root view. Never throws.
     *
     * @noinspection unused
     */
    public static void fill(View root) {
        try {
            if (root != null) {
                bttv.settings.ChatSettingsSheet.fill(root);
            }
        } catch (Throwable t) {
            Log.e("LBTTVChatSettingsSheet", "fill: ", t);
        }
    }
}
