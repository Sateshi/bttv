package bttv;

import android.content.Context;
import android.util.Log;

import androidx.core.util.Pair;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import bttv.emote.Emote;
import bttv.emote.Emotes;
import bttv.highlight.Blacklist;
import bttv.highlight.Highlight;
import tv.twitch.android.shared.chat.pub.model.messages.AutoModMessageFlags;
import tv.twitch.android.shared.chat.pub.model.messages.MessageToken;
import tv.twitch.android.shared.chat.pub.model.messages.MessageToken.TextToken;
import tv.twitch.android.shared.chat.pub.model.messages.MessageToken.EmoticonToken;
import tv.twitch.android.shared.chat.pub.messages.ui.ChatMessageInterface;
import tv.twitch.android.shared.chat.ChatMessageDelegate;
import tv.twitch.chat.AutoModFlags;
import tv.twitch.chat.ChatEmoticonToken;
import tv.twitch.chat.ChatMessageToken;
import tv.twitch.chat.ChatMessageTokenType;
import tv.twitch.chat.ChatTextToken;
import tv.twitch.chat.library.model.ChatMessageInfo;

public class Tokenizer {

    public static Pair<List<MessageToken>, Boolean> tokenize(List<MessageToken> orig) {
        Context ctx = Data.ctx;
        int channel = Data.currentBroadcasterId;

        // Don't add Emotes, when we don't have the channel's emotes (yet)
        // and we don't need to Highlight any messages
        if (!Emotes.channelHasEmotes(ctx, channel) && Highlight.getInstance().isEmpty()) {
            return new Pair<>(orig, false);
        }

        ArrayList<MessageToken> newTokens = new ArrayList<>(orig.size() + 5);
        boolean shouldHighlight = false;

        for (MessageToken token : orig) {
            // possible issue: emotes won't work in e.g. MentionToken or BitsToken
            if (!(token instanceof TextToken)) {
                if (token instanceof EmoticonToken && !newTokens.isEmpty()) {
                    if (newTokens.get(newTokens.size() - 1) instanceof EmoticonToken) {
                        newTokens.add(new TextToken(" ", new AutoModMessageFlags()));
                    }
                }
                newTokens.add(token);
                continue;
            }

            TextToken text = (TextToken) token;

            if (text.getText().equals(" ")) {
                // " ".split(" ") will produce an empty array
                // this is why we need to handle this edge-case
                newTokens.add(token);
                continue;
            }
            String[] tokens = text.getText().split(" ");

            StringBuilder currentText = new StringBuilder();
            for (String word : tokens) {
                Emote emote = Emotes.getEmote(ctx, word, channel);
                if (Highlight.shouldHighlight(word)) {
                    shouldHighlight = true;
                }
                if (emote == null) {
                    currentText.append(word).append(" ");
                    continue;
                }
                // emote found
                String before = currentText.toString();
                if (!before.isEmpty()) {
                    newTokens.add(new TextToken(currentText.toString(), text.getFlags())); // add everything before Emote as TextToken
                }
                newTokens.add(new EmoticonToken(word, "BTTV-" + emote.id)); // add Emote

                // prepare next TextToken
                currentText.setLength(0);
                currentText.append(' ');
            }
            String before = currentText.toString();
            if (!before.trim().isEmpty()) {
                newTokens.add(new TextToken(before, text.getFlags()));
            }
        }

        return new Pair<>(newTokens, shouldHighlight);
    }

    /** @noinspection unused */
    public static void retokenizeLiveChatMessage(ChatMessageInterface chatMessageInterface) {
        if (chatMessageInterface instanceof ChatMessageDelegate) {
            ChatMessageDelegate delegate = (ChatMessageDelegate) chatMessageInterface;
            retokenizeLiveChatMessage(delegate.chatMessage);
        } else {
            Log.w(
                "LBTTV",
                "retokenizeLiveChatMessage: interface it not a ChatMessageDelegate it's a "
                + chatMessageInterface.getClass().getName());
        }
    }

