package bttv.api;

import android.text.Layout;
import android.text.Spannable;
import android.text.style.ClickableSpan;
import android.text.style.ReplacementSpan;
import android.util.Log;
import android.view.MotionEvent;
import android.widget.TextView;

import bttv.emote.EmoteCardUtil;

/** Twitch 32.2.0 hooks of the emote card. Never throw. */
public class EmoteCard {
    private static final String TAG = "LBTTVEmoteCard";

    /**
     * Start of EmoteCardPresenter.B2(emoteId, ...): the card model of a
     * BTTV/FFZ/7TV emote (EmoteCardModelResponse llf), or null for Twitch emotes.
     *
     * @noinspection unused
     */
    public static Object getResponse(String emoteId) {
        try {
            return EmoteCardUtil.getEmoteResponseOrNull(emoteId);
        } catch (Throwable t) {
            Log.e(TAG, "getResponse " + emoteId, t);
            return null;
        }
    }

    /**
     * EmoteCardPresenter.D2: description shown under the emote name, or null
     * to keep Twitch's.
     *
     * @noinspection unused
     */
    public static String getDescription(String emoteId) {
        try {
            return EmoteCardUtil.getEmoteDescription(emoteId);
        } catch (Throwable t) {
            Log.e(TAG, "getDescription " + emoteId, t);
            return null;
        }
    }

    /**
     * Chat message movement method (pdo.onTouchEvent), before Twitch hands the
     * touch to LinkMovementMethod.
     *
     * An emote is an image (ReplacementSpan) over its text, with a ClickableSpan
     * over the same range. A tap on the left half of the image resolves to the
     * emote's start offset, where the ClickableSpan of what precedes it (the user
     * name when the message starts with the emote) also ends, and
     * LinkMovementMethod clicks the first span it finds: the user card opens
     * instead of the emote card. Here the touch is matched against the drawn
     * image instead. Returns true when a span was clicked.
     *
     * @noinspection unused
     */
    public static boolean onTouch(TextView widget, Spannable buffer, MotionEvent event) {
        try {
            if (event.getAction() != MotionEvent.ACTION_UP || widget == null || buffer == null) {
                return false;
            }
            Layout layout = widget.getLayout();
            if (layout == null) {
                return false;
            }
            float x = event.getX() - widget.getTotalPaddingLeft() + widget.getScrollX();
            int y = (int) event.getY() - widget.getTotalPaddingTop() + widget.getScrollY();
            int line = layout.getLineForVertical(y);
            int lineStart = layout.getLineStart(line);
            int lineEnd = layout.getLineEnd(line);
            for (ReplacementSpan image : buffer.getSpans(lineStart, lineEnd, ReplacementSpan.class)) {
                int start = buffer.getSpanStart(image);
                int end = buffer.getSpanEnd(image);
                if (start < lineStart || end > lineEnd) {
                    continue;
                }
                float left = layout.getPrimaryHorizontal(start);
                float right = end >= lineEnd ? layout.getLineRight(line) : layout.getPrimaryHorizontal(end);
                if (x < Math.min(left, right) || x > Math.max(left, right)) {
                    continue;
                }
                for (ClickableSpan link : buffer.getSpans(start, end, ClickableSpan.class)) {
                    if (buffer.getSpanStart(link) == start && buffer.getSpanEnd(link) == end) {
                        link.onClick(widget);
                        return true;
                    }
                }
                return false; // an image without its own link: keep Twitch's behaviour
            }
            return false;
        } catch (Throwable t) {
            Log.e(TAG, "onTouch", t);
            return false;
        }
    }
}
