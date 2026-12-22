/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * A tap that turns the reminder of a video on or off.
 */
record ReminderTap(String videoId, boolean isAdd) {
    private static final int ADD_COMMAND = 123790168;
    private static final int REMOVE_COMMAND = 124510444;
    private static final int COMMAND_PARAMS = 1;
    private static final int PARAMS_VIDEO_ID = 1;

    /**
     * Only the command itself is checked and not the commands nested in it, because the 'Set reminder'
     * snackbar shown after turning a reminder off has the command that turns it on again.
     *
     * @return The tap, or null if the command is not of a reminder.
     */
    static ReminderTap parse(byte[] command) {
        byte[] reminder = ProtoMessage.getField(command, ADD_COMMAND);
        final boolean isAdd = reminder != null;
        if (!isAdd) {
            reminder = ProtoMessage.getField(command, REMOVE_COMMAND);
        }
        byte[] params = reminder == null ? null : ProtoMessage.getField(reminder, COMMAND_PARAMS);
        if (params == null) return null;

        // The padding is URL encoded.
        String base64 = new String(params, StandardCharsets.UTF_8).replace("%3D", "").replace("=", "");
        byte[] videoId = ProtoMessage.getField(Base64.getUrlDecoder().decode(base64), PARAMS_VIDEO_ID);
        return videoId == null ? null : new ReminderTap(new String(videoId, StandardCharsets.UTF_8), isAdd);
    }
}
