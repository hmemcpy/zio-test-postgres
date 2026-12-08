package ziotest.postgres

import zio.*
import zio.jdbc.*
import zio.test.*

object ZioJdbcAspects {
  // Placeholder slot replaced per test by `isolatedDb` (minConnections = 0 opens no connections)
  val placeholderPool: ZLayer[Any, Throwable, ZConnectionPool] =
    ZLayer.succeed(ZConnectionPoolConfig.default.copy(minConnections = 0, maxConnections = 1)) >>>
      ZConnectionPool.postgres("localhost", 5432, "unused", Map.empty)

  private def makePool(cfg: TestDbConfig): ZIO[Scope, Throwable, ZConnectionPool] = {
    val props = Map("user" -> cfg.username, "password" -> cfg.password) ++
      cfg.schema.map("currentSchema" -> _)
    (ZLayer.succeed(ZConnectionPoolConfig.default) >>>
      ZConnectionPool.postgres(cfg.host, cfg.port, cfg.database, props)).build.map(_.get)
  }

  def isolatedDb(
    schema: Option[String] = None
  ): TestAspect.PerTest.AtLeastR[PostgresTemplate & ZConnectionPool] =
    new TestAspect.PerTest.AtLeastR[PostgresTemplate & ZConnectionPool] {
      override def perTest[R <: PostgresTemplate & ZConnectionPool, E](
        test: ZIO[R, TestFailure[E], TestSuccess]
      )(implicit trace: Trace): ZIO[R, TestFailure[E], TestSuccess] =
        ZIO.scoped {
          for {
            tpl  <- ZIO.service[PostgresTemplate]
            cfg  <- tpl.cloneDb(schema).orDie
            pool <- makePool(cfg).orDie
            res  <- test.updateService[ZConnectionPool](_ => pool)
          } yield res
        }
    }
}
