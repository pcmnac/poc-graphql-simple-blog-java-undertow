# Contributing

## Setup
JDK 21 or newer. The Gradle wrapper downloads Gradle; nothing else to install.

```sh
./gradlew check          # Spotless (google-java-format) + JUnit 5 tests: what CI runs
./gradlew spotlessApply  # fix formatting
./gradlew run            # http://localhost:8080/graphql
```

## Flow
1. Branch from an up-to-date `main`.
2. Make the change, with a test when it changes behavior. Run `./gradlew check`.
3. Open a pull request to `main`. CI runs `check` and `installDist`, CodeQL and dependency review. Do not push to `main` directly.

## Commits
Short imperative subject. Dependabot uses the `⬆️` prefix for dependency bumps.

## Dependencies
- Exact versions only, set in `gradle/libs.versions.toml`.
- After a version bump, refresh `gradle/verification-metadata.xml` with
  `./gradlew --write-verification-metadata sha256 check installDist` and commit it.
- GitHub Actions are pinned by commit SHA with a version comment.

## Security
Report vulnerabilities privately as described in [SECURITY.md](./SECURITY.md), not in public issues.

See also [AGENTS.md](./AGENTS.md) and the decisions in [docs/adr](./docs/adr/README.md).
