package bttv.api;

import android.util.Log;

import tv.twitch.android.shared.chat.irc.ChatIrcClient;
import tv.twitch.android.shared.chat.irc.LoggedInUser;

/** Twitch 32.2.0 hooks of the anonymous chat. Never throw. */
public class AnonChat {
    private static final String TAG = "LBTTVAnonChat";

    /**
     * Start of ChatIrcClient.setActiveUser (sp5.m): returns the user the chat
     * should connect with (the anonymous one while anon chat is enabled).
     *
     * @noinspection unused
     */
    public static LoggedInUser onSetActiveUser(ChatIrcClient client, LoggedInUser user) {
        try {
            return bttv.AnonChat.onSetActiveUser(client, user);
        } catch (Throwable t) {
            Log.e(TAG, "onSetActiveUser: ", t);
            return user;
        }
    }

    /** settings: anon chat toggled */
    public static void reconnect(boolean asAnon) {
        try {
            bttv.AnonChat.reconnect(asAnon);
        } catch (Throwable t) {
            Log.e(TAG, "reconnect: ", t);
        }
    }

    /**
     * Constructors of the message input states (kop, mnp): isVisible. The input
     * is hidden while the chat is anonymous (the server ignores what it sends).
     *
     * @noinspection unused
     */
    public static boolean isInputVisible(boolean visible) {
        return visible && !bttv.AnonChat.isAnonRightNow;
    }
}
