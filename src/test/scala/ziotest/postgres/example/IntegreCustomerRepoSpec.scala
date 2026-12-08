package ziotest.postgres.example

import doobie.Transactor
import doobie.implicits.*
import zio.*
import zio.http.Client
import zio.interop.catz.*
import zio.test.*
import ziotest.postgres.*
import ziotest.postgres.PostgresAspects.isolatedIntegreDb

import java.nio.file.Path

object SharedIntegrePostgres {
  private val templateLayer: ZLayer[Client, Throwable, IntegreTemplate] =
    ZLayer
      .fromZIO {
        for {
          baseUrl <- System.envOrElse("INTEGRESQL_URL", "http://127.0.0.1:5001")
          pgHost  <- System.envOrElse("INTEGRESQL_PGHOST", "127.0.0.1")
          pgPort  <- System.env("INTEGRESQL_PGPORT").flatMap {
                       case Some(p) => ZIO.attempt(p.toInt)
                       case None    => ZIO.succeed(5432)
                     }
        } yield IntegreTemplate.live(
          baseUrl = baseUrl,
          migrationDir = Path.of("src/test/resources/db/migration"),
          migrate = Migrations.flyway("classpath:db/migration"),
          rewriteConfig = _.copy(host = pgHost, port = pgPort)
        )
      }
      .flatten

  val bootstrap: ZLayer[Any, Throwable, TestEnvironment & IntegreTemplate & Transactor[Task]] =
    testEnvironment ++
      (Client.default >>> templateLayer) ++
      PostgresSpec.placeholderTransactor
}

abstract class IntegrePostgresSpec
    extends ZIOSpec[TestEnvironment & IntegreTemplate & Transactor[Task]] {
  override val bootstrap = SharedIntegrePostgres.bootstrap
}

object IntegreCustomerRepoSpec extends IntegrePostgresSpec {
  override def spec =
    suite("CustomerRepo (IntegreSQL)")(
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
    ) @@ isolatedIntegreDb()
}
