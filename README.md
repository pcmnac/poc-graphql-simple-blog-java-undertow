# poc-graphql-simple-blog-java-undertow

A proof of concept of a simple blog **GraphQL API** (posts, comments, users) in Java on **Undertow** with plain
[graphql-java](https://www.graphql-java.com/) and DataLoader batching. It is the Undertow sibling of the Node API
[poc-graphql-simple-blog](https://github.com/pcmnac/poc-graphql-simple-blog) and of
[poc-graphql-simple-blog-java-springboot](https://github.com/pcmnac/poc-graphql-simple-blog-java-springboot): same schema, same
data store ([JSONPlaceholder](https://jsonplaceholder.typicode.com), a fake REST API), different server stack. The two sample
clients ([React + Apollo](https://github.com/pcmnac/poc-graphql-simple-blog-client-react-apollo),
[Angular + Apollo](https://github.com/pcmnac/poc-graphql-simple-blog-client-angular-apollo)) default to
`http://localhost:8080/graphql`, which is this API's default address too.

## Requirements

JDK 21 or newer (Gradle uses a Java 21 toolchain). The Gradle wrapper downloads Gradle itself; nothing else to install.

## Usage

```sh
./gradlew run    # http://localhost:8080/graphql
```

```sh
curl -s localhost:8080/graphql -H 'content-type: application/json' \
  -d '{"query":"{ post(id: 3) { title author { name address { city } } comments { name } } }"}'
```

The schema is in [`src/main/resources/graphql/simple-blog.schema.graphqls`](./src/main/resources/graphql/simple-blog.schema.graphqls):
`hello`, `posts`, `post(id)` and `users`, with `Post.author`, `Post.comments`, `Comment.post` and `User.posts` as nested fields.
There are no mutations in this version. Only `POST /graphql` with `Content-Type: application/json`
(`{"query": "...", "operationName": "...", "variables": {...}}`) is accepted; `GET /health` answers `{"status":"UP"}`.

**GraphiQL is not served and introspection is off by default.** The old build shipped a GraphiQL page loading scripts over
plain HTTP from a CDN; it was removed. Use any GraphQL client (Apollo Sandbox, Insomnia, curl). For local tooling that needs
the schema, run with `GRAPHQL_INTROSPECTION=true`.

## Configuration

Environment variables, all optional; see [`.env.example`](./.env.example). A bad value stops the start with a clear message.

| Variable                | Default                                       | Purpose                                        |
| ----------------------- | --------------------------------------------- | ---------------------------------------------- |
| `HOST` / `PORT`         | `0.0.0.0` / `8080`                            | Listening address                              |
| `UPSTREAM_API_URL`      | `https://jsonplaceholder.typicode.com`        | REST data store                                |
| `UPSTREAM_TIMEOUT_MS`   | `5000`                                        | Connect and request timeout towards the store  |
| `CORS_ORIGINS`          | `http://localhost:3000,http://localhost:4200` | Allowed browser origins (no wildcard accepted) |
| `GRAPHQL_INTROSPECTION` | `false`                                       | Schema introspection                           |
| `MAX_QUERY_DEPTH`       | `10`                                          | Maximum query depth                            |
| `MAX_BODY_KB`           | `100`                                         | Maximum request body size                      |

(The old `-Dhost` system property, which was also read as the port, is gone.)

## Scripts

```sh
./gradlew check          # Spotless (google-java-format) + JUnit 5 tests: what CI runs
./gradlew spotlessApply  # fix formatting
./gradlew installDist    # runnable distribution in build/install
```

## Architecture and decisions

- `web/` is the HTTP boundary: `GraphQlHandler` validates method, content type, body size and JSON shape before anything
  reaches GraphQL; `CorsHandler` allows explicit origins only; `BlogServer` wires Undertow, `/health`, security headers and
  graceful shutdown (in-flight requests get 10 s on SIGTERM/SIGINT).
- `graphql/BlogGraphQl` holds the schema wiring and the resolvers. DataLoaders are created **per request**, so one level of
  the query is resolved with one upstream call (`/users?id=1&id=2`) and nothing is cached across requests (the first version
  kept global loaders). Depth is limited because the schema is cyclic (`Post.comments.post.comments...`); introspection is
  refused per request unless enabled; resolver failures are logged and answered with a generic "Internal server error".
- `upstream/` is the only code that talks to the REST data store (JDK `HttpClient`, timeouts, Jackson). Resolvers block on it,
  so they run on virtual threads.
- There is no authentication: the data is public fake data. Put the API behind your own auth before pointing it at a real store.

## Supply-chain protections

- **Exact versions, no ranges.** Every library and plugin is pinned in `gradle/libs.versions.toml` (no `+`, no `latest`).
- **Dependency verification.** `gradle/verification-metadata.xml` holds the SHA-256 of every dependency and plugin artifact;
  Gradle refuses anything that does not match. Refresh it with
  `./gradlew --write-verification-metadata sha256 check installDist` after a version bump.
- **Wrapper pinned and verified.** `distributionSha256Sum` in `gradle-wrapper.properties`; CI validates the wrapper jar.
- **GitHub Actions pinned by SHA** (`uses: owner/repo@<sha> # vX.Y.Z`), `contents: read` permissions, CodeQL (Java) and
  dependency review on pull requests.
- **Dependabot** (`.github/dependabot.yml`) bumps Gradle and Actions weekly with a 3-day cooldown. Gradle has no
  install-time quarantine setting, so the cooldown is the only release-age delay.

## Documentation

[AGENTS.md](./AGENTS.md) (for coding agents), [docs/adr](./docs/adr/README.md) (decisions), [CONTRIBUTING.md](./CONTRIBUTING.md).

## Security

See [SECURITY.md](./SECURITY.md).

## License

MIT, see [LICENSE](./LICENSE).
