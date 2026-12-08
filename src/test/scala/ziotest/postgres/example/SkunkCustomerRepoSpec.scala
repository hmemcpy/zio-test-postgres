package ziotest.postgres.example

import skunk.*
import skunk.codec.all.*
import skunk.implicits.*
import zio.*
import zio.interop.catz.*
import zio.test.*
import ziotest.postgres.*
import ziotest.postgres.SkunkAspects.{SessionPool, isolatedDb}

object SharedSkunkPostgres {
  val bootstrap: ZLayer[Any, Throwable, TestEnvironment & PostgresTemplate & SessionPool] =
    testEnvironment ++
      PostgresTemplate.live(Migrations.flyway("classpath:db/migration")) ++
      SkunkAspects.placeholderPool
}

abstract class SkunkPostgresSpec
    extends ZIOSpec[TestEnvironment & PostgresTemplate & SessionPool] {
  override val bootstrap = SharedSkunkPostgres.bootstrap
}

object SkunkCustomerRepoSpec extends SkunkPostgresSpec {
  private val insertCustomer: Query[String, Long] =
    sql"INSERT INTO customers (email) VALUES ($text) RETURNING id".query(int8)

  private val selectCustomer: Query[Long, Customer] =
    sql"SELECT id, email FROM customers WHERE id = $int8".query(int8 ~ text).map {
      case id ~ email => Customer(id, email)
    }

  override def spec =
    suite("CustomerRepo (Skunk)")(
      test("creates and fetches a customer") {
        for {
          pool   <- ZIO.service[SessionPool]
          loaded <- pool.use { session =>
                      for {
                        id  <- session.prepare(insertCustomer).flatMap(_.unique("igal@example.com"))
                        res <- session.prepare(selectCustomer).flatMap(_.option(id))
                      } yield res
                    }
        } yield assertTrue(loaded.map(_.email).contains("igal@example.com"))
      },
      test("enforces unique emails") {
        for {
          pool <- ZIO.service[SessionPool]
          err  <- pool.use { session =>
                    session.prepare(insertCustomer).flatMap { cmd =>
                      cmd.unique("igal@example.com") *> cmd.unique("igal@example.com")
                    }
                  }.exit
        } yield assertTrue(err.isFailure)
      }
    ) @@ isolatedDb()
}
