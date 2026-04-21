package com.example.template.application.db

import com.example.template.application.config.requiredString
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.ApplicationConfig
import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import javax.sql.DataSource

object Database {
    fun createDataSource(config: ApplicationConfig): HikariDataSource {
        val dbJdbcUrl = config.requiredString("app.db.jdbcUrl")
        val dbUser = config.requiredString("app.db.user")
        val dbPassword = config.requiredString("app.db.password")

        val hikari = HikariConfig().apply {
            jdbcUrl = dbJdbcUrl
            username = dbUser
            password = dbPassword
            maximumPoolSize = 10
            isAutoCommit = true
        }
        return HikariDataSource(hikari)
    }

    fun migrate(dataSource: DataSource) {
        Flyway.configure()
            .dataSource(dataSource)
            .outOfOrder(true)
            .locations(
                "classpath:db/migration/account",
                "classpath:db/migration/product",
            )
            .load()
            .migrate()
    }

    fun createDsl(dataSource: DataSource): DSLContext = DSL.using(dataSource, SQLDialect.POSTGRES)
}
