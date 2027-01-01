package com.scamchickenwings.todoapp.data.plan

import com.scamchickenwings.todoapp.domain.model.PlanException
import com.scamchickenwings.todoapp.domain.model.PlanProblem
import com.scamchickenwings.todoapp.domain.model.PlannedHabit
import com.scamchickenwings.todoapp.domain.model.PlannedTodo
import com.scamchickenwings.todoapp.domain.model.TodoPriority
import com.sun.net.httpserver.HttpServer
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The request our server gets (backend/, PlanController), and its answers as the app reads them. */
class HttpPlanApiTest {
    private var status = 200
    private var answer = """
        {"category":{"name":"Đi Phú Quốc","icon":"star"},"assumptions":["Bạn đi 3 ngày."],
        "todos":[{"title":"Đặt vé","description":null,"dueDate":"2026-12-15","dueTime":"09:00","priority":"high"},
        {"title":"Mua kem chống nắng","description":"Loại chịu nước","dueDate":null,"dueTime":null,"priority":"medium"}],
        "habits":[{"name":"Tập bơi","description":null,"icon":"droplets","weekdays":[1,3,7],"timesPerDay":1}],"new":1}
    """.trimIndent()
    private var online = true
    private val requests = mutableListOf<Triple<String, String?, String>>()

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/ai/plans") { call ->
            requests += Triple(call.requestMethod, call.requestHeaders.getFirst("X-Device-Id"), call.requestBody.readBytes().decodeToString())
            val body = answer.toByteArray()
            call.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
            call.responseBody.use { it.write(body) }
        }
        start()
    }
    private val api = HttpPlanApi(
        open = { URL("http://127.0.0.1:${server.address.port}/ai/plans").openConnection(Proxy.NO_PROXY) as HttpURLConnection },
        online = { online },
    )

    @After fun stop() = server.stop(0)

    private fun ask() = runBlocking { api.draft("Đi \"Phú Quốc\"", LocalDate.of(2026, 12, 14), ZoneId.of("Asia/Ho_Chi_Minh"), "vi-VN", "phone") }

    private fun failure() = runCatching { ask() }.exceptionOrNull() as PlanException

    @Test fun `a goal is sent and the draft is read`() {
        val plan = ask()
        assertEquals(
            Triple("POST", "phone", """{"goal":"Đi \"Phú Quốc\"","today":"2026-12-14","timeZone":"Asia/Ho_Chi_Minh","language":"vi-VN"}"""),
            requests.single(),
        )
        assertEquals("Đi Phú Quốc", plan.categoryName)
        assertEquals(listOf("Bạn đi 3 ngày."), plan.assumptions)
        assertEquals(
            listOf(
                PlannedTodo("Đặt vé", "", LocalDate.of(2026, 12, 15), LocalTime.of(9, 0), TodoPriority.HIGH),
                PlannedTodo("Mua kem chống nắng", "Loại chịu nước"),
            ),
            plan.todos,
        )
        assertEquals(PlannedHabit("Tập bơi", "", "droplets", "#2EC4B6", daysMask = 0b1000101), plan.habits.single())
        assertEquals(3, plan.keptCount)
    }

    @Test fun `only habits come without a category`() {
        answer = """{"category":null,"assumptions":[],"todos":[],"habits":[]}"""
        assertEquals("", ask().categoryName)
    }

    @Test fun `each refusal of the server has its own problem`() {
        status = 429
        answer = """{"code":"daily_limit"}"""
        assertEquals(PlanProblem.DAILY_LIMIT, failure().problem)
        status = 422
        answer = """{"code":"goal_refused"}"""
        assertEquals(PlanProblem.GOAL_REFUSED, failure().problem)
        answer = """{"code":"goal_too_vague","question":"Bạn đi mấy ngày?"}"""
        assertEquals(PlanProblem.GOAL_TOO_VAGUE, failure().problem)
        assertEquals("Bạn đi mấy ngày?", failure().question)
        status = 503
        for (text in listOf("""{"code":"ai_unavailable"}""", "<html>", "")) {
            answer = text
            assertEquals(PlanProblem.UNAVAILABLE, failure().problem)
        }
    }

    @Test fun `an answer that makes no sense is not a draft`() {
        val todo = """"title":"A","dueDate":"soon","priority":"high""""
        for (text in listOf("", "[]", """{"todos":[{$todo}]}""", """{"todos":[{"title":"A","priority":"urgent"}]}""")) {
            answer = text
            assertEquals(text, PlanProblem.UNAVAILABLE, failure().problem)
        }
    }

    @Test fun `no server is a problem of the network only without one`() {
        server.stop(0)
        assertEquals(PlanProblem.UNAVAILABLE, failure().problem)
        online = false
        assertEquals(PlanProblem.OFFLINE, failure().problem)
        assertTrue(requests.isEmpty())
    }
}
