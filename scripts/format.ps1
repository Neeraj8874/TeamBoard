# Rewrites sources: google-java-format (and ktlint for Gradle scripts), then Prettier for the frontend.
. "$PSScriptRoot/common.ps1"
Invoke-Gradle spotlessApply
Invoke-FrontendNpm run format
