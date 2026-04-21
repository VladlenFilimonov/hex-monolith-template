package com.example.template.account.persistence

import org.jooq.Field
import org.jooq.Table
import org.jooq.impl.DSL.field
import org.jooq.impl.DSL.name
import org.jooq.impl.DSL.table
import java.time.OffsetDateTime

internal val ACCOUNTS: Table<*> = table(name("account"))
internal val ACCOUNT_ID: Field<String> = field(name("account_id"), String::class.java)
internal val ACCOUNT_DISPLAY_NAME: Field<String> = field(name("display_name"), String::class.java)
internal val ACCOUNT_CREATED_AT: Field<OffsetDateTime> = field(name("created_at"), OffsetDateTime::class.java)
