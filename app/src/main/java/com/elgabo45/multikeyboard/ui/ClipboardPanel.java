package com.elgabo45.multikeyboard.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.Prefs;
import java.util.ArrayList;
import java.util.List;

/** Gboard-inspired clipboard panel with a persistent local history. */
public class ClipboardPanel extends LinearLayout {

    public interface Listener {
        void onPaste(String text);

        void onAbc();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final TextView title;
    private final IconButton back;
    private final IconButton clear;
    private final ScrollView scroll;
    private final LinearLayout list;
    private final TextView empty;
    private final List<String> items = new ArrayList<String>();

    public ClipboardPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(10), dp(6), dp(10), dp(6));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        back = new IconButton(context, Key.TYPE_BACK);
        back.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onAbc();
                        }
                    }
                });
        header.addView(back, new LayoutParams(dp(36), dp(36)));

        title = new TextView(context);
        title.setText(R.string.clipboard_title);
        title.setTextSize(16);
        title.setPadding(dp(6), 0, 0, 0);
        header.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        clear = new IconButton(context, Key.TYPE_TRASH);
        clear.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.clearClipboardHistory(context);
                        clearSystemClipboard();
                        Toast.makeText(context, R.string.clipboard_cleared, Toast.LENGTH_SHORT)
                                .show();
                        refresh();
                    }
                });
        header.addView(clear, new LayoutParams(dp(36), dp(36)));
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, dp(40)));

        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);
        scroll = scrollView;
        list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        scroll.addView(
                list,
                new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        empty = new TextView(context);
        empty.setText(R.string.clipboard_empty);
        empty.setTextSize(14);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(12), dp(12), dp(12), dp(12));
        refresh();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        title.setTextColor(theme.barText);
        back.setColor(theme.specialKeyText);
        clear.setColor(theme.specialKeyText);
        refresh();
    }

    public void refresh() {
        String primary = readSystemClipboard();
        if (Prefs.isClipboardHistoryEnabled(context) && primary.length() > 0) {
            Prefs.addClipboardItem(context, primary);
        }
        items.clear();
        if (primary.length() > 0) {
            items.add(primary);
        }
        if (Prefs.isClipboardHistoryEnabled(context)) {
            for (String saved : Prefs.getClipboardHistory(context)) {
                if (saved.length() > 0 && !items.contains(saved)) {
                    items.add(saved);
                }
            }
        }
        rebuildList();
    }

    private void rebuildList() {
        list.removeAllViews();
        if (items.isEmpty()) {
            list.addView(empty, new LayoutParams(LayoutParams.MATCH_PARENT, dp(120)));
            styleEmpty();
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(context);
                row.setOrientation(HORIZONTAL);
                LinearLayout.LayoutParams rowParams =
                        new LinearLayout.LayoutParams(
                                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                rowParams.setMargins(0, dp(3), 0, dp(3));
                list.addView(row, rowParams);
            }
            final String item = items.get(i);
            TextView card = new TextView(context);
            card.setText(item);
            card.setTextSize(13);
            card.setMaxLines(3);
            card.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.setPadding(dp(10), dp(9), dp(10), dp(9));
            card.setMinHeight(dp(58));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (listener != null) {
                                listener.onPaste(item);
                            }
                        }
                    });
            card.setOnLongClickListener(
                    new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            Prefs.removeClipboardItem(context, item);
                            if (item.equals(readSystemClipboard())) {
                                clearSystemClipboard();
                            }
                            Toast.makeText(context, R.string.clipboard_removed, Toast.LENGTH_SHORT)
                                    .show();
                            refresh();
                            return true;
                        }
                    });
            styleCard(card);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            params.setMargins(dp(3), 0, dp(3), 0);
            if (row != null) {
                row.addView(card, params);
            }
        }
        if (items.size() % 2 == 1 && row != null) {
            View spacer = new View(context);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
            params.setMargins(dp(3), 0, dp(3), 0);
            row.addView(spacer, params);
        }
    }

    private void styleEmpty() {
        if (theme == null) {
            return;
        }
        empty.setTextColor(theme.barText);
    }

    private void styleCard(TextView card) {
        if (theme == null) {
            return;
        }
        card.setTextColor(theme.keyText);
        card.setBackgroundDrawable(rounded(theme.keyBg, 10));
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private String readSystemClipboard() {
        try {
            ClipboardManager manager =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null && manager.hasPrimaryClip()) {
                ClipData clip = manager.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence value = clip.getItemAt(0).coerceToText(context);
                    if (value != null) {
                        return value.toString();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private void clearSystemClipboard() {
        try {
            ClipboardManager manager =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null) {
                manager.setPrimaryClip(ClipData.newPlainText("", ""));
            }
        } catch (Exception ignored) {
        }
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private static class IconButton extends View {
        private final int iconType;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private int color = 0xFF3C4043;

        IconButton(Context context, int iconType) {
            super(context);
            this.iconType = iconType;
            this.density = context.getResources().getDisplayMetrics().density;
            setClickable(true);
            setFocusable(true);
        }

        void setColor(int color) {
            this.color = color;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            IconDrawer.draw(
                    canvas,
                    iconType,
                    getWidth() / 2f,
                    getHeight() / 2f,
                    19 * density,
                    paint,
                    color,
                    false);
        }
    }
}
