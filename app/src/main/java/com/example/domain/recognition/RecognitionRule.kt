package com.example.domain.recognition

import com.example.domain.model.BotState
import com.example.domain.model.ButtonShape

data class RecognitionRulesConfig(
    val version: String = "1.0.0",
    val supportedDomains: List<String> = listOf("pr.social", "www.instagram.com", "instagram.com"),
    val minConfidence: Float = 0.65f,
    val retryLimit: Int = 2,
    val timeoutMs: Long = 12_000L,
    val rules: List<RecognitionRule> = emptyList()
)

data class RecognitionRule(
    val name: String,
    val targetBotState: BotState,
    val textPatterns: List<String>,
    val excludePatterns: List<String> = emptyList(),
    val indicativeColors: List<String> = emptyList(),
    val allowedShapes: List<ButtonShape> = emptyList(),
    val minConfidence: Float = 0.65f,
    val expectedNeighbors: List<String> = emptyList(),
    val excludedSections: List<String> = emptyList(),
    val previousStates: List<BotState> = emptyList(),
    val nextStates: List<BotState> = emptyList(),
    val allowedAction: String = "",
    val verificationMethod: String = ""
)
