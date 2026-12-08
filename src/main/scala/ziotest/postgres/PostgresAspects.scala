package ziotest.postgres

import doobie.Transactor
import doobie.hikari.HikariTransactor
import zio.*
import zio.interop.catz.*
import zio.test.*

object PostgresAspects {
  private[postgres] def makeTransactor(cfg: TestDbConfig): ZIO[Scope, Throwable, Transactor[Task]] =
    for {
      ec <- ZIO.executor.map(_.asExecutionContext)
      xa <- HikariTransactor
              .newHikariTransactor[Task](
                driverClassName = "org.postgresql.Driver",
                url = cfg.jdbcUrl,
                user = cfg.username,
                pass = cfg.password,
                connectEC = ec,
                logHandler = None
              )
              .toScopedZIO
    } yield xa

  def isolatedDb(
    schema: Option[String] = None
  ): TestAspect.PerTest.AtLeastR[PostgresTemplate & Transactor[Task]] =
    new TestAspect.PerTest.AtLeastR[PostgresTemplate & Transactor[Task]] {
      override def perTest[R <: PostgresTemplate & Transactor[Task], E](
        test: ZIO[R, TestFailure[E], TestSuccess]
      )(implicit trace: Trace): ZIO[R, TestFailure[E], TestSuccess] =
        ZIO.scoped {
          for {
            tpl <- ZIO.service[PostgresTemplate]
            cfg <- tpl.cloneDb(schema).orDie
            xa  <- makeTransactor(cfg).orDie
            res <- test.updateService[Transactor[Task]](_ => xa)
          } yield res
        }
    }

  def isolatedIntegreDb(
    schema: Option[String] = None
  ): TestAspect.PerTest.AtLeastR[IntegreTemplate & Transactor[Task]] =
    new TestAspect.PerTest.AtLeastR[IntegreTemplate & Transactor[Task]] {
      override def perTest[R <: IntegreTemplate & Transactor[Task], E](
        test: ZIO[R, TestFailure[E], TestSuccess]
      )(implicit trace: Trace): ZIO[R, TestFailure[E], TestSuccess] =
        ZIO.scoped {
          for {
            tpl <- ZIO.service[IntegreTemplate]
            cfg <- tpl.checkoutDb(schema).orDie
            xa  <- makeTransactor(cfg).orDie
            res <- test.updateService[Transactor[Task]](_ => xa)
          } yield res
        }
    }
}