    /** @noinspection unused */
    public static void retokenizeLiveChatMessage(tv.twitch.chat.ChatMessageInfo info) {
        try {
            Context ctx = Data.ctx;
            int channel = Data.currentBroadcasterId;

            ArrayList<tv.twitch.chat.ChatMessageToken> newTokens = new ArrayList<>(info.tokens.length + 10);

            boolean shouldHighlight = false;
            boolean shouldBlock = false;

            for (tv.twitch.chat.ChatMessageToken token : info.tokens) {
                Log.d("LBTTV", "retokenizeLiveChatMessage: " + token);
                if (!isTextTokenOld(token)) {
                    if (isEmoteTokenOld(token) && !newTokens.isEmpty()) {
                        tv.twitch.chat.ChatMessageToken prevToken = newTokens.get(newTokens.size() - 1);
                        if (prevToken != null && !endsWithSpaceOld(prevToken)) {
                            ChatTextToken spaceToken = new ChatTextToken();
                            spaceToken.text = " ";
                            spaceToken.autoModFlags = new AutoModFlags();
                            newTokens.add(spaceToken);
                        }
                    }
                    newTokens.add(token);
                    continue;
                }

                ChatTextToken textToken = (ChatTextToken) token;
                String text = textToken.text;

                if (text.equals(" ")) {
                    // " ".split(" ") will produce an empty array
                    // this is why we need to handle this edge-case
                    newTokens.add(textToken);
                    continue;
                }
                String[] tokens = text.split(" ");

                StringBuilder currentText = new StringBuilder();
                for (String word : tokens) {
                    if (Blacklist.shouldBlock(word)) {
                        shouldBlock = true;
                    }
                    if (Highlight.shouldHighlight(word)) {
                        shouldHighlight = true;
                    }
                    Emote emote = Emotes.getEmote(ctx, word, channel);
                    if (emote == null) {
                        currentText.append(word).append(" ");
                        continue;
                    }
                    // emote found
                    String before = currentText.toString();
                    if (!before.isEmpty()) {
                        ChatTextToken everythingBeforeEmote = new ChatTextToken();
                        everythingBeforeEmote.text = before;
                        everythingBeforeEmote.autoModFlags = textToken.autoModFlags;
                        newTokens.add(everythingBeforeEmote);
                    }
                    ChatEmoticonToken emoteToken = new ChatEmoticonToken();
                    emoteToken.emoticonText = word;
                    emoteToken.emoticonId = "BTTV-" + emote.id;
                    newTokens.add(emoteToken);

                    // prepare next TextToken
                    currentText.setLength(0);
                    currentText.append(' ');
                }
                String before = currentText.toString();
                if (!before.trim().isEmpty()) {
                    ChatTextToken everything = new ChatTextToken();
                    everything.text = before;
                    everything.autoModFlags = textToken.autoModFlags;
                    newTokens.add(everything);
                }
            }

            info.tokens = newTokens.toArray(new ChatMessageToken[0]);

            if (shouldBlock) {
                info.messageType = "bttv-blocked-message";
            } else if (shouldHighlight) {
                info.messageType = "bttv-highlighted-message";
            }
        } catch (Throwable throwable) {
            Log.e("LBTTV", "retokenizeLiveChatMessage: " + throwable.getMessage());
        }
    }

    /**
     * Twitch 32.2.0: called at the end of the ChatMessageInfo constructor
     * (patches/emotes/u46.smali.patch), so every chat message gets the
     * BTTV/FFZ/7TV emotes before Twitch renders it. Must never throw.
     *
     * @noinspection unused
     */
    public static void retokenizeChatMessageInfo(ChatMessageInfo info) {
        try {
            if (info == null || info.tokens == null) {
                return;
            }
            retokenizeLiveChatMessage(info);
        } catch (Throwable t) {
            Log.e("LBTTV", "retokenizeChatMessageInfo failed", t);
        }
        bttv.api.Badges.addToChatMessageInfo(info);
    }

