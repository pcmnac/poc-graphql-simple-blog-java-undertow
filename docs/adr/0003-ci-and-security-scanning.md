# 0003: CI, CodeQL, dependency review and SHA-pinned actions

- Status: Accepted
- Date: 2026-12-09

## Context
The repo had no CI. Supply-chain risk also exists in workflow actions, not only in libraries.

## Decision
- `ci.yml` runs on push to `main` and on pull requests with `contents: read`: Temurin 21, `gradle/actions/setup-gradle`, then
  `./gradlew check installDist --no-daemon` (Spotless, tests, dependency verification always on).
- `codeql.yml` runs CodeQL (Java) on push to `main`, pull requests and weekly; a `dependency-review` job runs on pull requests.
- Every `uses:` is pinned by full commit SHA with a `# vX.Y.Z` comment; Dependabot bumps both.
- No deploy job and no secrets in the workflows.

## Consequences
- Pull requests fail on formatting, tests, checksum mismatches or risky new dependencies.
- Action updates arrive through Dependabot PRs instead of moving tags.
