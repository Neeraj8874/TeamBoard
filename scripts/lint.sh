#!/usr/bin/env bash
# Every static check the build enforces: formatting, Checkstyle, PMD, SpotBugs + find-sec-bugs.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
gradle spotlessCheck checkstyleMain checkstyleTest pmdMain pmdTest spotbugsMain spotbugsTest
# Frontend: Prettier, ESLint (strict TS, react-hooks, jsx-a11y, architecture zones), tsc, API types.
npm_frontend run format:check
npm_frontend run lint
npm_frontend run typecheck
npm_frontend run check:api
