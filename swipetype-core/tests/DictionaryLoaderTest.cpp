#include <gtest/gtest.h>
#include <swipetype/DictionaryLoader.h>
#include <swipetype/SwipeTypeTypes.h>
#include "TestHelpers.h"
#include <vector>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <unistd.h>
#include <string>

using namespace swipetype;
using namespace swipetype::test;

class DictionaryLoaderTest : public ::testing::Test {
protected:
    DictionaryLoader loader;
    std::vector<std::string> tempFiles;

    void TearDown() override {
        for (const auto& path : tempFiles) {
            std::remove(path.c_str());
        }
    }

    // Write little-endian uint16 to buf at offset
    static void writeU16LE(std::vector<uint8_t>& buf, size_t offset, uint16_t val) {
        buf[offset]     = static_cast<uint8_t>(val & 0xFF);
        buf[offset + 1] = static_cast<uint8_t>((val >> 8) & 0xFF);
    }
    static void writeU32LE(std::vector<uint8_t>& buf, size_t offset, uint32_t val) {
        buf[offset]     = static_cast<uint8_t>(val & 0xFF);
        buf[offset + 1] = static_cast<uint8_t>((val >> 8) & 0xFF);
        buf[offset + 2] = static_cast<uint8_t>((val >> 16) & 0xFF);
        buf[offset + 3] = static_cast<uint8_t>((val >> 24) & 0xFF);
    }

    /// Create a minimal valid .glide file in memory and return as byte vector.
    /// Format:
    ///   32-byte header: magic(4) version(2) flags(2) entryCount(4) langLen(2) langTag(N) pad
    ///   Each entry:     wordLen(1) word(N) frequency(4) flags(1)
    std::vector<uint8_t> makeMinimalDict(
        const std::string& lang,
        const std::vector<std::pair<std::string, uint32_t>>& words)
    {
        // Build entries first, then header
        std::vector<uint8_t> entries;
        for (const auto& [word, freq] : words) {
            uint8_t wlen = static_cast<uint8_t>(word.size());
            entries.push_back(wlen);
            for (char c : word) entries.push_back(static_cast<uint8_t>(c));
            // frequency: 4 bytes LE
            entries.push_back(static_cast<uint8_t>(freq         & 0xFF));
            entries.push_back(static_cast<uint8_t>((freq >>  8) & 0xFF));
            entries.push_back(static_cast<uint8_t>((freq >> 16) & 0xFF));
            entries.push_back(static_cast<uint8_t>((freq >> 24) & 0xFF));
            // flags: 1 byte
            entries.push_back(0x00);
        }

        // Header: exactly 32 bytes
        std::vector<uint8_t> buf(DICT_HEADER_SIZE, 0);
        writeU32LE(buf, 0, DICT_MAGIC);
        writeU16LE(buf, 4, DICT_VERSION);
        writeU16LE(buf, 6, 0);  // flags
        writeU32LE(buf, 8, static_cast<uint32_t>(words.size()));
        uint16_t langLen = static_cast<uint16_t>(std::min(lang.size(), size_t(18)));
        writeU16LE(buf, 12, langLen);
        for (size_t i = 0; i < langLen; ++i) buf[14 + i] = static_cast<uint8_t>(lang[i]);

        // Append entries
        buf.insert(buf.end(), entries.begin(), entries.end());
        return buf;
    }

    /// Write byte vector to a temporary file and return its path.
    std::string writeToTempFile(const std::vector<uint8_t>& data) {
        char tmp[] = "/tmp/swipetype_test_XXXXXX";
        int fd = mkstemp(tmp);
        if (fd < 0) return "";

        std::string path(tmp);
        tempFiles.push_back(path);

        // Write via fstream; fd is still open, so use fdopen or just write to path
        if (!data.empty()) {
            std::ofstream out(path, std::ios::binary | std::ios::trunc);
            out.write(reinterpret_cast<const char*>(data.data()),
                      static_cast<std::streamsize>(data.size()));
        }
        close(fd);
        return path;
    }
};

TEST_F(DictionaryLoaderTest, LoadValidDictionary) {
    std::string w1 = syntheticToken(101, 5);
    std::string w2 = syntheticToken(102, 5);
    std::string w3 = syntheticToken(103, 5);
    auto data = makeMinimalDict("en-US", {{w1, 100}, {w2, 200}, {w3, 50}});
    std::string path = writeToTempFile(data);
    ASSERT_FALSE(path.empty());

    bool ok = loader.load(path);
    EXPECT_TRUE(ok) << loader.getLastError().message;
    EXPECT_TRUE(loader.isLoaded());
    EXPECT_EQ(loader.getEntryCount(), 3u);
}

