package ziotest.postgres.example

import doobie.*
import doobie.implicits.*

final case class Customer(id: Long, email: String)

object CustomerRepo {
  def create(email: String): ConnectionIO[Long] =
    sql"INSERT INTO customers (email) VALUES ($email)".update
      .withUniqueGeneratedKeys[Long]("id")

  def find(id: Long): ConnectionIO[Option[Customer]] =
    sql"SELECT id, email FROM customers WHERE id = $id"
      .query[Customer]
      .option
}
