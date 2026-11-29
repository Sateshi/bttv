/**
 * Stub. Twitch 32.2.0, unobfuscated: tokens of ChatMessageInterface.getTokens()
 * (o86.b: VOD chat replay and other message models).
 */
package tv.twitch.android.shared.chat.pub.messages.data;

public abstract class MessageToken {
    public static final class TextToken extends MessageToken {
        public TextToken(String text, AutoModMessageFlags flags) {
        }

        public final String getText() {
            return null;
        }

        public final AutoModMessageFlags getFlags() {
            return null;
        }
    }

    public static final class EmoticonToken extends MessageToken {
        public EmoticonToken(String text, String id) {
        }

        public final String getText() {
            return null;
        }

        public final String getId() {
            return null;
        }
    }
}
