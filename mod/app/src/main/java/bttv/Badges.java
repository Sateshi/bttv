package bttv;

import android.graphics.Color;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import tv.twitch.android.models.chat.MessageBadge;
import tv.twitch.chat.library.model.ChatMessageBadge;
import tv.twitch.chat.library.model.ChatMessageInfo;

public class Badges {
    public static final String TAG = "LBTTVBadges";
    public static final String BADGE_VERSION = "bttv-android";

    // userToBadgesMap maps all known users to their badges for all providers
    private static final ConcurrentHashMap<String, List<BTTVBadge>> userToBadgesMap = new ConcurrentHashMap<>();

    /*
    * Appends our badges to the list of badges if the user has any
    */
    /** live chat: ChatMessageInfo.badges, a list of ChatMessageBadge (c36) */
    public static void appendToBadges(ChatMessageInfo chatMessageInfo, List<Object> originalBadges) {
        appendToBadges(chatMessageInfo.userInfo == null ? null : chatMessageInfo.userInfo.userId, originalBadges, true);
    }

    /**
     * Appends the user's badges to the list. live: the list holds ChatMessageBadge
     * (u46.f), otherwise MessageBadge (ChatMessageInterface.getBadges(), VOD replay).
     */
    public static void appendToBadges(String userId, List<Object> originalBadges, boolean live) {
        if (userId == null) {
            return;
        }
        List<BTTVBadge> ourBadges = userToBadgesMap.get(userId);

        if (ourBadges == null) {
            return;
        }

        Log.d(TAG, "appendToBadges(" + userId + "): ourBadges: " + Arrays.toString(ourBadges.toArray()));

        // FFZ supports overwriting badges, so we might have to remove badges from the list later
        ArrayList<String> keysToRemove = new ArrayList<>(1);

        for (int i = 0; i < ourBadges.size(); i++) {
            BTTVBadge badge = ourBadges.get(i);
            String name = userId + "-" + i;
            if (indexOf(originalBadges, name) < 0) { // the message may go through two hooks
                originalBadges.add(live ? new ChatMessageBadge(name, BADGE_VERSION) : new MessageBadge(name, BADGE_VERSION));
            }
            if (badge.removes != null) {
                keysToRemove.add(badge.removes);
            }
        }

        // Remove overwritten badges
        for (String key : keysToRemove) {
            int i = indexOf(originalBadges, key);
            if (i >= 0) {
                originalBadges.remove(i);
            }
        }
    }

