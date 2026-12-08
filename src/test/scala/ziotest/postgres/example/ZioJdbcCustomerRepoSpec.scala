package ziotest.postgres.example

import zio.*
import zio.jdbc.*
import zio.test.*
import ziotest.postgres.*
import ziotest.postgres.ZioJdbcAspects.isolatedDb

object SharedZioJdbcPostgres {
  val bootstrap: ZLayer[Any, Throwable, TestEnvironment & PostgresTemplate & ZConnectionPool] =
    testEnvironment ++
      PostgresTemplate.live(Migrations.flyway("classpath:db/migration")) ++
      ZioJdbcAspects.placeholderPool
}

abstract class ZioJdbcPostgresSpec
    extends ZIOSpec[TestEnvironment & PostgresTemplate & ZConnectionPool] {
  override val bootstrap = SharedZioJdbcPostgres.bootstrap
}

object ZioJdbcCustomerRepoSpec extends ZioJdbcPostgresSpec {
  private given JdbcDecoder[Customer] =
    JdbcDecoder[(Long, String)].map { case (id, email) => Customer(id, email) }

  private def create(email: String): ZIO[ZConnectionPool, Throwable, Long] =
    transaction {
      sql"INSERT INTO customers (email) VALUES ($email) RETURNING id"
        .query[Long]
        .selectOne
        .someOrFail(new RuntimeException("Insert returned no id"))
    }

  private def find(id: Long): ZIO[ZConnectionPool, Throwable, Option[Customer]] =
    transaction {
      sql"SELECT id, email FROM customers WHERE id = $id"
        .query[Customer]
        .selectOne
    }

  override def spec =
    suite("CustomerRepo (zio-jdbc)")(
      test("creates and fetches a customer") {
        for {
          id     <- create("igal@example.com")
          loaded <- find(id)
        } yield assertTrue(loaded.map(_.email).contains("igal@example.com"))
      },
      test("enforces unique emails") {
        for {
          _   <- create("igal@example.com")
          err <- create("igal@example.com").exit
        } yield assertTrue(err.isFailure)
      }
    ) @@ isolatedDb()
}
