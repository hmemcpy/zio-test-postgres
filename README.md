# zio-test-postgres

Fast, isolated, parallel-safe PostgreSQL integration tests in ZIO Test 2 using PostgreSQL template databases and a `PerTest` aspect (`updateService`).

Companion repository for the blog post: [Fast, isolated Postgres integration tests in ZIO Test](https://hmemcpy.com/posts/fast-isolated-postgres-tests-in-zio-test/).

## Supported frameworks

- **Database clients:** Doobie, `zio-jdbc`, Skunk
- **Backends:** Testcontainers (self-contained) and [IntegreSQL](https://github.com/allaboutapps/integresql)

## Running the examples

### Path 1: Self-contained Testcontainers (Docker required)

Run all Testcontainers examples (Doobie, `zio-jdbc`, and Skunk):

```bash
sbt "testOnly ziotest.postgres.example.CustomerRepoSpec ziotest.postgres.example.CustomerRepoSecondSpec ziotest.postgres.example.ZioJdbcCustomerRepoSpec ziotest.postgres.example.SkunkCustomerRepoSpec"
```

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
