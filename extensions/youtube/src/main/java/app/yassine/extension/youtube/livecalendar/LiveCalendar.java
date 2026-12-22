/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import com.google.protobuf.MessageLite;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.yassine.extension.youtube.livecalendar.DeviceCalendar.CalendarInfo;

/**
 * Offers to add an upcoming live stream to the calendar of the device when its reminder is turned on,
 * and to remove it when the reminder is turned off.
 */
@SuppressWarnings("unused")
public final class LiveCalendar {
    static final String TAG = "LiveCalendar";

    private static final String[] PERMISSIONS = {
            Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR
    };
    private static final int PERMISSION_REQUEST_CODE = 0x4C43;

    private static final String PREFERENCES = "yassine_live_calendar";
    private static final String CALENDAR_ID = "calendar_id";
    private static final String WAS_DENIED = "was_denied";

    private static final Handler MAIN_THREAD = new Handler(Looper.getMainLooper());
    private static final ExecutorService BACKGROUND = Executors.newCachedThreadPool();

    /** The activity of each command router. */
    private static final Map<Object, WeakReference<Activity>> ACTIVITIES =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** The last tap, to not ask about a reminder that was changed again while its video was fetched. */
    private static volatile ReminderTap lastTap;

    /** Replaced by the next one, so repeated taps do not queue. Used on the main thread only. */
    private static Toast lastToast;

    /**
     * Injection point.
     * Called when an activity creates its command router.
     */
    public static void setActivity(Object router, Activity activity) {
        ACTIVITIES.put(router, new WeakReference<>(activity));
    }

    /**
     * Injection point.
     * Called for each command the command router of an activity runs.
     */
    public static void onCommand(Object router, MessageLite command) {
        try {
            WeakReference<Activity> reference = ACTIVITIES.get(router);
            Activity activity = reference == null ? null : reference.get();
            if (activity == null || command == null) return;

            ReminderTap tap = ReminderTap.parse(command.toByteArray());
            if (tap == null) return;

            lastTap = tap;
            inBackground(activity, () -> {
                if (tap.isAdd()) {
                    onReminderAdded(activity, tap);
                } else {
                    onReminderRemoved(activity, tap);
                }
            });
        } catch (Exception ex) {
            Log.e(TAG, "Could not read a command", ex);
        }
    }

    private static void onReminderAdded(Activity activity, ReminderTap tap) {
        UpcomingStream stream = UpcomingStream.fetch(tap.videoId());
        if (stream == null) {
            showToast(activity, Strings.NO_START_TIME);
            return;
        }

        showAddSheet(activity, tap, stream, null);
    }

    /**
     * Must be called off the main thread.
     *
     * @param picked The calendar the user picked for this stream, or null to suggest one.
     */
    private static void showAddSheet(Activity activity, ReminderTap tap, UpcomingStream stream, CalendarInfo picked) {
        if (!hasPermissions(activity)) {
            showSheet(activity, tap, () -> LiveCalendarSheet.showAccess(activity, stream,
                    () -> requestAccess(activity),
                    // Short, as it can cover the button that allows the access.
                    () -> showToast(activity, Strings.ACCESS_FIRST, Toast.LENGTH_SHORT),
                    () -> isAccessAllowed(activity),
                    () -> inBackground(activity, () -> showAddSheet(activity, tap, stream, null))));
            return;
        }

        List<CalendarInfo> calendars = getCalendars(activity);
        if (calendars.isEmpty()) {
            showToast(activity, Strings.NONE);
            return;
        }
        List<CalendarEvent> duplicates = findDuplicates(activity, stream);
        Set<Long> usedIds = getCalendarIds(duplicates);
        CalendarInfo calendar = picked != null
                ? picked
                : DeviceCalendar.getSuggested(calendars, getSavedCalendar(activity), usedIds);

        showSheet(activity, tap, () -> LiveCalendarSheet.showAdd(activity, stream, calendar, duplicates,
                calendars.size() < 2 ? null : () -> LiveCalendarSheet.showPicker(
                        activity, calendars, calendar.id(), usedIds, newPicked -> {
                            // A calendar for another copy does not replace the usual calendar.
                            if (usedIds.isEmpty()) {
                                saveCalendar(activity, newPicked.id());
                            }
                            inBackground(activity, () -> showAddSheet(activity, tap, stream, newPicked));
                        }),
                () -> inBackground(activity, () -> addEvent(activity, calendar, stream))));
    }

    private static void addEvent(Activity activity, CalendarInfo calendar, UpcomingStream stream) {
        new DeviceCalendar(activity).addEvent(calendar.id(), stream);
        showToast(activity, String.format(Strings.ADDED, calendar.name()));
    }

