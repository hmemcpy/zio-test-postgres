package ziotest.postgres

import com.dimafeng.testcontainers.PostgreSQLContainer
import doobie.{Fragment, Transactor}
import doobie.implicits.*
import doobie.util.transactor.Strategy
import org.testcontainers.utility.DockerImageName
import zio.*
import zio.interop.catz.*

final case class PostgresTemplate(
  admin: TestDbConfig,
  adminXa: Transactor[Task],
  templateDb: String,
  counter: Ref[Long]
) {
  def execAdmin(sql: String): Task[Unit] =
    Fragment.const(sql).update.run.transact(adminXa).unit

  def cloneDb(schema: Option[String] = None): Task[TestDbConfig] =
    for {
      n     <- counter.updateAndGet(_ + 1)
      dbName = s"test_$n"
      _     <- execAdmin(s"CREATE DATABASE $dbName WITH TEMPLATE $templateDb")
    } yield admin.copy(database = dbName, schema = schema)
}

object PostgresTemplate {
  def live(
    migrate: TestDbConfig => Task[Unit],
    image: String = "postgres:16"
  ): ZLayer[Any, Throwable, PostgresTemplate] =
    ZLayer.scoped {
      for {
        container <- ZIO.acquireRelease(
          ZIO.attemptBlocking {
            val pg = new PostgreSQLContainer(Some(DockerImageName.parse(image)))
            pg.container.withCommand("postgres", "-c", "max_connections=500")
            pg.start()
            pg
          }
        )(pg => ZIO.attemptBlocking(pg.stop()).orDie)

        admin = TestDbConfig(
          host = container.container.getHost,
          port = container.container.getMappedPort(5432),
          database = "postgres",
          username = container.username,
          password = container.password
        )
        // CREATE DATABASE / ALTER DATABASE cannot run inside a transaction block,
        // so we use Strategy.void (autocommit) on the admin transactor.
        adminXa = Transactor.strategy.set(
          Transactor.fromDriverManager[Task](
            driver = "org.postgresql.Driver",
            url = admin.jdbcUrl,
            user = admin.username,
            password = admin.password,
            logHandler = None
          ),
          Strategy.void
        )
        counter <- Ref.make(0L)
        tpl      = PostgresTemplate(admin, adminXa, templateDb = "test_db", counter)

        _ <- tpl.execAdmin(s"CREATE DATABASE ${tpl.templateDb} TEMPLATE template0")
        _ <- migrate(admin.copy(database = tpl.templateDb))
        _ <- tpl.execAdmin(s"ALTER DATABASE ${tpl.templateDb} WITH ALLOW_CONNECTIONS false")
      } yield tpl
    }
}
