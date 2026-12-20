import android.os.Bundle;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;
import com.elgabo45.multikeyboard.input.ClipboardSuggestionPolicy;
import com.elgabo45.multikeyboard.input.EditorSession;
import com.elgabo45.multikeyboard.input.ImageCommitSupport;
import com.elgabo45.multikeyboard.input.Key;
import com.elgabo45.multikeyboard.input.KeyboardLayout;
import com.elgabo45.multikeyboard.input.Language;
import com.elgabo45.multikeyboard.util.ClipboardEntry;
import java.util.Arrays;

public final class CoreSmoke {
    private static final class TestInputConnection implements InputConnection {
        boolean committed;

        @Override
        public boolean commitContent(InputContentInfo info, int flags, Bundle options) {
            committed = true;
            return true;
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static String bases(KeyboardLayout.Row row, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end; i++) {
            String base = row.keys.get(i).base;
            if (base != null) result.append(base);
        }
        return result.toString();
    }

    private static void assertRows(int layout, String top, String middle, String bottom) {
        java.util.List<KeyboardLayout.Row> rows =
                KeyboardLayout.build(
                        Language.ENGLISH.withLayout(layout),
                        KeyboardLayout.MODE_LETTERS,
                        false,
                        new KeyboardLayout.Options());
        require(rows.size() == 4, "layout " + layout + " must have 3 letter rows + action row");
        require(
                top.equals(bases(rows.get(0), 0, rows.get(0).keys.size())),
                "top row layout " + layout);
        require(
                middle.equals(bases(rows.get(1), 0, rows.get(1).keys.size())),
                "home row layout " + layout);
        require(
                bottom.equals(bases(rows.get(2), 1, rows.get(2).keys.size() - 1)),
                "bottom row layout " + layout);
        float width = 0f;
        for (Key key : rows.get(2).keys) width += key.weight;
        require(width <= 10.01f, "bottom row exceeds 10u for layout " + layout + ": " + width);
    }

    private static void testKeyboardLayouts() {
        assertRows(Language.LAYOUT_AZERTY, "azertyuiop", "qsdfghjklm", "wxcvbn");
        assertRows(Language.LAYOUT_QWERTZ, "qwertzuiopü", "asdfghjklöä", "yxcvbnmß");
        assertRows(Language.LAYOUT_COLEMAK, "qwfpgjluy", "arstdhneio", "zxcvbkm");
        assertRows(Language.LAYOUT_DVORAK, "',.pyfgcrl", "aoeuidhtns", ";qjkxbmwvz");
        require(
                Language.isLayoutAllowed(Language.FRENCH, Language.LAYOUT_COLEMAK),
                "French must support Colemak override");
        require(
                Language.isLayoutAllowed(Language.GERMAN, Language.LAYOUT_DVORAK),
                "German must support Dvorak override");
        require(
                !Language.isLayoutAllowed(Language.JAPANESE, Language.LAYOUT_DVORAK),
                "Japanese must reject Latin override");

        for (Language language : Language.ALL) {
            java.util.List<KeyboardLayout.Row> rows =
                    KeyboardLayout.build(
                            language,
                            KeyboardLayout.MODE_LETTERS,
                            false,
                            new KeyboardLayout.Options());
            require(rows != null && !rows.isEmpty(), "missing rows for " + language.code);
            for (KeyboardLayout.Row row : rows)
                require(!row.keys.isEmpty(), "empty row for " + language.code);
        }

        java.util.List<KeyboardLayout.Row> first =
                KeyboardLayout.build(
                        Language.ENGLISH,
                        KeyboardLayout.MODE_LETTERS,
                        false,
                        new KeyboardLayout.Options());
        first.get(0).keys.get(0).label = "corrupted";
        java.util.List<KeyboardLayout.Row> second =
                KeyboardLayout.build(
                        Language.ENGLISH,
                        KeyboardLayout.MODE_LETTERS,
                        false,
                        new KeyboardLayout.Options());
        require(
                "q".equals(second.get(0).keys.get(0).label),
                "cached layout leaked a caller mutation");
    }

    private static void testClipboardSuggestionPolicy() {
        ClipboardEntry image = ClipboardEntry.image("/tmp/clipboard.png", "image/png", null);
        ClipboardEntry text = ClipboardEntry.text("hello from clipboard");
        ClipboardEntry selected =
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(image, text), new String[0], false, null);
        require(selected == text, "unsupported clipboard image must not replace text suggestion");

        selected =
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(image, text), new String[] {"image/*"}, false, null);
        require(selected == image, "editor-advertised image should be eligible for suggestion");

        ClipboardEntry contact = ClipboardEntry.text("5551234567");
        selected =
                ClipboardSuggestionPolicy.choose(
                        Arrays.asList(contact, text), new String[0], false, null);
        require(
                selected == text,
                "contact-like text should be skipped when address suggestions are disabled");
    }

    private static void testEditorCapabilities() {
        require(
                ImageCommitSupport.acceptsMimeType(new String[] {"image/*"}, "image/png"),
                "wildcard image MIME rejected");
        require(
                ImageCommitSupport.acceptsMimeType(new String[] {"image/png"}, "image/png"),
                "exact image MIME rejected");
        require(
                !ImageCommitSupport.acceptsMimeType(new String[] {"image/png"}, "image/gif"),
                "mismatched image MIME accepted");
        require(
                !ImageCommitSupport.acceptsImageMimeTypes(new String[] {"*/*"}),
                "generic MIME wildcard must not enable images");

        EditorSession session = new EditorSession();
        session.start(null);
        require(
                !session.isActive() && session.hidesSuggestions() && session.disablesLearning(),
                "missing editor metadata must fail closed");
        session.finish();

        EditorInfo editor = new EditorInfo();
        editor.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        editor.contentMimeTypes = new String[] {"text/plain", "image/png"};
        session.start(editor);
        require(session.isActive(), "normal editor session did not start");
        require(!session.hidesSuggestions(), "plain text field lost local suggestions");
        require(session.disablesLearning(), "NO_SUGGESTIONS field must not be learned");
        require(
                session.acceptedImageMimeTypes().length == 1,
                "image MIME capabilities were not filtered");
        session.finish();
        require(
                session.acceptedImageMimeTypes().length == 0,
                "editor MIME capabilities leaked after finish");

        EditorInfo password = new EditorInfo();
        password.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        session.start(password);
        require(
                session.hidesSuggestions() && session.disablesLearning(),
                "password field not protected");
    }

    public static void main(String[] args) {
        testKeyboardLayouts();
        testClipboardSuggestionPolicy();
        testEditorCapabilities();
        System.out.println(
                "Core smoke passed: 15 languages, 4 Latin profiles, cache isolation, clipboard policy, editor privacy and MIME gates.");
    }
}
