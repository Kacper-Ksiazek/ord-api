package com.ord.core.word.api.crud.requests.enums

import com.ord.shared.annotations.ExportToOpenAPI

@ExportToOpenAPI
enum class GetAllWordsSortOptions {
    CREATED_AT,
    SOURCE_WORD,
    NEXT_REVIEW_AT,
}
