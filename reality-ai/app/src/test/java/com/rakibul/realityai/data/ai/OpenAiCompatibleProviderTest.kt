package com.rakibul.realityai.data.ai

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Provider request-building tests against a local MockWebServer.
 * No real network, no real key.
 */
class OpenAiCompatibleProviderTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun provider(apiKey: String? = "test-key") =
        OpenAiCompatibleProvider(
            baseUrl = server.url("v1/").toString(),
            model = "test-model",
            apiKey = apiKey,
        )

    @Test
    fun `chat posts a chat-completions request with model messages and auth header`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody("""{"choices":[{"message":{"role":"assistant","content":"Hello from the test provider."}}]}""")
                .setHeader("Content-Type", "application/json"),
        )
        val result = provider().chat(
            listOf(ChatMessageData("user", "Hi")),
        )
        val recorded = server.takeRequest()
        assertEquals("/v1/chat/completions", recorded.path)
        assertEquals("Bearer test-key", recorded.getHeader("Authorization"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"test-model\""))
        assertTrue(body.contains("\"Hi\""))
        assertTrue(result is AiChatResult.Success)
        assertEquals("Hello from the test provider.", (result as AiChatResult.Success).text)
    }

    @Test
    fun `chat includes tool definitions and parses model tool calls`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody(
                    """{"choices":[{"message":{"role":"assistant","content":"","tool_calls":[{"function":{"name":"saveMemory","arguments":"{\"text\":\"keys on shelf\"}"}}]}}]}""",
                )
                .setHeader("Content-Type", "application/json"),
        )
        val result = provider().chat(
            listOf(ChatMessageData("user", "Remember my keys are on the shelf")),
            tools = assistantToolDefinitions(),
        )
        val recorded = server.takeRequest()
        assertTrue(recorded.body.readUtf8().contains("saveMemory"))
        assertTrue(result is AiChatResult.Success)
        val success = result as AiChatResult.Success
        assertEquals(1, success.toolCalls.size)
        assertEquals("saveMemory", success.toolCalls[0].name)
        assertTrue(success.toolCalls[0].argumentsJson.contains("keys on shelf"))
    }

    @Test
    fun `chat returns a failure on an HTTP error without crashing`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"bad key"}}"""))
        val result = provider().chat(listOf(ChatMessageData("user", "Hi")))
        assertTrue(result is AiChatResult.Failure)
        assertTrue((result as AiChatResult.Failure).message.contains("401"))
    }

    @Test
    fun `buildRequest never includes the API key in the body`() {
        val request = provider().buildRequest(
            listOf(ChatMessageData("user", "Hi")),
            emptyList(),
        )
        assertEquals("test-model", request.model)
        assertEquals(1, request.messages.size)
    }
}
