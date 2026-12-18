package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.util.Util;
import java.util.List;

/**
 * In-window language chooser. Unlike an AlertDialog, it is attached to the IME window itself, so it
 * works reliably on Android 4.4 where a Service context has no application window token.
 */
public class LanguagePanel extends FrameLayout {

    public interface Listener {
        void onLanguageSelected(Language language);
    }

    private final float density;
    private final LinearLayout card;
    private Theme theme;
    private Listener listener;

    public LanguagePanel(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(0x99000000);
        setClickable(true);
        setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        setVisibility(GONE);
                    }
                });

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        // Consume taps on the card so only taps outside dismiss the panel.
                    }
                });
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        scroll.addView(
                card,
                new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LayoutParams params =
                new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER);
        int marginX = dp(22);
        int marginY = dp(8);
        params.setMargins(marginX, marginY, marginX, marginY);
        addView(scroll, params);
        setVisibility(GONE);
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void show(List<Language> languages, final Language current) {
        if (theme == null) {
            return;
        }
        card.removeAllViews();
        card.setBackgroundDrawable(rounded(theme.keyBg, 16, theme.divider, 1));

        TextView title = new TextView(getContext());
        title.setText(R.string.choose_language);
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(theme.barText);
        title.setPadding(dp(10), dp(2), dp(10), dp(6));
        card.addView(title);

        for (int i = 0; i < languages.size(); i++) {
            final Language language = languages.get(i);
            final boolean selected = current != null && language.code.equals(current.code);
            TextView row = new TextView(getContext());
            row.setText(
                    (selected ? "\u2713  " : "    ")
                            + language.nativeName
                            + "  \u00b7  "
                            + language.name);
            row.setTextSize(16);
            row.setTextColor(selected ? theme.accent : theme.keyText);
            row.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            if (selected) {
                row.setBackgroundDrawable(rounded(Util.withAlpha(theme.accent, 24), 10, 0, 0));
            }
            row.setClickable(true);
            row.setOnClickListener(
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            setVisibility(GONE);
                            if (listener != null) {
                                listener.onLanguageSelected(language);
                            }
                        }
                    });
            card.addView(
                    row,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        setVisibility(VISIBLE);
        bringToFront();
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private GradientDrawable rounded(
            int color, float radiusDp, int strokeColor, int strokeWidthDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeWidthDp > 0) {
            drawable.setStroke(dp(strokeWidthDp), strokeColor);
        }
        return drawable;
    }
}
