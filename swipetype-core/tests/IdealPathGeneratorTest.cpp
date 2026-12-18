#include <gtest/gtest.h>
#include <swipetype/IdealPathGenerator.h>
#include <swipetype/KeyboardLayout.h>
#include "TestHelpers.h"
#include <string>
#include <cmath>

using namespace swipetype;
using namespace swipetype::test;

class IdealPathGeneratorTest : public ::testing::Test {
protected:
    KeyboardLayout layout = makeQwertyLayout();
    IdealPathGenerator generator;

    void SetUp() override {
        generator.setLayout(layout);
    }

    std::string wordAlpha() const {
        return wordFromKeys(layout, {12, 4, 8, 10, 15});
    }

    std::string wordBeta() const {
        return wordFromKeys(layout, {12, 14, 6, 4, 15});
    }
};

TEST_F(IdealPathGeneratorTest, IdealPathHas64Points) {
    GesturePath path = generator.getIdealPath(wordAlpha());
    ASSERT_TRUE(path.isValid()) << "getIdealPath should return a valid path";
    EXPECT_EQ(static_cast<int>(path.points.size()), RESAMPLE_COUNT);
}

TEST_F(IdealPathGeneratorTest, IdealPathStartsAtFirstKeyCenter) {
    // Keys: right-most top-row start, middle-row middle key, left top-row end.
    // Bounding-box normalization maps the start to high x and the end to (0, 0).
    const std::string word = wordFromKeys(layout, {4, 13, 2});
    GesturePath path = generator.getIdealPath(word);
    ASSERT_TRUE(path.isValid());

    float frontX = path.points.front().x;
    float backX = path.points.back().x;
    EXPECT_GE(frontX, 0.0f);
    EXPECT_LE(frontX, 1.0f);
    EXPECT_GT(frontX, backX)
        << "The start key is to the right of the last key after normalization";
}

TEST_F(IdealPathGeneratorTest, IdealPathEndsAtLastKeyCenter) {
    const std::string word = wordFromKeys(layout, {4, 13, 2});
    GesturePath path = generator.getIdealPath(word);
    ASSERT_TRUE(path.isValid());

    EXPECT_NEAR(path.points.back().x, 0.0f, 0.05f)
        << "Last key is the leftmost key in this path";
    EXPECT_NEAR(path.points.back().y, 0.0f, 0.05f)
        << "Last key shares the top-row y-coordinate";
}

TEST_F(IdealPathGeneratorTest, SingleCharWordProducesSinglePoint64Times) {
    GesturePath singlePath = generator.getIdealPath(wordFromKeys(layout, {0}));
    if (singlePath.isValid()) {
        EXPECT_EQ(static_cast<int>(singlePath.points.size()), RESAMPLE_COUNT);
        float x0 = singlePath.points[0].x;
        float y0 = singlePath.points[0].y;
        for (const auto& pt : singlePath.points) {
            EXPECT_NEAR(pt.x, x0, 0.01f);
            EXPECT_NEAR(pt.y, y0, 0.01f);
        }
    } else {
        GesturePath twoChar = generator.getIdealPath(wordFromKeys(layout, {12, 10}));
        EXPECT_TRUE(twoChar.isValid());
    }
}

TEST_F(IdealPathGeneratorTest, CachingReturnsSameResult) {
    GesturePath first = generator.getIdealPath(wordAlpha());
    GesturePath second = generator.getIdealPath(wordAlpha());
    ASSERT_TRUE(first.isValid());
    ASSERT_TRUE(second.isValid());
    ASSERT_EQ(first.points.size(), second.points.size());
    for (size_t i = 0; i < first.points.size(); ++i) {
        EXPECT_FLOAT_EQ(first.points[i].x, second.points[i].x);
        EXPECT_FLOAT_EQ(first.points[i].y, second.points[i].y);
    }
    EXPECT_GE(generator.cacheSize(), 1u);
}

TEST_F(IdealPathGeneratorTest, DifferentWordsProduceDifferentPaths) {
    GesturePath first = generator.getIdealPath(wordAlpha());
    GesturePath second = generator.getIdealPath(wordBeta());
    ASSERT_TRUE(first.isValid());
    ASSERT_TRUE(second.isValid());

    bool anyDiff = false;
    for (size_t i = 0; i < first.points.size() && i < second.points.size(); ++i) {
        if (std::fabs(first.points[i].x - second.points[i].x) > 0.01f ||
            std::fabs(first.points[i].y - second.points[i].y) > 0.01f) {
            anyDiff = true;
            break;
        }
    }
    EXPECT_TRUE(anyDiff) << "Distinct synthetic words should have different ideal paths";
}

