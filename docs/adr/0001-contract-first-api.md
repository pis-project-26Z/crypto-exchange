# 1. Contract-first REST API in a separate `api` module

Status: Accepted

## Context

The frontend and the backend are written by different people at the same time. They need one exact description of
every endpoint, request and response, and it must not drift away from the code. Writing the controllers first and
generating the specification from them makes the specification a side effect that nobody reviews.

## Decision

- The API is written first, as OpenAPI 3 files in `api/` (`auth.yaml`, `prices.yaml`, `portfolio.yaml`, shared parts
  in `common.yaml`), one file per feature.
- The Gradle module `:api` generates Java interfaces (delegate pattern) and models from them with OpenAPI Generator.
  The backend depends on that module and implements the delegates; it never declares REST mappings by hand.
- Generated models end in `Rest` and are mapped to the domain with MapStruct in the web adapter.

## Consequences

- A change of the API is a reviewed change of a YAML file; a backend that does not match the contract does not compile.
- The contract is ready before the implementation, so the frontend can start in parallel.
- Generated code has its own conventions, and some OpenAPI features are not supported by the generator, which
  occasionally limits how the contract can be written.
