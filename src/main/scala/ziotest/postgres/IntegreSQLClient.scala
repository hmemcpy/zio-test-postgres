package ziotest.postgres

import zio.*
import zio.http.*
import zio.json.*
import zio.stream.ZStream

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path}
import java.security.MessageDigest

final case class InitTemplateRequest(hash: String)
final case class TemplateDatabase(templateHash: String, config: TestDbConfig)
final case class TemplateResponse(database: TemplateDatabase)
final case class TestDbResponse(id: Int, database: TemplateDatabase)

object IntegreCodecs {
  given JsonEncoder[InitTemplateRequest] = DeriveJsonEncoder.gen
  given JsonDecoder[TestDbConfig]        = DeriveJsonDecoder.gen
  given JsonDecoder[TemplateDatabase]    = DeriveJsonDecoder.gen
  given JsonDecoder[TemplateResponse]    = DeriveJsonDecoder.gen
  given JsonDecoder[TestDbResponse]      = DeriveJsonDecoder.gen
}
import IntegreCodecs.given

final class IntegreSQLClient(baseUrl: URL, client: Client) {
  private def request(req: Request): Task[Response] =
    ZIO.scoped(client.batched(req))

  private def decodeJson[A: JsonDecoder](resp: Response): Task[A] =
    resp.body.asString.flatMap { body =>
      ZIO.fromEither(body.fromJson[A]).mapError(msg => new RuntimeException(s"JSON decode failed: $msg ($body)"))
    }

  def initializeTemplate(hash: String)(migrate: TestDbConfig => Task[Unit]): Task[Unit] = {
    val req = Request
      .post(baseUrl / "api" / "v1" / "templates", Body.fromString(InitTemplateRequest(hash).toJson))
      .addHeader(Header.ContentType(MediaType.application.json))

    request(req).flatMap { resp =>
      resp.status match {
        case Status.Ok =>
          for {
            parsed <- decodeJson[TemplateResponse](resp)
            _      <- migrate(parsed.database.config).onError(_ => discardTemplate(hash).ignore)
            _      <- finalizeTemplate(hash)
          } yield ()
        case Status.Locked =>
          ZIO.unit // already initialized (or initializing) in another process
        case other =>
          resp.body.asString.flatMap(body =>
            ZIO.fail(new RuntimeException(s"IntegreSQL initializeTemplate failed ($other): $body"))
          )
      }
    }
  }

  private def finalizeTemplate(hash: String): Task[Unit] =
    request(Request.put(baseUrl / "api" / "v1" / "templates" / hash, Body.empty)).unit

  private def discardTemplate(hash: String): Task[Unit] =
    request(Request.delete(baseUrl / "api" / "v1" / "templates" / hash)).unit

  def getTestDatabase(hash: String): Task[TestDbResponse] =
    request(Request.get(baseUrl / "api" / "v1" / "templates" / hash / "tests")).flatMap { resp =>
      if (resp.status == Status.Ok) decodeJson[TestDbResponse](resp)
      else
        resp.body.asString.flatMap(body =>
          ZIO.fail(new RuntimeException(s"IntegreSQL getTestDatabase failed (${resp.status}): $body"))
        )
    }

  def returnTestDatabase(hash: String, id: Int): Task[Unit] =
    request(Request.delete(baseUrl / "api" / "v1" / "templates" / hash / id.toString)).unit
}

final case class IntegreTemplate(
  hash: String,
  client: IntegreSQLClient,
  rewriteConfig: TestDbConfig => TestDbConfig = identity
) {
  def checkoutDb(schema: Option[String] = None): ZIO[Scope, Throwable, TestDbConfig] =
    ZIO
      .acquireRelease(client.getTestDatabase(hash))(res =>
        client.returnTestDatabase(hash, res.id).ignore
      )
      .map(res => rewriteConfig(res.database.config).copy(schema = schema))
}

object IntegreTemplate {
  def hashDirectory(dir: Path): Task[String] =
    for {
      md <- ZIO.attempt(MessageDigest.getInstance("MD5"))
      _  <- ZStream
              .fromJavaStreamScoped(ZIO.fromAutoCloseable(ZIO.attemptBlocking(Files.walk(dir))))
              .filterZIO(p => ZIO.attemptBlocking(Files.isRegularFile(p)))
              .runCollect
              .flatMap { paths =>
                ZIO.foreachDiscard(paths.sorted) { p =>
                  for {
                    _ <- ZIO.succeed(md.update(dir.relativize(p).toString.getBytes(StandardCharsets.UTF_8)))
                    _ <- ZStream.fromPath(p).runForeachChunk(chunk => ZIO.succeed(md.update(chunk.toArray)))
                  } yield ()
                }
              }
      hex <- ZIO.succeed(md.digest().map("%02x".format(_)).mkString)
    } yield hex

  def live(
    baseUrl: String,
    migrationDir: Path,
    migrate: TestDbConfig => Task[Unit],
    rewriteConfig: TestDbConfig => TestDbConfig = identity
  ): ZLayer[Client, Throwable, IntegreTemplate] =
    ZLayer.fromZIO {
      for {
        url    <- ZIO.fromEither(URL.decode(baseUrl))
        http   <- ZIO.service[Client]
        client  = new IntegreSQLClient(url, http)
        hash   <- hashDirectory(migrationDir)
        _      <- client.initializeTemplate(hash)(cfg => migrate(rewriteConfig(cfg)))
      } yield IntegreTemplate(hash, client, rewriteConfig)
    }
}
