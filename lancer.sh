#!/usr/bin/env bash
# Compile les sources actuelles (incrémental) puis lance PDF4Teachers.
cd "$(dirname "$0")" && exec ./gradlew run "$@"
