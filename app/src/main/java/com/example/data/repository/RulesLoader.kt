package com.example.data.repository

import android.content.Context
import com.example.domain.model.BotState
import com.example.domain.model.ButtonShape
import com.example.domain.recognition.RecognitionEngine
import com.example.domain.recognition.RecognitionRule
import com.example.domain.recognition.RecognitionRulesConfig
import org.json.JSONArray
import org.json.JSONObject

class RulesLoader(private val context: Context) {

    fun loadFromAssets(assetName: String = "recognition_rules.json"): RecognitionRulesConfig {
        return runCatching {
            val rawJson = context.assets.open(assetName).bufferedReader().use { it.readText() }
            parseJson(rawJson)
        }.getOrElse {
            RecognitionEngine.defaultRules()
        }
    }

    fun parseJson(rawJson: String): RecognitionRulesConfig {
        val root = JSONObject(rawJson)
        val version = root.optString("version", "1.0.0")
        val domains = root.optJSONArray("supportedDomains").toStringList()
        val defaults = root.optJSONObject("defaults")
        val defaultMinConf = defaults?.optDouble("minConfidence", 0.65)?.toFloat() ?: 0.65f
        val retryLimit = defaults?.optInt("retryLimit", 2) ?: 2
        val timeoutMs = defaults?.optLong("timeoutMs", 12_000L) ?: 12_000L

        val statesArr = root.optJSONArray("states") ?: JSONArray()
        val rules = buildList {
            for (i in 0 until statesArr.length()) {
                val obj = statesArr.optJSONObject(i) ?: continue
                val targetState = runCatching {
                    BotState.valueOf(obj.optString("targetBotState"))
                }.getOrNull() ?: continue

                add(
                    RecognitionRule(
                        name = obj.optString("name", "RULE_$i"),
                        targetBotState = targetState,
                        textPatterns = obj.optJSONArray("textPatterns").toStringList(),
                        excludePatterns = obj.optJSONArray("excludePatterns").toStringList(),
                        indicativeColors = obj.optJSONArray("indicativeColors").toStringList(),
                        allowedShapes = obj.optJSONArray("allowedShapes").toStringList().mapNotNull {
                            runCatching { ButtonShape.valueOf(it) }.getOrNull()
                        },
                        minConfidence = obj.optDouble("minConfidence", defaultMinConf.toDouble()).toFloat(),
                        expectedNeighbors = obj.optJSONArray("expectedNeighbors").toStringList(),
                        excludedSections = obj.optJSONArray("excludedSections").toStringList(),
                        previousStates = obj.optJSONArray("previousStates").toStringList().mapNotNull {
                            runCatching { BotState.valueOf(it) }.getOrNull()
                        },
                        nextStates = obj.optJSONArray("nextStates").toStringList().mapNotNull {
                            runCatching { BotState.valueOf(it) }.getOrNull()
                        },
                        allowedAction = obj.optString("allowedAction", ""),
                        verificationMethod = obj.optString("verificationMethod", "")
                    )
                )
            }
        }

        return RecognitionRulesConfig(
            version = version,
            supportedDomains = domains.ifEmpty { listOf("pr.social", "www.instagram.com", "instagram.com") },
            minConfidence = defaultMinConf,
            retryLimit = retryLimit,
            timeoutMs = timeoutMs,
            rules = rules
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val value = optString(i)
                if (value.isNotBlank()) add(value)
            }
        }
    }
}
