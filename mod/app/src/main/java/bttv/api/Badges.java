package bttv.api;

import android.util.Log;

import java.util.List;

import tv.twitch.android.models.chat.MessageBadge;
import tv.twitch.chat.library.model.ChatMessageInfo;

public class Badges {
    public static final String TAG = "LBTTVBadges";
    /** @noinspection unused */
    public static void appendToBadges(ChatMessageInfo chatMessageInfo, List<Object> originalBadges) {
        try {
            bttv.Badges.appendToBadges(chatMessageInfo, originalBadges);
        } catch(Throwable t) {
            Log.e(TAG, "appendToBadges: ", t);
        }
    }

    /** @noinspection unused */
    public static String getUrl(int channelId, String badgeName, String badgeVersion) {
        try {
            return bttv.Badges.getUrl(channelId, badgeName, badgeVersion);
        } catch (Throwable t) {
            Log.e(TAG, "getUrl: ", t);
            return null;
        }
    }

    private static final ThreadLocal<String> currentUserId = new ThreadLocal<>();

    /**
     * Twitch 32.2.0: the message whose badges are about to be read
     * (o86.b, right after ChatMessageInterface.getBadges()).
     *
     * @noinspection unused
     */
    public static void setCurrentMessage(tv.twitch.android.shared.chat.pub.messages.ui.ChatMessageInterface message) {
        try {
            tv.twitch.android.models.Tuid tuid = message == null ? null : message.getUserId();
            currentUserId.set(tuid == null ? null : tuid.toString());
        } catch (Throwable t) {
            currentUserId.set(null);
            Log.e(TAG, "setCurrentMessage: ", t);
        }
    }

    /** @noinspection unused (Twitch 32.2.0, o86.b) returns a copy with the user's BTTV badges */
    public static List<MessageBadge> withOurBadges(List<MessageBadge> badges) {
        try {
            String userId = currentUserId.get();
            if (badges == null || userId == null) {
                return badges;
            }
            List<Object> copy = new java.util.ArrayList<>(badges);
            bttv.Badges.appendToBadges(userId, copy, false);
            //noinspection unchecked
            return (List<MessageBadge>) (List<?>) copy;
        } catch (Throwable t) {
            Log.e(TAG, "withOurBadges: ", t);
            return badges;
        }
    }

    /**
     * Twitch 32.2.0, live chat: called from the ChatMessageInfo (u46) constructor
     * through Tokenizer.retokenizeChatMessageInfo. Replaces info.badges (u46.f,
     * List of ChatMessageBadge c36) with a copy holding the user's badges.
     */
    public static void addToChatMessageInfo(ChatMessageInfo info) {
        try {
            if (info == null || info.userInfo == null || info.badges == null) {
                return;
            }
            List<Object> copy = new java.util.ArrayList<>(info.badges);
            bttv.Badges.appendToBadges(info.userInfo.userId, copy, true);
            if (copy.size() != info.badges.size()) {
                //noinspection unchecked
                info.badges = (List<tv.twitch.chat.library.model.ChatMessageBadge>) (List<?>) copy;
            }
        } catch (Throwable t) {
            Log.e(TAG, "addToChatMessageInfo: ", t);
        }
    }

    /** @noinspection unused (Twitch 32.2.0, hm5.b = ChatBadgeProvider.getChatBadgeImageUrl) */
    public static String getUrl(String badgeName, String badgeVersion) {
        return getUrl(-1, badgeName, badgeVersion);
    }
}
