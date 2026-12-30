package com.ord.testconfig

import com.ord.core.auth.services.OtpCodeGenerator
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

/** Makes OTP codes predictable for every integration test. */
@TestConfiguration
class FixedOtpCodeTestConfiguration {

    @Bean
    @Primary
    fun fixedOtpCodeGenerator(): OtpCodeGenerator = OtpCodeGenerator { FIXED_OTP_CODE }

    companion object {
        const val FIXED_OTP_CODE = "000000"
    }
}
