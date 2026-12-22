/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import app.yassine.extension.youtube.livecalendar.CalendarEvent.Match;
import app.yassine.extension.youtube.livecalendar.DeviceCalendar.CalendarInfo;

/**
 * The bottom sheets of {@link LiveCalendar}. They have no cancel button,
 * as a swipe down, a tap outside or the back gesture closes them like the menus of the app.
 */
final class LiveCalendarSheet {
    private static final int MONTH_COLOR_DARK = 0xFFFF6B62;
    private static final int MONTH_COLOR_LIGHT = 0xFFCC0000;
    private static final float LOCKED_ALPHA = 0.45f;

    /**
     * @param calendar         The calendar the stream is added to.
     * @param duplicates       The events of the stream that are already in the calendars.
     * @param onChangeCalendar Runs when the calendar is tapped, or null if there is no other calendar.
     */
    static void showAdd(Activity activity, UpcomingStream stream, CalendarInfo calendar,
                        List<CalendarEvent> duplicates, Runnable onChangeCalendar, Runnable onAdd) {
        Ui.setTheme(activity);
        LinearLayout sheet = createSheet(activity);
        Dialog dialog = new SlideSheet(activity, sheet);

        Set<String> usedNames = new LinkedHashSet<>();
        boolean isDuplicate = false;
        for (CalendarEvent event : duplicates) {
            usedNames.add(event.calendarName());
            isDuplicate |= event.calendarId() == calendar.id();
        }
        if (isDuplicate) {
            addQuestion(sheet, Strings.DUPLICATE, Strings.DUPLICATE_NOTE);
        } else if (!duplicates.isEmpty()) {
            addQuestion(sheet, Strings.ANOTHER,
                    String.format(Strings.ANOTHER_NOTE, String.join(", ", usedNames)));
        }

        addHeader(sheet, stream.title(), stream.channel(), stream.startMillis());
        addCalendarCard(sheet, calendar, onChangeCalendar == null ? null : () -> {
            dialog.dismiss();
            onChangeCalendar.run();
        });
        addButton(sheet, isDuplicate ? Strings.ADD_AGAIN : Strings.ADD,
                !isDuplicate, dialog, onAdd);
        dialog.show();
    }

    /**
     * Shows the stream with a card that asks for access to the calendars in the place of the calendar.
     * The sheet stays open behind the system dialog, so nothing is lost if the access is not allowed.
     *
     * @param onAllow   Runs when the user wants to allow the access.
     * @param onLocked  Runs when the user tries to add the stream before that.
     * @param isAllowed If the access is allowed.
     * @param onAllowed Runs once the access is allowed and the sheet closes.
     */
    static void showAccess(Activity activity, UpcomingStream stream, Runnable onAllow, Runnable onLocked,
                           BooleanSupplier isAllowed, Runnable onAllowed) {
        Ui.setTheme(activity);
        LinearLayout sheet = createSheet(activity);
        SlideSheet dialog = new SlideSheet(activity, sheet);

        addHeader(sheet, stream.title(), stream.channel(), stream.startMillis());
        View card = createAccessCard(activity, onAllow);
        sheet.addView(card, fullWidth(Ui.dp(20)));

        Button button = Ui.createButton(activity, Strings.ADD, false, () -> {
            onLocked.run();
            Ui.flash(card, Ui.dp(12));
        });
        button.setAlpha(LOCKED_ALPHA);
        addButton(sheet, button);

        dialog.setOnFocus(() -> {
            if (isAllowed.getAsBoolean()) {
                dialog.dismiss();
                onAllowed.run();
            }
        });
        dialog.show();
    }

    /**
     * @param expected  What the event should have, or null if it is not known.
     * @param isAnother If an event of the same stream was just removed.
     */
    static void showRemove(Activity activity, CalendarEvent event, Match match,
                           CalendarEvent.Details expected, boolean isAnother, Runnable onRemove) {
        Ui.setTheme(activity);
        LinearLayout sheet = createSheet(activity);
        Dialog dialog = new SlideSheet(activity, sheet);

        final boolean isSure = match == Match.EXACT;
        if (isAnother || !isSure) {
            addQuestion(sheet,
                    isAnother ? Strings.REMOVE_ANOTHER : Strings.REMOVE_UNSURE,
                    isSure ? null : match == Match.EDITED
                            ? Strings.EDITED_NOTE
                            : Strings.LINKED_NOTE);
        }
        addHeader(sheet, event.title(), event.calendarName(), event.startMillis());
        if (!isSure && expected != null) {
            addDifferences(sheet, event.details(), expected, match == Match.EDITED);
        }
        addButton(sheet, Strings.REMOVE, isSure, dialog, onRemove);
        dialog.show();
    }

