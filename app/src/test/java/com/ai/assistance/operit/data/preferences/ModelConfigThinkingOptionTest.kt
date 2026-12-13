package com.ai.assistance.operit.data.preferences

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ai.assistance.operit.data.collects.ModelThinkingConfigDefaults
import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.ModelConfigData
import com.ai.assistance.operit.data.model.forModel
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelConfigThinkingOptionTest {
    private val copilotRules = ModelThinkingConfigDefaults.forProvider(ApiProviderType.GITHUB_COPILOT.name)

    // gemini 族只有 low/medium/high/max，gpt-6.1 族多一个 xhigh。
    private val mixedModels = "gemini-4-argon,gpt-6.1-sol"

    private fun copilotConfig(
        modelName: String,
        rules: String = copilotRules,
        optionId: String = "",
        optionIds: Map<String, String> = emptyMap(),
    ) = ModelConfigData(
        id = "copilot",
        name = "copilot",
        modelName = modelName,
        apiProviderType = ApiProviderType.GITHUB_COPILOT,
        thinkingConfigurations = rules,
        thinkingOptionId = optionId,
        thinkingOptionIds = optionIds,
    )

    private fun migrate(
        migration: (MutablePreferences) -> Unit,
        vararg configs: ModelConfigData,
    ): Map<String, ModelConfigData> {
        val json = ModelConfigManager.json
        val preferences = mutablePreferencesOf()
        preferences[ModelConfigManager.CONFIG_LIST_KEY] = json.encodeToString(configs.map { it.id })
        configs.forEach { preferences[stringPreferencesKey("config_${it.id}")] = json.encodeToString(it) }

        migration(preferences)

        return configs.associate { config ->
            config.id to json.decodeFromString<ModelConfigData>(
                requireNotNull(preferences[stringPreferencesKey("config_${config.id}")])
            )
        }
    }

    @Test
    fun versionFourFillsDefaultRulesOnlyForEmptyCopilotConfigs() {
        val openAi =
            ModelConfigData(
                id = "openai",
                name = "openai",
                modelName = "gpt-5",
                apiProviderType = ApiProviderType.OPENAI,
                thinkingConfigurations = "[]",
            )

        val migrated =
            migrate(
                ModelConfigManager::migratePreferencesFromVersionFour,
                copilotConfig("gemini-4-argon", rules = "[]"),
                openAi,
            )

        assertEquals(copilotRules, migrated.getValue("copilot").thinkingConfigurations)
        assertEquals("[]", migrated.getValue("openai").thinkingConfigurations)
    }

    @Test
    fun versionFiveSpreadsTheSharedOptionToEachModelAndValidatesPerModel() {
        val migrated =
            migrate(
                ModelConfigManager::migratePreferencesFromVersionFive,
                copilotConfig(mixedModels, optionId = "xhigh"),
            ).getValue("copilot")

        assertEquals(mapOf("gemini-4-argon" to "low", "gpt-6.1-sol" to "xhigh"), migrated.thinkingOptionIds)
        assertEquals("low", migrated.thinkingOptionId)
    }

    @Test
    fun eachModelKeepsItsOwnOptionAndNarrowingUsesIt() {
        val config =
            ModelConfigManager.normalizeThinkingOptions(
                copilotConfig(mixedModels),
                mapOf("gemini-4-argon" to "max", "gpt-6.1-sol" to "xhigh"),
            )

        assertEquals("max", config.forModel("gemini-4-argon").thinkingOptionId)
        assertEquals("xhigh", config.forModel("gpt-6.1-sol").thinkingOptionId)
    }

    @Test
    fun providerChangeResetsOptionsAndSameProviderKeepsThem() {
        val current =
            copilotConfig(mixedModels, optionIds = mapOf("gemini-4-argon" to "max", "gpt-6.1-sol" to "xhigh"))

        assertEquals(
            current.thinkingOptionIds,
            ModelConfigManager.nextThinkingOptionIdsForProvider(current, ApiProviderType.GITHUB_COPILOT.name),
        )
        assertEquals(
            emptyMap<String, String>(),
            ModelConfigManager.nextThinkingOptionIdsForProvider(current, ApiProviderType.OPENAI.name),
        )
        assertEquals(
            mapOf("gemini-4-argon" to "low", "gpt-6.1-sol" to "low"),
            ModelConfigManager.normalizeThinkingOptions(current.copy(thinkingOptionIds = emptyMap())).thinkingOptionIds,
        )
    }
}
