package com.ai.assistance.operit.api.chat.llmprovider

import android.content.Context
import com.ai.assistance.operit.core.chat.hooks.PromptTurn
import com.ai.assistance.operit.data.api.GitHubCopilotAuthException
import com.ai.assistance.operit.data.api.GitHubCopilotModel
import com.ai.assistance.operit.data.collects.ModelThinkingConfigDefaults
import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.ModelOption
import com.ai.assistance.operit.data.model.ModelParameter
import com.ai.assistance.operit.data.model.ToolPrompt
import com.ai.assistance.operit.data.stats.ProviderUsageSnapshot
import com.ai.assistance.operit.util.stream.Stream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.Mockito

class GitHubCopilotProviderTest {
    private fun model(vararg endpoints: String) = GitHubCopilotModel(
        id = "m",
        name = "M",
        vendor = "",
        supportedEndpoints = endpoints.toList(),
        supportsToolCalls = true,
        supportsVision = false,
        maxContextTokens = 0,
        isChatDefault = false,
    )

    @Test
    fun routingPrefersChatCompletionsAndUsesResponsesOnlyWhenRequired() {
        assertEquals(ApiProviderType.OPENAI_GENERIC, GitHubCopilotRouting.protocolFor(model()))
        assertEquals(
            ApiProviderType.OPENAI_GENERIC,
            GitHubCopilotRouting.protocolFor(model("/chat/completions", "/responses")),
        )
        assertEquals(
            ApiProviderType.OPENAI_RESPONSES_GENERIC,
            GitHubCopilotRouting.protocolFor(model("/responses")),
        )
        assertEquals(
            "https://api.business.githubcopilot.com/responses",
            GitHubCopilotRouting.endpointFor(
                "https://api.business.githubcopilot.com",
                ApiProviderType.OPENAI_RESPONSES_GENERIC,
            ),
        )
    }

    @Test
    fun constructionDoesNotRequireLoginAndFailuresSurfaceOnRequest() = runBlocking {
        var resolveCalls = 0
        val provider = GitHubCopilotProvider(
            modelId = "gpt-x",
            resolveRoute = {
                resolveCalls++
                throw GitHubCopilotAuthException("GitHub Copilot is not logged in")
            },
            fetchModels = { Result.success(emptyList()) },
        )

        assertEquals(0, resolveCalls)
        assertEquals("GITHUB_COPILOT:gpt-x", provider.providerModel)
        assertEquals(0L, provider.inputTokenCount)
        provider.cancelStreaming()
        provider.release()

        val connection = provider.testConnection(mockContext())
        assertTrue(connection.exceptionOrNull() is GitHubCopilotAuthException)
        try {
            provider.calculateInputTokens(emptyList())
            fail("Expected GitHubCopilotAuthException")
        } catch (expected: GitHubCopilotAuthException) {
        }
        assertEquals(2, resolveCalls)
    }

    @Test
    fun routeIsResolvedOnceAndReusedAfterLogin() = runBlocking {
        var resolveCalls = 0
        val route = RecordingRoute()
        val provider = GitHubCopilotProvider(
            modelId = "gpt-x",
            resolveRoute = {
                resolveCalls++
                route
            },
            fetchModels = { Result.success(emptyList()) },
        )

        assertEquals(42L, provider.calculateInputTokens(emptyList()))
        assertEquals("ok", provider.testConnection(mockContext()).getOrThrow())
        provider.cancelStreaming()
        assertEquals(1, resolveCalls)
        assertEquals(1, route.cancelCalls)
        assertEquals(7L, provider.inputTokenCount)
    }

    private fun mockContext(): Context = Mockito.mock(Context::class.java)

