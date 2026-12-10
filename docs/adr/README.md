# Architecture decision records

Short records of decisions that shape this repo. Format (MADR-lite): Title, Status, Context, Decision, Consequences.

| ADR | Title |
| --- | --- |
| [0001](./0001-exact-versions-and-dependency-verification.md) | Exact versions and Gradle dependency verification |
| [0002](./0002-plain-graphql-java-on-undertow.md) | Plain graphql-java on Undertow with per-request DataLoaders |
| [0003](./0003-ci-and-security-scanning.md) | CI, CodeQL, dependency review and SHA-pinned actions |
| [0004](./0004-http-boundary-hardening.md) | Harden the HTTP and GraphQL boundary |

## Adding one
Copy the last file, use the next number and a short kebab-case name, set `Status` (`Proposed`, `Accepted`, `Superseded by NNNN`),
date it, and add a row above. Do not rewrite an accepted ADR; write a new one that supersedes it.
