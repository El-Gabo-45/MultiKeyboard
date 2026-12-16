package com.elgabo45.multikeyboard.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.util.Util;

/** Minimal clipboard panel that works on Android 4.4's clipboard API. */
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
    private final TextView content;
    private final TextView paste;
    private final TextView close;

    public ClipboardPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(10), dp(12), dp(10));

        title = new TextView(context);
        title.setText(R.string.clipboard_title);
        title.setTextSize(15);
        title.setPadding(dp(4), 0, 0, dp(6));
        addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        content = new TextView(context);
        content.setTextSize(16);
        content.setPadding(dp(12), dp(10), dp(12), dp(10));
        content.setMaxLines(6);
        content.setEllipsize(TextUtils.TruncateAt.END);
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setPadding(0, dp(8), 0, 0);
        paste = new TextView(context);
        paste.setText(R.string.clipboard_paste);
        paste.setTextSize(14);
        paste.setGravity(Gravity.CENTER);
        paste.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                String text = content.getText().toString();
                if (listener != null && text.length() > 0) {
                    listener.onPaste(text);
                }
            }
        });
        row.addView(paste, new LinearLayout.LayoutParams(0, dp(42), 2f));

        close = new TextView(context);
        close.setText(R.string.clipboard_close);
        close.setTextSize(14);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onAbc();
                }
            }
        });
        row.addView(close, new LinearLayout.LayoutParams(0, dp(42), 1.5f));
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        refresh();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        title.setTextColor(theme.barText);
        content.setTextColor(theme.keyText);
        content.setBackgroundDrawable(rounded(theme.keyBg, 10));
        paste.setTextColor(theme.accentText);
        paste.setBackgroundDrawable(rounded(theme.accent, 10));
        paste.setPadding(dp(8), 0, dp(8), 0);
        close.setTextColor(theme.specialKeyText);
        close.setBackgroundDrawable(rounded(theme.specialKeyBg, 10));
        close.setPadding(dp(8), 0, dp(8), 0);
        applyMargins(paste);
        applyMargins(close);
    }

    private void applyMargins(TextView view) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.setMargins(dp(4), 0, dp(4), 0);
        view.setLayoutParams(params);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    public void refresh() {
        String text = "";
        try {
            ClipboardManager manager = (ClipboardManager) context
                    .getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null && manager.hasPrimaryClip()) {
                ClipData clip = manager.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence value = clip.getItemAt(0).coerceToText(context);
                    if (value != null) {
                        text = value.toString();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (text.length() == 0) {
            content.setText(R.string.clipboard_empty);
        } else {
            content.setText(text);
        }
        paste.setEnabled(text.length() > 0);
        paste.setAlpha(text.length() > 0 ? 1f : 0.5f);
    }

    private int dp(float value) {
        return Math.round(value * density);
    }
}
