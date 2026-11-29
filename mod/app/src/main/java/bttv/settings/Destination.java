package bttv.settings;

/**
 * Targets of the BTTV settings links. Used to be extra values of Twitch's
 * SettingsDestination enum; the mod keeps its own enum so that reading a
 * setting never depends on a patched (and obfuscated) Twitch class.
 */
public enum Destination {
    BTTV,
    BTTV_HIGHLIGHTS,
    BTTV_CREDITS,
    BTTV_BLACKLIST,
    BTTV_INVOKE_UPDATE_CHECK;

    /** Same name in Twitch's SettingsDestination (the legacy 19.0.1 settings screen). */
    public tv.twitch.android.models.settings.SettingsDestination toTwitch() {
        return tv.twitch.android.models.settings.SettingsDestination.valueOf(name());
    }
}
