# Every static check the build enforces: formatting, Checkstyle, PMD, SpotBugs + find-sec-bugs.
. "$PSScriptRoot/common.ps1"
Invoke-Gradle spotlessCheck checkstyleMain checkstyleTest pmdMain pmdTest spotbugsMain spotbugsTest
# Frontend: Prettier, ESLint (strict TS, react-hooks, jsx-a11y, architecture zones), tsc, API types.
Invoke-FrontendNpm run format:check
Invoke-FrontendNpm run lint
Invoke-FrontendNpm run typecheck
Invoke-FrontendNpm run check:api
