#!/usr/bin/env bash
# Prepares a release for both platforms under one version:
#  - Android: publishes the library into the Maven repository on the gh-pages branch (committed locally).
#  - iOS: builds and zips the XCFramework and points Package.swift at the GitHub release that will host it.
# Nothing is pushed or uploaded; the printed commands publish it.
#
# Usage: scripts/release.sh 0.2.0
set -euo pipefail

version="${1:?Usage: $0 <version>   (x.y.z, e.g. 0.2.0)}"
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Version must be x.y.z: Swift Package Manager only resolves semantic-version tags." >&2
    exit 1
fi

cd "$(dirname "$0")/.."

# The repository is taken from the URL already in Package.swift, so it's defined in one place.
repo="$(sed -nE 's|^let releaseUrl = "(https://github.com/[^/]+/[^/]+)/releases/.*|\1|p' Package.swift)"
if [[ -z "$repo" ]]; then
    echo "Could not find the GitHub repository in Package.swift's releaseUrl." >&2
    exit 1
fi
owner="$(basename "$(dirname "$repo")")"
name="$(basename "$repo")"

# Android: publish straight into a gh-pages worktree, so Gradle merges maven-metadata.xml with earlier versions.
pages=ondevice-kit/build/gh-pages
git worktree remove --force "$pages" 2>/dev/null || rm -rf "$pages"
git worktree prune
if git show-ref --verify --quiet refs/heads/gh-pages; then
    git worktree add "$pages" gh-pages
elif git ls-remote --exit-code --heads origin gh-pages >/dev/null 2>&1; then
    git fetch origin gh-pages
    git worktree add -b gh-pages "$pages" origin/gh-pages
else
    git worktree add --orphan -b gh-pages "$pages"
fi
if [[ -d "$pages/maven/com/gt15/ondevice-kit/$version" ]]; then
    echo "Version $version is already in the Maven repository on gh-pages." >&2
    exit 1
fi
touch "$pages/.nojekyll" # serve the files as-is instead of through Jekyll

./gradlew -PreleaseVersion="$version" -PreleaseRepo="$PWD/$pages/maven" \
    :ondevice-kit:publishAllPublicationsToReleaseRepository \
    :ondevice-kit:assembleOndeviceKitReleaseXCFramework

git -C "$pages" add -A
git -C "$pages" commit -q -m "Publish ondevice-kit $version"

# iOS
out=ondevice-kit/build/swift-package
zip="$out/OndeviceKit.xcframework.zip"
rm -rf "$out"
mkdir -p "$out"
ditto -c -k --keepParent --norsrc --noextattr ondevice-kit/build/XCFrameworks/release/OndeviceKit.xcframework "$zip"
checksum="$(shasum -a 256 "$zip" | cut -d' ' -f1)" # what `swift package compute-checksum` computes
url="$repo/releases/download/$version/OndeviceKit.xcframework.zip"

sed -i '' -E \
    -e "s|^let releaseUrl = \".*\"|let releaseUrl = \"$url\"|" \
    -e "s|^let releaseChecksum = \".*\"|let releaseChecksum = \"$checksum\"|" \
    Package.swift

cat <<EOF

Android: com.gt15:ondevice-kit:$version committed to the local gh-pages branch
  served from https://$owner.github.io/$name/maven
iOS: Package.swift now points at $url
  checksum $checksum

To publish (the zip must be online before anyone resolves the tag):
  git add Package.swift && git commit -m "Release $version"
  git tag $version && git push origin HEAD gh-pages $version
  gh release create $version "$zip" --title "$version" --repo $owner/$name
EOF
