package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class EmojiDataTest {

    @Test
    public void kaomojiCategoryContainsTextEmoticonsAndJapaneseFaces() {
        List<String> values =
                Arrays.asList(EmojiData.forCategory(null, EmojiData.CATEGORY_KAOMOJI));

        assertTrue(values.contains(":D"));
        assertTrue(values.contains("<3"));
        assertTrue(values.contains("¯\\_(ツ)_/¯"));
        assertTrue(values.contains("(＾▽＾)"));
        assertTrue(EmojiData.isTextEmoticon("¯\\_(ツ)_/¯"));
        assertFalse(EmojiData.isTextEmoticon("😂"));
    }
}
