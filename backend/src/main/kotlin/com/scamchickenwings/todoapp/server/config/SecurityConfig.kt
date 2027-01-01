package com.scamchickenwings.todoapp.server.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

/** Closed unless listed here. No sessions or cookies, so there is nothing for CSRF to use. */
@Configuration
class SecurityConfig {
    @Bean
    fun api(http: HttpSecurity): SecurityFilterChain = http
        .csrf { it.disable() }
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .authorizeHttpRequests {
            it.requestMatchers("/actuator/health").permitAll()
            // Open until there are accounts; AiUsage limits it per phone and for the whole server
            it.requestMatchers(HttpMethod.POST, "/ai/plans").permitAll()
            it.anyRequest().denyAll()
        }
        .build()
}
