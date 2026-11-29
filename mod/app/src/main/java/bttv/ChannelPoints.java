package bttv;

import android.util.Log;
import android.view.View;
import android.view.View.OnClickListener;

import bttv.settings.Settings;

public class ChannelPoints {
    /** the button is bound more than once per state change, claim only once */
    private static long lastClaimAt = 0;

    public static void autoRedeem(OnClickListener onClickListener) {
        if (ResUtil.getBooleanFromSettings(Settings.AutoRedeemChannelPointsEnabled)) {
            onClickListener.onClick(null);
        }
    }

    /**
     * Twitch 32.2.0: called when the channel points button switches to "bonus
     * available" (v99, CommunityPointsButtonViewDelegate). The click is posted
     * so it does not run inside Twitch's view state rendering. Must never throw.
     *
     * @noinspection unused
     */
    public static void autoRedeem(final View button, final OnClickListener onClickListener) {
        try {
            if (button == null || onClickListener == null
                    || !ResUtil.getBooleanFromSettings(Settings.AutoRedeemChannelPointsEnabled)) {
                return;
            }
            button.post(() -> {
                try {
                    long now = android.os.SystemClock.elapsedRealtime();
                    if (now - lastClaimAt < 3000) {
                        return;
                    }
                    if (button.isEnabled() && button.isAttachedToWindow()) {
                        lastClaimAt = now;
                        Log.i("LBTTVChannelPoints", "claiming channel points bonus");
                        onClickListener.onClick(button);
                    }
                } catch (Throwable t) {
                    Log.e("LBTTVChannelPoints", "autoRedeem click failed", t);
                }
            });
        } catch (Throwable t) {
            Log.e("LBTTVChannelPoints", "autoRedeem failed", t);
        }
    }
}
