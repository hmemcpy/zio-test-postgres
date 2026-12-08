# zio-test-postgres

Fast, isolated, parallel-safe PostgreSQL integration tests in ZIO Test 2 using PostgreSQL template databases and a `PerTest` aspect (`updateService`).

> [!NOTE]
> Read the full walkthrough on the blog: **[Fast, isolated Postgres integration tests in ZIO Test](https://hmemcpy.com/posts/fast-isolated-postgres-tests-in-zio-test/)**

## Usage

Every spec in the JVM shares a single Postgres container and one migrated `test_db` template via `bootstrap`, while `@@ isolatedDb()` clones a fresh database and connection pool per test:

```scala
import doobie.Transactor
import doobie.implicits.*
import zio.*
import zio.interop.catz.*
import zio.test.*
import ziotest.postgres.PostgresAspects.isolatedDb

object CustomerRepoSpec extends PostgresSpec {
  override def spec =
    suite("CustomerRepo")(
      test("creates and fetches a customer") {
        for {
          xa     <- ZIO.service[Transactor[Task]]
          id     <- CustomerRepo.create("igal@example.com").transact(xa)
          loaded <- CustomerRepo.find(id).transact(xa)
        } yield assertTrue(loaded.map(_.email).contains("igal@example.com"))
      },
      test("enforces unique emails") {
        for {
          xa  <- ZIO.service[Transactor[Task]]
          _   <- CustomerRepo.create("igal@example.com").transact(xa)
          err <- CustomerRepo.create("igal@example.com").transact(xa).exit
        } yield assertTrue(err.isFailure)
      }
    ) @@ isolatedDb()
}
```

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
