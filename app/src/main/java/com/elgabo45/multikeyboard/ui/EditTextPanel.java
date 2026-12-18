package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elgabo45.multikeyboard.R;
import java.util.ArrayList;
import java.util.List;

/** Gboard-style text editing pad: cursor movement, selection and clipboard actions. */
public class EditTextPanel extends LinearLayout {

    public interface Listener {
        void onLeft();

        void onRight();

        void onUp();

        void onDown();

        void onHome();

        void onEnd();

        void onSelectAll();

        void onCopy();

        void onCut();

        void onPaste();

        void onDelete();

        void onAbc();
    }

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final TextView title;
    private final List<TextView> textButtons = new ArrayList<TextView>();
    private final List<Integer> buttonStyles = new ArrayList<Integer>();
    private final TextView arrowLeft;
    private final TextView arrowRight;
    private final TextView arrowUp;
    private final TextView arrowDown;

    private static final int STYLE_KEY = 0;
    private static final int STYLE_ACTION = 1;
    private static final int STYLE_ACCENT = 2;

    public EditTextPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(6), dp(6), dp(6), dp(6));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(context);
        title.setText(R.string.panel_edit_text);
        title.setTextSize(13);
        header.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView abc =
                addButton(
                        header,
                        "ABC",
                        1.4f,
                        STYLE_ACCENT,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onAbc();
                            }
                        });
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, dp(28)));

        LinearLayout arrows = row();
        arrowLeft =
                addButton(
                        arrows,
                        "\u2190",
                        1f,
                        STYLE_KEY,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onLeft();
                            }
                        });
        arrowUp =
                addButton(
                        arrows,
                        "\u2191",
                        1f,
                        STYLE_KEY,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onUp();
                            }
                        });
        arrowDown =
                addButton(
                        arrows,
                        "\u2193",
                        1f,
                        STYLE_KEY,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onDown();
                            }
                        });
        arrowRight =
                addButton(
                        arrows,
                        "\u2192",
                        1f,
                        STYLE_KEY,
                        new Runnable() {
                            @Override
                            public void run() {
                                if (listener != null) listener.onRight();
                            }
                        });
        addView(arrows, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = row();
        addButton(
                nav,
                context.getString(R.string.edit_home),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onHome();
                    }
                });
        addButton(
                nav,
                context.getString(R.string.edit_end),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onEnd();
                    }
                });
        addButton(
                nav,
                context.getString(R.string.edit_select_all),
                1.5f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onSelectAll();
                    }
                });
        addButton(
                nav,
                context.getString(R.string.edit_delete),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onDelete();
                    }
                });
        addView(nav, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout clip = row();
        addButton(
                clip,
                context.getString(R.string.edit_copy),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onCopy();
                    }
                });
        addButton(
                clip,
                context.getString(R.string.edit_cut),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onCut();
                    }
                });
        addButton(
                clip,
                context.getString(R.string.edit_paste),
                1f,
                STYLE_ACTION,
                new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onPaste();
                    }
                });
        addView(clip, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        return row;
    }

    private TextView addButton(
            LinearLayout parent, String label, float weight, int style, final Runnable action) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(style == STYLE_KEY ? 21 : 12);
        view.setSingleLine(true);
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        action.run();
                    }
                });
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, weight);
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        parent.addView(view, params);
        textButtons.add(view);
        buttonStyles.add(style);
        return view;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        title.setTextColor(theme.barText);
        for (int i = 0; i < textButtons.size(); i++) {
            TextView view = textButtons.get(i);
            int style = buttonStyles.get(i);
            int normal =
                    style == STYLE_KEY
                            ? theme.keyBg
                            : (style == STYLE_ACCENT ? theme.accent : theme.specialKeyBg);
            int pressed =
                    style == STYLE_KEY
                            ? theme.keyPressedBg
                            : (style == STYLE_ACCENT ? theme.accent : theme.specialKeyPressedBg);
            int textColor =
                    style == STYLE_KEY
                            ? theme.keyText
                            : (style == STYLE_ACCENT ? theme.accentText : theme.specialKeyText);
            view.setTextColor(textColor);
            StateListDrawable states = new StateListDrawable();
            states.addState(new int[] {android.R.attr.state_pressed}, rounded(pressed, 9));
            states.addState(new int[] {}, rounded(normal, 9));
            view.setBackgroundDrawable(states);
        }
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * density);
    }
}
