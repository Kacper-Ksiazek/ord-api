package com.ord.config.properties

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration
@ConfigurationProperties(prefix = "openai")
class OpenAIProperties(
    var apiKey: String = "",
    var apiUrl: String = "",
    var maxTokens: Int = 0,
    var temperature: Float = 0.7f,

    var maximumNumberOfOpenAIAPIRequestAttempts: Int = 5,

    // Timeout configurations
    var connectTimeoutSeconds: Int = 10,
    var readTimeoutSeconds: Int = 45,
    var writeTimeoutSeconds: Int = 10,

    // Retry configurations
    var retryMaxAttempts: Int = 3,
    var retryBackoffSeconds: Long = 2,
    var retryMaxBackoffSeconds: Long = 30,

    // Collect streamed responses before emitting them. Off in every runtime profile;
    // switched on by the integration tests, which block on the stream.
    var bufferStreamedResponses: Boolean = false,
) {
    val authenticationHeaderValue: String
        get() = "Bearer $apiKey"
}
