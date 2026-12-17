package com.elgabo45.multikeyboard.swipe;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class SwipeTyperTest {

    @Test
    public void pathToLetterSequence_collapsesRepeats() {
        SwipeTyper typer = new SwipeTyper();
        List<SwipeTyper.KeyRect> keys = Arrays.asList(
                new SwipeTyper.KeyRect('h', 0, 0, 10, 10),
                new SwipeTyper.KeyRect('i', 10, 0, 10, 10)
        );
        List<float[]> path = new ArrayList<float[]>();
        path.add(new float[]{0,0});
        path.add(new float[]{1,0});
        path.add(new float[]{10,0});
        path.add(new float[]{11,0});
        assertEquals("hi", typer.pathToLetterSequence(path, keys));
    }

    @Test
    public void suggest_returnsClosestWord() {
        SwipeTyper typer = new SwipeTyper();
        List<SwipeTyper.KeyRect> keys = Arrays.asList(
                new SwipeTyper.KeyRect('h', 0, 0, 10, 10),
                new SwipeTyper.KeyRect('e', 10, 0, 10, 10),
                new SwipeTyper.KeyRect('y', 20, 0, 10, 10),
                new SwipeTyper.KeyRect('b', 30, 0, 10, 10)
        );
        List<float[]> path = new ArrayList<float[]>();
        path.add(new float[]{0,0});
        path.add(new float[]{10,0});
        path.add(new float[]{20,0});
        List<String> candidates = Arrays.asList("hey", "bye", "he");
        List<String> res = typer.suggest(path, keys, candidates, 3);
        assertFalse(res.isEmpty());
        assertEquals("hey", res.get(0).toLowerCase());
    }
}
