#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/n1t0s/ntshub/Routes.java tests/RoutesTest.java
java -cp "$tmp" com.n1t0s.ntshub.RoutesTest
