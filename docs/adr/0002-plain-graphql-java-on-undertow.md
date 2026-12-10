# 0002: Plain graphql-java on Undertow with per-request DataLoaders

- Status: Accepted
- Date: 2026-12-09

## Context
The PoC used Undertow 2.0.1 and graphql-java through graphql-java-tools 5.0.0 (graphql-java 7 era), with Unirest/httpclient/org.json for
the upstream and global DataLoaders that cached across requests (PR #1).

## Decision
Keep Undertow (2.4.4) and use graphql-java 26.2 directly: data fetchers over java-dataloader 6.0.0, with DataLoaders created per request so
one query level costs one upstream call (`/users?id=1&id=2`) and nothing is cached across requests. The upstream client is the JDK
`HttpClient` with Jackson, in `upstream/` only. Resolvers block on it and run on virtual threads. Java 21 toolchain, JUnit 5 tests.

## Consequences
- The server stack stays different from the Spring Boot sibling (`poc-graphql-simple-blog-java-springboot`), which is the point of the PoC.
- No `graphql-java-tools`; schema wiring is explicit in `BlogGraphQl`.
