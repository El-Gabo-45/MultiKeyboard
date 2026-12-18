#include "swipetype/GestureEngine.h"

#include <algorithm>
#include <cctype>
#include <cfloat>
#include <cmath>
#include <cstdio>

#include "swipetype/DictionaryLoader.h"
#include "swipetype/IdealPathGenerator.h"
#include "swipetype/PathProcessor.h"
#include "swipetype/Scorer.h"
#include "swipetype/SwipeTypeTypes.h"

#ifdef __ANDROID__
#include <android/log.h>
#define ST_LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, "SwipeTypeCore", __VA_ARGS__)
#else
#define ST_LOGD(...)                       \
    do {                                   \
        std::fprintf(stderr, __VA_ARGS__); \
        std::fprintf(stderr, "\n");        \
    } while (0)
#endif

namespace swipetype {

namespace {

// ---------------------------------------------------------------------------
// Small UTF-8 / endpoint helpers (no heap-heavy regex or locale machinery).
// ---------------------------------------------------------------------------

int32_t decodeUtf8At(const std::string& s, size_t pos, size_t* nextPos = nullptr) {
    if (pos >= s.size()) return -1;
    unsigned char c = static_cast<unsigned char>(s[pos]);
    if (c < 0x80) {
        if (nextPos) *nextPos = pos + 1;
        return static_cast<int32_t>(c);
    }
    int extra = 0;
    uint32_t cp = 0;
    if ((c & 0xE0) == 0xC0) {
        extra = 1;
        cp = c & 0x1F;
    } else if ((c & 0xF0) == 0xE0) {
        extra = 2;
        cp = c & 0x0F;
    } else if ((c & 0xF8) == 0xF0) {
        extra = 3;
        cp = c & 0x07;
    } else {
        if (nextPos) *nextPos = pos + 1;
        return static_cast<int32_t>(c);
    }

    if (pos + static_cast<size_t>(extra) >= s.size()) {
        if (nextPos) *nextPos = s.size();
        return static_cast<int32_t>(c);
    }
    for (int i = 1; i <= extra; ++i) {
        unsigned char b = static_cast<unsigned char>(s[pos + static_cast<size_t>(i)]);
        if ((b & 0xC0) != 0x80) {
            if (nextPos) *nextPos = pos + 1;
            return static_cast<int32_t>(c);
        }
        cp = (cp << 6) | (b & 0x3F);
    }
    if (nextPos) *nextPos = pos + static_cast<size_t>(extra) + 1;
    return static_cast<int32_t>(cp);
}

int32_t firstCodePoint(const std::string& s) {
    return s.empty() ? -1 : decodeUtf8At(s, 0);
}

int32_t lastCodePoint(const std::string& s) {
    if (s.empty()) return -1;
    size_t i = s.size() - 1;
    while (i > 0 && (static_cast<unsigned char>(s[i]) & 0xC0) == 0x80) {
        --i;
    }
    return decodeUtf8At(s, i);
}

int32_t foldAscii(int32_t cp) {
    if (cp >= 'A' && cp <= 'Z') return cp - 'A' + 'a';
    return cp;
}

bool containsCodePoint(const std::vector<int32_t>& list, int32_t cp) {
    return std::find(list.begin(), list.end(), cp) != list.end();
}

float pointDistanceToKey(const GesturePoint& p, const KeyDescriptor& key) {
    float dx = p.x - key.centerX;
    float dy = p.y - key.centerY;
    return std::sqrt(dx * dx + dy * dy);
}

/**
 * Find the letter keys close enough to an endpoint that the intended
 * start/end character may be ambiguous (finger lifted near a key edge or
 * drifted slightly onto a neighbouring key). Results are ordered by how
 * well the endpoint lands inside the key rectangle and capped to a few keys.
 */
std::vector<int32_t> nearbyEndpointChars(const KeyboardLayout& layout, float x, float y,
                                         float scoreMargin, int maxCount) {
    struct ScoredKey {
        int32_t cp;
        float score;
    };
    std::vector<ScoredKey> candidates;
    candidates.reserve(layout.keys.size());

    float minScore = FLT_MAX;
    for (const auto& key : layout.keys) {
        if (!key.isCharacterKey()) continue;
        int32_t cp = foldAscii(key.codePoint);
        if (cp < 0) continue;
        float hw = std::max(key.width * 0.5f, 1.0f);
        float hh = std::max(key.height * 0.5f, 1.0f);
        float nx = (x - key.centerX) / hw;
        float ny = (y - key.centerY) / hh;
        float score = std::sqrt(nx * nx + ny * ny);
        if (score < minScore) minScore = score;

        bool merged = false;
        for (auto& existing : candidates) {
            if (existing.cp == cp) {
                if (score < existing.score) existing.score = score;
                merged = true;
                break;
            }
        }
        if (!merged) {
            candidates.push_back({cp, score});
        }
    }

    std::sort(candidates.begin(), candidates.end(),
              [](const ScoredKey& a, const ScoredKey& b) { return a.score < b.score; });

    std::vector<int32_t> result;
    for (const auto& c : candidates) {
        if (!result.empty() && c.score > minScore + scoreMargin) break;
        if (static_cast<int>(result.size()) >= maxCount) break;
        result.push_back(c.cp);
    }
    return result;
}

}  // namespace

struct GestureEngine::Impl {
    PathProcessor pathProcessor;
    IdealPathGenerator idealPathGen;
    Scorer scorer;
    DictionaryLoader dictLoader;
    KeyboardLayout layout;
    ScoringConfig config;
    ErrorCallback errorCallback;
    ErrorInfo lastError;
    bool initialized = false;

