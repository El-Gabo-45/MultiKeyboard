package com.elgabo45.multikeyboard.input;

import static org.junit.Assert.*;

import android.text.InputType;
import org.junit.Test;

public class InputSecurityPolicyTest {

    @Test
    public void password_disablesSuggestionsAndLearning() {
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        InputSecurityPolicy p = new InputSecurityPolicy(type);
        assertTrue(p.password);
        assertTrue(p.noSuggestions);
        assertTrue(p.noLearning);
    }

    @Test
    public void noSuggestionsFlag_keepsKeyboardCandidatesButDisablesLearning() {
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        InputSecurityPolicy p = new InputSecurityPolicy(type);
        assertFalse(p.password);
        assertFalse(p.noSuggestions);
        assertTrue(p.noLearning);
    }

    @Test
    public void emailText_keepsCandidatesButDoesNotLearn() {
        int type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
        InputSecurityPolicy p = new InputSecurityPolicy(type);
        assertFalse(p.password);
        assertFalse(p.noSuggestions);
        assertTrue(p.noLearning);
    }

    @Test
    public void normalText_allowsBoth() {
        int type = InputType.TYPE_CLASS_TEXT;
        InputSecurityPolicy p = new InputSecurityPolicy(type);
        assertFalse(p.password);
        assertFalse(p.noSuggestions);
        assertFalse(p.noLearning);
    }
}