    private class RecordingRoute : AIService {
        var cancelCalls = 0
        override val inputTokenCount: Long = 7L
        override val cachedInputTokenCount: Long = 0L
        override val outputTokenCount: Long = 0L
        override val providerModel: String = "OPENAI_RESPONSES_GENERIC:gpt-x"
        override fun resetTokenCounts() = Unit
        override fun cancelStreaming() {
            cancelCalls++
        }
        override suspend fun getModelsList(context: Context): Result<List<ModelOption>> =
            Result.success(emptyList())
        override suspend fun sendMessage(
            context: Context,
            chatHistory: List<PromptTurn>,
            modelParameters: List<ModelParameter<*>>,
            enableThinking: Boolean,
            stream: Boolean,
            availableTools: List<ToolPrompt>?,
            preserveThinkInHistory: Boolean,
            onTokensUpdated: suspend (input: Long, cachedInput: Long, output: Long) -> Unit,
            onUsageReported: (suspend (ProviderUsageSnapshot, attempt: Int) -> Unit)?,
            onNonFatalError: suspend (error: String) -> Unit,
            enableRetry: Boolean,
            recordTokenUsage: Boolean,
            onUsageFinalized: (suspend (attempt: Int?) -> Unit)?,
        ): Stream<String> = throw UnsupportedOperationException()
        override suspend fun testConnection(context: Context): Result<String> = Result.success("ok")
        override suspend fun calculateInputTokens(
            chatHistory: List<PromptTurn>,
            availableTools: List<ToolPrompt>?,
        ): Long = 42L
    }

    @Test(expected = IllegalArgumentException::class)
    fun routingRejectsModelsWithoutSupportedProtocol() {
        GitHubCopilotRouting.protocolFor(model("/v1/messages"))
    }

    @Test
    fun initiatorFollowsOnlyTheLastMessage() {
        val userTurn = JSONObject(
            """{"messages":[{"role":"assistant","content":"a"},{"role":"user","content":"q"}]}"""
        )
        val toolTurn = JSONObject(
            """{"messages":[{"role":"user","content":"q"},{"role":"tool","content":"r"}]}"""
        )
        val responsesToolTurn = JSONObject(
            """{"input":[{"role":"user","content":"q"},{"type":"function_call_output","output":"r"}]}"""
        )
        assertEquals("user", GitHubCopilotRequestClassifier.initiator(userTurn))
        assertEquals("agent", GitHubCopilotRequestClassifier.initiator(toolTurn))
        assertEquals("agent", GitHubCopilotRequestClassifier.initiator(responsesToolTurn))
    }

    @Test
    fun imageDetectionCoversChatAndResponsesParts() {
        val chat = JSONObject(
            """{"messages":[{"role":"user","content":[{"type":"image_url","image_url":{"url":"x"}}]}]}"""
        )
        val responses = JSONObject("""{"input":[{"role":"user","content":[{"type":"input_image"}]}]}""")
        val text = JSONObject("""{"messages":[{"role":"user","content":"image_url"}]}""")
        assertTrue(GitHubCopilotRequestClassifier.containsImage(chat))
        assertTrue(GitHubCopilotRequestClassifier.containsImage(responses))
        assertFalse(GitHubCopilotRequestClassifier.containsImage(text))
    }

    @Test
    fun responsesThinkingConvertsReasoningEffortIntoResponsesReasoningObject() {
        val copilotRules = ModelThinkingConfigDefaults.forProvider(ApiProviderType.GITHUB_COPILOT.name)
        val enabledJson = JSONObject("""{"model":"gpt-5.3-codex","input":[]}""")
        applyGitHubCopilotResponsesThinking(
            requestJson = enabledJson,
            modelName = "gpt-5.3-codex",
            apiEndpoint = "https://api.individual.githubcopilot.com/responses#",
            thinkingConfigurations = copilotRules,
            enableThinking = true,
            optionId = "xhigh",
        )
        assertFalse(enabledJson.has("reasoning_effort"))
        assertEquals("xhigh", enabledJson.getJSONObject("reasoning").getString("effort"))
        assertEquals("auto", enabledJson.getJSONObject("reasoning").getString("summary"))
        assertEquals(
            "reasoning.encrypted_content",
            enabledJson.getJSONArray("include").getString(0),
        )

        val disabledJson = JSONObject("""{"model":"gpt-5.3-codex","input":[]}""")
        applyGitHubCopilotResponsesThinking(
            requestJson = disabledJson,
            modelName = "gpt-5.3-codex",
            apiEndpoint = "https://api.individual.githubcopilot.com/responses#",
            thinkingConfigurations = copilotRules,
            enableThinking = false,
            optionId = "xhigh",
        )
        assertFalse(disabledJson.has("reasoning_effort"))
        assertFalse(disabledJson.has("reasoning"))
    }
}
