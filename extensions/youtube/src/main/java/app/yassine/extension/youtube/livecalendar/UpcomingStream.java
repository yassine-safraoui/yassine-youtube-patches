/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * An upcoming live stream or Premiere.
 */
record UpcomingStream(String videoId, String title, String channel, long startMillis, long endMillis) {
    private static final String PLAYER_URL = "https://youtubei.googleapis.com/youtubei/v1/player"
            + "?prettyPrint=false"
            + "&fields=playabilityStatus.liveStreamability.liveStreamabilityRenderer.offlineSlate"
            + ".liveStreamOfflineSlateRenderer.scheduledStartTime"
            + ",microformat.playerMicroformatRenderer.liveBroadcastDetails.startTimestamp"
            + ",videoDetails.title,videoDetails.author,videoDetails.lengthSeconds";
    private static final int TIMEOUT_MILLIS = 10_000;

    /** Live streams have no planned end. */
    private static final long DEFAULT_LENGTH_MILLIS = TimeUnit.HOURS.toMillis(1);

    CalendarEvent.Details details() {
        return new CalendarEvent.Details(title, startMillis);
    }

    /**
     * Must be called off the main thread.
     *
     * @return The stream, or null if the request failed or the video has no planned start.
     */
    static UpcomingStream fetch(String videoId) {
        try {
            return parse(videoId, request(videoId));
        } catch (IOException | JSONException ex) {
            Log.w(LiveCalendar.TAG, "Could not fetch " + videoId, ex);
            return null;
        }
    }

    /**
     * Sent as the website and without the account of the user, which is enough to get the planned start.
     */
    private static JSONObject request(String videoId) throws IOException, JSONException {
        Locale locale = Locale.getDefault();
        JSONObject client = new JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", "2.20250101.00.00")
                .put("hl", locale.getLanguage().isEmpty() ? "en" : locale.getLanguage())
                .put("gl", locale.getCountry().isEmpty() ? "US" : locale.getCountry());
        byte[] body = new JSONObject()
                .put("context", new JSONObject().put("client", client))
                .put("videoId", videoId)
                .toString().getBytes(StandardCharsets.UTF_8);

        HttpURLConnection connection = (HttpURLConnection) new URL(PLAYER_URL).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Response code " + connection.getResponseCode());
            }

            ByteArrayOutputStream response = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[8192];
                for (int count; (count = input.read(buffer)) != -1; ) {
                    response.write(buffer, 0, count);
                }
            }
            return new JSONObject(response.toString("UTF-8"));
        } finally {
            connection.disconnect();
        }
    }

    static UpcomingStream parse(String videoId, JSONObject response) {
        JSONObject details = response.optJSONObject("videoDetails");
        final long startMillis = getStartMillis(response);
        if (details == null || startMillis == 0) {
            return null;
        }

        // Zero for live streams, and the length of the video for Premieres.
        final long lengthMillis = TimeUnit.SECONDS.toMillis(details.optLong("lengthSeconds"));
        return new UpcomingStream(videoId, details.optString("title"), details.optString("author"),
                startMillis, startMillis + (lengthMillis > 0 ? lengthMillis : DEFAULT_LENGTH_MILLIS));
    }

    private static long getStartMillis(JSONObject response) {
        JSONObject node = response;
        for (String key : new String[]{"playabilityStatus", "liveStreamability", "liveStreamabilityRenderer",
                "offlineSlate", "liveStreamOfflineSlateRenderer"}) {
            node = node == null ? null : node.optJSONObject(key);
        }
        final long startSeconds = node == null ? 0 : node.optLong("scheduledStartTime");
        if (startSeconds > 0) {
            return TimeUnit.SECONDS.toMillis(startSeconds);
        }

        // Also present if the server asks to sign in to play the video.
        node = response;
        for (String key : new String[]{"microformat", "playerMicroformatRenderer", "liveBroadcastDetails"}) {
            node = node == null ? null : node.optJSONObject(key);
        }
        String start = node == null ? "" : node.optString("startTimestamp");
        return start.isEmpty() ? 0 : OffsetDateTime.parse(start).toInstant().toEpochMilli();
    }
}
