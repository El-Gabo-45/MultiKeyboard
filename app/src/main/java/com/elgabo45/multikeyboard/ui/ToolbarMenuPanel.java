package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.Key;

/** Gboard-style tool menu with quick access to every aux panel. */
public class ToolbarMenuPanel extends LinearLayout {

    public interface Listener {
        void onEmoji();

        void onClipboard();

        void onEditText();

        void onResize();

        void onLanguages();

        void onUndo();

        void onSettings();

        void onHide();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final MenuItemView[] items = new MenuItemView[8];

    public ToolbarMenuPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout row1 = new LinearLayout(context);
        row1.setOrientation(HORIZONTAL);
        addView(row1, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        items[0] = addItem(row1, Key.TYPE_EMOJI, R.string.panel_emoji, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onEmoji();
            }
        });
        items[1] = addItem(row1, Key.TYPE_CLIPBOARD, R.string.panel_clipboard, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onClipboard();
            }
        });
        items[2] = addItem(row1, Key.TYPE_EDIT, R.string.panel_edit_text, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onEditText();
            }
        });
        items[3] = addItem(row1, Key.TYPE_RESIZE, R.string.panel_resize, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onResize();
            }
        });

        LinearLayout row2 = new LinearLayout(context);
        row2.setOrientation(HORIZONTAL);
        addView(row2, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        items[4] = addItem(row2, Key.TYPE_LANG, R.string.panel_languages, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onLanguages();
            }
        });
        items[5] = addItem(row2, Key.TYPE_UNDO, R.string.panel_undo, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onUndo();
            }
        });
        items[6] = addItem(row2, Key.TYPE_SETTINGS, R.string.panel_settings, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onSettings();
            }
        });
        items[7] = addItem(row2, Key.TYPE_HIDE, R.string.panel_hide, new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onHide();
            }
        });
    }

    private MenuItemView addItem(LinearLayout row, int iconType, int labelRes, final Runnable action) {
        MenuItemView view = new MenuItemView(context, iconType, context.getString(labelRes));
        view.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                LayoutParams.MATCH_PARENT, 1f);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.addView(view, params);
        return view;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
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
        private final String label;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private boolean pressed;
        private Theme itemTheme;
        private final float itemDensity;

        MenuItemView(Context context, int iconType, String label) {
            super(context);
            this.iconType = iconType;
            this.label = label;
            this.itemDensity = context.getResources().getDisplayMetrics().density;
            setClickable(true);
            setFocusable(true);
        }

        void setTheme(Theme theme) {
            this.itemTheme = theme;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (itemTheme == null) {
                return;
            }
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
            float iconSize = 21 * itemDensity;
            float iconCenterX = Math.min(getWidth() * 0.23f, 26 * itemDensity);
            int color = pressed ? itemTheme.accent : itemTheme.specialKeyText;
            IconDrawer.draw(canvas, iconType, iconCenterX, getHeight() / 2f,
                    iconSize, paint, color, false);

            float textLeft = iconCenterX + 17 * itemDensity;
            float available = Math.max(0, getWidth() - textLeft - 5 * itemDensity);
            textPaint.setColor(itemTheme.keyText);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setFakeBoldText(false);
            float size = 12 * itemDensity;
            textPaint.setTextSize(size);
            if (textPaint.measureText(label) > available && available > 0) {
                size = Math.max(9 * itemDensity, size * available / textPaint.measureText(label));
                textPaint.setTextSize(size);
            }
            String shown = TextUtils.ellipsize(label, textPaint, available,
                    TextUtils.TruncateAt.END).toString();
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = getHeight() / 2f - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(shown, textLeft, baseline, textPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed = true;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    boolean inside = event.getX() >= 0 && event.getX() <= getWidth()
                            && event.getY() >= 0 && event.getY() <= getHeight();
                    if (inside != pressed) {
                        pressed = inside;
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean click = pressed;
                    pressed = false;
                    invalidate();
                    if (click && event.getX() >= 0 && event.getX() <= getWidth()
                            && event.getY() >= 0 && event.getY() <= getHeight()) {
                        performClick();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    pressed = false;
                    invalidate();
                    return true;
                default:
                    return super.onTouchEvent(event);
            }
        }
    }

    private int dp(float value, Context unused) {
        return Math.round(value * density);
    }
}
