# 0004: Harden the HTTP and GraphQL boundary

- Status: Accepted
- Date: 2026-12-09

## Context
The schema is cyclic (`Post.comments.post.comments...`). The old server had no CORS handling, read the port from the wrong property, and shipped
a GraphiQL page that loaded scripts over plain HTTP from a CDN. There is no authentication: the data is public fake data.

## Decision
`GraphQlHandler` validates method (POST), content type, body size and JSON shape before GraphQL runs. `CorsHandler` allows explicit origins
only. Query depth is limited, introspection is refused unless `GRAPHQL_INTROSPECTION=true`, resolver errors are logged and answered with a
generic message, security headers and `/health` are served, and shutdown is graceful. The GraphiQL page was removed. Everything is configured
through environment variables (`AppConfig`), and a bad value stops the start.

## Consequences
- Malformed requests get 405/415/400/413 with a JSON `errors` body instead of a plain-text exception message.
- Browsers from other origins are blocked until added to `CORS_ORIGINS`.
- Authentication is still out of scope; put the API behind your own before using a real store.
