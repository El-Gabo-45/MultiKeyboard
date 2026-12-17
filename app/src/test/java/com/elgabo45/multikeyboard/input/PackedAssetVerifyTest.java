package com.elgabo45.multikeyboard.input;

import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class PackedAssetVerifyTest {
    private static File repoRoot() {
        File cwd = new File(System.getProperty("user.dir"));
        if (new File(cwd, "data").isDirectory()) return cwd;
        if (cwd.getParentFile() != null && new File(cwd.getParentFile(), "data").isDirectory()) {
            return cwd.getParentFile();
        }
        return cwd;
    }

    @Test
    public void allPackedDictionariesMatchTextSources() throws Exception {
        File root = repoRoot();
        String[] codes = {"de","el","en","es","fr","it","ja","ko","pt","ru","sr","uk","yue","zh","zh_bpmf"};
        for (String code : codes) {
            File txt = new File(root, "data/dict/" + code + ".txt");
            File bin = new File(root, "app/src/main/assets/dict/" + code + ".bin");
            Dictionary text = Dictionary.fromReader(code,
                    new InputStreamReader(new FileInputStream(txt), StandardCharsets.UTF_8));
            Dictionary packed = Dictionary.fromBinary(code, Files.readAllBytes(bin.toPath()));
            assertEquals("size " + code, text.size(), packed.size());
            if ("ja".equals(code)) {
                assertEquals("exact", text.lookupJapaneseExact("こう", 10),
                        packed.lookupJapaneseExact("こう", 10));
                assertEquals("predictive", text.lookupJapanesePredictive("にほん", 30),
                        packed.lookupJapanesePredictive("にほん", 30));
            } else if ("zh".equals(code) || "yue".equals(code)) {
                assertEquals("phonetic exact", text.lookupJapaneseExact("ni", 10),
                        packed.lookupJapaneseExact("ni", 10));
                assertEquals("phonetic predictive", text.lookupJapanesePredictive("ni", 30),
                        packed.lookupJapanesePredictive("ni", 30));
            } else if (!"zh_bpmf".equals(code)) {
                assertEquals("top " + code, text.getTopWords(20), packed.getTopWords(20));
                assertEquals("lookup " + code, text.lookup("de", 20), packed.lookup("de", 20));
                String top = text.getTopWords(1).get(0);
                assertTrue("contains " + code, packed.containsWord(top));
            }
        }
    }

    @Test
    public void allPackedNgramsMatchTextSources() throws Exception {
        File root = repoRoot();
        String[] codes = {"de","el","en","es","fr","it","ko","pt","ru","sr","uk"};
        // Small parser mirroring legacy format, compare a few sampled keys per asset.
        for (String code : codes) {
            File bin = new File(root, "app/src/main/assets/ngram/" + code + ".bin");
            java.nio.ByteBuffer buf = java.nio.ByteBuffer.wrap(Files.readAllBytes(bin.toPath()));
            NextWordModel model = NextWordModel.fromBinary(buf);
            List<String> lines = Files.readAllLines(new File(root, "data/ngram/" + code + ".txt").toPath(),
                    StandardCharsets.UTF_8);
            int checked = 0;
            for (String line : lines) {
                String[] p = line.split("\t");
                if (p.length != 3 || p[0].length() != 1) continue;
                String[] actual;
                if ("B".equals(p[0])) {
                    actual = model.lookupBigram(p[1]);
                } else if ("T".equals(p[0])) {
                    int sp = p[1].indexOf(' ');
                    if (sp <= 0) continue;
                    actual = model.lookupTrigram(p[1].substring(0, sp), p[1].substring(sp + 1));
                } else {
                    continue;
                }
                if (actual == null) continue;
                List<String> expected = Arrays.asList(p[2].split(","));
                assertEquals("ngram " + code + " key=" + p[1],
                        expected, Arrays.asList(actual));
                checked++;
                if (checked >= 55) break;
            }
            assertTrue("checked " + code, checked > 0);
        }
    }
}
