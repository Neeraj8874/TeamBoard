#!/usr/bin/env bash
# Rewrites sources: google-java-format (and ktlint for Gradle scripts), then Prettier for the frontend.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
gradle spotlessApply
npm_frontend run format