    void reportError(ErrorCode code, const std::string& msg) {
        lastError = {code, msg};
        if (errorCallback) {
            errorCallback(lastError);
        }
    }
};

GestureEngine::GestureEngine() : pImpl(new Impl()) {}
GestureEngine::~GestureEngine() {
    delete pImpl;
}

GestureEngine::GestureEngine(GestureEngine&& other) noexcept : pImpl(other.pImpl) {
    other.pImpl = nullptr;
}

GestureEngine& GestureEngine::operator=(GestureEngine&& other) noexcept {
    if (this != &other) {
        delete pImpl;
        pImpl = other.pImpl;
        other.pImpl = nullptr;
    }
    return *this;
}

bool GestureEngine::init(const KeyboardLayout& layout, const std::string& dictPath) {
    if (!pImpl) return false;

    if (!layout.isValid()) {
        pImpl->reportError(ErrorCode::LAYOUT_INVALID, "KeyboardLayout is invalid");
        return false;
    }

    if (!pImpl->dictLoader.load(dictPath)) {
        auto err = pImpl->dictLoader.getLastError();
        pImpl->reportError(err.code, err.message);
        return false;
    }

    pImpl->layout = layout;
    pImpl->idealPathGen.setLayout(layout);
    pImpl->scorer.configure(pImpl->config);
    pImpl->initialized = true;
    return true;
}

bool GestureEngine::initWithData(const KeyboardLayout& layout, const uint8_t* dictData,
                                 size_t dictSize) {
    if (!pImpl) return false;

    if (!layout.isValid()) {
        pImpl->reportError(ErrorCode::LAYOUT_INVALID, "KeyboardLayout is invalid");
        return false;
    }

    if (!pImpl->dictLoader.loadFromMemory(dictData, dictSize)) {
        auto err = pImpl->dictLoader.getLastError();
        pImpl->reportError(err.code, err.message);
        return false;
    }

    pImpl->layout = layout;
    pImpl->idealPathGen.setLayout(layout);
    pImpl->scorer.configure(pImpl->config);
    pImpl->initialized = true;
    return true;
}

std::vector<GestureCandidate> GestureEngine::recognize(const RawGesturePath& rawPath,
                                                       int maxCandidates) {
    std::vector<GestureCandidate> results;
    if (!pImpl) return results;

    // Step 0: Validation
    if (!pImpl->initialized) {
        pImpl->reportError(ErrorCode::ENGINE_NOT_INITIALIZED, "Engine not initialized");
        return results;
    }
    maxCandidates = std::max(1, std::min(maxCandidates, MAX_MAX_CANDIDATES));
    if (rawPath.isEmpty()) {
        pImpl->reportError(ErrorCode::PATH_TOO_SHORT, "Gesture path too short");
        return results;
    }

    // Step 1: Path Normalization
    GesturePath normalizedPath = pImpl->pathProcessor.normalize(rawPath, pImpl->layout);
    if (!normalizedPath.isValid()) return results;

    // Step 2: Determine possible start/end character keys.
    //
    // Endpoints are deliberately tolerant: a fast swipe may release slightly
    // off the last key, and slow swipes drift. We gather candidate characters
    // near both endpoints instead of requiring the exact nearest-key match.
    const GesturePoint& startPoint = rawPath.points.front();
    const GesturePoint& endPoint = rawPath.points.back();

    std::vector<int32_t> startKeys =
        nearbyEndpointChars(pImpl->layout, startPoint.x, startPoint.y, 0.55f, 4);
    std::vector<int32_t> endKeys =
        nearbyEndpointChars(pImpl->layout, endPoint.x, endPoint.y, 0.55f, 4);

    ST_LOGD("PIPELINE: startKeys=%zu endKeys=%zu rawPts=%zu arc=%.1f", startKeys.size(),
            endKeys.size(), rawPath.points.size(), normalizedPath.totalArcLength);

    // Step 3: Candidate retrieval.
    auto gatherEntries = [&](const std::vector<int32_t>& starts, const std::vector<int32_t>& ends) {
        std::vector<const DictionaryEntry*> out;
        if (starts.empty()) return out;
        const auto& all = pImpl->dictLoader.getAllEntries();
        const bool useEnds = !ends.empty();
        for (const auto& e : all) {
            if (e.word.empty()) continue;
            int32_t first = foldAscii(firstCodePoint(e.word));
            if (!containsCodePoint(starts, first)) continue;
            if (useEnds) {
                int32_t last = foldAscii(lastCodePoint(e.word));
                if (!containsCodePoint(ends, last)) continue;
            }
            out.push_back(&e);
        }
        return out;
    };

    std::vector<const DictionaryEntry*> dictEntries = gatherEntries(startKeys, endKeys);
    if (dictEntries.empty()) {
        // Endpoint was on a boundary or key not represented in the dictionary:
        // widen the endpoint search and retry before falling back to start-only.
        startKeys = nearbyEndpointChars(pImpl->layout, startPoint.x, startPoint.y, 1.25f, 6);
        endKeys = nearbyEndpointChars(pImpl->layout, endPoint.x, endPoint.y, 1.25f, 6);
        dictEntries = gatherEntries(startKeys, endKeys);
    }
    if (dictEntries.empty()) {
        dictEntries = gatherEntries(startKeys, {});
    }
    if (dictEntries.empty()) {
        // Last resort (e.g. layout without matching first letter): score a
        // bounded sample of all entries rather than silently producing nothing.
        const auto& all = pImpl->dictLoader.getAllEntries();
        size_t limit = std::min<size_t>(all.size(), 512);
        for (size_t i = 0; i < limit; ++i) {
            if (!all[i].word.empty()) dictEntries.push_back(&all[i]);
        }
    }
    if (dictEntries.empty()) return results;

    // Step 4: Scoring.
    struct ScoredEntry {
        const DictionaryEntry* entry;
        float dtwDistance;
        float rankCost;
        float confidence;
    };
    std::vector<ScoredEntry> scored;
    scored.reserve(dictEntries.size());

    // Shape dominates, while log-frequency breaks close shape ties in favour
    // of common words. Raw DTW is already scale-invariant because paths are
    // normalised to a unit bounding box; using it directly (rather than
    // dividing by the worst candidate) keeps the frequency prior stable.
    static constexpr float kLogFrequencyWeight = 0.0090f;
    static constexpr float kLengthPenaltyWeight = 0.050f;
    static constexpr float kEndpointPenaltyPerDp = 0.0012f;
    static constexpr float kConfidenceTemperature = 0.14f;

    const float gestureLen = normalizedPath.totalArcLength;

    for (const auto* entry : dictEntries) {
        const GesturePath& ideal = pImpl->idealPathGen.getIdealPathRef(entry->word);
        if (!ideal.isValid()) continue;

        float dtw = pImpl->scorer.computeDTWDistance(normalizedPath, ideal);
        if (dtw >= FLT_MAX * 0.5f) continue;

        float cost = dtw;

        // Path-length consistency without a hard length filter: pruned words
        // still compete, but implausibly short/long ideal paths are penalised.
        if (gestureLen > 1.0f && ideal.totalArcLength > 1.0f) {
            float ratio = gestureLen / ideal.totalArcLength;
            ratio = std::max(0.05f, std::min(ratio, 20.0f));
            cost += kLengthPenaltyWeight * std::fabs(std::log(ratio));
        }

        // Soft endpoint distance penalty: allows slight drift off the target
        // key while still preferring words whose first/last keys are close.
        if (ideal.startKeyIndex >= 0 &&
            ideal.startKeyIndex < static_cast<int32_t>(pImpl->layout.keys.size())) {
            const KeyDescriptor& k = pImpl->layout.keys[static_cast<size_t>(ideal.startKeyIndex)];
            float freeRadius = std::max(k.width, k.height) * 0.40f;
            float d = pointDistanceToKey(startPoint, k);
            if (d > freeRadius) cost += (d - freeRadius) * kEndpointPenaltyPerDp;
        }
        if (ideal.endKeyIndex >= 0 &&
            ideal.endKeyIndex < static_cast<int32_t>(pImpl->layout.keys.size())) {
            const KeyDescriptor& k = pImpl->layout.keys[static_cast<size_t>(ideal.endKeyIndex)];
            float freeRadius = std::max(k.width, k.height) * 0.40f;
            float d = pointDistanceToKey(endPoint, k);
            if (d > freeRadius) cost += (d - freeRadius) * kEndpointPenaltyPerDp;
        }

        // Frequency prior in log space: ratio differences stay meaningful
        // across the whole frequency range instead of collapsing near zero.
        cost -= kLogFrequencyWeight * std::log(static_cast<float>(entry->frequency) + 1.0f);

        float confidence = 1.0f / (1.0f + std::exp(cost / kConfidenceTemperature));
        scored.push_back({entry, dtw, cost, confidence});
    }

    if (scored.empty()) return results;

    std::sort(scored.begin(), scored.end(), [](const ScoredEntry& a, const ScoredEntry& b) {
        if (a.rankCost != b.rankCost) return a.rankCost < b.rankCost;
        if (a.dtwDistance != b.dtwDistance) return a.dtwDistance < b.dtwDistance;
        return a.entry->frequency > b.entry->frequency;
    });

    ST_LOGD("PIPELINE: scored=%zu  bestDtw=%.4f  bestCost=%.4f  top='%s'", scored.size(),
            scored.front().dtwDistance, scored.front().rankCost,
            scored.front().entry->word.c_str());

    uint32_t maxFreq = pImpl->dictLoader.getMaxFrequency();
    size_t resultCount = std::min<size_t>(scored.size(), static_cast<size_t>(maxCandidates));
    results.reserve(resultCount);
    for (size_t i = 0; i < resultCount; ++i) {
        const auto& s = scored[i];
        GestureCandidate candidate;
        candidate.word = s.entry->word;
        candidate.confidence = s.confidence;
        candidate.sourceFlags = SOURCE_MAIN_DICT;
        candidate.dtwScore = s.dtwDistance;
        candidate.frequencyScore =
            (maxFreq > 0) ? static_cast<float>(s.entry->frequency) / static_cast<float>(maxFreq)
                          : 0.0f;
        results.push_back(std::move(candidate));
    }

    return results;
}

void GestureEngine::shutdown() {
    if (pImpl) {
        pImpl->dictLoader.unload();
        pImpl->idealPathGen.clearCache();
        pImpl->initialized = false;
    }
}

bool GestureEngine::isInitialized() const {
    return pImpl && pImpl->initialized;
}

bool GestureEngine::updateLayout(const KeyboardLayout& layout) {
    if (!pImpl || !pImpl->initialized) return false;
    if (!layout.isValid()) {
        pImpl->reportError(ErrorCode::LAYOUT_INVALID, "KeyboardLayout is invalid");
        return false;
    }
    pImpl->layout = layout;
    pImpl->idealPathGen.setLayout(layout);  // clears cache
    return true;
}

void GestureEngine::configure(const ScoringConfig& config) {
    if (pImpl) {
        pImpl->config = config;
        pImpl->scorer.configure(config);
    }
}

void GestureEngine::setErrorCallback(ErrorCallback callback) {
    if (pImpl) pImpl->errorCallback = std::move(callback);
}

ErrorInfo GestureEngine::getLastError() const {
    return pImpl ? pImpl->lastError : ErrorInfo();
}

}  // namespace swipetype
