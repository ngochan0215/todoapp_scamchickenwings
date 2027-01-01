package com.scamchickenwings.todoapp.server.ai

import java.time.Duration
import java.time.ZoneId
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app.ai")
data class AiProperties(
    /** "mock" or "groq". */
    val provider: String = "mock",
    val model: String,
    val apiKey: String = "",
    val baseUrl: String,
    val timeout: Duration,
    val dailyLimitPerCaller: Int,
    val dailyLimitTotal: Int,
    val zone: ZoneId,
)
