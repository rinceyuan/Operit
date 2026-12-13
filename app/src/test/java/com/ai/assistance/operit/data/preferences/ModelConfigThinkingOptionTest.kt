package com.ai.assistance.operit.data.preferences

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ai.assistance.operit.data.collects.ModelThinkingConfigDefaults
import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.ModelConfigData
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelConfigThinkingOptionTest {
    private val copilotRules = ModelThinkingConfigDefaults.forProvider(ApiProviderType.GITHUB_COPILOT.name)

    private fun copilotConfig(modelName: String, rules: String, optionId: String) =
        ModelConfigData(
            id = "copilot",
            name = "copilot",
            modelName = modelName,
            apiProviderType = ApiProviderType.GITHUB_COPILOT,
            thinkingConfigurations = rules,
            thinkingOptionId = optionId,
        )

    private fun migrate(vararg configs: ModelConfigData): Map<String, ModelConfigData> {
        val json = ModelConfigManager.json
        val preferences = mutablePreferencesOf()
        preferences[ModelConfigManager.CONFIG_LIST_KEY] = json.encodeToString(configs.map { it.id })
        configs.forEach { preferences[stringPreferencesKey("config_${it.id}")] = json.encodeToString(it) }

        ModelConfigManager.migratePreferencesFromVersionFour(preferences)

        return configs.associate { config ->
            config.id to json.decodeFromString<ModelConfigData>(
                requireNotNull(preferences[stringPreferencesKey("config_${config.id}")])
            )
        }
    }

    @Test
    fun migrationGivesEmptyCopilotConfigsDefaultRulesAndAValidOption() {
        val migrated = migrate(copilotConfig("gemini-4-argon", "[]", ""))["copilot"]!!

        assertEquals(copilotRules, migrated.thinkingConfigurations)
        assertEquals("low", migrated.thinkingOptionId)
    }

    @Test
    fun migrationCorrectsCopilotOptionsMissingFromTheCurrentModel() {
        val migrated = migrate(copilotConfig("gemini-4-argon", copilotRules, "xhigh"))["copilot"]!!

        assertEquals("low", migrated.thinkingOptionId)
    }

    @Test
    fun migrationLeavesOtherProvidersEmptyRulesUntouched() {
        val openAi =
            ModelConfigData(
                id = "openai",
                name = "openai",
                modelName = "gpt-5",
                apiProviderType = ApiProviderType.OPENAI,
                thinkingConfigurations = "[]",
                thinkingOptionId = "",
            )

        val migrated = migrate(openAi)["openai"]!!

        assertEquals("[]", migrated.thinkingConfigurations)
        assertEquals("", migrated.thinkingOptionId)
    }

    @Test
    fun switchingModelsKeepsValidOptionsAndResetsUnsupportedOnes() {
        val current = copilotConfig("gpt-5.3-codex", copilotRules, "xhigh")
        val provider = ApiProviderType.GITHUB_COPILOT.name

        assertEquals("xhigh", ModelConfigManager.nextThinkingOptionIdForProvider(current, provider, "grok-4.7"))
        assertEquals("low", ModelConfigManager.nextThinkingOptionIdForProvider(current, provider, "gemini-4-argon"))
        assertEquals(
            "high",
            ModelConfigManager.nextThinkingOptionIdForProvider(
                current.copy(thinkingOptionId = "high"),
                provider,
                "gemini-4-argon",
            ),
        )
    }
}
