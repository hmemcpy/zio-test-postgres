package ziotest.postgres

import org.flywaydb.core.Flyway
import zio.*

final case class TestDbConfig(
  host: String,
  port: Int,
  database: String,
  username: String,
  password: String,
  schema: Option[String] = None
) {
  def jdbcUrl: String = {
    val base = s"jdbc:postgresql://$host:$port/$database"
    schema.fold(base)(s => s"$base?currentSchema=$s")
  }
}

object Migrations {
  def flyway(locations: String*)(cfg: TestDbConfig): Task[Unit] =
    ZIO.attemptBlocking {
      Flyway
        .configure()
        .dataSource(cfg.jdbcUrl, cfg.username, cfg.password)
        .locations(locations*)
        .load()
        .migrate()
    }.unit
}