    /**
     * @param usedIds The calendars that already have the stream.
     */
    static void showPicker(Activity activity, List<CalendarInfo> calendars, long selectedId,
                           Set<Long> usedIds, Consumer<CalendarInfo> onPicked) {
        Ui.setTheme(activity);
        LinearLayout sheet = SlideSheet.createPanel(activity);
        Dialog dialog = new SlideSheet(activity, sheet);

        TextView title = createText(activity, Strings.CHOOSE, 18, true);
        title.setPadding(Ui.dp(20), Ui.dp(16), Ui.dp(20), Ui.dp(8));
        sheet.addView(title);

        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, Ui.dp(12));
        for (CalendarInfo calendar : calendars) {
            LinearLayout row = createCalendarRow(activity, calendar);
            row.setPadding(Ui.dp(20), Ui.dp(12), Ui.dp(20), Ui.dp(12));
            if (usedIds.contains(calendar.id())) {
                TextView used = Ui.createSecondaryText(activity, Strings.USED, 14);
                used.setPadding(Ui.dp(12), 0, Ui.dp(4), 0);
                row.addView(used);
            }
            if (calendar.id() == selectedId) {
                row.addView(Ui.createCheckmark(activity), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
                row.setSelected(true);
            }
            setRowClick(row, () -> {
                dialog.dismiss();
                onPicked.accept(calendar);
            });
            list.addView(row);
        }
        ScrollView scrollView = new ScrollView(activity);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.addView(list);
        sheet.addView(scrollView);
        dialog.show();
    }

