package com.example.template.application

import com.example.template.commons.error.ErrorCodes
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("RequestErrorHandling")

fun Application.installRequestErrorHandling() {
    install(StatusPages) {
        exception<ContentTransformationException> { call, cause ->
            logger.warn("Invalid request payload", cause)
            respondInvalidPayload(call)
        }
        exception<BadRequestException> { call, cause ->
            logger.warn("Bad request", cause)
            respondInvalidPayload(call)
        }
        exception<Throwable> { call, cause ->
            if (cause is CancellationException) {
                throw cause
            }
            logger.error("Unhandled error", cause)
            respondError(
                call = call,
                status = HttpStatusCode.InternalServerError,
                code = ErrorCodes.APPLICATION_INTERNAL_SERVER_ERROR,
                message = "Internal server error",
            )
        }
    }
}

private suspend fun respondInvalidPayload(call: ApplicationCall) = respondError(
    call = call,
    status = HttpStatusCode.BadRequest,
    code = ErrorCodes.APPLICATION_INVALID_REQUEST_PAYLOAD,
    message = "Invalid request payload",
)

private suspend fun respondError(call: ApplicationCall, status: HttpStatusCode, code: String, message: String) {
    call.respond(
        status,
        ErrorResponse(
            errorCode = code,
            errorMessage = message,
        ),
    )
}

@Serializable
private data class ErrorResponse(val errorCode: String, val errorMessage: String)
