package bttv.api;

import android.util.Log;
import android.view.View;

public class SleepTimer {
    /**
     * Twitch 32.2.0: the player controls were created (root view of the
     * bottom_player_overlay_controls layout in z840 for live, of
     * bottom_player_control_overlay_widget in r83). Never throws.
     *
     * @noinspection unused
     */
    public static void onInit(final View controls) {
        try {
            if (controls != null) {
                bttv.SleepTimer.onInit(controls.getContext(), controls);
            }
        } catch (Throwable e) {
            Log.e("LBTTVSleepTimer", "onInit failed: ", e);
        }
    }
}
