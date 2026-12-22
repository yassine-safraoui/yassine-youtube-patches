/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

/**
 * Sizes, colors and views in the style of the app. Used on the main thread only.
 */
final class Ui {
    private static final int FLASH_ALPHA = 0x59;
    private static final int FLASH_DURATION = 900;

    private static boolean isDark = true;

    /**
     * Uses the light or the dark colors, as the theme of the app can differ from that of the device.
     */
    static void setTheme(Context context) {
        TypedValue value = new TypedValue();
        if (!context.getTheme().resolveAttribute(android.R.attr.textColorPrimary, value, true)) return;

        final int textColor = value.resourceId == 0 ? value.data : context.getColor(value.resourceId);
        isDark = Color.luminance(textColor) > 0.5f;
    }

    static boolean isDark() {
        return isDark;
    }

    static int getTextColor() {
        return isDark ? Color.WHITE : 0xFF0F0F0F;
    }

    static int getSheetColor() {
        return isDark ? 0xFF0F0F0F : Color.WHITE;
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0xFFFFFF) | (alpha << 24);
    }

    static int dp(float dp) {
        return Math.round(dp * Resources.getSystem().getDisplayMetrics().density);
    }

    static int getThemeResource(Context context, int attribute) {
        TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(attribute, value, true) ? value.resourceId : 0;
    }

    static TextView createText(Context context, CharSequence text, int size) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(getTextColor());
        return view;
    }

    static TextView createSecondaryText(Context context, CharSequence text, int size) {
        TextView view = createText(context, text, size);
        view.setTextColor(withAlpha(getTextColor(), 0xB3));
        return view;
    }

    static TextView toSingleLine(TextView view) {
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    static Button createButton(Context context, String text, boolean isAccent, Runnable onClick) {
        final int textColor = isAccent ? getSheetColor() : getTextColor();
        GradientDrawable background = new GradientDrawable();
        background.setColor(isAccent ? getTextColor() : withAlpha(getTextColor(), 0x1F));
        background.setCornerRadius(dp(24));

        Button button = new Button(context, null, 0);
        button.setText(text);
        button.setTextSize(16);
        button.setTextColor(textColor);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        toSingleLine(button);
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(withAlpha(textColor, 0x33)), background, null));
        button.setOnClickListener(v -> onClick.run());
        return button;
    }

    /**
     * Lights up a view twice to point the user to it.
     */
    static void flash(View view, int cornerRadius) {
        GradientDrawable light = new GradientDrawable();
        light.setColor(getTextColor());
        light.setCornerRadius(cornerRadius);
        light.setAlpha(0);
        // Behind the content of the view, so its texts and buttons stay readable.
        Drawable background = view.getBackground();
        if (background instanceof LayerDrawable layers) {
            background = layers.getDrawable(0);
        }
        view.setBackground(new LayerDrawable(new Drawable[]{background, light}));
        ObjectAnimator.ofInt(light, "alpha", 0, FLASH_ALPHA, 0, FLASH_ALPHA, 0)
                .setDuration(FLASH_DURATION)
                .start();
    }

    static View createCheckmark(Context context) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(getTextColor());
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        return new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                final float size = getWidth() / 24f;
                Path path = new Path();
                path.moveTo(4 * size, 12.5f * size);
                path.lineTo(9.3f * size, 18 * size);
                path.lineTo(20.5f * size, 6 * size);
                canvas.drawPath(path, paint);
            }
        };
    }

    private Ui() {
    }
}
