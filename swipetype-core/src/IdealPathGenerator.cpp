#include "swipetype/IdealPathGenerator.h"

#include <algorithm>
#include <cmath>
#include <unordered_map>

#include "swipetype/SwipeTypeTypes.h"
#include "swipetype/UnicodeUtils.h"

namespace swipetype {

struct IdealPathGenerator::Impl {
    KeyboardLayout layout;
    bool layoutSet = false;
    std::unordered_map<std::string, GesturePath> cache;
    static constexpr size_t MAX_CACHE_ENTRIES = 2048;

    static float euclidean(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return std::sqrt(dx * dx + dy * dy);
    }

    // Resample helper: same algorithm as PathProcessor
    static std::vector<GesturePoint> resamplePoints(const std::vector<GesturePoint>& points,
                                                    int count) {
        if (points.size() < 2 || count < 2) return points;

        float totalLen = 0.0f;
        for (size_t i = 1; i < points.size(); ++i) {
            totalLen += euclidean(points[i - 1].x, points[i - 1].y, points[i].x, points[i].y);
        }
        if (totalLen < 1e-6f) {
            return std::vector<GesturePoint>(count, points[0]);
        }

        float interval = totalLen / static_cast<float>(count - 1);
        std::vector<GesturePoint> result;
        result.reserve(count);
        result.push_back(points[0]);

        float D = 0.0f;
        std::vector<GesturePoint> pts = points;
        size_t i = 1;

        while (i < pts.size() && static_cast<int>(result.size()) < count - 1) {
            float dx = pts[i].x - pts[i - 1].x;
            float dy = pts[i].y - pts[i - 1].y;
            float d = std::sqrt(dx * dx + dy * dy);

            if (D + d >= interval) {
                float t = (interval - D) / d;
                GesturePoint np;
                np.x = pts[i - 1].x + t * dx;
                np.y = pts[i - 1].y + t * dy;
                np.timestamp = pts[i - 1].timestamp +
                               static_cast<int64_t>(
                                   t * static_cast<float>(pts[i].timestamp - pts[i - 1].timestamp));
                result.push_back(np);
                pts.insert(pts.begin() + static_cast<int>(i), np);
                D = 0.0f;
                ++i;
            } else {
                D += d;
                ++i;
            }
        }
        while (static_cast<int>(result.size()) < count) {
            result.push_back(pts.back());
        }
        result.resize(count);
        return result;
    }

    // Normalize to [0,1] bounding box
    static GesturePath normalizeBB(const std::vector<GesturePoint>& points, float arcLen) {
        GesturePath result;
        if (points.empty()) return result;

        float minX = points[0].x, maxX = points[0].x;
        float minY = points[0].y, maxY = points[0].y;
        for (const auto& p : points) {
            minX = std::min(minX, p.x);
            maxX = std::max(maxX, p.x);
            minY = std::min(minY, p.y);
            maxY = std::max(maxY, p.y);
        }
        float width = maxX - minX;
        float height = maxY - minY;

        if (width < 0.001f && height < 0.001f) {
            result.points.assign(points.size(), NormalizedPoint(0.5f, 0.5f, 0.5f));
            result.aspectRatio = 1.0f;
            result.totalArcLength = arcLen;
            return result;
        }

        float scale = std::max(width, height);
        result.aspectRatio = (height > 0.001f) ? (width / height) : 1.0f;
        result.totalArcLength = arcLen;

        int64_t firstTs = points.front().timestamp;
        int64_t lastTs = points.back().timestamp;
        float tsRange = static_cast<float>(lastTs - firstTs);

        result.points.reserve(points.size());
        for (const auto& p : points) {
            float nx = (p.x - minX) / scale;
            float ny = (p.y - minY) / scale;
            float nt =
                (tsRange > 0.0f) ? static_cast<float>(p.timestamp - firstTs) / tsRange : 0.5f;
            result.points.emplace_back(nx, ny, nt);
        }
        return result;
    }

