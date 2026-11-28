package tv.twitch.android.models.channel;

import tv.twitch.android.models.Tuid;

public interface ChannelInfo {
    Tuid getTuid();

    String getName();

    String getDisplayName();
}
