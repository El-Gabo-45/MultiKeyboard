package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;

/** Gboard-style tool menu with one-handed mode and direct toolbar pinning. */
public class ToolbarMenuPanel extends LinearLayout {

    public interface Listener {
        void onEmoji();

        void onClipboard();

        void onEditText();

        void onResize();

        void onLanguages();

        void onUndo();

        void onOneHanded();

        void onTheme();

        void onGif();

        void onSticker();

        void onToggleToolbarItem(String item);

        /** Long-press drag dropped an item on the main toolbar at this index. */
        void onToolbarDrop(String item, int index);

        void onSettings();

        void onHide();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final MenuItemView[] items = new MenuItemView[13];
    private MenuItemView oneHandedItem;
    private SuggestionBar suggestionBar;
    private OverlayView overlay;
    private final Handler dragHandler = new Handler();
    private MenuItemView dragCandidate;
    private boolean itemDragging;
    private float dragRawX;
    private float dragRawY;

    public ToolbarMenuPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout row1 = new LinearLayout(context);
        row1.setOrientation(HORIZONTAL);
        addView(row1, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        int index = 0;
        items[index++] =
                addItem(
                        row1,
                        Key.TYPE_EMOJI,
                        Prefs.TOOLBAR_EMOJI,
                        R.string.panel_emoji,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onEmoji();
                            }
                        });
        items[index++] =
                addItem(
                        row1,
                        Key.TYPE_CLIPBOARD,
                        Prefs.TOOLBAR_CLIPBOARD,
                        R.string.panel_clipboard,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onClipboard();
                            }
                        });
        items[index++] =
                addItem(
                        row1,
                        Key.TYPE_EDIT,
                        Prefs.TOOLBAR_EDIT,
                        R.string.panel_edit_text,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onEditText();
                            }
                        });

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(HORIZONTAL);
        addView(row2, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        items[index++] =
                addItem(
                        row2,
                        Key.TYPE_RESIZE,
                        Prefs.TOOLBAR_RESIZE,
                        R.string.panel_resize,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onResize();
                            }
                        });
        items[index++] =
                addItem(
                        row2,
                        Key.TYPE_LANG,
                        Prefs.TOOLBAR_LANGUAGES,
                        R.string.panel_languages,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onLanguages();
                            }
                        });
        items[index++] =
                addItem(
                        row2,
                        Key.TYPE_UNDO,
                        Prefs.TOOLBAR_UNDO,
                        R.string.panel_undo,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onUndo();
                            }
                        });

        LinearLayout row3 = new LinearLayout(context);
        row3.setOrientation(HORIZONTAL);
        addView(row3, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        items[index++] =
                addItem(
                        row3,
                        Key.TYPE_SETTINGS,
                        Prefs.TOOLBAR_SETTINGS,
                        R.string.panel_settings,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onSettings();
                            }
                        });
        items[index++] =
                addItem(
                        row3,
                        Key.TYPE_THEME,
                        Prefs.TOOLBAR_THEME,
                        R.string.panel_theme,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onTheme();
                            }
                        });
        items[index++] =
                addItem(
                        row3,
                        Key.TYPE_GIF,
                        Prefs.TOOLBAR_GIF,
                        R.string.panel_gif,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onGif();
                            }
                        });

        LinearLayout row4 = new LinearLayout(context);
        row4.setOrientation(HORIZONTAL);
        addView(row4, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        items[index++] =
                addItem(
                        row4,
                        Key.TYPE_STICKER,
                        Prefs.TOOLBAR_STICKER,
                        R.string.panel_sticker,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onSticker();
                            }
                        });
        items[index++] =
                addItem(
                        row4,
                        Key.TYPE_HIDE,
                        Prefs.TOOLBAR_HIDE,
                        R.string.panel_hide,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onHide();
                            }
                        });
        items[index] =
                addItem(
                        row4,
                        Key.TYPE_ONE_HANDED,
                        Prefs.TOOLBAR_ONE_HANDED,
                        oneHandedLabel(),
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onOneHanded();
                            }
                        });
        oneHandedItem = items[index];
        syncOneHandedItem();
    }

    private String oneHandedLabel() {
        String mode = Prefs.getOneHanded(context);
        if (Prefs.ONE_HANDED_LEFT.equals(mode)) {
            return context.getString(R.string.panel_one_handed_left);
        }
        if (Prefs.ONE_HANDED_RIGHT.equals(mode)) {
            return context.getString(R.string.panel_one_handed_right);
        }
        return context.getString(R.string.panel_one_handed_off);
    }

    private void syncOneHandedItem() {
        if (oneHandedItem != null) {
            oneHandedItem.setLabel(oneHandedLabel());
        }
    }

    /** Refreshes pinned indicators and the current one-handed state. */
    public void refresh() {
        syncOneHandedItem();
        for (MenuItemView item : items) {
            if (item != null) {
                item.invalidate();
            }
        }
    }

    private MenuItemView addItem(
            LinearLayout row, int iconType, String toolbarId, int labelRes, final Runnable action) {
        return addItem(row, iconType, toolbarId, context.getString(labelRes), action);
    }

    private MenuItemView addItem(
            LinearLayout row, int iconType, String toolbarId, String label, final Runnable action) {
        MenuItemView view = new MenuItemView(context, iconType, toolbarId, label);
        view.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        action.run();
                    }
                });
        LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(view, params);
        return view;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setSuggestionBar(SuggestionBar suggestionBar) {
        this.suggestionBar = suggestionBar;
    }

    public void setOverlay(OverlayView overlay) {
        this.overlay = overlay;
    }

    void beginItemDrag(MenuItemView item, float rawX, float rawY) {
        dragCandidate = item;
        itemDragging = true;
        dragRawX = rawX;
        dragRawY = rawY;
        item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (overlay != null) {
            overlay.showToolbarDragGhost(rawX, rawY, item.iconType, item.label);
        }
        if (suggestionBar != null) {
            suggestionBar.startExternalDrag(item.toolbarId);
            suggestionBar.updateExternalDrag(rawX, rawY);
        }
        refresh();
    }

    void moveItemDrag(MenuItemView item, float rawX, float rawY) {
        if (!itemDragging || dragCandidate != item) {
            return;
        }
        dragRawX = rawX;
        dragRawY = rawY;
        if (overlay != null) {
            overlay.showToolbarDragGhost(rawX, rawY, item.iconType, item.label);
        }
        if (suggestionBar != null) {
            suggestionBar.updateExternalDrag(rawX, rawY);
        }
    }

    void endItemDrag(MenuItemView item, float rawX, float rawY, boolean cancelled) {
        dragHandler.removeCallbacksAndMessages(null);
        if (!itemDragging || dragCandidate != item) {
            return;
        }
        dragRawX = rawX;
        dragRawY = rawY;
        int dropIndex = -1;
        if (!cancelled && suggestionBar != null) {
            dropIndex = suggestionBar.endExternalDrag(rawX, rawY);
        } else if (suggestionBar != null) {
            suggestionBar.cancelExternalDrag();
        }
        if (overlay != null) {
            overlay.hideToolbarDragGhost();
        }
        dragCandidate = null;
        itemDragging = false;
        if (!cancelled && dropIndex >= 0 && listener != null) {
            listener.onToolbarDrop(item.toolbarId, dropIndex);
        }
        refresh();
    }

    public void cancelDrag() {
        dragHandler.removeCallbacksAndMessages(null);
        dragCandidate = null;
        itemDragging = false;
        if (suggestionBar != null) {
            suggestionBar.cancelExternalDrag();
        }
        if (overlay != null) {
            overlay.hideToolbarDragGhost();
        }
        refresh();
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        for (MenuItemView item : items) {
            if (item != null) {
                item.setTheme(theme);
            }
        }
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private class MenuItemView extends View {
        private final int iconType;
        private final String toolbarId;
        private String label;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private boolean pressed;
        private boolean pinPressed;
        private Theme itemTheme;
        private final float itemDensity;
        private final float touchSlop;
        private float downRawX;
        private float downRawY;
        private final Runnable longPressRunnable =
                new Runnable() {
                    @Override
                    public void run() {
                        if (!pressed || pinPressed) {
                            return;
                        }
                        pressed = false;
                        invalidate();
                        beginItemDrag(MenuItemView.this, downRawX, downRawY);
                    }
                };

        MenuItemView(Context context, int iconType, String toolbarId, String label) {
            super(context);
            this.iconType = iconType;
            this.toolbarId = toolbarId;
            this.label = label;
            this.itemDensity = context.getResources().getDisplayMetrics().density;
            this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            setClickable(true);
            setFocusable(true);
        }

        void setLabel(String value) {
            this.label = value == null ? "" : value;
        }

        void setTheme(Theme theme) {
            this.itemTheme = theme;
            invalidate();
        }

        private boolean isPinned() {
            return toolbarId != null && Prefs.getToolbarEnabled(getContext()).contains(toolbarId);
        }

        private boolean inPinArea(float x, float y) {
            float size = 30 * itemDensity;
            return x >= getWidth() - size && y <= size;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (itemTheme == null) {
                return;
            }
            boolean pinned = isPinned();
            RectF rect = new RectF(0, 0, getWidth(), getHeight());
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(pressed ? itemTheme.keyPressedBg : itemTheme.specialKeyBg);
            canvas.drawRoundRect(rect, 15 * itemDensity, 15 * itemDensity, paint);
            if (pressed) {
                paint.setColor(itemTheme.accent);
                paint.setAlpha(28);
                canvas.drawRoundRect(rect, 15 * itemDensity, 15 * itemDensity, paint);
                paint.setAlpha(255);
            }
            if (pinPressed) {
                paint.setColor(Util.withAlpha(itemTheme.accent, 34));
                canvas.drawCircle(
                        getWidth() - 14 * itemDensity, 14 * itemDensity, 14 * itemDensity, paint);
            }
            float iconSize = 21 * itemDensity;
            float iconCenterX = Math.min(getWidth() * 0.23f, 26 * itemDensity);
            int color = pressed ? itemTheme.accent : itemTheme.specialKeyText;
            boolean oneHandedActive =
                    iconType == Key.TYPE_ONE_HANDED
                            && !Prefs.ONE_HANDED_OFF.equals(Prefs.getOneHanded(getContext()));
            IconDrawer.draw(
                    canvas,
                    iconType,
                    iconCenterX,
                    getHeight() / 2f,
                    iconSize,
                    paint,
                    color,
                    oneHandedActive);

            float textLeft = iconCenterX + 17 * itemDensity;
            float available = Math.max(0, getWidth() - textLeft - 8 * itemDensity);
            textPaint.setColor(itemTheme.keyText);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setFakeBoldText(false);
            float size = 12 * itemDensity;
            textPaint.setTextSize(size);
            if (textPaint.measureText(label) > available && available > 0) {
                size = Math.max(9 * itemDensity, size * available / textPaint.measureText(label));
                textPaint.setTextSize(size);
            }
            String shown =
                    TextUtils.ellipsize(label, textPaint, available, TextUtils.TruncateAt.END)
                            .toString();
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = getHeight() / 2f - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(shown, textLeft, baseline, textPaint);

            // Small pin toggle in the top-right corner: tap it to add or remove
            // this shortcut from the suggestion toolbar directly.
            float pinSize = 12 * itemDensity;
            float pinCx = getWidth() - 14 * itemDensity;
            float pinCy = 14 * itemDensity;
            int pinColor = pinned ? itemTheme.accent : Util.withAlpha(itemTheme.keyText, 105);
            IconDrawer.draw(canvas, Key.TYPE_PIN, pinCx, pinCy, pinSize, paint, pinColor, pinned);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            float rawX = event.getRawX();
            float rawY = event.getRawY();
            boolean inside = x >= 0 && x <= getWidth() && y >= 0 && y <= getHeight();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = rawX;
                    downRawY = rawY;
                    if (inPinArea(x, y)) {
                        pinPressed = true;
                        pressed = false;
                    } else {
                        pressed = true;
                        pinPressed = false;
                        dragHandler.postDelayed(
                                longPressRunnable, ViewConfiguration.getLongPressTimeout());
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (itemDragging && dragCandidate == this) {
                        moveItemDrag(this, rawX, rawY);
                        return true;
                    }
                    if (pinPressed) {
                        boolean overPin = inside && inPinArea(x, y);
                        if (pinPressed != overPin) {
                            pinPressed = overPin;
                            invalidate();
                        }
                    } else {
                        float dx = rawX - downRawX;
                        float dy = rawY - downRawY;
                        if (dx * dx + dy * dy > touchSlop * touchSlop) {
                            dragHandler.removeCallbacks(longPressRunnable);
                            // Allow direct drag upward into the toolbar edit area
                            // (also works for swipe-based testing on old Android).
                            if (pressed && dy < -touchSlop * 2) {
                                pressed = false;
                                invalidate();
                                beginItemDrag(MenuItemView.this, rawX, rawY);
                                return true;
                            }
                        }
                        if (pressed != inside) {
                            pressed = inside;
                            invalidate();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    dragHandler.removeCallbacks(longPressRunnable);
                    if (itemDragging && dragCandidate == this) {
                        endItemDrag(this, rawX, rawY, false);
                        return true;
                    }
                    boolean clickPin = pinPressed && inside && inPinArea(x, y);
                    boolean clickBody = pressed && inside;
                    pinPressed = false;
                    pressed = false;
                    invalidate();
                    if (clickPin) {
                        if (listener != null) {
                            listener.onToggleToolbarItem(toolbarId);
                        }
                        invalidate();
                    } else if (clickBody) {
                        performClick();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragHandler.removeCallbacks(longPressRunnable);
                    if (itemDragging && dragCandidate == this) {
                        endItemDrag(this, rawX, rawY, true);
                    }
                    pinPressed = false;
                    pressed = false;
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }
}
