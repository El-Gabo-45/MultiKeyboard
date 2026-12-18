package com.elgabo45.multikeyboard.swipe;

import static org.junit.Assert.*;

import com.elgabo45.multikeyboard.TestTokens;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class SwipeTyperTest {

    @Test
    public void pathToLetterSequence_collapsesRepeats() {
        SwipeTyper typer = new SwipeTyper();
        String token = TestTokens.letters(91, 2);
        char first = token.charAt(0);
        char second = token.charAt(1);
        List<SwipeTyper.KeyRect> keys =
                Arrays.asList(
                        new SwipeTyper.KeyRect(first, 0, 0, 10, 10),
                        new SwipeTyper.KeyRect(second, 10, 0, 10, 10));
        List<float[]> path = new ArrayList<float[]>();
        path.add(new float[] {0, 0});
        path.add(new float[] {1, 0});
        path.add(new float[] {10, 0});
        path.add(new float[] {11, 0});
        assertEquals(token, typer.pathToLetterSequence(path, keys));
    }

    @Test
    public void suggest_returnsClosestWord() {
        SwipeTyper typer = new SwipeTyper();
        String token = TestTokens.letters(92, 3);
        char a = token.charAt(0);
        char b = token.charAt(1);
        char c = token.charAt(2);
        char d = TestTokens.otherLetter(c);
        List<SwipeTyper.KeyRect> keys =
                Arrays.asList(
                        new SwipeTyper.KeyRect(a, 0, 0, 10, 10),
                        new SwipeTyper.KeyRect(b, 10, 0, 10, 10),
                        new SwipeTyper.KeyRect(c, 20, 0, 10, 10),
                        new SwipeTyper.KeyRect(d, 30, 0, 10, 10));
        List<float[]> path = new ArrayList<float[]>();
        path.add(new float[] {0, 0});
        path.add(new float[] {10, 0});
        path.add(new float[] {20, 0});
        List<String> candidates = Arrays.asList(token, "" + d + b + c, "" + a + b);
        List<String> res = typer.suggest(path, keys, candidates, 3);
        assertFalse(res.isEmpty());
        assertEquals(token, res.get(0).toLowerCase());
    }
}
