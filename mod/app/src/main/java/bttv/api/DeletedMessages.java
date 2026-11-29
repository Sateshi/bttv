package bttv.api;

import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.SpannedString;
import android.text.style.StyleSpan;

import bttv.Data;
import bttv.Res;
import bttv.ResUtil;
import bttv.settings.Settings;


public class DeletedMessages {

    /** Must never throw: called from Twitch's deleted message rendering (a300.k). */
    public static Spanned reSpan(Spanned original) {
        try {
            return reSpanUnsafe(original);
        } catch (Throwable t) {
            android.util.Log.e("LBTTVDeletedMessages", "reSpan failed", t);
            return null;
        }
    }

    private static Spanned reSpanUnsafe(Spanned original) {
        if (!ResUtil.getBooleanFromSettings(Settings.ShowDeletedMessagesEnabled)) {
            return null;
        }

        String removedByModText = ResUtil.getLocaleString(Data.ctx, Res.strings.bttv_removed_by_mod);
        if (original == null || original.toString().endsWith("(" + removedByModText + ")")) {
            return original; // already marked (the span is rebuilt on every bind)
        }
        SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder(original);
        SpannableString postFix = new SpannableString("(" + removedByModText + ")");
        postFix.setSpan(new StyleSpan(Typeface.ITALIC), 0, postFix.length(), 0);
        spannableStringBuilder.append(postFix);

        return new SpannedString(spannableStringBuilder);
    }
}
