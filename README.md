# zio-test-postgres

Fast, isolated, parallel-safe PostgreSQL integration tests in ZIO Test 2 using PostgreSQL template databases and a `PerTest` aspect (`updateService`), with Doobie and optional [IntegreSQL](https://github.com/allaboutapps/integresql) support.

Companion repository for the blog post: [Fast, isolated Postgres integration tests in ZIO Test](https://hmemcpy.com/posts/fast-isolated-postgres-tests-in-zio-test/).

## What's included

- **`ziotest.postgres.PostgresTemplate`** - Starts a single Postgres Testcontainer, migrates a `test_db` template once, locks it with `ALLOW_CONNECTIONS false`, and clones fresh per-test databases via `CREATE DATABASE ... WITH TEMPLATE test_db` using Doobie (`Strategy.void`).
- **`ziotest.postgres.IntegreSQLClient` & `IntegreTemplate`** - Native ZIO 2 (`zio-http` + `zio-json` + `zio-streams`) client for [IntegreSQL](https://github.com/allaboutapps/integresql).
- **`ziotest.postgres.PostgresAspects`** - `isolatedDb()` and `isolatedIntegreDb()` `PerTest` aspects that swap a fresh scoped `HikariTransactor` into each test via `updateService`.
- **Examples** - Runnable `CustomerRepoSpec` suites demonstrating both paths.

## Running the examples

### Path 1: Self-contained Testcontainers (Docker required)

```bash
sbt "testOnly ziotest.postgres.example.CustomerRepoSpec ziotest.postgres.example.CustomerRepoSecondSpec"
```

Both specs share a single Postgres container via `bootstrap`, while every test gets its own isolated cloned database in parallel.

### Path 2: IntegreSQL

Start Postgres + IntegreSQL:

```bash
docker compose up -d
```

Run the IntegreSQL spec:

```bash
sbt "testOnly ziotest.postgres.example.IntegreCustomerRepoSpec"
```

Run it a second time to see IntegreSQL skip Flyway completely (`423 Locked`) and serve pre-cloned databases in milliseconds.

When finished:

```bash
docker compose down
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
