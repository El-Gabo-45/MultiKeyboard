package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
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

/** Unicode emoji picker with categories, recents and an ABC/backspace bar. */
public class EmojiPanel extends LinearLayout {

    public interface Listener {
        void onEmoji(String emoji);

        void onBackspace();

        void onAbc();

        void onSpace();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final GridView grid;
    private final EmojiAdapter adapter = new EmojiAdapter();
    private final TextView[] tabs = new TextView[EmojiData.TAB_LABELS.length];
    private final List<String> current = new ArrayList<String>();
    private int category = EmojiData.CATEGORY_SMILEYS;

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
        tabScroll.addView(tabBar, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            TextView tab = new TextView(context);
            tab.setText(EmojiData.TAB_LABELS[i]);
            tab.setTextSize(18);
            tab.setGravity(Gravity.CENTER);
            tab.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(36)));
            tab.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    showCategory(index);
                }
            });
            tabs[i] = tab;
            tabBar.addView(tab);
        }
        addView(tabScroll, new LayoutParams(LayoutParams.MATCH_PARENT, dp(38)));

        grid = new GridView(context);
        grid.setNumColumns(8);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(2));
        grid.setHorizontalSpacing(dp(2));
        grid.setPadding(dp(4), dp(4), dp(4), dp(4));
        grid.setClipToPadding(false);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view,
                                    int position, long id) {
                if (position < 0 || position >= current.size()) {
                    return;
                }
                String emoji = current.get(position);
                Prefs.addEmojiRecent(context, emoji);
                if (listener != null) {
                    listener.onEmoji(emoji);
                }
            }
        });
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(context);
        bottom.setOrientation(HORIZONTAL);
        bottom.setPadding(dp(3), dp(3), dp(3), dp(4));

        TextView abc = new TextView(context);
        abc.setText("ABC");
        abc.setTextSize(14);
        abc.setGravity(Gravity.CENTER);
        abc.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onAbc();
                }
            }
        });
        bottom.addView(abc, new LinearLayout.LayoutParams(0, dp(42), 1.5f));

        TextView space = new TextView(context);
        space.setText(R.string.emoji_space);
        space.setTextSize(12);
        space.setGravity(Gravity.CENTER);
        space.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onSpace();
                }
            }
        });
        bottom.addView(space, new LinearLayout.LayoutParams(0, dp(42), 4.2f));

        IconButton backspace = new IconButton(context, Key.TYPE_BACKSPACE);
        backspace.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onBackspace();
                }
            }
        });
        bottom.addView(backspace, new LinearLayout.LayoutParams(0, dp(42), 1.5f));
        addView(bottom, new LayoutParams(LayoutParams.MATCH_PARENT, dp(49)));

        // Store references for theming by tagging.
        abc.setTag("key");
        space.setTag("key");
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
        adapter.notifyDataSetChanged();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof LinearLayout && child != null) {
                LinearLayout bottom = (LinearLayout) child;
                for (int j = 0; j < bottom.getChildCount(); j++) {
                    View item = bottom.getChildAt(j);
                    if (item instanceof TextView) {
                        TextView tv = (TextView) item;
                        tv.setTextColor(theme.specialKeyText);
                        tv.setBackgroundDrawable(keyBackground(theme.specialKeyBg));
                    } else if (item instanceof IconButton) {
                        item.setBackgroundDrawable(keyBackground(theme.specialKeyBg));
                        ((IconButton) item).setColor(theme.specialKeyText);
                    }
                }
            }
        }
    }

    private GradientDrawable keyBackground(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(9));
        return drawable;
    }

    public void refreshRecents() {
        if (category == EmojiData.CATEGORY_RECENTS) {
            showCategory(category);
        }
    }

    public void showCategory(int index) {
        category = index;
        current.clear();
        if (index == EmojiData.CATEGORY_RECENTS) {
            current.addAll(Prefs.getEmojiRecents(context));
        } else {
            current.addAll(Arrays.asList(EmojiData.forCategory(index)));
        }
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
            TextView view = convertView instanceof TextView ? (TextView) convertView : new TextView(context);
            view.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            view.setText(current.get(position));
            view.setTextSize(24);
            view.setGravity(Gravity.CENTER);
            view.setTextColor(theme == null ? 0xFF202124 : theme.keyText);
            view.setIncludeFontPadding(false);
            return view;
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
            IconDrawer.draw(canvas, iconType, getWidth() / 2f, getHeight() / 2f,
                    22 * density, paint, color, false);
        }
    }
}
