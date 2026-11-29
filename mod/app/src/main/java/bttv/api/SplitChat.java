package bttv.api;

import android.util.Log;
import android.view.View;

public class SplitChat {
    private final static String TAG = "LBTTVSplitChat";

    /**
     * Twitch 32.2.0: end of the generic onBindViewHolder (r4.m / s4.m).
     * adapter implements RecyclerAdapterItemLocator (prw). Never throws.
     *
     * @noinspection unused
     */
    public static void onBind(Object adapter, int position, View itemView) {
        try {
            bttv.SplitChat.onBind(adapter, position, itemView);
        } catch (Throwable t) {
            Log.e(TAG, "onBind: ", t);
        }
    }
}