    private static List<CalendarInfo> getCalendars(Activity activity) {
        return new DeviceCalendar(activity).getWritableCalendars();
    }

    private static List<CalendarEvent> findDuplicates(Activity activity, UpcomingStream stream) {
        return CalendarEvent.getDuplicates(new DeviceCalendar(activity).findEvents(stream.videoId()),
                stream.videoId(), stream.details());
    }

    private static Set<Long> getCalendarIds(List<CalendarEvent> events) {
        Set<Long> ids = new HashSet<>();
        for (CalendarEvent event : events) {
            ids.add(event.calendarId());
        }
        return ids;
    }

    private static void onReminderRemoved(Activity activity, ReminderTap tap) {
        // Without the permissions, no event was added.
        if (!hasPermissions(activity)) return;

        DeviceCalendar calendar = new DeviceCalendar(activity);
        CalendarEvent event = CalendarEvent.getSurest(calendar.findEvents(tap.videoId()), tap.videoId());
        if (event != null) {
            showRemoveSheet(activity, tap, calendar, event, false);
        }
    }

    /**
     * Must be called off the main thread.
     *
     * @param isAnother If an event of the same stream was just removed.
     */
    private static void showRemoveSheet(Activity activity, ReminderTap tap, DeviceCalendar calendar, CalendarEvent event,
                                        boolean isAnother) {
        String videoId = tap.videoId();
        CalendarEvent.Match match = event.getMatch(videoId);
        // Without a marker, the event can only be compared with the stream itself.
        UpcomingStream stream = match == CalendarEvent.Match.LINKED ? UpcomingStream.fetch(videoId) : null;
        CalendarEvent.Details expected = stream == null ? event.original() : stream.details();

        showSheet(activity, tap, () -> LiveCalendarSheet.showRemove(activity, event, match, expected, isAnother,
                () -> inBackground(activity, () -> {
                    if (!calendar.removeEvent(event.id())) {
                        showToast(activity, Strings.FAILED);
                        return;
                    }
                    showToast(activity, Strings.REMOVED);

                    // The stream can be added more than once. Less sure events are not asked about
                    // after a surer one, as the event of the stream is already removed.
                    CalendarEvent next = CalendarEvent.getSurest(calendar.findEvents(videoId), videoId);
                    if (next != null && next.getMatch(videoId) == match) {
                        showRemoveSheet(activity, tap, calendar, next, true);
                    }
                })));
    }

    private static void showSheet(Activity activity, ReminderTap tap, Runnable show) {
        MAIN_THREAD.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed() || tap != lastTap) return;
            show.run();
        });
    }

    private static void inBackground(Activity activity, Runnable action) {
        BACKGROUND.execute(() -> {
            try {
                action.run();
            } catch (Exception ex) {
                Log.e(TAG, "Could not use the calendar", ex);
                showToast(activity, Strings.FAILED);
            }
        });
    }

    private static void showToast(Context context, String text) {
        showToast(context, text, Toast.LENGTH_LONG);
    }

    private static void showToast(Context context, String text, int duration) {
        Context app = context.getApplicationContext();
        MAIN_THREAD.post(() -> {
            if (lastToast != null) lastToast.cancel();
            lastToast = Toast.makeText(app, text, duration);
            lastToast.show();
        });
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private static long getSavedCalendar(Context context) {
        return getPreferences(context).getLong(CALENDAR_ID, -1);
    }

    private static void saveCalendar(Context context, long id) {
        getPreferences(context).edit().putLong(CALENDAR_ID, id).apply();
    }

    private static boolean hasPermissions(Context context) {
        for (String permission : PERMISSIONS) {
            if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    /**
     * Android no longer shows its dialog after the user denied the access twice,
     * so the settings of the app are opened then.
     */
    private static void requestAccess(Activity activity) {
        // It would cover the button of the system dialog.
        if (lastToast != null) lastToast.cancel();

        final boolean canAskAgain = activity.shouldShowRequestPermissionRationale(PERMISSIONS[0]);
        if (!canAskAgain && getPreferences(activity).getBoolean(WAS_DENIED, false)) {
            showToast(activity, Strings.ACCESS_SETTINGS);
            activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", activity.getPackageName(), null)));
            return;
        }
        activity.requestPermissions(PERMISSIONS, PERMISSION_REQUEST_CODE);
    }

    private static boolean isAccessAllowed(Activity activity) {
        final boolean isAllowed = hasPermissions(activity);
        // Android only wants a reason to be shown if the user denied the access once.
        if (isAllowed || activity.shouldShowRequestPermissionRationale(PERMISSIONS[0])) {
            getPreferences(activity).edit().putBoolean(WAS_DENIED, !isAllowed).apply();
        }
        return isAllowed;
    }

    private LiveCalendar() {
    }
}
