package com.example.template.product.persistence

import org.jooq.Field
import org.jooq.Table
import org.jooq.impl.DSL.field
import org.jooq.impl.DSL.name
import org.jooq.impl.DSL.table
import java.time.OffsetDateTime

internal val PRODUCTS: Table<*> = table(name("product"))
internal val PRODUCT_ID: Field<String> = field(name("product_id"), String::class.java)
internal val PRODUCT_NAME: Field<String> = field(name("name"), String::class.java)
internal val PRODUCT_OWNER_ACCOUNT_ID: Field<String> = field(name("owner_account_id"), String::class.java)
internal val PRODUCT_CREATED_AT: Field<OffsetDateTime> = field(name("created_at"), OffsetDateTime::class.java)
