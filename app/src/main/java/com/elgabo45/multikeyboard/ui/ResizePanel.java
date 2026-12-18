package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.util.Prefs;
import java.util.ArrayList;
import java.util.List;

/** Live keyboard height control, accessible directly from the keyboard toolbar. */
public class ResizePanel extends LinearLayout {

    public interface Listener {
        void onHeightChanged(int heightDp);

        void onClose();
    }

    private static final int MIN_DP = 170;
    private static final int MAX_DP = 400;

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final TextView title;
    private final TextView valueText;
    private final TextView done;
    private final SeekBar seekBar;
    private final List<TextView> chips = new ArrayList<TextView>();
    private final List<Integer> chipValues = new ArrayList<Integer>();

    public ResizePanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(context);
        title.setText(R.string.panel_resize);
        title.setTextSize(14);
        header.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        valueText = new TextView(context);
        valueText.setTextSize(14);
        valueText.setGravity(Gravity.END);
        header.addView(valueText, new LayoutParams(dp(62), LayoutParams.WRAP_CONTENT));

        done = new TextView(context);
        done.setText(R.string.resize_done);
        done.setTextSize(13);
        done.setGravity(Gravity.CENTER);
        done.setPadding(dp(14), dp(5), dp(14), dp(5));
        done.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onClose();
                        }
                    }
                });
        LinearLayout.LayoutParams doneParams =
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        doneParams.setMargins(dp(8), 0, 0, 0);
        header.addView(done, doneParams);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        int current = Prefs.getKeyboardHeight(context);
        valueText.setText(current + " dp");

        seekBar = new SeekBar(context);
        seekBar.setMax(MAX_DP - MIN_DP);
        seekBar.setProgress(current - MIN_DP);
        seekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                        int value = MIN_DP + progress;
                        valueText.setText(value + " dp");
                        if (fromUser && listener != null) {
                            listener.onHeightChanged(value);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {}
                });
        addView(seekBar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(38)));

        LinearLayout presets = new LinearLayout(context);
        presets.setOrientation(HORIZONTAL);
        presets.setPadding(0, dp(4), 0, 0);
        addPreset(presets, R.string.resize_small, 250);
        addPreset(presets, R.string.resize_normal, 340);
        addPreset(presets, R.string.resize_large, 400);
        addView(presets, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void addPreset(LinearLayout parent, int labelRes, final int heightDp) {
        final TextView chip = new TextView(context);
        chip.setText(labelRes);
        chip.setTextSize(13);
        chip.setGravity(Gravity.CENTER);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setPadding(dp(8), dp(10), dp(8), dp(10));
        chip.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        seekBar.setProgress(heightDp - MIN_DP);
                        if (listener != null) {
                            listener.onHeightChanged(heightDp);
                        }
                    }
                });
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(chip, params);
        chips.add(chip);
        chipValues.add(heightDp);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        title.setTextColor(theme.keyText);
        valueText.setTextColor(theme.accent);
        done.setTextColor(theme.accentText);
        done.setBackgroundDrawable(rounded(theme.accent, 16));
        for (int i = 0; i < chips.size(); i++) {
            TextView chip = chips.get(i);
            chip.setTextColor(theme.specialKeyText);
            StateListDrawable states = new StateListDrawable();
            states.addState(
                    new int[] {android.R.attr.state_pressed},
                    rounded(theme.specialKeyPressedBg, 12));
            states.addState(new int[] {}, rounded(theme.specialKeyBg, 12));
            chip.setBackgroundDrawable(states);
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
