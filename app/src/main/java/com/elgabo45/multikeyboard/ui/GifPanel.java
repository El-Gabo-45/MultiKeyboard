package com.elgabo45.multikeyboard.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.elgabo45.multikeyboard.R;
import com.elgabo45.multikeyboard.util.Util;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Simple GIF/sticker browser (Giphy public beta key) with search and trending. */
public class GifPanel extends LinearLayout {

    static {
        try {
            java.security.Security.insertProviderAt(org.conscrypt.Conscrypt.newProvider(), 1);
        } catch (Throwable ignored) {
        }
    }

    public interface Listener {
        void onGifSelected(String url, String previewUrl);

        void onBackToKeyboard();

        void onBackspace();
    }

    private static final String GIPHY_KEY = "sXpGFDGZs0Dv1mmNFvYaGUvYwKX0PWIh";
    private static final String TRENDING_GIF =
            "https://api.giphy.com/v1/gifs/trending?api_key=" + GIPHY_KEY + "&limit=24&rating=g";
    private static final String SEARCH_GIF =
            "https://api.giphy.com/v1/gifs/search?api_key=" + GIPHY_KEY + "&limit=24&rating=g&q=";
    private static final String TRENDING_STICKER =
            "https://api.giphy.com/v1/stickers/trending?api_key="
                    + GIPHY_KEY
                    + "&limit=24&rating=g";
    private static final String SEARCH_STICKER =
            "https://api.giphy.com/v1/stickers/search?api_key="
                    + GIPHY_KEY
                    + "&limit=24&rating=g&q=";

    private final Context context;
    private final float density;
    private Theme theme;
    private Listener listener;
    private final EditText search;
    private final GridView grid;
    private final GifAdapter adapter = new GifAdapter();
    private final TextView tabGifs;
    private final TextView tabStickers;
    private final TextView abc;
    private final TextView backspace;
    private final TextView status;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService exec = Executors.newFixedThreadPool(3);
    private boolean stickers = false;
    private String lastQuery = "";

    static class GifItem {
        String previewUrl; // still/downsized
        String gifUrl;
    }

    public GifPanel(Context context) {
        super(context);
        this.context = context;
        this.density = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackgroundColor(0xFFEEF1F6);

        // top bar: tabs + search
        LinearLayout top = new LinearLayout(context);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(6), dp(4), dp(6), dp(4));

        tabGifs = makeTab("GIFs", false);
        tabStickers = makeTab("Stickers", false);
        tabGifs.setOnClickListener(
                new OnClickListener() {
                    public void onClick(View v) {
                        setMode(false);
                    }
                });
        tabStickers.setOnClickListener(
                new OnClickListener() {
                    public void onClick(View v) {
                        setMode(true);
                    }
                });
        top.addView(tabGifs, new LinearLayout.LayoutParams(dp(72), dp(32)));
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(dp(82), dp(32));
        stLp.setMargins(dp(6), 0, 0, 0);
        top.addView(tabStickers, stLp);

        search = new EditText(context);
        search.setHint(R.string.gif_search_hint);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setPadding(dp(10), dp(6), dp(10), dp(6));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setBackgroundDrawable(null);
        LinearLayout.LayoutParams sLp =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.setMargins(dp(8), 0, 0, 0);
        top.addView(search, sLp);
        addView(
                top,
                new LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        status = new TextView(context);
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(8), dp(4), dp(8), dp(4));
        status.setText(R.string.gif_loading);
        addView(
                status,
                new LayoutParams(LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new GridView(context);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(dp(4));
        grid.setVerticalSpacing(dp(4));
        grid.setPadding(dp(4), dp(2), dp(4), dp(2));
        grid.setClipToPadding(false);
        grid.setAdapter(adapter);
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
                    public void onClick(View v) {
                        if (listener != null) listener.onBackToKeyboard();
                    }
                });
        bottom.addView(abc, new LinearLayout.LayoutParams(0, dp(40), 1.5f));

        TextView hint = new TextView(context);
        hint.setText(R.string.gif_powered);
        hint.setTextSize(10);
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(0xFF888888);
        bottom.addView(hint, new LinearLayout.LayoutParams(0, dp(40), 4f));

        backspace = new TextView(context);
        backspace.setText("⌫");
        backspace.setTextSize(18);
        backspace.setGravity(Gravity.CENTER);
        backspace.setOnClickListener(
                new OnClickListener() {
                    public void onClick(View v) {
                        if (listener != null) listener.onBackspace();
                    }
                });
        bottom.addView(backspace, new LinearLayout.LayoutParams(0, dp(40), 1.5f));
        addView(bottom, new LayoutParams(LayoutParams.MATCH_PARENT, dp(46)));

