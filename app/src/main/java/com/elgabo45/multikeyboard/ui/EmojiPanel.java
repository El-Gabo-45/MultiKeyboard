package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.EmojiData;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.Prefs;
import com.elgabo45.multikeyboard.util.Util;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unicode emoji picker with recents, categories and an ABC/space/backspace bar. */
public class EmojiPanel extends LinearLayout {

    public interface Listener {
        void onEmoji(String emoji);

        void onBackspace();

        void onAbc();

        void onSpace();

        void onGif();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final GridView grid;
    private final EmojiAdapter adapter = new EmojiAdapter();
    private final TextView[] tabs = new TextView[EmojiData.TAB_LABELS.length];
    private final List<String> current = new ArrayList<String>();
    private final HorizontalScrollView recentScroll;
    private final LinearLayout recentRow;
    private final TextView abc;
    private final TextView gif;
    private final TextView kaomoji;
    private final TextView space;
    private final IconButton backspace;
    private int category = EmojiData.CATEGORY_SMILEYS;
    private int emojiSizeSp = 24;

    public EmojiPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackgroundColor(0xFFEEF1F6);

        HorizontalScrollView tabScroll = new HorizontalScrollView(context);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabBar = new LinearLayout(context);
        tabBar.setOrientation(HORIZONTAL);
        tabScroll.addView(
                tabBar,
                new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            TextView tab = new TextView(context);
            tab.setTypeface(
                    i == EmojiData.CATEGORY_KAOMOJI
                            ? Typeface.DEFAULT
                            : EmojiData.typeface(context));
            tab.setContentDescription(EmojiData.CATEGORY_NAMES[i]);
            tab.setText(EmojiData.TAB_LABELS[i]);
            tab.setTextSize(i == EmojiData.CATEGORY_KAOMOJI ? 14 : 18);
            tab.setGravity(Gravity.CENTER);
            tab.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(34)));
            tab.setOnClickListener(
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showCategory(index);
                        }
                    });
            tabs[i] = tab;
            tabBar.addView(tab);
        }
        addView(tabScroll, new LayoutParams(LayoutParams.MATCH_PARENT, dp(36)));

        recentScroll = new HorizontalScrollView(context);
        recentScroll.setHorizontalScrollBarEnabled(false);
        recentRow = new LinearLayout(context);
        recentRow.setOrientation(HORIZONTAL);
        recentRow.setGravity(Gravity.CENTER_VERTICAL);
        recentRow.setPadding(dp(4), 0, dp(4), 0);
        recentScroll.addView(
                recentRow,
                new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        addView(recentScroll, new LayoutParams(LayoutParams.MATCH_PARENT, dp(38)));

        grid = new GridView(context);
        grid.setNumColumns(8);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(2));
        grid.setHorizontalSpacing(dp(2));
        grid.setPadding(dp(4), dp(2), dp(4), dp(4));
        grid.setClipToPadding(false);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(
                new android.widget.AdapterView.OnItemClickListener() {
                    @Override
                    public void onItemClick(
                            android.widget.AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {
                        if (position < 0 || position >= current.size()) {
                            return;
                        }
                        String emoji = current.get(position);
                        if (category != EmojiData.CATEGORY_KAOMOJI) {
                            Prefs.addEmojiRecent(context, emoji);
                            rebuildRecentStrip();
                        }
                        if (listener != null) {
                            listener.onEmoji(emoji);
                        }
                    }
                });
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(context);
        bottom.setOrientation(HORIZONTAL);
        bottom.setPadding(dp(3), dp(2), dp(3), dp(4));

        abc = new TextView(context);
        abc.setText("ABC");
        abc.setTextSize(14);
        abc.setGravity(Gravity.CENTER);
        abc.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onAbc();
                        }
                    }
                });
        bottom.addView(abc, new LinearLayout.LayoutParams(0, dp(40), 1.2f));

        gif = new TextView(context);
        gif.setText("GIF");
        gif.setTextSize(13);
        gif.setGravity(Gravity.CENTER);
        gif.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onGif();
                        }
                    }
                });
        bottom.addView(gif, new LinearLayout.LayoutParams(0, dp(40), 1.0f));

        kaomoji = new TextView(context);
        kaomoji.setText(":-)");
        kaomoji.setTextSize(13);
        kaomoji.setGravity(Gravity.CENTER);
        kaomoji.setTypeface(Typeface.DEFAULT);
        kaomoji.setContentDescription(EmojiData.CATEGORY_NAMES[EmojiData.CATEGORY_KAOMOJI]);
        kaomoji.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCategory(EmojiData.CATEGORY_KAOMOJI);
                    }
                });
        bottom.addView(kaomoji, new LinearLayout.LayoutParams(0, dp(40), 1.1f));

        space = new TextView(context);
        space.setText(R.string.emoji_space);
        space.setTextSize(12);
        space.setGravity(Gravity.CENTER);
        space.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onSpace();
                        }
                    }
                });
        bottom.addView(space, new LinearLayout.LayoutParams(0, dp(40), 3.1f));

        backspace = new IconButton(context, Key.TYPE_BACKSPACE);
        backspace.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onBackspace();
                        }
                    }
                });
        bottom.addView(backspace, new LinearLayout.LayoutParams(0, dp(40), 1.5f));
        addView(bottom, new LayoutParams(LayoutParams.MATCH_PARENT, dp(46)));

        updateSettings();
        showCategory(category);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        for (TextView tab : tabs) {
            tab.setTextColor(theme.specialKeyText);
        }
        applyTabStyles();
        abc.setTextColor(theme.specialKeyText);
        gif.setTextColor(theme.specialKeyText);
        kaomoji.setTextColor(theme.specialKeyText);
        space.setTextColor(theme.specialKeyText);
        StyleDrawable.apply(abc, theme.specialKeyBg, theme.specialKeyPressedBg, dp(9));
        StyleDrawable.apply(gif, theme.specialKeyBg, theme.specialKeyPressedBg, dp(9));
        StyleDrawable.apply(kaomoji, theme.specialKeyBg, theme.specialKeyPressedBg, dp(9));
        StyleDrawable.apply(space, theme.specialKeyBg, theme.specialKeyPressedBg, dp(9));
        StyleDrawable.apply(backspace, theme.specialKeyBg, theme.specialKeyPressedBg, dp(9));
        backspace.setColor(theme.specialKeyText);
        adapter.notifyDataSetChanged();
        rebuildRecentStrip();
    }

    public void updateSettings() {
        emojiSizeSp = Prefs.getEmojiSize(context);
        rebuildRecentStrip();
        adapter.notifyDataSetChanged();
    }

    public void refreshRecents() {
        rebuildRecentStrip();
        if (category == EmojiData.CATEGORY_RECENTS) {
            showCategory(category);
        }
    }

    private void rebuildRecentStrip() {
        recentRow.removeAllViews();
        List<String> recents =
                Prefs.areEmojiRecentsEnabled(context)
                        ? Prefs.getEmojiRecents(context)
                        : new ArrayList<String>();
        boolean show = !recents.isEmpty();
        recentScroll.setVisibility(show ? VISIBLE : GONE);
        if (!show) {
            return;
        }
        for (int i = 0; i < recents.size() && i < 24; i++) {
            final String emoji = recents.get(i);
            TextView view = new TextView(context);
            view.setTypeface(EmojiData.typeface(context));
            view.setText(emoji);
            view.setTextSize(Math.max(14, emojiSizeSp - 2));
            view.setGravity(Gravity.CENTER);
            view.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(36)));
            view.setTextColor(theme == null ? 0xFF202124 : theme.keyText);
            view.setIncludeFontPadding(false);
            view.setOnClickListener(
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            Prefs.addEmojiRecent(context, emoji);
                            rebuildRecentStrip();
                            if (listener != null) {
                                listener.onEmoji(emoji);
                            }
                        }
                    });
            recentRow.addView(view);
        }
    }

    public void showCategory(int index) {
        category = index;
        current.clear();
        if (index == EmojiData.CATEGORY_RECENTS) {
            current.addAll(Prefs.getEmojiRecents(context));
        } else {
            current.addAll(Arrays.asList(EmojiData.forCategory(context, index)));
        }
        grid.setNumColumns(index == EmojiData.CATEGORY_KAOMOJI ? 2 : 8);
        adapter.notifyDataSetChanged();
        grid.setSelection(0);
        applyTabStyles();
    }

    private void applyTabStyles() {
        for (int i = 0; i < tabs.length; i++) {
            if (theme == null) {
                continue;
            }
            GradientDrawable bg = new GradientDrawable();
            if (i == category) {
                bg.setColor(Util.withAlpha(theme.accent, 38));
                bg.setCornerRadius(dp(10));
            } else {
                bg.setColor(0x00000000);
            }
            tabs[i].setBackgroundDrawable(bg);
            tabs[i].setTextColor(i == category ? theme.accent : theme.barText);
        }
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private class EmojiAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return current.size();
        }

        @Override
        public Object getItem(int position) {
            return current.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView view =
                    convertView instanceof TextView
                            ? (TextView) convertView
                            : new TextView(context);
            view.setLayoutParams(
                    new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            boolean textEmoticon = category == EmojiData.CATEGORY_KAOMOJI;
            view.setTypeface(textEmoticon ? Typeface.DEFAULT : EmojiData.typeface(context));
            view.setText(current.get(position));
            view.setTextSize(textEmoticon ? 15 : emojiSizeSp);
            view.setSingleLine(textEmoticon);
            view.setGravity(Gravity.CENTER);
            view.setTextColor(theme == null ? 0xFF202124 : theme.keyText);
            view.setIncludeFontPadding(false);
            return view;
        }
    }

    private static class StyleDrawable {
        static void apply(View view, int normalColor, int pressedColor, int radiusPx) {
            GradientDrawable normal = new GradientDrawable();
            normal.setColor(normalColor);
            normal.setCornerRadius(radiusPx);
            GradientDrawable pressed = new GradientDrawable();
            pressed.setColor(pressedColor);
            pressed.setCornerRadius(radiusPx);
            android.graphics.drawable.StateListDrawable states =
                    new android.graphics.drawable.StateListDrawable();
            states.addState(new int[] {android.R.attr.state_pressed}, pressed);
            states.addState(new int[] {}, normal);
            view.setBackgroundDrawable(states);
        }
    }

    private static class IconButton extends View {
        private final int iconType;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int color = 0xFF3C4043;
        private final float density;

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
                    22 * density,
                    paint,
                    color,
                    false);
        }
    }
}
