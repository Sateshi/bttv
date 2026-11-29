package bttv;

import android.util.Log;

import org.jetbrains.annotations.NotNull;
import org.json.JSONException;

import java.io.IOException;
import java.util.List;

import bttv.emote.ChannelEmoteData;
import bttv.emote.Emote;
import bttv.emote.Emotes;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Network {

    private static final int GLOBAL_CHANNEL_ID = -2;
    public static final String BTTV_API_HOST = "https://api.betterttv.net";
    public static final String FFZ_API_HOST = "https://api.frankerfacez.com/v1";
    public static final String STV_API_HOST = "https://7tv.io/v3";
    public static final String CHATTERINO_API_HOST = "https://api.chatterino.com";

    // Twitch >= 2x ships OkHttp obfuscated (R8), so the mod cannot call it by
    // name any more: plain HttpURLConnection on a small thread pool instead.
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);

    public interface Callback {
        void onFailure(IOException e);

        void onResponse(Response response) throws IOException;
    }

    /** The parts of okhttp3.Response the mod used. */
    public static final class Response implements AutoCloseable {
        public final String url;
        public final int code;
        private final String text;

        Response(String url, int code, String text) {
            this.url = url;
            this.code = code;
            this.text = text;
        }

        public boolean isSuccessful() {
            return code >= 200 && code < 300;
        }

        public Response body() {
            return this;
        }

        public String string() {
            return text;
        }

        @Override
        public void close() {
        }

        @NotNull
        @Override
        public String toString() {
            return "Response{code=" + code + ", url=" + url + "}";
        }
    }

    public static void get(String url, Callback cb) {
        EXECUTOR.execute(() -> {
            Response response;
            try {
                response = fetch(url);
            } catch (IOException e) {
                cb.onFailure(e);
                return;
            } catch (Throwable t) {
                cb.onFailure(new IOException(t));
                return;
            }
            try {
                cb.onResponse(response);
            } catch (Throwable t) {
                Log.e("LBTTVNetwork", "callback failed for " + url, t);
            }
        });
    }

    private static Response fetch(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "bttv-android");
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            if (in != null) {
                try (InputStream is = in) {
                    byte[] chunk = new byte[16384];
                    int n;
                    while ((n = is.read(chunk)) != -1) {
                        buf.write(chunk, 0, n);
                    }
                }
            }
            return new Response(url, code, new String(buf.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            conn.disconnect();
        }
    }

    private static class ResponseHandler implements Callback {
        private final Emotes.Source source;
        private final int channelId;

        public ResponseHandler(Emotes.Source source, int channelId) {
            Log.d("LBTTV", "ResponseHandler: "  + source.toString() + " ch: " + channelId);
            this.source = source;
            this.channelId = channelId;
        }

        @Override
        public final void onFailure(@NotNull IOException e) {
            Log.e("LBTTVNetworkFail", "Call failed: " + source + " ch: " + channelId, e);
        }

        @Override
        public final void onResponse(Response response) throws IOException {
            Log.d("LBTTVNetwork", "onResponse " + response);
            try (Response responseBody = response.body()) {
                if (!response.isSuccessful())
                    throw new IOException("Unexpected code " + response);

                String json = responseBody.string();


                if (channelId == GLOBAL_CHANNEL_ID) {
                    // Global
                    Emotes.setGlobal(Emote.fromJSONArray(json, source), source);
                } else {
                    // Channel
                    switch (source) {
                        case BTTV:
                            ChannelEmoteData chEmData = ChannelEmoteData.fromJson(json);
                            Emotes.addChannelBTTV(channelId, chEmData);
                            break;
                        case FFZ:
                            List<Emote> emotes = Emote.fromJSONArray(json, source);
                            Emotes.addChannelFFZ(channelId, emotes);
                            break;
                        case STV:
                            emotes = Emote.fromJSONArray(json, source);
                            Emotes.addChannel7TV(channelId, emotes);
                            break;
                        default:
                            Log.e("LBTTVNetwork", "Source unknown!", new Exception());
                    }
                }
            } catch (JSONException e) {
                e.printStackTrace();
                Log.e("LBTTVNetwork", e.getMessage(), e);
            }
        }
    }

    public static void getBTTVGlobalEmotes() {
        get(BTTV_API_HOST + "/3/cached/emotes/global", new ResponseHandler(Emotes.Source.BTTV, GLOBAL_CHANNEL_ID));
    }

    public static void getFFZGlobalEmotes() {
        get(BTTV_API_HOST + "/3/cached/frankerfacez/emotes/global", new ResponseHandler(Emotes.Source.FFZ, GLOBAL_CHANNEL_ID));
    }

    public static void get7TVGlobalEmotes() {
        get(STV_API_HOST + "/emote-sets/global", new ResponseHandler(Emotes.Source.STV, GLOBAL_CHANNEL_ID));
    }

    public static void getBTTVChannelEmotes(int channelId) {
        get(BTTV_API_HOST + "/3/cached/users/twitch/" + channelId, new ResponseHandler(Emotes.Source.BTTV, channelId));
    }

    public static void getFFZChannelEmotes(int channelId) {
        get(BTTV_API_HOST + "/3/cached/frankerfacez/users/twitch/" + channelId,
                new ResponseHandler(Emotes.Source.FFZ, channelId));
    }

    public static void get7TVChannelEmotes(int channelId) {
        get(STV_API_HOST + "/users/twitch/" + channelId,
                new ResponseHandler(Emotes.Source.STV, channelId));
    }

}
