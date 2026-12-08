package ziotest.postgres

import doobie.Transactor
import zio.*
import zio.interop.catz.*
import zio.test.*

object PostgresSpec {
  // Placeholder slot replaced per test by `isolatedDb` (opens zero connections)
  val placeholderTransactor: ULayer[Transactor[Task]] =
    ZLayer.succeed(
      Transactor.fromDriverManager[Task](
        driver = "org.postgresql.Driver",
        url = "jdbc:postgresql://localhost:5432/unused",
        logHandler = None
      )
    )
}
