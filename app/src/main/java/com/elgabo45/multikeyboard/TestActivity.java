package com.elgabo45.multikeyboard;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.elgabo45.multikeyboard.ui.Theme;

/** A tiny playground used to try the IME immediately after installing it. */
public class TestActivity extends Activity {

    private Theme theme;
    private float density;
    private EditText editText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        theme = Theme.fromPrefs(this);
        getWindow().setBackgroundDrawable(new ColorDrawable(theme.keyboardBg));
        if (Build.VERSION.SDK_INT >= 21) {
            Api21.setStatusBarColor(this, theme.dark ? 0xFF000000 : 0xFFDDE2EA);
        }
        setContentView(buildContent());
        editText.postDelayed(
                new Runnable() {
                    @Override
                    public void run() {
                        editText.requestFocus();
                        InputMethodManager imm =
                                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
                        }
                    }
                },
                350);
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private GradientDrawable rounded(int color, float radiusDp, int strokeColor, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeWidth > 0) {
            drawable.setStroke(dp(strokeWidth), strokeColor);
        }
        return drawable;
    }

    private View buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(theme.keyboardBg);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(22), dp(20), dp(20));
        scroll.addView(
                content,
                new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText(R.string.test_title);
        title.setTextSize(26);
        title.setTextColor(theme.keyText);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        content.addView(title);

        TextView description = new TextView(this);
        description.setText(R.string.test_description);
        description.setTextSize(14);
        description.setTextColor(theme.barText);
        description.setPadding(0, dp(6), 0, dp(14));
        description.setLineSpacing(dp(2), 1f);
        content.addView(description);

        if (!isImeEnabled()) {
            TextView warning = new TextView(this);
            warning.setText(R.string.test_not_enabled);
            warning.setTextSize(14);
            warning.setTextColor(theme.dark ? 0xFFF28B82 : 0xFFD93025);
            warning.setPadding(0, 0, 0, dp(10));
            content.addView(warning);
        }

        editText = new EditText(this);
        editText.setHint(R.string.test_hint);
        editText.setTextSize(18);
        editText.setTextColor(theme.keyText);
        editText.setHintTextColor(theme.barText);
        editText.setBackgroundDrawable(rounded(theme.keyBg, 16, theme.divider, 1));
        editText.setPadding(dp(14), dp(14), dp(14), dp(14));
        editText.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editText.setSingleLine(false);
        editText.setImeOptions(EditorInfo.IME_ACTION_NONE);
        editText.setGravity(Gravity.TOP | Gravity.START);
        editText.setMinLines(5);
        editText.setHorizontallyScrolling(false);
        LinearLayout.LayoutParams editParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        content.addView(editText, editParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(14), 0, 0);

        TextView picker =
                button(
                        R.string.test_change_keyboard,
                        theme.specialKeyBg,
                        theme.specialKeyText,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                InputMethodManager imm =
                                        (InputMethodManager)
                                                getSystemService(Context.INPUT_METHOD_SERVICE);
                                if (imm != null) {
                                    imm.showInputMethodPicker();
                                }
                            }
                        });
        LinearLayout.LayoutParams pickerParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pickerParams.setMargins(dp(3), 0, dp(3), 0);
        buttons.addView(picker, pickerParams);

        TextView settings =
                button(
                        R.string.test_settings,
                        theme.accent,
                        theme.accentText,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                startActivity(
                                        new Intent(TestActivity.this, SettingsActivity.class));
                            }
                        });
        LinearLayout.LayoutParams settingsParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        settingsParams.setMargins(dp(3), 0, dp(3), 0);
        buttons.addView(settings, settingsParams);
        content.addView(buttons);
        return scroll;
    }

    private TextView button(
            int labelRes, int background, int foreground, View.OnClickListener listener) {
        TextView view = new TextView(this);
        view.setText(labelRes);
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(foreground);
        view.setBackgroundDrawable(rounded(background, 12, 0, 0));
        view.setPadding(dp(8), dp(12), dp(8), dp(12));
        view.setClickable(true);
        view.setOnClickListener(listener);
        return view;
    }

    private boolean isImeEnabled() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) {
            return false;
        }
        for (android.view.inputmethod.InputMethodInfo info : imm.getEnabledInputMethodList()) {
            if (getPackageName().equals(info.getPackageName())) {
                return true;
            }
        }
        return false;
    }

    @TargetApi(21)
    private static class Api21 {
        static void setStatusBarColor(Activity activity, int color) {
            activity.getWindow().setStatusBarColor(color);
        }
    }
}