    /**
     * Twitch 32.2.0: tokens of any message model (live chat, VOD chat replay)
     * right after ChatMessageInterface.getTokens() in o86.b. Returns a new
     * list with the emotes, or the original one. Idempotent, never throws.
     *
     * @noinspection unused
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List retokenizeTokens(List tokens) {
        try {
            if (tokens == null || tokens.isEmpty()) {
                return tokens;
            }
            for (Object token : tokens) {
                if (token instanceof tv.twitch.android.shared.chat.pub.messages.data.MessageToken) {
                    return retokenizeReplayTokens(tokens);
                }
            }
            return retokenizeLibraryTokens(tokens);
        } catch (Throwable t) {
            Log.e("LBTTV", "retokenizeTokens failed", t);
            return tokens;
        }
    }

    /**
     * Twitch 32.2.0, o86.b: tokens of tv.twitch.android.shared.chat.pub.messages.data
     * (TextToken(text, flags), EmoticonToken(text, id)), e.g. VOD chat replay.
     */
    private static List<Object> retokenizeReplayTokens(List<Object> tokens) {
        Context ctx = Data.ctx;
        int channel = Data.currentBroadcasterId;
        if (!Emotes.channelHasEmotes(ctx, channel)) {
            return tokens;
        }
        ArrayList<Object> newTokens = new ArrayList<>(tokens.size() + 10);
        boolean changed = false;
        for (Object token : tokens) {
            if (!(token instanceof tv.twitch.android.shared.chat.pub.messages.data.MessageToken.TextToken)) {
                newTokens.add(token);
                continue;
            }
            tv.twitch.android.shared.chat.pub.messages.data.MessageToken.TextToken textToken =
                    (tv.twitch.android.shared.chat.pub.messages.data.MessageToken.TextToken) token;
            String text = textToken.getText();
            if (text == null || text.trim().isEmpty()) {
                newTokens.add(token);
                continue;
            }
            StringBuilder current = new StringBuilder();
            int i = 0;
            while (i < text.length()) {
                int end = text.indexOf(' ', i);
                if (end == -1) {
                    end = text.length();
                }
                String word = text.substring(i, end);
                Emote emote = word.isEmpty() ? null : Emotes.getEmote(ctx, word, channel);
                if (emote == null) {
                    current.append(word);
                } else {
                    if (current.length() > 0) {
                        newTokens.add(new tv.twitch.android.shared.chat.pub.messages.data.MessageToken.TextToken(current.toString(), textToken.getFlags()));
                        current.setLength(0);
                    }
                    newTokens.add(new tv.twitch.android.shared.chat.pub.messages.data.MessageToken.EmoticonToken(word, "BTTV-" + emote.id));
                    changed = true;
                }
                if (end < text.length()) {
                    current.append(' ');
                }
                i = end + 1;
            }
            if (current.length() > 0) {
                newTokens.add(new tv.twitch.android.shared.chat.pub.messages.data.MessageToken.TextToken(current.toString(), textToken.getFlags()));
            }
        }
        return changed ? newTokens : tokens;
    }

    /** chat library tokens (MessageToken dpp: TextToken bpp, EmoteToken yop) */
    private static List<tv.twitch.chat.library.model.MessageToken> retokenizeLibraryTokens(List<tv.twitch.chat.library.model.MessageToken> tokens) {
        try {
            Context ctx = Data.ctx;
            int channel = Data.currentBroadcasterId;
            if (!Emotes.channelHasEmotes(ctx, channel)) {
                return tokens;
            }
            ArrayList<tv.twitch.chat.library.model.MessageToken> newTokens = new ArrayList<>(tokens.size() + 10);
            boolean changed = false;
            for (tv.twitch.chat.library.model.MessageToken token : tokens) {
                if (!isTextToken(token)) {
                    if (isEmoteToken(token) && !newTokens.isEmpty()) {
                        tv.twitch.chat.library.model.MessageToken prev = newTokens.get(newTokens.size() - 1);
                        if (prev != null && !endsWithSpace(prev) && !isEmoteToken(prev) && isTextToken(prev)) {
                            newTokens.add(new tv.twitch.chat.library.model.MessageToken.TextToken(" ", new tv.twitch.chat.library.model.AutoModFlags(0, 0, 0, 0)));
                            changed = true;
                        }
                    }
                    newTokens.add(token);
                    continue;
                }
                tv.twitch.chat.library.model.MessageToken.TextToken textToken = (tv.twitch.chat.library.model.MessageToken.TextToken) token;
                String text = textToken.getText();
                if (text == null || text.trim().isEmpty()) {
                    newTokens.add(token);
                    continue;
                }
                // split on spaces but keep them, so the text is unchanged when no emote is found
                StringBuilder current = new StringBuilder();
                int i = 0;
                while (i < text.length()) {
                    int end = text.indexOf(' ', i);
                    if (end == -1) {
                        end = text.length();
                    }
                    String word = text.substring(i, end);
                    Emote emote = word.isEmpty() ? null : Emotes.getEmote(ctx, word, channel);
                    if (emote == null) {
                        current.append(word);
                    } else {
                        if (current.length() > 0) {
                            newTokens.add(new tv.twitch.chat.library.model.MessageToken.TextToken(current.toString(), textToken.getFlags()));
                            current.setLength(0);
                        }
                        newTokens.add(new tv.twitch.chat.library.model.MessageToken.EmoteToken(word, "BTTV-" + emote.id));
                        changed = true;
                    }
                    if (end < text.length()) {
                        current.append(' ');
                    }
                    i = end + 1;
                }
                if (current.length() > 0) {
                    newTokens.add(new tv.twitch.chat.library.model.MessageToken.TextToken(current.toString(), textToken.getFlags()));
                }
            }
            return changed ? newTokens : tokens;
        } catch (Throwable t) {
            Log.e("LBTTV", "retokenizeTokens failed", t);
            return tokens;
        }
    }

