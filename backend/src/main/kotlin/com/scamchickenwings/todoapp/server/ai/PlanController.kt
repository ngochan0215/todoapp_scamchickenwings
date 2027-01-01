package com.scamchickenwings.todoapp.server.ai

import com.fasterxml.jackson.annotation.JsonInclude
import java.time.DateTimeException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController

/** Everything can be missing here, so a bad request gets the app's own error code. */
data class PlanRequest(
    val goal: String? = null,
    val today: String? = null,
    val timeZone: String? = null,
    val language: String? = null,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class PlanErrorBody(val code: String, val question: String? = null)

@RestController
class PlanController(private val service: PlanService) {

    @PostMapping("/ai/plans")
    fun plan(@RequestHeader("X-Device-Id", required = false) deviceId: String?, @RequestBody request: PlanRequest): PlanDraft =
        service.draft(callerOf(deviceId), request.toGoal())

    /**
     * Who the daily limit counts for. There are no accounts yet, so it is the phone. With sign-in, this
     * becomes "user:<id>" from the access token, and SecurityConfig asks for one; nothing else changes.
     */
    private fun callerOf(deviceId: String?): String = "device:" + read { UUID.fromString(deviceId.orEmpty()) }

    private fun PlanRequest.toGoal(): PlanGoal {
        val text = goal?.trim().orEmpty()
        if (text.isEmpty() || text.length > MAX_GOAL_LENGTH) throw PlanException(PlanError.INVALID_REQUEST)
        val language = language.orEmpty()
        if (!LANGUAGE.matches(language)) throw PlanException(PlanError.INVALID_REQUEST)
        return PlanGoal(text, read { LocalDate.parse(today.orEmpty()) }, read { ZoneId.of(timeZone.orEmpty()) }, language)
    }

    private fun <T> read(block: () -> T): T = try {
        block()
    } catch (e: DateTimeException) {
        throw PlanException(PlanError.INVALID_REQUEST, cause = e)
    } catch (e: IllegalArgumentException) {
        throw PlanException(PlanError.INVALID_REQUEST, cause = e)
    }

    @ExceptionHandler
    fun failed(e: PlanException): ResponseEntity<PlanErrorBody> =
        ResponseEntity.status(e.error.status).body(PlanErrorBody(e.error.code, e.question))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(): ResponseEntity<PlanErrorBody> = failed(PlanException(PlanError.INVALID_REQUEST))

    private companion object {
        const val MAX_GOAL_LENGTH = 500
        val LANGUAGE = Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*")
    }
}
