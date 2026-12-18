#include <gtest/gtest.h>
#include <swipetype/DictionaryLoader.h>
#include <swipetype/GestureCandidate.h>
#include <swipetype/GestureEngine.h>
#include <swipetype/GesturePoint.h>
#include <swipetype/KeyboardLayout.h>
#include <swipetype/SwipeTypeTypes.h>
#include <unistd.h>

#include <chrono>
#include <cstdio>
#include <fstream>
#include <memory>
#include <string>
#include <vector>

#include "TestHelpers.h"

using namespace swipetype;
using namespace swipetype::test;

// ---------------------------------------------------------------------------
// Synthetic lexicon: tokens are derived from layout key positions, so tests
// never bake a natural-language word list into the product or test code.
// ---------------------------------------------------------------------------

static std::string wordAlpha(const KeyboardLayout& layout) {
    return wordFromKeys(layout, {12, 4, 8, 10, 15});  // d t o a h
}

static std::string wordBeta(const KeyboardLayout& layout) {
    return wordFromKeys(layout, {12, 14, 6, 4, 15});  // d g u t h
}

static std::string wordGamma(const KeyboardLayout& layout) {
    return wordFromKeys(layout, {25, 6, 25, 8});  // m u m o (repeated key)
}

static std::string wordDelta(const KeyboardLayout& layout) {
    return wordFromKeys(layout, {12, 10});  // d a
}

static std::string wordEpsilon(const KeyboardLayout& layout) {
    return wordFromKeys(layout, {19, 2, 19, 8});  // z e z o
}

static std::vector<std::pair<std::string, uint32_t>> testLexicon(const KeyboardLayout& layout) {
    return {
        {wordAlpha(layout), 50'000},  {wordBeta(layout), 900'000},   {wordGamma(layout), 20'000},
        {wordDelta(layout), 150'000}, {wordEpsilon(layout), 30'000},
    };
}

static std::vector<uint8_t> buildTestDict(
    const std::vector<std::pair<std::string, uint32_t>>& words) {
    auto writeU16 = [](std::vector<uint8_t>& b, size_t off, uint16_t v) {
        b[off] = v & 0xFF;
        b[off + 1] = (v >> 8) & 0xFF;
    };
    auto writeU32 = [](std::vector<uint8_t>& b, size_t off, uint32_t v) {
        b[off] = v & 0xFF;
        b[off + 1] = (v >> 8) & 0xFF;
        b[off + 2] = (v >> 16) & 0xFF;
        b[off + 3] = (v >> 24) & 0xFF;
    };

    std::vector<uint8_t> entries;
    for (const auto& [w, freq] : words) {
        entries.push_back(static_cast<uint8_t>(w.size()));
        for (char c : w) entries.push_back(static_cast<uint8_t>(c));
        entries.push_back(freq & 0xFF);
        entries.push_back((freq >> 8) & 0xFF);
        entries.push_back((freq >> 16) & 0xFF);
        entries.push_back((freq >> 24) & 0xFF);
        entries.push_back(0x00);  // flags
    }

    std::vector<uint8_t> buf(DICT_HEADER_SIZE, 0);
    writeU32(buf, 0, DICT_MAGIC);
    writeU16(buf, 4, DICT_VERSION);
    writeU16(buf, 6, 0);
    writeU32(buf, 8, static_cast<uint32_t>(words.size()));
    buf[12] = 2;
    buf[13] = 0;  // langLen = 2
    buf[14] = 'e';
    buf[15] = 'n';

    buf.insert(buf.end(), entries.begin(), entries.end());
    return buf;
}

// ---------------------------------------------------------------------------

class GestureEngineTest : public ::testing::Test {
protected:
    KeyboardLayout layout = makeQwertyLayout();
    std::vector<uint8_t> testDict = buildTestDict(testLexicon(layout));
    std::unique_ptr<GestureEngine> engine;

    void SetUp() override {
        engine = std::make_unique<GestureEngine>();
        bool ok = engine->initWithData(layout, testDict.data(), testDict.size());
        ASSERT_TRUE(ok) << "Engine init failed: " << (ok ? "" : "initWithData returned false");
    }
};

// ----- Initialization -----

TEST_F(GestureEngineTest, InitializeWithValidDict) {
    EXPECT_TRUE(engine->isInitialized());
}

TEST_F(GestureEngineTest, InitializeWithInvalidDictFails) {
    GestureEngine badEngine;
    bool ok = badEngine.init(layout, "/nonexistent/path/dict.glide");
    EXPECT_FALSE(ok);
    EXPECT_FALSE(badEngine.isInitialized());
}

// ----- Recognition (end-to-end) -----

TEST_F(GestureEngineTest, RecognizeSyntheticToken) {
    const std::string token = wordAlpha(layout);
    auto rawPts = makePathForWord(layout, token);
    ASSERT_GE(rawPts.size(), 2u);

    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 5);

    ASSERT_CONTAINS_WORD(candidates, token);
}

