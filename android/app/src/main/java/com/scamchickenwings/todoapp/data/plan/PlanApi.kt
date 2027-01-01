package com.scamchickenwings.todoapp.data.plan

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import com.scamchickenwings.todoapp.BuildConfig
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.domain.model.Plan
import com.scamchickenwings.todoapp.domain.model.PlanException
import com.scamchickenwings.todoapp.domain.model.PlanProblem
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** H05: our server, which asks the AI. The AI's key is only there, never in the app. */
interface PlanApi {
    /** Throws [PlanException] when there is no draft. */
    suspend fun draft(goal: String, today: LocalDate, zone: ZoneId, language: String, deviceId: String): Plan
}

class HttpPlanApi internal constructor(
    /** Replaced in tests, which have their own server. */
    private val open: () -> HttpURLConnection,
    private val online: () -> Boolean,
) : PlanApi {
    @Inject constructor(@ApplicationContext context: Context) : this(
        open = { URL("${BuildConfig.PLANNER_URL}/ai/plans").openConnection() as HttpURLConnection },
        online = { context.getSystemService<ConnectivityManager>()?.activeNetwork != null },
    )

    override suspend fun draft(goal: String, today: LocalDate, zone: ZoneId, language: String, deviceId: String): Plan {
        val body = JSON.encodeToString(PlanRequest.serializer(), PlanRequest(goal, today.toString(), zone.id, language))
        return try {
            val (status, answer) = post(body, deviceId)
            if (status == HttpURLConnection.HTTP_OK) JSON.decodeFromString(PlanAnswer.serializer(), answer).toPlan()
            else throw problem(answer)
        } catch (e: IOException) {
            throw PlanException(if (online()) PlanProblem.UNAVAILABLE else PlanProblem.OFFLINE, cause = e)
        } catch (e: IllegalArgumentException) { // SerializationException is one
            throw PlanException(PlanProblem.UNAVAILABLE, cause = e)
        } catch (e: DateTimeException) {
            throw PlanException(PlanProblem.UNAVAILABLE, cause = e)
        }
    }

    private suspend fun post(body: String, deviceId: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val connection = open()
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-Device-Id", deviceId)
            connection.outputStream.use { it.write(body.toByteArray()) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            status to stream?.use { it.readBytes().decodeToString() }.orEmpty()
        } finally {
            connection.disconnect()
        }
    }

    private fun problem(answer: String): PlanException {
        // Something between the app and the server may answer with a page of its own
        val error = runCatching { JSON.decodeFromString(ErrorAnswer.serializer(), answer) }.getOrNull()
        val problem = when (error?.code) {
            "daily_limit" -> PlanProblem.DAILY_LIMIT
            "goal_too_vague" -> PlanProblem.GOAL_TOO_VAGUE
            "goal_refused" -> PlanProblem.GOAL_REFUSED
            else -> PlanProblem.UNAVAILABLE
        }
        return PlanException(problem, error?.question)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        /** The server gives the AI a minute, and may ask it twice. */
        const val READ_TIMEOUT_MS = 130_000
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private class PlanRequest(val goal: String, val today: String, val timeZone: String, val language: String)

@Serializable
private class ErrorAnswer(val code: String, val question: String? = null)

@Serializable
private class PlanAnswer(
    val category: CategoryAnswer? = null,
    val assumptions: List<String> = emptyList(),
    val todos: List<TodoAnswer> = emptyList(),
    val habits: List<HabitAnswer> = emptyList(),
) {
    fun toPlan() = Plan(
        categoryName = category?.name.orEmpty(),
        categoryIcon = category?.icon ?: "star",
        assumptions = assumptions,
        todos = todos.map {
            PlannedTodo(
                title = it.title,
                description = it.description.orEmpty(),
                dueDate = it.dueDate?.let(LocalDate::parse),
                dueTime = it.dueTime?.let(LocalTime::parse),
                priority = TodoPriority.valueOf(it.priority.uppercase()),
            )
        },
        habits = habits.mapIndexed { index, it ->
            PlannedHabit(
                name = it.name,
                description = it.description.orEmpty(),
                icon = it.icon,
                color = HABIT_COLORS[index % HABIT_COLORS.size],
                daysMask = DaysMask.of(it.weekdays.map(DayOfWeek::of)),
                targetCount = it.timesPerDay,
            )
        },
    )
}

@Serializable
private class CategoryAnswer(val name: String, val icon: String)

@Serializable
private class TodoAnswer(
    val title: String,
    val description: String? = null,
    val dueDate: String? = null,
    val dueTime: String? = null,
    val priority: String = "medium",
)

@Serializable
private class HabitAnswer(
    val name: String,
    val description: String? = null,
    val icon: String,
    val weekdays: List<Int>,
    val timesPerDay: Int = 1,
)

/** Sticker colours (ui/theme StickerColor), so the habits of one plan can be told apart. */
private val HABIT_COLORS = listOf("#2EC4B6", "#FF8A3D", "#4DA8FF", "#C86BFA", "#FF5C93")
