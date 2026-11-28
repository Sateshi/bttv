package bttv;

import android.util.Log;

import java.lang.ref.WeakReference;

import bttv.settings.Settings;
import tv.twitch.android.shared.chat.irc.AnonymousUsers;
import tv.twitch.android.shared.chat.irc.ChatIrcClient;
import tv.twitch.android.shared.chat.irc.LoggedInUser;

/**
 * Anonymous chat: read the chat as an anonymous "justinfan" user, so the
 * account does not appear in the channel's user list.
 *
 * Twitch 32.2.0 talks IRC over WebSocket itself (ChatIrcClient, sp5). Its
 * active user starts as the anonymous user and is switched to the logged in
 * user through setActiveUser(), which leaves the channels, reconnects with the
 * new credentials and joins them again. The mod hooks that call: while anon
 * chat is enabled the anonymous user is used instead, and the real user is kept
 * so the switch can be undone.
 */
public class AnonChat {
    private static final String TAG = "LBTTVAnonChat";

    private static WeakReference<ChatIrcClient> client = new WeakReference<>(null);
    private static LoggedInUser realUser = null;
    private static LoggedInUser anonUser = null;
    public static boolean isAnonRightNow = false;

    /** start of ChatIrcClient.setActiveUser(user): the user to really use */
    public static LoggedInUser onSetActiveUser(ChatIrcClient irc, LoggedInUser user) {
        client = new WeakReference<>(irc);
        if (user != null && !isAnonymous(user)) {
            realUser = user;
        }
        if (isAnonChatEnabled() && user != null && !isAnonymous(user)) {
            Log.i(TAG, "joining the chat anonymously");
            isAnonRightNow = true;
            return getAnonUser();
        }
        isAnonRightNow = user != null && isAnonymous(user);
        return user;
    }

    /** the setting was toggled: switch the chat connection right away */
    public static void reconnect(boolean asAnon) {
        ChatIrcClient irc = client.get();
        if (irc == null || realUser == null) {
            Log.w(TAG, "reconnect: no chat client or logged in user yet");
            return;
        }
        if (asAnon == isAnonRightNow) {
            return;
        }
        Log.i(TAG, "reconnect: anonymous=" + asAnon);
        // goes through onSetActiveUser, which reads the (already saved) setting
        irc.setActiveUser(realUser);
    }

    private static LoggedInUser getAnonUser() {
        if (anonUser == null) {
            anonUser = AnonymousUsers.anonymousUser();
        }
        return anonUser;
    }

    private static boolean isAnonymous(LoggedInUser user) {
        return user.oauthToken == null || "0".equals(user.userId);
    }

    private static boolean isAnonChatEnabled() {
        return ResUtil.getBooleanFromSettings(Settings.AnonChatEnabled);
    }
}