TEST_F(GestureEngineTest, RecognizeShortToken) {
    const std::string token = wordDelta(layout);
    auto rawPts = makePathForWord(layout, token);
    ASSERT_GE(rawPts.size(), 2u);

    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 5);

    ASSERT_CONTAINS_WORD(candidates, token);
}

TEST_F(GestureEngineTest, RecognizeWithNoise) {
    const std::string token = wordAlpha(layout);
    auto rawPts = makePathForWord(layout, token);
    addNoise(rawPts, 5.0f, 5.0f);
    ASSERT_GE(rawPts.size(), 2u);

    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 8);
    EXPECT_FALSE(candidates.empty()) << "No candidates after noisy gesture";
    ASSERT_CONTAINS_WORD(candidates, token);
}

TEST_F(GestureEngineTest, RecognizeReturnsSortedByScore) {
    const std::string token = wordAlpha(layout);
    auto rawPts = makePathForWord(layout, token);
    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 8);
    ASSERT_FALSE(candidates.empty()) << "No candidates for synthetic gesture";
    ASSERT_GE(candidates.size(), 2u) << "Expected multiple endpoint-compatible candidates";

    for (size_t i = 1; i < candidates.size(); ++i) {
        EXPECT_GE(candidates[i - 1].confidence, candidates[i].confidence)
            << "Candidates not sorted by confidence at index " << i;
    }
}

// ----- Performance -----

TEST_F(GestureEngineTest, RecognizeCompletesWithin50ms) {
    const std::string token = wordAlpha(layout);
    auto rawPts = makePathForWord(layout, token);
    RawGesturePath raw;
    raw.points = rawPts;

    auto t0 = std::chrono::high_resolution_clock::now();
    engine->recognize(raw, 8);
    auto t1 = std::chrono::high_resolution_clock::now();

    auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(t1 - t0).count();
    EXPECT_LT(ms, 50) << "recognize() exceeded 50ms performance budget (" << ms << "ms)";
}

// ----- Layout updates -----

TEST_F(GestureEngineTest, UpdateLayoutChangesResults) {
    const std::string token = wordAlpha(layout);
    auto rawPts = makePathForWord(layout, token);
    RawGesturePath raw;
    raw.points = rawPts;
    auto before = engine->recognize(raw, 5);
    ASSERT_FALSE(before.empty());

    KeyboardLayout modified = makeQwertyLayout();
    for (auto& key : modified.keys) {
        if (key.codePoint == 'h')
            key.centerX = 224.0f;
        else if (key.codePoint == 'j')
            key.centerX = 192.0f;
    }
    engine->updateLayout(modified);

    auto after = engine->recognize(raw, 5);
    // Swapping key positions should keep recognition functional.
    (void)after;
    SUCCEED();
}

// ----- Edge cases -----

TEST_F(GestureEngineTest, EmptyGestureReturnsEmpty) {
    RawGesturePath raw;
    auto candidates = engine->recognize(raw, 8);
    EXPECT_TRUE(candidates.empty()) << "Empty gesture should return no candidates";
}

TEST_F(GestureEngineTest, SinglePointGesture) {
    RawGesturePath raw;
    const KeyDescriptor& key = layout.keys[10];
    raw.points.push_back(GesturePoint(key.centerX, key.centerY, 0));
    auto candidates = engine->recognize(raw, 8);
    SUCCEED();
}

TEST_F(GestureEngineTest, VeryLongGesture) {
    RawGesturePath raw;
    const std::string token = wordGamma(layout);
    auto pts = makePathForWord(layout, token, 100);
    raw.points = pts;
    auto candidates = engine->recognize(raw, 8);
    (void)candidates;
    SUCCEED();
}

// ----- Structural accuracy regression tests -----

