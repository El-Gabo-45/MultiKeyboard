package com.elgabo45.multikeyboard.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.input.ImageCommitSupport;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.util.ClipboardEntry;
import com.elgabo45.multikeyboard.util.ClipboardImageStore;
import com.elgabo45.multikeyboard.util.ClipboardReader;
import com.elgabo45.multikeyboard.util.Prefs;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Gboard-inspired clipboard panel with a persistent local history for text and images. */
public class ClipboardPanel extends LinearLayout {

    public interface Listener {
        void onPaste(ClipboardEntry entry);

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
    private final List<ClipboardEntry> items = new ArrayList<ClipboardEntry>();
    private ClipboardEntry primary;
    private boolean imagesEnabled;
    private String[] acceptedImageMimeTypes = new String[0];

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

    public void setAcceptedImageMimeTypes(String[] acceptedTypes) {
        String[] safeTypes = acceptedTypes == null ? new String[0] : acceptedTypes.clone();
        boolean enabled = ImageCommitSupport.acceptsImageMimeTypes(safeTypes);
        acceptedImageMimeTypes = safeTypes;
        imagesEnabled = enabled;
        refresh();
    }

    private boolean canPasteImage(ClipboardEntry entry) {
        return imagesEnabled
                && entry != null
                && ImageCommitSupport.acceptsMimeType(acceptedImageMimeTypes, entry.mime);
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
        primary = ClipboardReader.readPrimary(context);
        if (primary != null && primary.isImage() && !canPasteImage(primary)) {
            primary = null;
        }
        items.clear();
        boolean historyEnabled = Prefs.isClipboardHistoryEnabled(context);
        if (historyEnabled) {
            loadHistory();
            if (primary != null
                    && (!primary.isImage() || canPasteImage(primary))
                    && !items.contains(primary)) {
                boolean added = false;
                if (primary.isText()) {
                    Prefs.addClipboardItem(context, primary.text, 0L);
                    added = true;
                } else if (primary.isImage() && primary.path != null && primary.path.length() > 0) {
                    Prefs.addClipboardImage(context, primary.path, primary.mime, 0L);
                    added = true;
                }
                if (added) {
                    items.clear();
                    loadHistory();
                }
            }
        }
        if (primary != null
                && (!primary.isImage() || canPasteImage(primary))
                && !items.contains(primary)) {
            // Show the current primary clip even when history is off or it could not be saved.
            ClipboardEntry current =
                    primary.isImage()
                            ? ClipboardEntry.image(
                                    primary.path, primary.mime, primary.sourceUri, 0L)
                            : ClipboardEntry.text(primary.text, 0L);
            items.add(current != null ? current : primary);
        }
        Collections.sort(
                items,
                new Comparator<ClipboardEntry>() {
                    @Override
                    public int compare(ClipboardEntry first, ClipboardEntry second) {
                        if (first.time == second.time) {
                            return 0;
                        }
                        return first.time > second.time ? -1 : 1;
                    }
                });
        if (imagesEnabled) {
            Set<String> keepPaths = new HashSet<String>();
            for (ClipboardEntry entry : Prefs.getClipboardEntries(context)) {
                if (entry != null && entry.isImage() && entry.path != null) {
                    keepPaths.add(entry.path);
                }
            }
            ClipboardImageStore.pruneExcept(context, keepPaths);
        }
        rebuildList();
    }

    private void loadHistory() {
        for (ClipboardEntry saved : Prefs.getClipboardEntries(context)) {
            if (saved == null) {
                continue;
            }
            if (saved.isImage() && !canPasteImage(saved)) {
                continue;
            }
            if (saved.isImage()
                    && (saved.path == null
                            || !ClipboardImageStore.isCompleteImageFile(
                                    new File(saved.path), saved.mime))) {
                Prefs.removeClipboardEntry(context, saved);
                continue;
            }
            if (!items.contains(saved)) {
                items.add(saved);
            }
        }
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
            final ClipboardEntry entry = items.get(i);
            View card = entry.isImage() ? buildImageCard(entry) : buildTextCard(entry);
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

    private View buildTextCard(final ClipboardEntry entry) {
        TextView card = new TextView(context);
        card.setText(entry.text);
        card.setTextSize(13);
        card.setMaxLines(3);
        card.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.setPadding(dp(10), dp(9), dp(10), dp(9));
        card.setMinHeight(dp(58));
        card.setClickable(true);
        card.setFocusable(true);
        if (theme != null) {
            card.setTextColor(theme.keyText);
        }
        card.setBackgroundDrawable(cardBackground());
        wireCard(card, entry);
        return card;
    }

    private View buildImageCard(final ClipboardEntry entry) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        card.setPadding(dp(5), dp(5), dp(5), dp(5));
        card.setMinimumHeight(dp(84));
        card.setClickable(true);
        card.setFocusable(true);
        card.setBackgroundDrawable(cardBackground());

        ImageView preview = new ImageView(context);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackgroundColor(theme != null ? theme.specialKeyBg : 0xFFEEEEEE);
        int screenWidth = context.getResources().getDisplayMetrics().widthPixels;
        int cardWidth = Math.max(dp(96), (screenWidth - dp(26)) / 2);
        Bitmap thumbnail = loadThumbnail(entry.path, cardWidth, dp(96));
        if (thumbnail != null) {
            preview.setImageBitmap(thumbnail);
        }
        card.addView(preview, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(96)));

        TextView label = new TextView(context);
        label.setText(R.string.clipboard_image_label);
        label.setTextSize(12);
        label.setMaxLines(1);
        label.setPadding(0, dp(4), 0, 0);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        if (theme != null) {
            label.setTextColor(theme.keyText);
        }
        card.addView(
                label,
                new LinearLayout.LayoutParams(
                        LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        wireCard(card, entry);
        return card;
    }

    private void wireCard(final View card, final ClipboardEntry entry) {
        card.setOnClickListener(
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (listener != null) {
                            listener.onPaste(entry);
                        }
                    }
                });
        card.setOnLongClickListener(
                new OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        Prefs.removeClipboardEntry(context, entry);
                        if (primary != null && primary.equals(entry)) {
                            clearSystemClipboard();
                        }
                        Toast.makeText(context, R.string.clipboard_removed, Toast.LENGTH_SHORT)
                                .show();
                        refresh();
                        return true;
                    }
                });
    }

    private GradientDrawable cardBackground() {
        int color = theme != null ? theme.keyBg : 0xFFFFFFFF;
        return rounded(color, 10);
    }

    private Bitmap loadThumbnail(String path, int reqWidth, int reqHeight) {
        if (path == null || path.length() == 0) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int targetWidth = Math.max(1, reqWidth);
            int targetHeight = Math.max(1, reqHeight);
            int sample = 1;
            // Stop before either decoded dimension drops below the view size; otherwise
            // CENTER_CROP has to upscale the thumbnail and the preview looks blurry.
            while ((bounds.outWidth / (sample * 2)) >= targetWidth
                    && (bounds.outHeight / (sample * 2)) >= targetHeight) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, options);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void styleEmpty() {
        if (theme == null) {
            return;
        }
        empty.setTextColor(theme.barText);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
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
