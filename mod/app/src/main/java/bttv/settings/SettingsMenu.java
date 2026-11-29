package bttv.settings;

import android.content.Context;
import android.util.Log;

import java.lang.ref.WeakReference;

/**
 * Glue for the "BTTV" entry of Twitch's main settings list (Twitch 32.2.0).
 *
 * The patched settings presenter (pio.x2) creates a SubMenuModel without
 * destination and hands it to {@link #setEntry(Object)}; the patched submenu
 * click listener (lm2.E) asks {@link #onSubMenuClicked(Context, Object)}
 * first. Models are passed as Object so this class needs no Twitch stub.
 */
public class SettingsMenu {
    private static WeakReference<Object> entry = new WeakReference<>(null);

    /** @noinspection unused (called from smali) */
    public static void setEntry(Object model) {
        entry = new WeakReference<>(model);
    }

    /** @noinspection unused (called from smali); true when the click was the BTTV entry */
    public static boolean onSubMenuClicked(Context context, Object model) {
        try {
            if (model == null || model != entry.get()) {
                return false;
            }
            SettingsActivity.open(context);
            return true;
        } catch (Throwable t) {
            Log.e("LBTTVSettingsMenu", "onSubMenuClicked: ", t);
            return false;
        }
    }
}
