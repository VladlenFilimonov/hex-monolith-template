package com.example.template.application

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
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

@Serializable
data class SignUpRequest(val displayName: String? = null, val productName: String? = null)

@Serializable
data class SignUpResponse(val accountId: String, val productId: String)

@Serializable
private data class SignUpErrorResponse(val errorCode: String, val errorMessage: String)

fun Route.signUpRoutes(signUpUseCase: SignUpWithInitialProductUseCase) {
    post("/signup") {
        val request = call.receive<SignUpRequest>()
        when (
            val result = signUpUseCase.signUp(
                SignUpCommand(
                    displayName = request.displayName,
                    productName = request.productName,
                ),
            )
        ) {
            is Result.Err -> call.respondError(result.error)
            is Result.Ok -> call.respond(
                HttpStatusCode.Created,
                SignUpResponse(
                    accountId = result.value.accountId,
                    productId = result.value.productId,
                ),
            )
        }
    }
}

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
        SignUpErrorResponse(
            errorCode = error.toContextErrorCode("SIGNUP"),
            errorMessage = error.message,
        ),
    )
}
