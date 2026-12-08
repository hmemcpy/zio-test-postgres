package ziotest.postgres

import cats.effect.Resource
import cats.effect.std.Console
import fs2.io.net.Network
import natchez.Trace.Implicits.noop
import skunk.Session
import zio.*
import zio.interop.catz.*
import zio.test.*

object SkunkAspects {
  type SessionPool = Resource[Task, Session[Task]]

  val placeholderPool: ULayer[SessionPool] =
    ZLayer.succeed(Resource.eval(ZIO.fail(new IllegalStateException("Missing SkunkAspects.isolatedDb aspect"))))

  private def makeSessionPool(cfg: TestDbConfig): ZIO[Scope, Throwable, SessionPool] = {
    given Network[Task] = Network.forAsync[Task]
    given Console[Task] = Console.make[Task]

    Session
      .pooled[Task](
        host = cfg.host,
        port = cfg.port,
        user = cfg.username,
        database = cfg.database,
        password = Some(cfg.password),
        max = 4,
        parameters = Session.DefaultConnectionParameters ++
          cfg.schema.map("search_path" -> _)
      )
      .toScopedZIO
  }

  def isolatedDb(
    schema: Option[String] = None
  ): TestAspect.PerTest.AtLeastR[PostgresTemplate & SessionPool] =
    new TestAspect.PerTest.AtLeastR[PostgresTemplate & SessionPool] {
      override def perTest[R <: PostgresTemplate & SessionPool, E](
        test: ZIO[R, TestFailure[E], TestSuccess]
      )(implicit trace: Trace): ZIO[R, TestFailure[E], TestSuccess] =
        ZIO.scoped {
          for {
            tpl  <- ZIO.service[PostgresTemplate]
            cfg  <- tpl.cloneDb(schema).orDie
            pool <- makeSessionPool(cfg).orDie
            res  <- test.updateService[SessionPool](_ => pool)
          } yield res
        }
    }
}
