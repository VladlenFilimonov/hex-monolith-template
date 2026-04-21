package com.example.template.account.core.domain.model

import com.example.template.account.core.domain.value.AccountDisplayName
import com.example.template.commons.value.AccountId
import java.time.Instant

data class Account(val accountId: AccountId, val displayName: AccountDisplayName, val createdAt: Instant)
