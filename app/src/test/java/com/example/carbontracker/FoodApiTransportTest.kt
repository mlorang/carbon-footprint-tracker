package com.example.carbontracker

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.Assert.*
import org.junit.Test

class FoodApiTransportTest {
    @Test fun transportSendsAuthorizationAndPostBody() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var authorization: String? = null
        var received = ""
        var method = ""
        server.createContext("/estimate") { exchange ->
            authorization = exchange.requestHeaders.getFirst("Authorization")
            method = exchange.requestMethod
            received = exchange.requestBody.bufferedReader().readText()
            val response = "{\"co2e\":0.2}".toByteArray()
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            assertEquals("{\"co2e\":0.2}", UrlFoodApiTransport().request(
                "http://127.0.0.1:${server.address.port}/estimate", "test-token", "application/json", "{}".toByteArray()))
            assertEquals("Bearer test-token", authorization)
            assertEquals("POST", method)
            assertEquals("{}", received)
        } finally { server.stop(0) }
    }

    @Test fun authenticationRateLimitAndServerErrorsDoNotLeakResponseBodies() {
        for (status in listOf(401, 403, 429, 500)) {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/") { exchange ->
                val body = "sensitive-provider-detail".toByteArray()
                exchange.sendResponseHeaders(status, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            server.start()
            try {
                try {
                    UrlFoodApiTransport().request("http://127.0.0.1:${server.address.port}/", "token", null, null)
                    fail("Expected HTTP failure")
                } catch (e: FoodApiException) {
                    assertFalse(e.message!!.contains("sensitive-provider-detail"))
                }
            } finally { server.stop(0) }
        }
    }
}
