package com.example.template.product.`in`

import com.example.template.commons.error.ConflictError
import com.example.template.commons.error.DomainError
import com.example.template.commons.error.ForbiddenError
import com.example.template.commons.error.InternalError
import com.example.template.commons.error.NotFoundError
import com.example.template.commons.error.ValidationError
import com.example.template.commons.error.toContextErrorCode
import com.example.template.commons.result.Result
import com.example.template.product.core.port.inbound.CreateProductCommand
import com.example.template.product.core.port.inbound.CreateProductUseCase
import com.example.template.product.core.port.inbound.GetProductCommand
import com.example.template.product.core.port.inbound.GetProductUseCase
import com.example.template.product.core.port.inbound.ListProductsCommand
import com.example.template.product.core.port.inbound.ListProductsUseCase
import com.example.template.product.core.port.inbound.ProductView
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.productRoutes(createProductUseCase: CreateProductUseCase, getProductUseCase: GetProductUseCase, listProductsUseCase: ListProductsUseCase) {
    route("/products") {
        post {
            val request = call.receive<CreateProductRequest>()
            when (
                val result = createProductUseCase.create(
                    CreateProductCommand(
                        name = request.name,
                        ownerAccountId = request.ownerAccountId,
                    ),
                )
            ) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(HttpStatusCode.Created, result.value.toResponse())
            }
        }

        get {
            val limit = call.request.queryParameters["limit"]?.toIntOrNull()
            when (val result = listProductsUseCase.list(ListProductsCommand(limit = limit))) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(
                    HttpStatusCode.OK,
                    ProductsResponse(products = result.value.map { it.toResponse() }),
                )
            }
        }

        get("/{productId}") {
            when (val result = getProductUseCase.get(GetProductCommand(productId = call.parameters["productId"]))) {
                is Result.Err -> call.respondError(result.error)
                is Result.Ok -> call.respond(HttpStatusCode.OK, result.value.toResponse())
            }
        }
    }
}

private fun ProductView.toResponse(): ProductResponse = ProductResponse(
    productId = productId,
    name = name,
    ownerAccountId = ownerAccountId,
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
            errorCode = error.toContextErrorCode("PRODUCT"),
            errorMessage = error.message,
        ),
    )
}
