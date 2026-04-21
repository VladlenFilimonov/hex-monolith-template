package com.example.template.application

import com.example.template.account.core.port.outbound.AccountNotificationPort
import com.example.template.account.core.service.generator.UuidAccountIdGenerator
import com.example.template.account.`in`.accountRoutes
import com.example.template.account.out.webhook.HttpWebhookAccountNotificationAdapter
import com.example.template.application.config.optionalString
import com.example.template.application.config.requiredInt
import com.example.template.application.config.requiredString
import com.example.template.application.db.Database
import com.example.template.application.db.JooqTransactionRunner
import com.example.template.application.notification.InMemoryAccountNotificationAdapter
import com.example.template.application.wiring.buildAccountModule
import com.example.template.application.wiring.buildProductModule
import com.example.template.application.wiring.gateway.ProductAccountGateway
import com.example.template.application.wiring.transactional.TransactionalDeleteAccountWithProductsUseCase
import com.example.template.application.wiring.transactional.TransactionalSignUpWithInitialProductUseCase
import com.example.template.commons.clock.Clock
import com.example.template.product.core.service.generator.UuidProductIdGenerator
import com.example.template.product.`in`.productRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.install
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.yaml.YamlConfig
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing

fun main() {
    val config = requireNotNull(YamlConfig("application.yml")) {
        "Missing application.yml on classpath"
    }
    val host = config.requiredString("ktor.deployment.host")
    val port = config.requiredInt("ktor.deployment.port")
    embeddedServer(Netty, host = host, port = port) {
        module(config)
    }.start(wait = true)
}

fun Application.module(config: ApplicationConfig) {
    install(ContentNegotiation) {
        json()
    }

    val dataSource = Database.createDataSource(config)
    Database.migrate(dataSource)
    val dsl = Database.createDsl(dataSource)
    val transactionRunner = JooqTransactionRunner(dsl)
    val clock: Clock = SystemClock()

    monitor.subscribe(ApplicationStopping) {
        dataSource.close()
    }

    val accountIdGenerator = UuidAccountIdGenerator()
    val productIdGenerator = UuidProductIdGenerator()

    val deleteAccountWithProductsPort = TransactionalDeleteAccountWithProductsUseCase(
        transactionRunner = transactionRunner,
    )
    // AccountNotificationPort has two adapters: HTTP webhook (production) and in-memory (local).
    // Selection is a composition-root concern; core does not know which one is active.
    val accountNotificationPort: AccountNotificationPort =
        config.optionalString("app.notification.accountDeletedWebhookUrl")?.let { webhookUrl ->
            HttpWebhookAccountNotificationAdapter(webhookUrl = webhookUrl, clock = clock)
        } ?: InMemoryAccountNotificationAdapter(clock = clock)

    val account = buildAccountModule(
        dsl = dsl,
        transactionRunner = transactionRunner,
        clock = clock,
        accountIdGenerator = accountIdGenerator,
        deleteAccountWithProductsPort = deleteAccountWithProductsPort,
        accountNotificationPort = accountNotificationPort,
    )
    val productAccountGateway = ProductAccountGateway(
        getAccountUseCase = account.getAccountUseCase,
    )
    val product = buildProductModule(
        dsl = dsl,
        transactionRunner = transactionRunner,
        clock = clock,
        productIdGenerator = productIdGenerator,
        accountLookupPort = productAccountGateway,
    )
    val signUpUseCase = TransactionalSignUpWithInitialProductUseCase(
        transactionRunner = transactionRunner,
        accountIdGenerator = accountIdGenerator,
        productIdGenerator = productIdGenerator,
        clock = clock,
    )

    installRequestErrorHandling()

    routing {
        healthRoutes()

        accountRoutes(
            createAccountUseCase = account.createAccountUseCase,
            getAccountUseCase = account.getAccountUseCase,
            listAccountsUseCase = account.listAccountsUseCase,
            deleteAccountCascadeUseCase = account.deleteAccountCascadeUseCase,
        )

        productRoutes(
            createProductUseCase = product.createProductUseCase,
            getProductUseCase = product.getProductUseCase,
            listProductsUseCase = product.listProductsUseCase,
        )

        signUpRoutes(signUpUseCase)
    }
}
