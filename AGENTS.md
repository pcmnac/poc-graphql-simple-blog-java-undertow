# AGENTS.md

GraphQL API for a simple blog (posts, comments, users) in Java 21 on Undertow with plain graphql-java and DataLoader. A PoC; same schema
as the Node API `pcmnac/poc-graphql-simple-blog`, same data store (JSONPlaceholder over REST). Query-only. Default port 8080.

## Layout
- `src/main/java/com/github/pcmnac/graphql/` `web/` (`BlogServer`, `GraphQlHandler`, `CorsHandler`: the HTTP boundary), `graphql/BlogGraphQl`
  (schema wiring, resolvers, per-request DataLoaders), `upstream/` (the only code that calls the REST service), `config/AppConfig` (env vars), `bean/` records.
- `src/main/resources/graphql/simple-blog.schema.graphqls` schema; `.env.example` lists the env vars.
- `src/test/java/` JUnit 5 tests (`FakeBlogApi` replaces the upstream). `gradle/libs.versions.toml` versions; `gradle/verification-metadata.xml` checksums.
- `.github/workflows/` CI (`ci.yml`) and CodeQL (`codeql.yml`). `docs/adr/` decisions.

## Commands
- `./gradlew check` Spotless (google-java-format) + tests (what CI runs, together with `installDist`)
- `./gradlew spotlessApply` fix formatting; `./gradlew installDist` runnable distribution in `build/install`
- `./gradlew run` run on http://localhost:8080/graphql (JDK 21 toolchain; wrapper downloads Gradle)

## Conventions
- All versions are exact and live in `gradle/libs.versions.toml`. No `+`, ranges or `latest`.
- Gradle dependency verification is on. After a version bump refresh with
  `./gradlew --write-verification-metadata sha256 check installDist` and commit `gradle/verification-metadata.xml`.
- The Gradle wrapper is pinned with `distributionSha256Sum`; update it together with the wrapper version.
- GitHub Actions are pinned by full commit SHA with a `# vX.Y.Z` comment. Dependabot commits start with the `⬆️` prefix.
- DataLoaders are created per request; do not make them global. Config only through environment variables.

## Do not
- Loosen pins, disable dependency verification, serve GraphiQL, enable wildcard CORS, or commit secrets or `.env` files.
- Add deploy jobs or secrets to the workflows.