    /**
     * Generate the ideal path for a word by connecting key centers.
     */
    GesturePath generate(const std::string& word) const {
        if (!layoutSet) return GesturePath();

        std::vector<GesturePoint> keyPoints;
        std::vector<int32_t> keyIndices;
        int32_t previousKeyIndex = -1;
        int charIndex = 0;

        size_t position = 0;
        while (position < word.size()) {
            size_t nextPosition = position + 1;
            const int32_t codePoint = decodeUtf8At(word, position, &nextPosition);
            position = nextPosition;
            if (codePoint < 0) continue;

            const int32_t lowered = foldUnicodeCodePoint(codePoint);
            int32_t keyIndex = layout.findKeyByCodePoint(lowered);
            if (keyIndex < 0) {
                const int32_t fallbackCodePoint = canonicalKeyCodePoint(lowered);
                if (fallbackCodePoint >= 0 && fallbackCodePoint != lowered) {
                    keyIndex = layout.findKeyByCodePoint(fallbackCodePoint);
                }
            }
            if (keyIndex < 0 || keyIndex == previousKeyIndex) continue;

            const KeyDescriptor& key = layout.keys[static_cast<size_t>(keyIndex)];
            GesturePoint point;
            point.x = key.centerX;
            point.y = key.centerY;
            point.timestamp = static_cast<int64_t>(charIndex) * 100LL;
            keyPoints.push_back(point);
            keyIndices.push_back(keyIndex);
            previousKeyIndex = keyIndex;
            ++charIndex;
        }

        if (keyPoints.size() < 2) return GesturePath();

        float arcLen = 0.0f;
        for (size_t i = 1; i < keyPoints.size(); ++i) {
            arcLen +=
                euclidean(keyPoints[i - 1].x, keyPoints[i - 1].y, keyPoints[i].x, keyPoints[i].y);
        }

        auto resampled = resamplePoints(keyPoints, RESAMPLE_COUNT);
        auto path = normalizeBB(resampled, arcLen);
        path.startKeyIndex = keyIndices.front();
        path.endKeyIndex = keyIndices.back();

        return path;
    }
};

IdealPathGenerator::IdealPathGenerator() : pImpl(new Impl()) {}
IdealPathGenerator::~IdealPathGenerator() {
    delete pImpl;
}

IdealPathGenerator::IdealPathGenerator(IdealPathGenerator&& other) noexcept : pImpl(other.pImpl) {
    other.pImpl = nullptr;
}

IdealPathGenerator& IdealPathGenerator::operator=(IdealPathGenerator&& other) noexcept {
    if (this != &other) {
        delete pImpl;
        pImpl = other.pImpl;
        other.pImpl = nullptr;
    }
    return *this;
}

void IdealPathGenerator::setLayout(const KeyboardLayout& layout) {
    if (pImpl) {
        pImpl->layout = layout;
        pImpl->layoutSet = true;
        pImpl->cache.clear();
    }
}

GesturePath IdealPathGenerator::getIdealPath(const std::string& word) {
    return GesturePath(getIdealPathRef(word));
}

const GesturePath& IdealPathGenerator::getIdealPathRef(const std::string& word) {
    static const GesturePath kEmpty;
    if (!pImpl || !pImpl->layoutSet) return kEmpty;

    // Fast path: dictionary words are normally already lowercase, so avoid
    // allocating a lowercased key on every cached lookup.
    auto direct = pImpl->cache.find(word);
    if (direct != pImpl->cache.end()) {
        return direct->second;
    }

    // Normalize UTF-8 code points rather than treating each byte as a character.
    std::string key = lowercaseUtf8(word);

    auto it = pImpl->cache.find(key);
    if (it != pImpl->cache.end()) {
        return it->second;
    }

    // Keep native memory bounded on low-memory KitKat devices. A clear is
    // deliberately simple and deterministic; the most recent working set is
    // repopulated on subsequent gestures.
    if (pImpl->cache.size() >= Impl::MAX_CACHE_ENTRIES) {
        pImpl->cache.clear();
    }
    GesturePath path = pImpl->generate(key);
    auto inserted = pImpl->cache.emplace(std::move(key), std::move(path));
    return inserted.first->second;
}

void IdealPathGenerator::pregenerate(const std::vector<std::string>& words) {
    for (const auto& word : words) {
        getIdealPath(word);
    }
}

void IdealPathGenerator::clearCache() {
    if (pImpl) pImpl->cache.clear();
}

size_t IdealPathGenerator::cacheSize() const {
    return pImpl ? pImpl->cache.size() : 0;
}

}  // namespace swipetype
