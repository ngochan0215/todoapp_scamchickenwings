package com.scamchickenwings.todoapp.server.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.Message
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import org.slf4j.LoggerFactory
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

/** Drafts a plan. Throws [PlanException] when there is none to give. */
fun interface PlanGenerator {
    fun generate(goal: PlanGoal): RawPlan
}

/** Asks Claude for a plan in the JSON shape of ai/plan-schema.json. Never logs the goal or the answer. */
@Component
class ClaudePlanGenerator(private val properties: AiProperties, private val json: JsonMapper) : PlanGenerator {
    private val log = LoggerFactory.getLogger(javaClass)
    private val prompt = ClassPathResource("ai/plan-prompt.txt").getContentAsString(Charsets.UTF_8)

    private val outputConfig: OutputConfig = OutputConfig.builder()
        .effort(OutputConfig.Effort.LOW)
        .format(JsonOutputFormat.builder().schema(readSchema()).build())
        .build()

    /** Made at the first plan, so the server also starts without a key. */
    private val client: AnthropicClient by lazy {
        val builder = AnthropicOkHttpClient.builder().fromEnv()
        if (properties.apiKey.isNotBlank()) builder.apiKey(properties.apiKey)
        if (properties.baseUrl.isNotBlank()) builder.baseUrl(properties.baseUrl)
        builder.timeout(properties.timeout).maxRetries(1).build()
    }

    override fun generate(goal: PlanGoal): RawPlan {
        val answer = try {
            client.messages().create(
                MessageCreateParams.builder()
                    .model(properties.model)
                    .maxTokens(MAX_TOKENS)
                    .system(prompt)
                    .outputConfig(outputConfig)
                    .addUserMessage(request(goal))
                    .build(),
            )
        } catch (e: AnthropicServiceException) {
            // Without a key the SDK still asks, and gets this answer
            if (e.statusCode() == 401) log.error("The AI service refused the key: check ANTHROPIC_API_KEY")
            else log.warn("The AI service answered with HTTP {}", e.statusCode())
            throw PlanException(PlanError.AI_UNAVAILABLE, cause = e)
        } catch (e: AnthropicException) {
            log.warn("The AI service could not be reached: {}", e.javaClass.simpleName)
            throw PlanException(PlanError.AI_UNAVAILABLE, cause = e)
        }
        log.info("Plan drafted: {} input and {} output tokens", answer.usage().inputTokens(), answer.usage().outputTokens())
        return read(answer)
    }

    private fun read(answer: Message): RawPlan {
        val stop = answer.stopReason().orElse(null)
        if (stop == StopReason.REFUSAL) throw PlanException(PlanError.GOAL_REFUSED)
        val text = answer.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull()
        if (stop != StopReason.END_TURN || text == null) {
            log.warn("The AI stopped without a usable plan: {}", stop)
            throw PlanException(PlanError.AI_UNAVAILABLE)
        }
        return try {
            json.readValue<RawPlan>(text)
        } catch (e: JacksonException) {
            // Its message could quote the answer, so only the type is logged
            log.warn("The AI's plan could not be read: {}", e.javaClass.simpleName)
            throw PlanException(PlanError.AI_UNAVAILABLE)
        }
    }

    private fun readSchema(): JsonOutputFormat.Schema {
        val schema = json.readValue<Map<String, Any>>(ClassPathResource("ai/plan-schema.json").getContentAsString(Charsets.UTF_8))
        return JsonOutputFormat.Schema.builder()
            .putAllAdditionalProperties(schema.mapValues { JsonValue.from(it.value) })
            .build()
    }

    companion object {
        /** Room for the longest plan and the thinking before it. */
        private const val MAX_TOKENS = 8_000L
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
