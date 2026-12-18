#pragma once

#include <cstddef>
#include <cstdint>
#include <string>

namespace swipetype {

/** Decode one UTF-8 code point. Invalid byte sequences are returned as their first byte. */
inline int32_t decodeUtf8At(const std::string& value, size_t position,
                            size_t* nextPosition = nullptr) {
    if (position >= value.size()) return -1;
    const uint8_t first = static_cast<uint8_t>(value[position]);
    if (first < 0x80) {
        if (nextPosition) *nextPosition = position + 1;
        return first;
    }

    int continuationCount = 0;
    uint32_t codePoint = 0;
    if ((first & 0xE0) == 0xC0) {
        continuationCount = 1;
        codePoint = first & 0x1F;
    } else if ((first & 0xF0) == 0xE0) {
        continuationCount = 2;
        codePoint = first & 0x0F;
    } else if ((first & 0xF8) == 0xF0) {
        continuationCount = 3;
        codePoint = first & 0x07;
    } else {
        if (nextPosition) *nextPosition = position + 1;
        return first;
    }

    if (position + static_cast<size_t>(continuationCount) >= value.size()) {
        if (nextPosition) *nextPosition = position + 1;
        return first;
    }
    for (int i = 1; i <= continuationCount; ++i) {
        const uint8_t byte = static_cast<uint8_t>(value[position + static_cast<size_t>(i)]);
        if ((byte & 0xC0) != 0x80) {
            if (nextPosition) *nextPosition = position + 1;
            return first;
        }
        codePoint = (codePoint << 6) | (byte & 0x3F);
    }

    const bool overlong = (continuationCount == 1 && codePoint < 0x80) ||
                          (continuationCount == 2 && codePoint < 0x800) ||
                          (continuationCount == 3 && codePoint < 0x10000);
    if (overlong || codePoint > 0x10FFFF || (codePoint >= 0xD800 && codePoint <= 0xDFFF)) {
        if (nextPosition) *nextPosition = position + 1;
        return first;
    }

    if (nextPosition) *nextPosition = position + static_cast<size_t>(continuationCount) + 1;
    return static_cast<int32_t>(codePoint);
}

inline void appendUtf8(std::string& output, int32_t value) {
    const uint32_t codePoint = static_cast<uint32_t>(value);
    if (codePoint <= 0x7F) {
        output.push_back(static_cast<char>(codePoint));
    } else if (codePoint <= 0x7FF) {
        output.push_back(static_cast<char>(0xC0 | (codePoint >> 6)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    } else if (codePoint <= 0xFFFF) {
        output.push_back(static_cast<char>(0xE0 | (codePoint >> 12)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    } else if (codePoint <= 0x10FFFF) {
        output.push_back(static_cast<char>(0xF0 | (codePoint >> 18)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 12) & 0x3F)));
        output.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
        output.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    }
}

/** Locale-independent lowercase mapping for the scripts supported by the glide dictionaries. */
inline int32_t foldUnicodeCodePoint(int32_t codePoint) {
    if (codePoint >= 'A' && codePoint <= 'Z') return codePoint + ('a' - 'A');
    if ((codePoint >= 0x00C0 && codePoint <= 0x00D6) ||
        (codePoint >= 0x00D8 && codePoint <= 0x00DE))
        return codePoint + 0x20;
    if (codePoint == 0x0178) return 0x00FF;
    if (codePoint >= 0x0100 && codePoint <= 0x012F && (codePoint % 2) == 0) return codePoint + 1;
    if (codePoint >= 0x0132 && codePoint <= 0x0137 && (codePoint % 2) == 0) return codePoint + 1;
    if (codePoint >= 0x0139 && codePoint <= 0x0148 && (codePoint % 2) == 1) return codePoint + 1;
    if (codePoint >= 0x014A && codePoint <= 0x0177 && (codePoint % 2) == 0) return codePoint + 1;
    if (codePoint >= 0x0391 && codePoint <= 0x03A1) return codePoint + 0x20;
    if (codePoint >= 0x03A3 && codePoint <= 0x03AB) return codePoint + 0x20;
    if (codePoint >= 0x0400 && codePoint <= 0x040F) return codePoint + 0x50;
    if (codePoint >= 0x0410 && codePoint <= 0x042F) return codePoint + 0x20;
    if (codePoint >= 0x0460 && codePoint <= 0x0481 && (codePoint % 2) == 0) return codePoint + 1;
    switch (codePoint) {
        case 0x0386: return 0x03AC;
        case 0x0388: return 0x03AD;
        case 0x0389: return 0x03AE;
        case 0x038A: return 0x03AF;
        case 0x038C: return 0x03CC;
        case 0x038E: return 0x03CD;
        case 0x038F: return 0x03CE;
        case 0x0130: return 'i';
        case 0x03AA: return 0x03CA;
        case 0x03C2: return 0x03C3;
        default: return codePoint;
    }
}

/**
 * Canonical key character used to compare dictionary endpoints with physical keys.
 * Accented Latin/Greek letters fall back to their base key if the layout lacks the accent key.
 */
inline int32_t canonicalKeyCodePoint(int32_t codePoint) {
    codePoint = foldUnicodeCodePoint(codePoint);
    if ((codePoint >= 0x0300 && codePoint <= 0x036F) ||
        (codePoint >= 0xFE00 && codePoint <= 0xFE0F))
        return -1;
    switch (codePoint) {
        case 0x00E0:
        case 0x00E1:
        case 0x00E2:
        case 0x00E3:
        case 0x00E4:
        case 0x00E5:
        case 0x0101:
        case 0x0103:
        case 0x0105: return 'a';
        case 0x00E7:
        case 0x0107:
        case 0x0109:
        case 0x010B:
        case 0x010D: return 'c';
        case 0x010F:
        case 0x0111: return 'd';
        case 0x00E8:
        case 0x00E9:
        case 0x00EA:
        case 0x00EB:
        case 0x0113:
        case 0x0115:
        case 0x0117:
        case 0x0119:
        case 0x011B: return 'e';
        case 0x011D:
        case 0x011F:
        case 0x0121:
        case 0x0123: return 'g';
        case 0x0125:
        case 0x0127: return 'h';
        case 0x00EC:
        case 0x00ED:
        case 0x00EE:
        case 0x00EF:
        case 0x0129:
        case 0x012B:
        case 0x012D:
        case 0x012F:
        case 0x0131: return 'i';
        case 0x0135: return 'j';
        case 0x0137: return 'k';
        case 0x013A:
        case 0x013C:
        case 0x013E:
        case 0x0140:
        case 0x0142: return 'l';
        case 0x00F1:
        case 0x0144:
        case 0x0146:
        case 0x0148:
        case 0x0149:
        case 0x014B: return 'n';
        case 0x00F2:
        case 0x00F3:
        case 0x00F4:
        case 0x00F5:
        case 0x00F6:
        case 0x00F8:
        case 0x014D:
        case 0x014F:
        case 0x0151: return 'o';
        case 0x0155:
        case 0x0157:
        case 0x0159: return 'r';
        case 0x015B:
        case 0x015D:
        case 0x015F:
        case 0x0161:
        case 0x0219: return 's';
        case 0x0163:
        case 0x0165:
        case 0x0167:
        case 0x021B: return 't';
        case 0x00F9:
        case 0x00FA:
        case 0x00FB:
        case 0x00FC:
        case 0x0169:
        case 0x016B:
        case 0x016D:
        case 0x016F:
        case 0x0171:
        case 0x0173: return 'u';
        case 0x0175: return 'w';
        case 0x00FD:
        case 0x00FF:
        case 0x0177: return 'y';
        case 0x017A:
        case 0x017C:
        case 0x017E: return 'z';
        case 0x03AC: return 0x03B1;
        case 0x03AD: return 0x03B5;
        case 0x03AE: return 0x03B7;
        case 0x03AF:
        case 0x03CA:
        case 0x0390: return 0x03B9;
        case 0x03CC: return 0x03BF;
        case 0x03CD:
        case 0x03CB:
        case 0x03B0: return 0x03C5;
        case 0x03CE: return 0x03C9;
        case 0x0451: return 0x0435;  // ё -> е when the layout has no dedicated ё key
        case 0x0453: return 0x0433;  // ѓ -> г
        case 0x0454: return 0x0435;  // є -> е
        case 0x0455: return 0x0437;  // ѕ -> з
        case 0x0457: return 0x0438;  // ї -> и
        case 0x045D: return 0x0438;  // ѝ -> и
        case 0x045E: return 0x0443;  // ў -> у
        default: return codePoint;
    }
}

inline int32_t firstCodePoint(const std::string& value) {
    return value.empty() ? -1 : decodeUtf8At(value, 0);
}

inline int32_t lastCodePoint(const std::string& value) {
    if (value.empty()) return -1;
    size_t position = value.size() - 1;
    while (position > 0 && (static_cast<uint8_t>(value[position]) & 0xC0) == 0x80) --position;
    return decodeUtf8At(value, position);
}

inline int32_t firstKeyCodePoint(const std::string& value) {
    size_t position = 0;
    while (position < value.size()) {
        size_t next = position + 1;
        const int32_t codePoint = decodeUtf8At(value, position, &next);
        position = next;
        const int32_t keyCodePoint = canonicalKeyCodePoint(codePoint);
        if (keyCodePoint >= 0) return keyCodePoint;
    }
    return -1;
}

inline int32_t lastKeyCodePoint(const std::string& value) {
    size_t position = 0;
    int32_t last = -1;
    while (position < value.size()) {
        size_t next = position + 1;
        const int32_t codePoint = decodeUtf8At(value, position, &next);
        position = next;
        const int32_t keyCodePoint = canonicalKeyCodePoint(codePoint);
        if (keyCodePoint >= 0) last = keyCodePoint;
    }
    return last;
}

inline std::string lowercaseUtf8(const std::string& value) {
    std::string result;
    result.reserve(value.size());
    size_t position = 0;
    while (position < value.size()) {
        size_t next = position + 1;
        int32_t codePoint = decodeUtf8At(value, position, &next);
        if (codePoint < 0) break;
        appendUtf8(result, foldUnicodeCodePoint(codePoint));
        position = next;
    }
    return result;
}

}  // namespace swipetype