    private static LinearLayout createSheet(Context context) {
        LinearLayout sheet = SlideSheet.createPanel(context);
        sheet.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(20));
        return sheet;
    }

    private static void addQuestion(LinearLayout sheet, String question, String note) {
        Context context = sheet.getContext();
        sheet.addView(createText(context, question, 20, true), fullWidth(Ui.dp(16)));
        if (note != null) {
            TextView noteView = Ui.createSecondaryText(context, note, 14);
            noteView.setLineSpacing(0, 1.15f);
            sheet.addView(noteView, fullWidth(Ui.dp(6)));
        }
    }

    /**
     * Adds a card with the title and the time the event should have, where they are not the same.
     */
    private static void addDifferences(LinearLayout sheet, CalendarEvent.Details event,
                                       CalendarEvent.Details expected, boolean isEdited) {
        Context context = sheet.getContext();
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(12));
        card.setBackground(createCardBackground(Ui.dp(12)));

        if (!event.title().equals(expected.title())) {
            addDifference(card, isEdited
                    ? Strings.ORIGINAL_TITLE
                    : Strings.STREAM_TITLE, expected.title());
        }
        if (event.startMillis() != expected.startMillis()) {
            addDifference(card, isEdited
                    ? Strings.ORIGINAL_TIME
                    : Strings.STREAM_TIME, formatTime(context, expected.startMillis()));
        }
        if (card.getChildCount() > 0) {
            sheet.addView(card, fullWidth(Ui.dp(20)));
        }
    }

    private static void addDifference(LinearLayout card, String label, String value) {
        Context context = card.getContext();
        card.addView(Ui.createSecondaryText(context, label, 13), fullWidth(Ui.dp(8)));
        TextView valueView = createText(context, value, 15, false);
        valueView.setMaxLines(2);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(valueView, fullWidth(Ui.dp(2)));
    }

    /**
     * Adds the date as a calendar page, beside the title, a detail and the time.
     */
    private static void addHeader(LinearLayout sheet, String title, String detail, long startMillis) {
        Context context = sheet.getContext();
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(createDatePage(context, startMillis));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = createText(context, title, 18, true);
        titleView.setMaxLines(2);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView);

        TextView detailView = Ui.toSingleLine(Ui.createSecondaryText(context, detail, 14));
        detailView.setPadding(0, Ui.dp(2), 0, 0);
        texts.addView(detailView);

        TextView timeView = createText(context, formatTime(context, startMillis), 14, true);
        timeView.setPadding(0, Ui.dp(6), 0, 0);
        texts.addView(timeView);

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        textParams.setMarginStart(Ui.dp(16));
        header.addView(texts, textParams);

        sheet.addView(header, fullWidth(Ui.dp(20)));
    }

    private static View createDatePage(Context context, long millis) {
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setBackground(createCardBackground(Ui.dp(16)));
        // The time beside it has the date too.
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        TextView month = createText(context,
                DateFormat.format("MMM", millis).toString().toUpperCase(Locale.getDefault()), 12, true);
        month.setTextColor(Ui.isDark() ? MONTH_COLOR_DARK : MONTH_COLOR_LIGHT);
        month.setGravity(Gravity.CENTER);
        page.addView(month);

        TextView day = createText(context, DateFormat.format("d", millis), 26, true);
        day.setIncludeFontPadding(false);
        day.setGravity(Gravity.CENTER);
        page.addView(day);

        page.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(68), Ui.dp(72)));
        return page;
    }

    /**
     * @return The day and the time, with the day as a word if it is today or tomorrow.
     */
    private static String formatTime(Context context, long startMillis) {
        final long now = System.currentTimeMillis();
        String day;
        if (DateUtils.isToday(startMillis) || DateUtils.isToday(startMillis - DateUtils.DAY_IN_MILLIS)) {
            day = DateUtils.getRelativeTimeSpanString(startMillis, now, DateUtils.DAY_IN_MILLIS).toString();
        } else {
            day = DateUtils.formatDateTime(context, startMillis,
                    DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_ALL);
        }
        return day + " \u00B7 " + DateUtils.formatDateTime(context, startMillis, DateUtils.FORMAT_SHOW_TIME);
    }

    private static void addCalendarCard(LinearLayout sheet, CalendarInfo calendar, Runnable onClick) {
        LinearLayout card = createCalendarRow(sheet.getContext(), calendar);
        card.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        if (onClick != null) {
            TextView change = Ui.createSecondaryText(
                    sheet.getContext(), Strings.CHANGE, 14);
            change.setPadding(Ui.dp(12), 0, Ui.dp(4), 0);
            card.addView(change);
            setRowClick(card, onClick);
        }
        card.setForeground(card.getBackground());
        card.setBackground(createCardBackground(Ui.dp(12)));
        card.setClipToOutline(true);
        sheet.addView(card, fullWidth(Ui.dp(20)));
    }

    private static View createAccessCard(Context context, Runnable onAllow) {
        LinearLayout card = new LinearLayout(context);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(12), Ui.dp(14));
        card.setBackground(createCardBackground(Ui.dp(12)));

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(createText(context, Strings.ACCESS, 16, true));
        TextView note = Ui.createSecondaryText(context, Strings.ACCESS_NOTE, 13);
        note.setPadding(0, Ui.dp(2), 0, 0);
        texts.addView(note);
        card.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        Button allow = Ui.createButton(context, Strings.ACCESS_ALLOW, true, onAllow);
        allow.setTextSize(14);
        allow.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
        LinearLayout.LayoutParams allowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(40));
        allowParams.setMarginStart(Ui.dp(12));
        card.addView(allow, allowParams);
        return card;
    }

    /**
     * Creates a row with the color, the name and the account of a calendar.
     */
    private static LinearLayout createCalendarRow(Context context, CalendarInfo calendar) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(52));

        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(calendar.color() | 0xFF000000);
        View dotView = new View(context);
        dotView.setBackground(dot);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(Ui.dp(12), Ui.dp(12));
        dotParams.setMarginEnd(Ui.dp(16));
        row.addView(dotView, dotParams);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.toSingleLine(createText(context, calendar.name(), 16, false)));
        if (!TextUtils.isEmpty(calendar.account()) && !calendar.account().equals(calendar.name())) {
            texts.addView(Ui.toSingleLine(
                    Ui.createSecondaryText(context, calendar.account(), 13)));
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }

    private static void setRowClick(View row, Runnable onClick) {
        row.setBackgroundResource(Ui.getThemeResource(
                row.getContext(), android.R.attr.selectableItemBackground));
        row.setOnClickListener(v -> onClick.run());
    }

    /**
     * @param isAccent If the button is what the user most likely wants. Otherwise closing the sheet is.
     */
    private static void addButton(LinearLayout sheet, String text, boolean isAccent, Dialog dialog,
                                  Runnable onClick) {
        Runnable action = () -> {
            dialog.dismiss();
            onClick.run();
        };
        addButton(sheet, Ui.createButton(sheet.getContext(), text, isAccent, action));
    }

    private static void addButton(LinearLayout sheet, Button button) {
        LinearLayout.LayoutParams params = fullWidth(Ui.dp(20));
        params.height = Ui.dp(48);
        sheet.addView(button, params);
    }

    private static TextView createText(Context context, CharSequence text, int size, boolean medium) {
        TextView view = Ui.createText(context, text, size);
        if (medium) {
            view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return view;
    }

    private static GradientDrawable createCardBackground(int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Ui.withAlpha(Ui.getTextColor(), 0x14));
        background.setCornerRadius(radius);
        return background;
    }

    private static LinearLayout.LayoutParams fullWidth(int topMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = topMargin;
        return params;
    }

    private LiveCalendarSheet() {
    }
}
