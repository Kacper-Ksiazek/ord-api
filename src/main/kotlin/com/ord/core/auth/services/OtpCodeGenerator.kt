package com.ord.core.auth.services

fun interface OtpCodeGenerator {
    fun generate(email: String): String
}
