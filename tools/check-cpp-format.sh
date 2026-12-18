#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

files=()
while IFS= read -r file; do
    files+=("$file")
done < <(git ls-files swipetype-core swipetype-android/src/main/cpp \
    | grep -E '\.(cpp|cc|cxx|h|hpp)$')

if [ ${#files[@]} -eq 0 ]; then
    exit 0
fi

"${CLANG_FORMAT:-clang-format}" --dry-run --Werror "${files[@]}"
