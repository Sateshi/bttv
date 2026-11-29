package bttv.emote;

import android.util.Log;

import bttv.Data;
import bttv.Res;
import bttv.ResUtil;
import tv.twitch.android.models.emotes.EmoteCardModel;
import tv.twitch.android.models.emotes.EmoteCardModelResponse;
import tv.twitch.android.models.emotes.EmoteCardType;

/**
 * Emote card (the sheet shown when an emote of a chat message is tapped) for
 * BTTV/FFZ/7TV emotes, whose ids ("BTTV-<id>") Twitch's GQL API does not know.
 */
public class EmoteCardUtil {
    private static final String TAG = "LBTTVEmoteCardUtil";

    /**
     * Twitch 32.2.0: start of EmoteCardPresenter.B2 (fetches the card). Returns
     * an EmoteCardModelResponse.Success for our emotes, null to let Twitch ask GQL.
     */
    public static EmoteCardModelResponse getEmoteResponseOrNull(String emoteId) {
        String id = emoteId == null ? null : EmoteUrlUtil.extractBTTVId(emoteId);
        if (id == null) {
            return null;
        }
        Emote emote = Emotes.getEmoteById(id);
        if (emote == null) {
            Log.w(TAG, "unknown emote " + emoteId);
            return null; // Twitch shows its error state
        }
        EmoteCardModel model = new EmoteCardModel.GenericEmoteCardModel(
                emoteId,
                emote.code,
                emote.getAssetType(),
                EmoteCardType.GenericEmoteCardType.Global.INSTANCE
        );
        return new EmoteCardModelResponse.Success(model);
    }

    /**
     * Twitch 32.2.0: description under the emote name (EmoteCardPresenter.D2).
     * Returns null for Twitch emotes.
     */
    public static String getEmoteDescription(String emoteId) {
        String id = emoteId == null ? null : EmoteUrlUtil.extractBTTVId(emoteId);
        if (id == null) {
            return null;
        }
        String fallback = ResUtil.getLocaleString(Data.ctx, Res.strings.bttv_emote_added_by_bttv);
        Emote emote = Emotes.getEmoteById(id);
        if (emote == null || emote.owner == null) {
            return fallback; // BTTV emotes have no owner
        }
        Res.strings template;
        switch (emote.source) {
            case STV:
                template = Res.strings.bttv_emote_added_by_bttv_stv;
                break;
            case FFZ:
                template = Res.strings.bttv_emote_added_by_bttv_ffz;
                break;
            default:
                return fallback;
        }
        return String.format(ResUtil.getLocaleString(Data.ctx, template), emote.owner);
    }
}