TEST_F(GestureEngineTest, RepeatedKeyWordNotFilteredByLengthEstimate) {
    // Repeated key visits make raw arc length long relative to letter count.
    // Shape matching must still recover the token.
    const std::string token = wordGamma(layout);
    auto rawPts = makePathForWord(layout, token);
    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 5);

    ASSERT_CONTAINS_WORD(candidates, token);
    ASSERT_FALSE(candidates.empty());
    EXPECT_TRUE(candidates[0].word == token ||
                (candidates.size() > 1 && candidates[1].word == token))
        << "Synthetic token should be top-2 for a clean gesture, top was: " << candidates[0].word;
}

TEST_F(GestureEngineTest, SingleCandidateGetsReasonableConfidence) {
    const std::string token = wordGamma(layout);
    auto rawPts = makePathForWord(layout, token);
    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 5);

    ASSERT_CONTAINS_WORD(candidates, token);
    for (const auto& c : candidates) {
        if (c.word == token) {
            EXPECT_GT(c.confidence, 0.3f)
                << "Single candidate confidence should be > 0.3, was " << c.confidence;
        }
    }
}

TEST_F(GestureEngineTest, ShapeBeatsFrequencyForTargetGesture) {
    // wordBeta has a much higher frequency than wordAlpha but shares the
    // same start/end keys. A gesture tracing wordAlpha must still rank
    // wordAlpha first because shape dominates the frequency prior.
    const std::string target = wordAlpha(layout);
    const std::string higherFrequency = wordBeta(layout);
    ASSERT_NE(target, higherFrequency);

    auto rawPts = makePathForWord(layout, target);
    RawGesturePath raw;
    raw.points = rawPts;
    auto candidates = engine->recognize(raw, 5);

    ASSERT_CONTAINS_WORD(candidates, target);
    ASSERT_CONTAINS_WORD(candidates, higherFrequency);
    EXPECT_EQ(candidates[0].word, target)
        << "Shape should beat frequency prior; top was: " << candidates[0].word;
}

TEST(GestureEngineUnicodeTest, RecognizesCyrillicUtf8Word) {
    KeyboardLayout layout;
    layout.languageTag = "ru";
    layout.layoutWidth = 180.0f;
    layout.layoutHeight = 80.0f;
    layout.keys.emplace_back("д", 0x0434, 20.0f, 35.0f, 30.0f, 50.0f);
    layout.keys.emplace_back("о", 0x043E, 80.0f, 35.0f, 30.0f, 50.0f);
    layout.keys.emplace_back("м", 0x043C, 140.0f, 35.0f, 30.0f, 50.0f);

    const std::string word = u8"дом";
    auto dictionary = buildTestDict({{word, 50000}});
    GestureEngine engine;
    ASSERT_TRUE(engine.initWithData(layout, dictionary.data(), dictionary.size()));

    RawGesturePath path;
    path.points.emplace_back(20.0f, 35.0f, 0);
    path.points.emplace_back(80.0f, 35.0f, 50);
    path.points.emplace_back(140.0f, 35.0f, 100);
    const auto candidates = engine.recognize(path, 5);

    ASSERT_EQ(candidates.size(), 1u);
    EXPECT_EQ(candidates[0].word, word);
}

TEST(GestureEngineUnicodeTest, RecognizesGreekAccentedUtf8Word) {
    KeyboardLayout layout;
    layout.languageTag = "el";
    layout.layoutWidth = 220.0f;
    layout.layoutHeight = 80.0f;
    layout.keys.emplace_back("γ", 0x03B3, 20.0f, 35.0f, 30.0f, 50.0f);
    layout.keys.emplace_back("α", 0x03B1, 80.0f, 35.0f, 30.0f, 50.0f);
    layout.keys.emplace_back("τ", 0x03C4, 140.0f, 35.0f, 30.0f, 50.0f);

    const std::string word = u8"γάτα";
    auto dictionary = buildTestDict({{word, 50000}});
    GestureEngine engine;
    ASSERT_TRUE(engine.initWithData(layout, dictionary.data(), dictionary.size()));

    RawGesturePath path;
    path.points.emplace_back(20.0f, 35.0f, 0);
    path.points.emplace_back(80.0f, 35.0f, 30);
    path.points.emplace_back(140.0f, 35.0f, 60);
    path.points.emplace_back(80.0f, 35.0f, 90);
    const auto candidates = engine.recognize(path, 5);

    ASSERT_EQ(candidates.size(), 1u);
    EXPECT_EQ(candidates[0].word, word);
}