TEST_F(DictionaryLoaderTest, LoadFromMemory) {
    auto data = makeMinimalDict("en-US",
        {{syntheticToken(104, 4), 1000}, {syntheticToken(105, 4), 2000}});
    bool ok = loader.loadFromMemory(data.data(), data.size());
    EXPECT_TRUE(ok) << loader.getLastError().message;
    EXPECT_EQ(loader.getEntryCount(), 2u);
}

TEST_F(DictionaryLoaderTest, RejectInvalidMagic) {
    auto data = makeMinimalDict("en-US", {{syntheticToken(106, 5), 100}});
    // Corrupt magic bytes
    data[0] = 0xDE; data[1] = 0xAD; data[2] = 0xBE; data[3] = 0xEF;
    bool ok = loader.loadFromMemory(data.data(), data.size());
    EXPECT_FALSE(ok);
    EXPECT_NE(loader.getLastError().code, ErrorCode::NONE);
}

TEST_F(DictionaryLoaderTest, RejectUnsupportedVersion) {
    auto data = makeMinimalDict("en-US", {{syntheticToken(107, 5), 100}});
    // Set version to 99
    data[4] = 99; data[5] = 0;
    bool ok = loader.loadFromMemory(data.data(), data.size());
    EXPECT_FALSE(ok);
    EXPECT_EQ(loader.getLastError().code, ErrorCode::DICT_VERSION_MISMATCH);
}

TEST_F(DictionaryLoaderTest, RejectTruncatedFile) {
    auto data = makeMinimalDict("en-US",
        {{syntheticToken(108, 5), 100}, {syntheticToken(109, 5), 200}});
    // Truncate halfway through entries
    data.resize(DICT_HEADER_SIZE + 3);
    bool ok = loader.loadFromMemory(data.data(), data.size());
    EXPECT_FALSE(ok);
}

TEST_F(DictionaryLoaderTest, LookupByPrefix) {
    std::string prefix = syntheticToken(110, 3);
    char first = prefix[0];
    std::string w1 = prefix + syntheticToken(111, 2);
    std::string w2 = prefix + syntheticToken(112, 3);
    std::string w3 = prefix + syntheticToken(113, 4);
    char otherFirst = static_cast<char>('a' + ((first - 'a' + 1) % 26));
    std::string other = syntheticTokenWithFirst(114, 5, otherFirst);
    auto data = makeMinimalDict("en-US",
        {{w1, 100}, {w2, 80}, {w3, 60}, {other, 200}});
    ASSERT_TRUE(loader.loadFromMemory(data.data(), data.size()));

    auto entries = loader.getEntriesStartingWith(first);
    EXPECT_EQ(entries.size(), 3u);

    bool hasW1 = false, hasW2 = false, hasW3 = false, hasOther = false;
    for (const auto* e : entries) {
        if (e->word == w1) hasW1 = true;
        if (e->word == w2) hasW2 = true;
        if (e->word == w3) hasW3 = true;
        if (e->word == other) hasOther = true;
    }
    EXPECT_TRUE(hasW1);
    EXPECT_TRUE(hasW2);
    EXPECT_TRUE(hasW3);
    EXPECT_FALSE(hasOther);
}

TEST_F(DictionaryLoaderTest, LookupByStartAndEndKey) {
    char start = static_cast<char>('a' + (syntheticToken(120, 1)[0] - 'a'));
    char end = static_cast<char>('a' + ((start - 'a' + 5) % 26));
    std::string target = syntheticTokenWithEnds(121, 5, start, end);
    std::string w2 = syntheticTokenWithEnds(122, 5, start,
        static_cast<char>('a' + ((end - 'a' + 1) % 26)));
    std::string w3 = syntheticTokenWithEnds(123, 5,
        static_cast<char>('a' + ((start - 'a' + 1) % 26)), end);
    std::string w4 = syntheticTokenWithEnds(124, 5,
        static_cast<char>('a' + ((start - 'a' + 2) % 26)),
        static_cast<char>('a' + ((end - 'a' + 2) % 26)));
    auto data = makeMinimalDict("en-US",
        {{target, 100}, {w2, 80}, {w3, 200}, {w4, 150}});
    ASSERT_TRUE(loader.loadFromMemory(data.data(), data.size()));

    auto matches = loader.getEntriesWithStartEnd(start, end);
    ASSERT_EQ(matches.size(), 1u);
    EXPECT_EQ(matches[0]->word, target);
}

TEST_F(DictionaryLoaderTest, EmptyFileFails) {
    std::string path = writeToTempFile({});
    ASSERT_FALSE(path.empty());
    bool ok = loader.load(path);
    EXPECT_FALSE(ok);
    EXPECT_NE(loader.getLastError().code, ErrorCode::NONE);
}