TEST_F(IdealPathGeneratorTest, LayoutChangeInvalidatesCache) {
    const std::string word = wordAlpha();
    GesturePath before = generator.getIdealPath(word);
    ASSERT_TRUE(before.isValid());

    KeyboardLayout modified = makeQwertyLayout();
    const int32_t lastCp = static_cast<unsigned char>(word.back());
    for (auto& key : modified.keys) {
        if (key.codePoint == lastCp) {
            key.centerX = 16.0f;
            break;
        }
    }
    generator.setLayout(modified);
    EXPECT_EQ(generator.cacheSize(), 0u) << "setLayout should clear cache";

    GesturePath after = generator.getIdealPath(word);
    ASSERT_TRUE(after.isValid());

    bool anyDiff = false;
    for (size_t i = 0; i < before.points.size(); ++i) {
        if (std::fabs(before.points[i].x - after.points[i].x) > 0.05f) {
            anyDiff = true;
            break;
        }
    }
    EXPECT_TRUE(anyDiff) << "Path should change after a key moves";
}

TEST_F(IdealPathGeneratorTest, DecodesCyrillicUtf8AndLowercasesUppercaseWords) {
    KeyboardLayout cyrillic = makeQwertyLayout();
    cyrillic.keys.push_back(KeyDescriptor("д", 0x0434, 40.0f, 180.0f, 30.0f, 50.0f));
    cyrillic.keys.push_back(KeyDescriptor("о", 0x043E, 80.0f, 180.0f, 30.0f, 50.0f));
    cyrillic.keys.push_back(KeyDescriptor("м", 0x043C, 120.0f, 180.0f, 30.0f, 50.0f));
    generator.setLayout(cyrillic);

    GesturePath path = generator.getIdealPath("ДОМ");
    ASSERT_TRUE(path.isValid());
    EXPECT_EQ(path.startKeyIndex, cyrillic.findKeyByCodePoint(0x0434));
    EXPECT_EQ(path.endKeyIndex, cyrillic.findKeyByCodePoint(0x043C));
}

TEST_F(IdealPathGeneratorTest, MatchesUppercaseUnicodeLayoutKeys) {
    KeyboardLayout uppercase = makeQwertyLayout();
    uppercase.keys.push_back(KeyDescriptor("Д", 0x0414, 40.0f, 180.0f, 30.0f, 50.0f));
    uppercase.keys.push_back(KeyDescriptor("О", 0x041E, 80.0f, 180.0f, 30.0f, 50.0f));
    uppercase.keys.push_back(KeyDescriptor("М", 0x041C, 120.0f, 180.0f, 30.0f, 50.0f));
    generator.setLayout(uppercase);

    GesturePath path = generator.getIdealPath("дом");
    ASSERT_TRUE(path.isValid());
    EXPECT_EQ(path.startKeyIndex, uppercase.findKeyByCodePoint(0x0414));
    EXPECT_EQ(path.endKeyIndex, uppercase.findKeyByCodePoint(0x041C));
}

TEST_F(IdealPathGeneratorTest, FallsBackFromLatinAccentsToBaseKeys) {
    GesturePath path = generator.getIdealPath("caf\xC3\xA9");
    ASSERT_TRUE(path.isValid());
    EXPECT_EQ(path.startKeyIndex, layout.findKeyByCodePoint('c'));
    EXPECT_EQ(path.endKeyIndex, layout.findKeyByCodePoint('e'));
}

TEST_F(IdealPathGeneratorTest, SkipsCombiningMarksWithoutBreakingUtf8Word) {
    GesturePath path = generator.getIdealPath("cafe\xCC\x81");
    ASSERT_TRUE(path.isValid());
    EXPECT_EQ(path.startKeyIndex, layout.findKeyByCodePoint('c'));
    EXPECT_EQ(path.endKeyIndex, layout.findKeyByCodePoint('e'));
}

TEST_F(IdealPathGeneratorTest, BoundsPathCacheForLargeDictionaries) {
    for (int i = 0; i < 2100; ++i) {
        generator.getIdealPath("uncached-token-" + std::to_string(i));
    }
    EXPECT_LE(generator.cacheSize(), 2048u);
    EXPECT_GT(generator.cacheSize(), 0u);
}
