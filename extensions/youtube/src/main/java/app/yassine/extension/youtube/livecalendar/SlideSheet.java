/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.Scroller;

/**
 * A sheet that slides up from the bottom of the screen, and closes when it is dragged down or when
 * the area outside it is tapped. Shortened from the SheetBottomDialog of Morphe.
 */
final class SlideSheet extends Dialog {
    private static final int ANIMATION_DURATION = 250;
    private static final float DIM_AMOUNT = 0.6f;

    private final View container;
    private boolean isDismissing;
    private Runnable onFocus;

    /**
     * @param panel A panel of {@link #createPanel(Context)}.
     */
    SlideSheet(Context context, View panel) {
        super(context);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCanceledOnTouchOutside(true);

        DraggableLinearLayout layout = new DraggableLinearLayout(context, this);
        // Lets the sheet be dragged from a little above it, and closes it when tapped.
        View spacer = new View(context);
        spacer.setOnClickListener(v -> cancel());
        layout.addView(spacer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(40)));
        layout.addView(panel);
        container = layout;

        LinearLayout wrapper = new LinearLayout(context);
        wrapper.addView(layout, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(wrapper);

        Window window = getWindow();
        if (window != null) {
            window.setWindowAnimations(0);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(DIM_AMOUNT);
        }
    }

    /**
     * Creates the rounded panel of a sheet, with the bar that shows it can be dragged.
     */
    static LinearLayout createPanel(Context context) {
        LinearLayout panel = new LinearLayout(context) {
            // Keeps a touch on an empty area, so the layout around it can take over the drag.
            @SuppressLint("ClickableViewAccessibility")
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                return true;
            }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams panelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        panelParams.setMargins(Ui.dp(8), 0, Ui.dp(8), Ui.dp(8));
        panel.setLayoutParams(panelParams);
        panel.setBackground(createBackground(Ui.getSheetColor(), 12));
        panel.setClipToOutline(true);

        View handle = new View(context);
        handle.setBackground(createBackground(Ui.withAlpha(Ui.getTextColor(), 0x33), 2));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.topMargin = Ui.dp(8);
        panel.addView(handle, handleParams);
        return panel;
    }

    private static GradientDrawable createBackground(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(Ui.dp(radius));
        return background;
    }

    /**
     * @param onFocus Runs when the sheet is in front, also after something that was opened over it is closed.
     */
    void setOnFocus(Runnable onFocus) {
        this.onFocus = onFocus;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !isDismissing && onFocus != null) {
            onFocus.run();
        }
    }

    @Override
    public void show() {
        super.show();
        container.setTranslationY(getContext().getResources().getDisplayMetrics().heightPixels);
        container.animate().translationY(0).setDuration(ANIMATION_DURATION).start();
    }

    @Override
    public void dismiss() {
        if (isDismissing) return;
        isDismissing = true;
        container.animate()
                .translationY(container.getHeight())
                .setDuration(ANIMATION_DURATION)
                .withEndAction(this::dismissNow)
                .start();
    }

    private void dismissNow() {
        Window window = getWindow();
        View decorView = window == null ? null : window.peekDecorView();
        // The activity can be closed during the animation, which also removes the window of the sheet.
        if (decorView != null && decorView.isAttachedToWindow()) {
            super.dismiss();
        }
    }

    /**
     * Closes the sheet if it is dragged down more than half of its height, or flung down.
     */
    private static final class DraggableLinearLayout extends LinearLayout {
        private static final int MIN_FLING_VELOCITY = 800; // px/s
        private static final float DISMISS_HEIGHT_FRACTION = 0.5f; // 50% of height.

        private float initialTouchRawY; // Raw Y on ACTION_DOWN.
        private float dragOffset; // Current drag translation.
        private boolean isDragging;
        private boolean isDragEnabled;

        private final Scroller scroller;
        private final VelocityTracker velocityTracker;
        private final Runnable settleRunnable;

        private final Dialog dialog;
        private float dismissThreshold;

        DraggableLinearLayout(Context context, Dialog dialog) {
            super(context);
            this.dialog = dialog;
            setOrientation(LinearLayout.VERTICAL);
            scroller = new Scroller(context, new DecelerateInterpolator());
            velocityTracker = VelocityTracker.obtain();
            settleRunnable = this::runSettleAnimation;

            setClickable(true);

            // Enable drag only after slide-in animation finishes.
            isDragEnabled = false;
            postDelayed(() -> isDragEnabled = true, ANIMATION_DURATION + 50);
        }

        /**
         * Updates the dismissal threshold when the layout's size changes.
         */
        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            dismissThreshold = h * DISMISS_HEIGHT_FRACTION;
        }

        /**
         * Intercepts touch events to initiate dragging when the content cannot scroll upward and the
         * touch movement exceeds the system's touch slop.
         */
        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (!isDragEnabled) return false;

            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    initialTouchRawY = ev.getRawY();
                    isDragging = false;
                    scroller.forceFinished(true);
                    removeCallbacks(settleRunnable);
                    velocityTracker.clear();
                    velocityTracker.addMovement(ev);
                    dragOffset = getTranslationY();
                    break;

                case MotionEvent.ACTION_MOVE:
                    float dy = ev.getRawY() - initialTouchRawY;
                    if (dy > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                        // No drag while a child can still scroll upward.
                        View target = findScrollableChild(this);
                        if (target == null || !target.canScrollVertically(-1)) {
                            isDragging = true;
                            return true; // Intercept touches for drag.
                        }
                    }
                    break;
            }
            return false;
        }

        /**
         * Handles touch events to perform dragging or trigger dismissal/return animations based on
         * drag distance or fling velocity.
         */
        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (!isDragEnabled) return super.onTouchEvent(ev);
            velocityTracker.addMovement(ev);

            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (isDragging) {
                        float deltaY = ev.getRawY() - initialTouchRawY;
                        dragOffset = Math.max(0, deltaY); // Prevent upward drag.
                        setTranslationY(dragOffset); // 1:1 following finger.
                    }
                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    velocityTracker.computeCurrentVelocity(1000);
                    float velocityY = velocityTracker.getYVelocity();

                    // Slide the dialog downward to dismiss it, or back to its original position.
                    scroller.startScroll(0, (int) dragOffset, 0,
                            (dragOffset > dismissThreshold || velocityY > MIN_FLING_VELOCITY
                                    ? getHeight() : 0) - (int) dragOffset,
                            ANIMATION_DURATION);
                    post(settleRunnable);
                    isDragging = false;
                    return true;
            }
            // Consume the touch event to prevent focus changes on child views.
            return true;
        }

        /**
         * Runs the settle animation, updating the layout's translation until the animation completes.
         * Dismisses the dialog if the drag offset reaches the view's height.
         */
        private void runSettleAnimation() {
            if (scroller.computeScrollOffset()) {
                dragOffset = scroller.getCurrY();
                setTranslationY(dragOffset);

                if (dragOffset >= getHeight()) {
                    dialog.dismiss();
                    scroller.forceFinished(true);
                } else {
                    post(settleRunnable);
                }
            } else {
                dragOffset = getTranslationY();
            }
        }

        /**
         * Recursively searches for a scrollable child view within the given view group.
         *
         * @param group The view group to search.
         * @return The scrollable child view, or null if none found.
         */
        private View findScrollableChild(ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.canScrollVertically(-1)) return child;
                if (child instanceof ViewGroup) {
                    View scroll = findScrollableChild((ViewGroup) child);
                    if (scroll != null) return scroll;
                }
            }
            return null;
        }
    }
}
