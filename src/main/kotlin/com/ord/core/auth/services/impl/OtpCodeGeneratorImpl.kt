package com.ord.core.auth.services.impl

import com.ord.config.properties.OtpProperties
import com.ord.core.auth.services.OtpCodeGenerator
import org.springframework.stereotype.Component
import kotlin.random.Random

@Component
class OtpCodeGeneratorImpl(
    private val otpProperties: OtpProperties,
) : OtpCodeGenerator {

    override fun generate(email: String): String = when {
        // Whitelisted emails use the configured code to skip email sending during development
        otpProperties.isEmailWhitelisted(email) && otpProperties.codeForWhitelisted.isNotBlank() -> {
            otpProperties.codeForWhitelisted
        }

        // Everyone else gets a random 6-digit code (including codes with leading zeros)
        else -> Random
            .nextInt(0, 1000000)
            .toString()
            .padStart(6, '0')
    }
}
