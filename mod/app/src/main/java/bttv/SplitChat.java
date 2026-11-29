package bttv;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.util.Map;
import java.util.WeakHashMap;

import bttv.settings.Settings;
import tv.twitch.android.core.adapters.RecyclerAdapterItemLocator;

/**
 * Split chat: every other chat message gets a slightly different background.
 *
 * Twitch 32.2.0: called at the end of the generic onBindViewHolder of Twitch's
 * adapters (r4.m / s4.m), so it sees every list of the app. Only views whose
 * root is chat_message_container (layout chat_message_item: live chat
 * messages) or chomment_root_view (chomment_list_item: VOD chat replay) are
 * touched.
 *
 * The chat buffer drops its oldest messages, so the adapter position of a
 * message changes over time and its parity can't be used. Instead each item
 * remembers whether it is tinted, and a new item takes the opposite of the
 * item above it (or below it, when scrolling up into older messages).
 */
public class SplitChat {
    private static final String TAG = "LBTTVSplitChat";

    private static final int TINT_DARK = 0x14FFFFFF;  // white, 8 %
    private static final int TINT_LIGHT = 0x14000000; // black, 8 %

    private static final Map<Object, Boolean> tinted = new WeakHashMap<>();
    private static int containerId = 0;
    private static int chommentRootId = 0;

    public static void onBind(Object adapter, int position, View itemView) {
        if (itemView == null) {
            return;
        }
        Context context = itemView.getContext();
        if (containerId == 0) {
            containerId = ResUtil.getResourceId(context, "chat_message_container", "id");
            chommentRootId = ResUtil.getResourceId(context, "chomment_root_view", "id");
        }
        int id = itemView.getId();
        if (id == 0 || (id != containerId && id != chommentRootId)) {
            return;
        }
        if (id == chommentRootId) {
            // VOD replay: Twitch always sets the root's background (x27.i), tint the text instead
            if (!(itemView instanceof android.view.ViewGroup) || ((android.view.ViewGroup) itemView).getChildCount() == 0) {
                return;
            }
            itemView = ((android.view.ViewGroup) itemView).getChildAt(0);
        }
        if (!ResUtil.getBooleanFromSettings(Settings.SplitChatEnabled)) {
            reset(itemView);
            return;
        }
        Drawable bg = itemView.getBackground();
        if (bg != null && !isOurs(bg)) {
            // Twitch gave this message its own background (mention, highlight...)
            return;
        }

        boolean tint;
        synchronized (tinted) {
            Object item = itemAt(adapter, position);
            if (item == null) {
                return;
            }
            Boolean known = tinted.get(item);
            if (known == null) {
                Boolean above = position > 0 ? tinted.get(itemAt(adapter, position - 1)) : null;
                if (above != null) {
                    known = !above;
                } else {
                    Boolean below = tinted.get(itemAt(adapter, position + 1));
                    known = below != null ? !below : (position % 2 == 1);
                }
                tinted.put(item, known);
            }
            tint = known;
        }

        if (tint) {
            itemView.setBackgroundColor(isNight(context) ? TINT_DARK : TINT_LIGHT);
        } else {
            reset(itemView);
        }
    }

    private static Object itemAt(Object adapter, int position) {
        if (position < 0 || !(adapter instanceof RecyclerAdapterItemLocator)) {
            return null;
        }
        try {
            return ((RecyclerAdapterItemLocator) adapter).getItemAtPosition(position);
        } catch (Throwable t) {
            return null; // out of range
        }
    }

    private static boolean isNight(Context context) {
        int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode != Configuration.UI_MODE_NIGHT_NO;
    }

    private static boolean isOurs(Drawable bg) {
        if (!(bg instanceof ColorDrawable)) {
            return false;
        }
        int color = ((ColorDrawable) bg).getColor();
        return color == TINT_DARK || color == TINT_LIGHT;
    }

    private static void reset(View view) {
        Drawable bg = view.getBackground();
        if (bg != null && isOurs(bg)) {
            view.setBackground(null);
        }
    }
}