        search.addTextChangedListener(
                new TextWatcher() {
                    public void beforeTextChanged(
                            CharSequence s, int start, int count, int after) {}

                    public void onTextChanged(CharSequence s, int start, int before, int count) {}

                    public void afterTextChanged(Editable s) {
                        final String q = s.toString().trim();
                        handler.removeCallbacksAndMessages(null);
                        handler.postDelayed(
                                new Runnable() {
                                    public void run() {
                                        load(q);
                                    }
                                },
                                450);
                    }
                });
        search.setOnEditorActionListener(
                new TextView.OnEditorActionListener() {
                    public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                        if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                            handler.removeCallbacksAndMessages(null);
                            load(search.getText().toString().trim());
                            return true;
                        }
                        return false;
                    }
                });

        setMode(false);
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setTheme(Theme theme) {
        this.theme = theme;
        setBackgroundColor(theme.keyboardBg);
        search.setTextColor(theme.keyText);
        search.setHintTextColor(Util.withAlpha(theme.keyText, 120));
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(theme.keyBg);
        sb.setCornerRadius(dp(16));
        search.setBackgroundDrawable(sb);
        status.setTextColor(Util.withAlpha(theme.keyText, 160));
        abc.setTextColor(theme.specialKeyText);
        abc.setBackgroundDrawable(makeBg(theme.specialKeyBg, dp(9)));
        backspace.setBackgroundDrawable(makeBg(theme.specialKeyBg, dp(9)));
        backspace.setTextColor(theme.specialKeyText);
        applyTabStyles();
    }

    public void refresh() {
        load(search.getText().toString().trim());
    }

    private void setMode(boolean stickersMode) {
        this.stickers = stickersMode;
        applyTabStyles();
        load(search.getText().toString().trim());
    }

    private void applyTabStyles() {
        if (theme == null) return;
        styleTab(tabGifs, !stickers);
        styleTab(tabStickers, stickers);
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setTextColor(selected ? theme.accentText : theme.keyText);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? theme.accent : theme.specialKeyBg);
        bg.setCornerRadius(dp(16));
        tab.setBackgroundDrawable(bg);
    }

    private TextView makeTab(String text, boolean selected) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(13);
        return t;
    }

    private void load(final String query) {
        lastQuery = query;
        status.setText(R.string.gif_loading);
        status.setVisibility(VISIBLE);
        final boolean st = stickers;
        exec.execute(
                new Runnable() {
                    public void run() {
                        try {
                            String endpoint;
                            if (query == null || query.length() == 0) {
                                endpoint = st ? TRENDING_STICKER : TRENDING_GIF;
                            } else {
                                endpoint =
                                        (st ? SEARCH_STICKER : SEARCH_GIF)
                                                + URLEncoder.encode(query, "UTF-8");
                            }
                            String json = httpGet(endpoint);
                            final List<GifItem> items = parseGiphy(json);
                            handler.post(
                                    new Runnable() {
                                        public void run() {
                                            if (!((query == null ? "" : query).equals(lastQuery)))
                                                return;
                                            adapter.setItems(items);
                                            status.setVisibility(items.isEmpty() ? VISIBLE : GONE);
                                            if (items.isEmpty()) status.setText(R.string.gif_empty);
                                        }
                                    });
                        } catch (Exception e) {
                            handler.post(
                                    new Runnable() {
                                        public void run() {
                                            status.setVisibility(VISIBLE);
                                            status.setText(R.string.gif_error);
                                        }
                                    });
                        }
                    }
                });
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        if (conn instanceof HttpsURLConnection) {
            enableTls12((HttpsURLConnection) conn);
        }
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", "MultiKeyboard/1.0");
        InputStream is = conn.getInputStream();
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } finally {
            try {
                is.close();
            } catch (Exception ignored) {
            }
            conn.disconnect();
        }
    }

    static void enableTls12(HttpsURLConnection conn) {
        try {
            SSLContext sc;
            try {
                sc = SSLContext.getInstance("TLSv1.3");
            } catch (Exception e) {
                sc = SSLContext.getInstance("TLSv1.2");
            }
            sc.init(null, null, null);
            conn.setSSLSocketFactory(new Tls12SocketFactory(sc.getSocketFactory()));
        } catch (Exception ignored) {
            // leave default
        }
    }

    static class Tls12SocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory base;

        Tls12SocketFactory(SSLSocketFactory base) {
            this.base = base;
        }

        private Socket patch(Socket s) {
            if (s instanceof SSLSocket) {
                try {
                    ((SSLSocket) s).setEnabledProtocols(new String[] {"TLSv1.2", "TLSv1.3"});
                } catch (Exception e) {
                    try {
                        ((SSLSocket) s).setEnabledProtocols(new String[] {"TLSv1.1", "TLSv1.2"});
                    } catch (Exception ignored) {
                    }
                }
            }
            return s;
        }

        public String[] getDefaultCipherSuites() {
            return base.getDefaultCipherSuites();
        }

        public String[] getSupportedCipherSuites() {
            return base.getSupportedCipherSuites();
        }

        public Socket createSocket(Socket s, String host, int port, boolean autoClose)
                throws java.io.IOException {
            return patch(base.createSocket(s, host, port, autoClose));
        }

        public Socket createSocket(String host, int port) throws java.io.IOException {
            return patch(base.createSocket(host, port));
        }

        public Socket createSocket(String host, int port, InetAddress localHost, int localPort)
                throws java.io.IOException {
            return patch(base.createSocket(host, port, localHost, localPort));
        }

        public Socket createSocket(InetAddress host, int port) throws java.io.IOException {
            return patch(base.createSocket(host, port));
        }

        public Socket createSocket(
                InetAddress address, int port, InetAddress localAddress, int localPort)
                throws java.io.IOException {
            return patch(base.createSocket(address, port, localAddress, localPort));
        }
    }

    // Minimal JSON parsing for Giphy response (no JSON library dependency).
    private List<GifItem> parseGiphy(String json) {
        List<GifItem> out = new ArrayList<GifItem>();
        if (json == null) return out;
        int idx = 0;
        while (true) {
            int obj = json.indexOf("\"images\"", idx);
            if (obj < 0) break;
            // take a window that covers this images object
            int end = json.indexOf("\"images\"", obj + 8);
            if (end < 0) end = Math.min(json.length(), obj + 6000);
            String block = json.substring(obj, end);
            String preview = extractUrl(block, "fixed_width_small_still");
            if (preview == null) preview = extractUrl(block, "fixed_width_still");
            if (preview == null) preview = extractUrl(block, "preview_gif");
            if (preview == null) preview = extractUrl(block, "fixed_width_small");
            String gif = extractUrl(block, "fixed_width");
            if (gif == null) gif = extractUrl(block, "downsized");
            if (gif == null) gif = extractUrl(block, "original");
            if (gif != null) {
                GifItem it = new GifItem();
                it.previewUrl = preview != null ? preview : gif;
                it.gifUrl = gif;
                out.add(it);
            }
            idx = obj + 8;
            if (out.size() >= 24) break;
        }
        return out;
    }

    private String extractUrl(String block, String imageKey) {
        int k = block.indexOf("\"" + imageKey + "\"");
        if (k < 0) return null;
        int u = block.indexOf("\"url\"", k);
        if (u < 0 || u > k + 800) return null;
        int colon = block.indexOf(':', u);
        int q1 = block.indexOf('"', colon + 1);
        int q2 = block.indexOf('"', q1 + 1);
        if (q1 < 0 || q2 < 0) return null;
        String url = block.substring(q1 + 1, q2).replace("\\/", "/");
        if (url.startsWith("http")) return url;
        return null;
    }

    private GradientDrawable makeBg(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    class GifAdapter extends BaseAdapter {
        private final List<GifItem> items = new ArrayList<GifItem>();

        void setItems(List<GifItem> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        public int getCount() {
            return items.size();
        }

        public Object getItem(int p) {
            return items.get(p);
        }

        public long getItemId(int p) {
            return p;
        }

        public View getView(final int position, View convertView, ViewGroup parent) {
            ImageView iv;
            if (convertView instanceof ImageView) iv = (ImageView) convertView;
            else {
                iv = new ImageView(context);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setLayoutParams(
                        new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(90)));
                iv.setBackgroundColor(0x22000000);
            }
            final GifItem item = items.get(position);
            iv.setImageDrawable(null);
            iv.setTag(item.previewUrl);
            loadImage(item.previewUrl, iv);
            iv.setOnClickListener(
                    new OnClickListener() {
                        public void onClick(View v) {
                            if (listener != null)
                                listener.onGifSelected(item.gifUrl, item.previewUrl);
                        }
                    });
            return iv;
        }
    }

    private void loadImage(final String urlStr, final ImageView target) {
        if (urlStr == null) return;
        exec.execute(
                new Runnable() {
                    public void run() {
                        try {
                            HttpURLConnection conn =
                                    (HttpURLConnection) new URL(urlStr).openConnection();
                            if (conn instanceof HttpsURLConnection)
                                enableTls12((HttpsURLConnection) conn);
                            conn.setConnectTimeout(10000);
                            conn.setReadTimeout(10000);
                            conn.setRequestProperty("User-Agent", "MultiKeyboard/1.0");
                            InputStream is = conn.getInputStream();
                            final Bitmap bmp = BitmapFactory.decodeStream(is);
                            try {
                                is.close();
                            } catch (Exception ignored) {
                            }
                            conn.disconnect();
                            if (bmp != null) {
                                handler.post(
                                        new Runnable() {
                                            public void run() {
                                                Object tag = target.getTag();
                                                if (urlStr.equals(tag)) target.setImageBitmap(bmp);
                                            }
                                        });
                            }
                        } catch (Exception ignored) {
                        }
                    }
                });
    }
}
