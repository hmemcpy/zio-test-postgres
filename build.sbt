name         := "zio-test-postgres"
organization := "com.hmemcpy"
version      := "0.1.0-SNAPSHOT"
scalaVersion := "3.3.4"

licenses += ("Apache-2.0", url("https://www.apache.org/licenses/LICENSE-2.0"))

val zioVersion            = "2.1.16"
val zioHttpVersion        = "3.1.0"
val doobieVersion         = "1.0.0-RC8"
val flywayVersion         = "11.3.4"
val testcontainersVersion = "0.41.8"
val tcJavaVersion         = "1.21.4"

libraryDependencies ++= Seq(
  "dev.zio"           %% "zio"                            % zioVersion,
  "dev.zio"           %% "zio-streams"                    % zioVersion,
  "dev.zio"           %% "zio-http"                       % zioHttpVersion,
  "dev.zio"           %% "zio-json"                       % "0.7.36",
  ("dev.zio"          %% "zio-jdbc"                       % "0.1.2").exclude("dev.zio", "zio-schema_3"),
  "dev.zio"           %% "zio-interop-cats"               % "23.1.0.3",
  "dev.zio"           %% "zio-test"                       % zioVersion,
  "dev.zio"           %% "zio-test-sbt"                   % zioVersion % Test,
  "org.tpolecat"      %% "doobie-core"                    % doobieVersion,
  "org.tpolecat"      %% "doobie-hikari"                  % doobieVersion,
  "org.tpolecat"      %% "doobie-postgres"                % doobieVersion,
  "org.tpolecat"      %% "skunk-core"                     % "0.6.5",
  "org.flywaydb"       % "flyway-core"                    % flywayVersion,
  "org.flywaydb"       % "flyway-database-postgresql"     % flywayVersion,
  "org.postgresql"     % "postgresql"                     % "42.7.5",
  "com.dimafeng"      %% "testcontainers-scala-postgresql" % testcontainersVersion,
  "org.testcontainers" % "testcontainers"                 % tcJavaVersion,
  "org.testcontainers" % "postgresql"                     % tcJavaVersion,
  "ch.qos.logback"     % "logback-classic"                % "1.5.17" % Test
)

testFrameworks += new TestFramework("zio.test.sbt.ZTestFramework")
