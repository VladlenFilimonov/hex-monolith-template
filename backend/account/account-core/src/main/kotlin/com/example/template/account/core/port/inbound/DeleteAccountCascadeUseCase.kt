package com.example.template.account.core.port.inbound

import com.example.template.commons.result.Result

interface DeleteAccountCascadeUseCase {
    suspend fun delete(command: DeleteAccountCascadeCommand): Result<DeleteAccountCascadeResult>
}

data class DeleteAccountCascadeCommand(val accountId: String?)

data class DeleteAccountCascadeResult(val accountId: String, val productsArchived: Int)
