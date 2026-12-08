package ziotest.postgres.example

import doobie.Transactor
import doobie.implicits.*
import zio.*
import zio.interop.catz.*
import zio.test.*
import ziotest.postgres.*
import ziotest.postgres.PostgresAspects.isolatedDb

object SharedPostgres {
  val bootstrap: ZLayer[Any, Throwable, TestEnvironment & PostgresTemplate & Transactor[Task]] =
    testEnvironment ++
      PostgresTemplate.live(Migrations.flyway("classpath:db/migration")) ++
      PostgresSpec.placeholderTransactor
}

abstract class PostgresSpec
    extends ZIOSpec[TestEnvironment & PostgresTemplate & Transactor[Task]] {
  override val bootstrap = SharedPostgres.bootstrap
}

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

object CustomerRepoSecondSpec extends PostgresSpec {
  override def spec =
    suite("CustomerRepo (second spec sharing bootstrap)")(
      test("also creates igal@example.com in complete isolation") {
        for {
          xa     <- ZIO.service[Transactor[Task]]
          id     <- CustomerRepo.create("igal@example.com").transact(xa)
          loaded <- CustomerRepo.find(id).transact(xa)
        } yield assertTrue(loaded.map(_.email).contains("igal@example.com"))
      }
    ) @@ isolatedDb()
}