    private static int indexOf(List<Object> badges, String name) {
        for (int i = 0; i < badges.size(); i++) {
            String n = nameOf(badges.get(i));
            if (n != null && n.equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    private static String nameOf(Object badge) {
        if (badge instanceof ChatMessageBadge) {
            return ((ChatMessageBadge) badge).name;
        }
        if (badge instanceof MessageBadge) {
            return ((MessageBadge) badge).getName();
        }
        return null;
    }

    public static String getUrl(int _channelId, String badgeName, String badgeVersion) {
        if (!BADGE_VERSION.equals(badgeVersion)) {
            return null;
        }
        Log.d(TAG, "getUrl(" + badgeName + ")");
        String[] split = badgeName.split("-");
        String userId = split[0];
        int ix = Integer.parseInt(split[1]);
        List<BTTVBadge> badges = userToBadgesMap.get(userId);
        if (badges == null) {
            Log.w(TAG, "getUrl: arr not found for " + badgeName);
            return null;
        }
        BTTVBadge badge = badges.get(ix);
        if (badge.bg != null) {
            Log.d(TAG, "getUrl: backgrounds.put(" + badge.url + ", " + badge.bg +")");
            Data.backgrounds.put(badge.url, badge.bg);
        }
        return badge.url;
    }

    public static void getBadges() {
        Network.get(Network.BTTV_API_HOST + "/3/cached/badges", new ResponseHandler(BTTVBadgeKind.BTTV));
        Network.get(Network.FFZ_API_HOST + "/badges/ids", new ResponseHandler(BTTVBadgeKind.FFZ));
        // Since API v3 7TV does cosmetics in an event-driven way,
        // Once a user joins, their presence, along their cosmetics is populated to us
        // this would require us to keep a connection to 7TV and wait for presence updates,
        // which is expensive in terms of CPU usage, so we are not doing that.
        // 7TV Badges are deprecated
        // Network.get(Network.STV_API_HOST + "/cosmetics?user_identifier=twitch_id", new ResponseHandler(BTTVBadgeKind.STV));
        Network.get(Network.CHATTERINO_API_HOST + "/badges", new ResponseHandler(BTTVBadgeKind.Chatterino));
    }

    private static class ResponseHandler implements Network.Callback {
        final BTTVBadgeKind kind;
        ResponseHandler(BTTVBadgeKind kind) {
            this.kind = kind;
        }

        @Override
        public void onFailure(@NonNull IOException e) {
            Log.e(TAG, "onFailure: ", e);
        }

        @Override
        public void onResponse(@NonNull Network.Response response) throws IOException {
            try (Network.Response responseBody = response.body()) {
                if (!response.isSuccessful())
                    throw new IOException("Unexpected code " + response);

                String json = responseBody.string();
                if (kind == BTTVBadgeKind.BTTV) {
                    JSONArray array = new JSONArray(json);
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.getJSONObject(i);
                        JSONObject badgeObj = item.getJSONObject("badge");

                        String userId = item.getString("providerId");
                        String description = badgeObj.getString("description");
                        String url = badgeObj.getString("svg");

                        BTTVBadge badge = new BTTVBadge(description, url);
                        appendBadgeToUser(userId, badge);
                    }
                } else if (kind == BTTVBadgeKind.STV) {
                    JSONObject obj = new JSONObject(json);
                    JSONArray array = obj.getJSONArray("badges");
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.getJSONObject(i);
                        JSONArray urls = item.getJSONArray("urls");
                        String url;
                        String description = item.getString("tooltip");

                        if (urls.length() >= 2) {
                            url = urls.getJSONArray(1).getString(1);
                        } else if (urls.length() >= 1) {
                            url = urls.getJSONArray(0).getString(1);
                        } else {
                            Log.w(TAG, "onResponse: ignoring because missing urls: " + item);
                            continue;
                        }

                        JSONArray usersArr = item.getJSONArray("users");
                        for (int j = 0; j < usersArr.length(); j++) {
                            String userId = usersArr.getString(j);
                            BTTVBadge badge = new BTTVBadge(description, url);
                            appendBadgeToUser(userId, badge);
                        }
                    }
                } else if (kind == BTTVBadgeKind.Chatterino) {
                    JSONObject obj = new JSONObject(json);
                    JSONArray array = obj.getJSONArray("badges");
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.getJSONObject(i);
                        String url;
                        String description = item.getString("tooltip");

                        if (item.has("image2")) {
                            url = item.getString("image2");
                        } else if (item.has("image1")) {
                            url = item.getString("image1");
                        } else {
                            Log.w(TAG, "onResponse: ignoring because missing urls: " + item);
                            continue;
                        }

                        JSONArray usersArr = item.getJSONArray("users");
                        for (int j = 0; j < usersArr.length(); j++) {
                            String userId = usersArr.getString(j);
                            BTTVBadge badge = new BTTVBadge(description, url);
                            appendBadgeToUser(userId, badge);
                        }
                    }

                } else if (kind == BTTVBadgeKind.FFZ) {
                    JSONObject obj = new JSONObject(json);
                    JSONArray badgeArray = obj.getJSONArray("badges");
                    JSONObject usersObj = obj.getJSONObject("users");

                    for (int i = 0; i < badgeArray.length(); i++) {
                        JSONObject badgeObj = badgeArray.getJSONObject(i);
                        String id = badgeObj.getString("id");

                        String description = badgeObj.getString("title");
                        String url = badgeObj.getJSONObject("urls").getString("2");
                        String replaces = badgeObj.getString("replaces");
                        String bg = badgeObj.getString("color");
                        Integer color = Color.parseColor(bg);

                        JSONArray usersArr = usersObj.getJSONArray(id);


                        for (int j = 0; j < usersArr.length(); j++) {
                            String userId = usersArr.getString(j);
                            BTTVBadge badge = new BTTVBadge(description, url, replaces, color);
                            appendBadgeToUser(userId, badge);
                        }
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
                Log.e(TAG, "onResponse: " + e.getMessage(), e);
                throw e;
            } catch (Exception e) {
                e.printStackTrace();
                Log.e(TAG, e.getMessage(), e);
            }
        }

        private static void appendBadgeToUser(String userId, BTTVBadge badge) {
            List<BTTVBadge> existingBadges = userToBadgesMap.get(userId);
            if (existingBadges == null) {
                existingBadges = new ArrayList<>();
            }
            existingBadges.add(badge);
            userToBadgesMap.put(userId, existingBadges);
        }
    }
}

enum BTTVBadgeKind {
    BTTV,
    FFZ,
    STV,
    Chatterino,
}

class BTTVBadge {
    String description;
    String url;
    String removes;
    Integer bg;

    public BTTVBadge(String description, String url) {
        this(description, url, null, null);
    }

    public BTTVBadge(String description, String url, String removes, Integer bg) {
        this.description = description;
        this.url = url;
        this.removes = removes;
        this.bg = bg;
    }
}
