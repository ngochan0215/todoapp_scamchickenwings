package com.scamchickenwings.todoapp.server.ai

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

/**
 * Asks a model on Groq for a plan in the JSON shape of ai/plan-schema.json. Never logs the goal or the answer.
 * https://console.groq.com/docs/structured-outputs
 */
@Component
@ConditionalOnProperty("app.ai.provider", havingValue = "groq")
class GroqPlanGenerator(private val properties: AiProperties, private val json: JsonMapper) : PlanGenerator {
    init {
        require(properties.apiKey.isNotBlank()) { "AI_PROVIDER is groq, so GROQ_API_KEY must be set" }
    }

    private val log = LoggerFactory.getLogger(javaClass)
    private val prompt = ClassPathResource("ai/plan-prompt.txt").getContentAsString(Charsets.UTF_8)
    private val schema = json.readValue<Map<String, Any>>(ClassPathResource("ai/plan-schema.json").getContentAsString(Charsets.UTF_8))
    private val client = HttpClient.newBuilder().connectTimeout(properties.timeout).build()

    override fun generate(goal: PlanGoal): RawPlan {
        val answer = ask(goal)
        if (answer.statusCode() != 200) {
            when (answer.statusCode()) {
                401, 403 -> log.error("Groq refused the key (HTTP {}): check GROQ_API_KEY", answer.statusCode())
                429 -> log.warn("Groq's own limit is reached")
                else -> log.warn("Groq answered with HTTP {}", answer.statusCode())
            }
            throw PlanException(PlanError.AI_UNAVAILABLE)
        }
        val plan = try {
            read(json.readValue<GroqAnswer>(answer.body()))
        } catch (e: JacksonException) {
            // Its message could quote the answer, so only the type is logged
            log.warn("The AI's plan could not be read: {}", e.javaClass.simpleName)
            throw PlanException(PlanError.AI_UNAVAILABLE)
        }
        if (plan.refused) throw PlanException(PlanError.GOAL_REFUSED)
        return plan
    }

    /** Tries once more when Groq fails, cannot be reached or throws its own draft away. */
    private fun ask(goal: PlanGoal): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create(properties.baseUrl.trimEnd('/') + "/chat/completions"))
            .timeout(properties.timeout)
            .header("Authorization", "Bearer ${properties.apiKey}")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body(goal))))
            .build()
        val first = try {
            send(request)
        } catch (_: IOException) {
            null
        }
        if (first != null && first.statusCode() < 500 && !first.isBadDraft()) return first
        return try {
            send(request)
        } catch (e: IOException) {
            log.warn("Groq could not be reached: {}", e.javaClass.simpleName)
            throw PlanException(PlanError.AI_UNAVAILABLE, cause = e)
        }
    }

    /** The AI's draft did not fit the schema, so Groq kept it back. The next draft is usually fine. */
    private fun HttpResponse<String>.isBadDraft() = statusCode() == 400 && "json_validate_failed" in body()

    private fun send(request: HttpRequest): HttpResponse<String> = try {
        client.send(request, HttpResponse.BodyHandlers.ofString())
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw PlanException(PlanError.AI_UNAVAILABLE, cause = e)
    }

    private fun body(goal: PlanGoal): Map<String, Any> = mapOf(
        "model" to properties.model,
        "max_completion_tokens" to MAX_TOKENS,
        "reasoning_effort" to "low",
        "include_reasoning" to false,
        "messages" to listOf(
            mapOf("role" to "system", "content" to prompt),
            mapOf("role" to "user", "content" to request(goal)),
        ),
        "response_format" to mapOf(
            "type" to "json_schema",
            "json_schema" to mapOf("name" to "plan", "strict" to true, "schema" to schema),
        ),
    )

    private fun read(answer: GroqAnswer): RawPlan {
        val choice = answer.choices.firstOrNull()
        val text = choice?.message?.content
        if (choice?.finish_reason != "stop" || text.isNullOrBlank()) {
            log.warn("The AI stopped without a usable plan: {}", choice?.finish_reason)
            throw PlanException(PlanError.AI_UNAVAILABLE)
        }
        val plan = json.readValue<RawPlan>(text)
        log.info("Plan drafted: {} input and {} output tokens", answer.usage?.prompt_tokens, answer.usage?.completion_tokens)
        return plan
    }

    /** The parts of Groq's answer that are used, with Groq's own names. */
    @Suppress("PropertyName", "ConstructorParameterNaming")
    private class GroqAnswer(val choices: List<Choice> = emptyList(), val usage: Usage? = null) {
        class Choice(val message: Message? = null, val finish_reason: String? = null)
        class Message(val content: String? = null)
        class Usage(val prompt_tokens: Int? = null, val completion_tokens: Int? = null)
    }

    companion object {
        /** Room for the longest plan and the thinking before it. Groq counts it against the tokens per minute. */
        private const val MAX_TOKENS = 4_000
        private const val CALENDAR_DAYS = 28L

        /** Models count weekdays badly, so the next four weeks are written out. */
        internal fun request(goal: PlanGoal): String = buildString {
            appendLine("Today is ${goal.today} (${weekday(goal.today)}), time zone ${goal.zone.id}.")
            appendLine("Language of the app: ${goal.language}.")
            append("Calendar: ")
            appendLine((0 until CALENDAR_DAYS).joinToString(", ") { goal.today.plusDays(it).let { day -> "${weekday(day)} $day" } })
            appendLine("<goal>")
            appendLine(goal.goal.replace("<", "‹").replace(">", "›"))
            append("</goal>")
        }

        private fun weekday(date: LocalDate) = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    }
}
