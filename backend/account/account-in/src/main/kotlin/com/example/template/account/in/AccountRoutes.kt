package com.example.template.account.`in`

import com.example.template.account.core.port.inbound.AccountView
import com.example.template.account.core.port.inbound.CreateAccountCommand
import com.example.template.account.core.port.inbound.CreateAccountUseCase
import com.example.template.account.core.port.inbound.DeleteAccountCascadeCommand
import com.example.template.account.core.port.inbound.DeleteAccountCascadeUseCase
import com.example.template.account.core.port.inbound.GetAccountCommand
import com.example.template.account.core.port.inbound.GetAccountUseCase
import com.example.template.account.core.port.inbound.ListAccountsCommand
import com.example.template.account.core.port.inbound.ListAccountsUseCase
import com.example.template.commons.error.ConflictError
import com.example.template.commons.error.DomainError
import com.example.template.commons.error.ForbiddenError
import com.example.template.commons.error.InternalError
import com.example.template.commons.error.NotFoundError
import com.example.template.commons.error.ValidationError
import com.example.template.commons.error.toContextErrorCode
import com.example.template.commons.result.Result
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.accountRoutes(
    createAccountUseCase: CreateAccountUseCase,
    getAccountUseCase: GetAccountUseCase,
    listAccountsUseCase: ListAccountsUseCase,
    deleteAccountCascadeUseCase: DeleteAccountCascadeUseCase,
) {
    route("/accounts") {
        post {
            val request = call.receive<CreateAccountRequest>()
            when (val result = createAccountUseCase.create(CreateAccountCommand(displayName = request.displayName))) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(HttpStatusCode.Created, result.value.toResponse())
            }
        }

        get {
            val limit = call.request.queryParameters["limit"]?.toIntOrNull()
            when (val result = listAccountsUseCase.list(ListAccountsCommand(limit = limit))) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(
                    HttpStatusCode.OK,
                    AccountsResponse(accounts = result.value.map { it.toResponse() }),
                )
            }
        }

        get("/{accountId}") {
            when (val result = getAccountUseCase.get(GetAccountCommand(accountId = call.parameters["accountId"]))) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(HttpStatusCode.OK, result.value.toResponse())
            }
        }

        delete("/{accountId}") {
            when (
                val result = deleteAccountCascadeUseCase.delete(
                    DeleteAccountCascadeCommand(accountId = call.parameters["accountId"]),
                )
            ) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(
                    HttpStatusCode.OK,
                    DeleteAccountCascadeResponse(
                        accountId = result.value.accountId,
                        productsArchived = result.value.productsArchived,
                    ),
                )
            }
        }
    }
}

private fun AccountView.toResponse(): AccountResponse = AccountResponse(
    accountId = accountId,
    displayName = displayName,
    createdAt = createdAt.toString(),
)

private suspend fun ApplicationCall.respondError(error: DomainError) {
    val status = when (error) {
        is ValidationError -> HttpStatusCode.BadRequest
        is NotFoundError -> HttpStatusCode.NotFound
        is ConflictError -> HttpStatusCode.Conflict
        is ForbiddenError -> HttpStatusCode.Forbidden
        is InternalError -> HttpStatusCode.InternalServerError
    }
    respond(
        status,
        ErrorResponse(
            errorCode = error.toContextErrorCode("ACCOUNT"),
            errorMessage = error.message,
        ),
    )
}
