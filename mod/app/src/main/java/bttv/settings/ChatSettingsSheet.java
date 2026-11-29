package bttv.settings;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import bttv.Res;
import bttv.ResUtil;

/**
 * "BTTV" section at the bottom of the chat settings bottom sheet (chat_settings_bottom_sheet,
 * view delegate eo6 in Twitch 32.2.0): the toggles that make sense while watching, and a link
 * to the full BTTV settings screen.
 */
public class ChatSettingsSheet {
    private static final String TAG = "LBTTVChatSettingsSheet";

    private static final Settings[] TOGGLES = {
            Settings.BTTVEmotesEnabled,
            Settings.FFZEmotesEnabled,
            Settings.SevenTVEmotesEnabled,
            Settings.SplitChatEnabled,
            Settings.ShowDeletedMessagesEnabled,
            Settings.AutoRedeemChannelPointsEnabled,
            Settings.AnonChatEnabled,
    };

    public static void fill(View root) {
        Context ctx = root.getContext();
        int containerId = ResUtil.getResourceId(ctx, "bttv_chat_settings_bs_container", "id");
        View found = containerId == 0 ? null : root.findViewById(containerId);
        if (!(found instanceof LinearLayout)) {
            Log.w(TAG, "container not found");
            return;
        }
        LinearLayout container = (LinearLayout) found;
        container.removeAllViews();
        for (Settings setting : TOGGLES) {
            if (setting.entry instanceof UserPreferences.Entry.BoolEntry) {
                container.addView(toggle(ctx, setting), matchWidth());
            }
        }
        container.addView(link(ctx), matchWidth());
    }

    private static View toggle(final Context ctx, final Settings setting) {
        final UserPreferences.Entry.BoolEntry entry = (UserPreferences.Entry.BoolEntry) setting.entry;
        Switch sw = new Switch(ctx);
        sw.setText(text(ctx, entry.primaryTextResource));
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        sw.setTextColor(textColor(ctx));
        sw.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14));
        sw.setChecked(entry.get(ctx).get());
        sw.setOnCheckedChangeListener((button, checked) -> {
            entry.set(ctx, new UserPreferences.Entry.BoolValue(checked));
            if (setting == Settings.AnonChatEnabled) {
                bttv.api.AnonChat.reconnect(checked);
            }
        });
        return sw;
    }

    private static View link(final Context ctx) {
        TextView link = new TextView(ctx);
        link.setText(allSettingsLabel(ctx) + "  ›");
        link.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        link.setTextColor(textColor(ctx));
        link.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14));
        link.setOnClickListener(v -> {
            Intent intent = new Intent(ctx, SettingsActivity.class);
            if (!(ctx instanceof android.app.Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            ctx.startActivity(intent);
        });
        return link;
    }

    private static String allSettingsLabel(Context ctx) {
        String lang = ctx.getResources().getConfiguration().getLocales().get(0).getLanguage();
        return "fr".equals(lang) ? "Tous les réglages BTTV" : "All BTTV settings";
    }

    private static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static int textColor(Context ctx) {
        int night = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_NO ? 0xFF0E0E10 : 0xFFEFEFF1;
    }

    private static String text(Context ctx, Res.strings key) {
        if (key == null) {
            return "";
        }
        String s = ResUtil.getLocaleString(ctx, key);
        return s == null ? key.name() : s;
    }

    private static int dp(Context ctx, int v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density);
    }
}