    public static void retokenizeLiveChatMessage(ChatMessageInfo info) {
        Context ctx = Data.ctx;
        int channel = Data.currentBroadcasterId;

        ArrayList<tv.twitch.chat.library.model.MessageToken> newTokens = new ArrayList<>(info.tokens.size() + 10);

        boolean shouldHighlight = false;
        boolean shouldBlock = false;

        for (tv.twitch.chat.library.model.MessageToken token : info.tokens) {
            if (!isTextToken(token)) {
                if (isEmoteToken(token) && !newTokens.isEmpty()) {
                    tv.twitch.chat.library.model.MessageToken prevToken = newTokens.get(newTokens.size() - 1);
                    if (prevToken != null && !endsWithSpace(prevToken)) {
                        tv.twitch.chat.library.model.MessageToken.TextToken spaceToken = new tv.twitch.chat.library.model.MessageToken.TextToken(
                                " ",
                                new tv.twitch.chat.library.model.AutoModFlags(0, 0, 0, 0)
                        );
                        newTokens.add(spaceToken);
                    }
                }
                newTokens.add(token);
                continue;
            }

            tv.twitch.chat.library.model.MessageToken.TextToken textToken = (tv.twitch.chat.library.model.MessageToken.TextToken) token;
            String text = textToken.getText();

            if (text.equals(" ")) {
                // " ".split(" ") will produce an empty array
                // this is why we need to handle this edge-case
                newTokens.add(textToken);
                continue;
            }
            String[] tokens = text.split(" ");

            StringBuilder currentText = new StringBuilder();
            for(String word : tokens) {
                if (Blacklist.shouldBlock(word)) {
                    shouldBlock = true;
                }
                if (Highlight.shouldHighlight(word)) {
                    shouldHighlight = true;
                }
                Emote emote = Emotes.getEmote(ctx, word, channel);
                if (emote == null) {
                    currentText.append(word).append(" ");
                    continue;
                }
                // emote found
                String before = currentText.toString();
                if (!before.isEmpty()) {
                    tv.twitch.chat.library.model.MessageToken.TextToken everythingBeforeEmote = new tv.twitch.chat.library.model.MessageToken.TextToken(before, textToken.getFlags());
                    newTokens.add(everythingBeforeEmote);
                }
                tv.twitch.chat.library.model.MessageToken.EmoteToken emoteToken = new tv.twitch.chat.library.model.MessageToken.EmoteToken(word, "BTTV-" + emote.id);
                newTokens.add(emoteToken);

                // prepare next TextToken
                currentText.setLength(0);
                currentText.append(' ');
            }
            String before = currentText.toString();
            if (!before.trim().isEmpty()) {
                tv.twitch.chat.library.model.MessageToken.TextToken everything = new tv.twitch.chat.library.model.MessageToken.TextToken(
                        before, textToken.getFlags()
                );
                newTokens.add(everything);
            }
        }

        info.tokens = newTokens;

        if (shouldBlock) {
            info.messageType = "bttv-blocked-message";
        } else if (shouldHighlight) {
            info.messageType = "bttv-highlighted-message";
        }
    }

    private static boolean endsWithSpace(@NotNull tv.twitch.chat.library.model.MessageToken token) {
        if (!(token instanceof tv.twitch.chat.library.model.MessageToken.TextToken)) {
            return false;
        }
        tv.twitch.chat.library.model.MessageToken.TextToken textToken = (tv.twitch.chat.library.model.MessageToken.TextToken) token;
        String text = textToken.getText();
        if (text.isEmpty()) {
            return false;
        }
        char lastChar = text.charAt(text.length() - 1);
        return lastChar == ' ';
    }

    private static boolean endsWithSpaceOld(@NotNull tv.twitch.chat.ChatMessageToken token) {
        if (token.type.getValue() != ChatMessageTokenType.Text.getValue()) {
            return false;
        }
        ChatTextToken textToken = (ChatTextToken) token;
        String text = textToken.text;
        if (text.isEmpty()) {
            return false;
        }
        char lastChar = text.charAt(text.length() - 1);
        return lastChar == ' ';
    }

    private static boolean isTextToken(tv.twitch.chat.library.model.MessageToken token) {
        if (token == null) {
            return false;
        }
        return token instanceof tv.twitch.chat.library.model.MessageToken.TextToken;
    }

    private static boolean isTextTokenOld(tv.twitch.chat.ChatMessageToken token) {
        if (token == null) {
            return false;
        }
        return token.type.getValue() == ChatMessageTokenType.Text.getValue();
    }


    private static boolean isEmoteToken(tv.twitch.chat.library.model.MessageToken token) {
        if (token == null) {
            return false;
        }
        return token instanceof tv.twitch.chat.library.model.MessageToken.EmoteToken;
    }

    private static boolean isEmoteTokenOld(tv.twitch.chat.ChatMessageToken token) {
        if (token == null) {
            return false;
        }
        return token.type.getValue() == ChatMessageTokenType.Emoticon.getValue();
    }
}
