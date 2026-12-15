package com.example.domain.recognition

import com.example.domain.model.BotState
import com.example.domain.model.ButtonShape
import com.example.domain.model.OcrBlockSnapshot
import com.example.domain.model.RecognitionDecision
import com.example.domain.model.RecognitionSource
import com.example.domain.model.ScreenObservation
import com.example.domain.model.UiNodeSnapshot
import com.example.domain.url.InstagramUrlAnalyzer
import com.example.domain.url.InstagramUrlInfo
import com.example.domain.url.TargetDomainType

class RecognitionEngine(
    private val rulesConfig: RecognitionRulesConfig = defaultRules(),
    private val profileVerifier: ProfileVerifier = ProfileVerifier()
) {

    private val handleRegex = Regex("""@([A-Za-z0-9._]{2,30})""")
    private val balanceRegex = Regex("""\$\s?\d+(?:\.\d{1,4})?""")

    fun analyze(
        observation: ScreenObservation,
        currentState: BotState,
        expectedTaskHandle: String? = null,
        previousBalance: String? = null,
        confirmedUrls: Set<String> = emptySet(),
        confirmedHandles: Set<String> = emptySet()
    ): RecognitionDecision {
        val safeNodes = observation.nodes.filter { it.isVisible && !it.isPassword }
        val allNodeTexts = safeNodes.mapNotNull { it.combinedLabel.takeIf { s -> s.isNotBlank() } }
        val allOcrTexts = observation.ocrBlocks.mapNotNull { it.text.takeIf { s -> s.isNotBlank() } }
        val combinedText = (allNodeTexts + allOcrTexts).joinToString("\n")
        val normalizedAll = TextNormalizer.normalize(combinedText)

        val extractedBalance = balanceRegex.find(combinedText)?.value?.replace(" ", "")
        val extractedHandle = extractTargetHandle(combinedText, expectedTaskHandle)
        val extractedUrls = InstagramUrlAnalyzer.extractAndClassify(
            rawText = "${observation.domainUrl}\n$combinedText",
            fallbackHandle = extractedHandle
        )
        val primaryUrl = extractedUrls.firstOrNull()

        // 1. Strict Password/Security/Login gate first
        if (observation.nodes.any { it.isPassword }) {
            return RecognitionDecision(
                detectedState = BotState.LOGIN_REQUIRED,
                matchedRuleName = "PASSWORD_FIELD_GUARD",
                confidence = 0.99f,
                source = RecognitionSource.ACCESSIBILITY_PLUS_CONTEXT,
                targetLabel = null,
                targetNode = null,
                requiresHumanConfirmation = true,
                explanation = "Champ mot de passe détecté : arrêt sécuritaire immédiat sans lecture des identifiants.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        val securityRule = rulesConfig.rules.firstOrNull { it.targetBotState == BotState.CAPTCHA_OR_SECURITY_CHECK }
        if (securityRule != null && matchesSecurityRule(securityRule, normalizedAll)) {
            val isLogin = normalizedAll.contains("se connecter") ||
                normalizedAll.contains("log in") ||
                normalizedAll.contains("sign in") ||
                normalizedAll.contains("mot de passe") ||
                normalizedAll.contains("password")
            val isSessionExpired = normalizedAll.contains("session expiree") ||
                normalizedAll.contains("session expired")
            val state = when {
                isSessionExpired -> BotState.SESSION_EXPIRED
                isLogin -> BotState.LOGIN_REQUIRED
                else -> BotState.CAPTCHA_OR_SECURITY_CHECK
            }
            return RecognitionDecision(
                detectedState = state,
                matchedRuleName = securityRule.name,
                confidence = 0.95f,
                source = resolveSource(safeNodes, observation.ocrBlocks),
                targetLabel = null,
                targetNode = null,
                requiresHumanConfirmation = true,
                explanation = "Signal de sécurité ou d'authentification détecté ($state) : arrêt sûr.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // 2. Domain verification
        val domainType = resolveEffectiveDomain(observation, normalizedAll)
        if (domainType == TargetDomainType.UNKNOWN) {
            return RecognitionDecision(
                detectedState = BotState.NAVIGATION_ERROR,
                matchedRuleName = "UNSUPPORTED_DOMAIN",
                confidence = 0.85f,
                source = RecognitionSource.DOMAIN_HEURISTIC,
                targetLabel = null,
                targetNode = null,
                requiresHumanConfirmation = true,
                explanation = "Domaine non reconnu (${observation.domainUrl.ifBlank { observation.packageName }}) : en attente de pr.social/tasks ou instagram.com.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // 3. Instagram Profile / Browser Instagram detection
        if (domainType == TargetDomainType.INSTAGRAM) {
            val profileResult = profileVerifier.verify(
                observation = observation,
                expectedTaskHandle = expectedTaskHandle ?: extractedHandle,
                confirmedUrls = confirmedUrls,
                confirmedHandles = confirmedHandles
            )
            return when (profileResult.status) {
                ProfileFollowStatus.ALREADY_FOLLOWED -> {
                    val alreadyNode = safeNodes.firstOrNull { TextNormalizer.isAlreadyFollowedLabel(it.combinedLabel) }
                    RecognitionDecision(
                        detectedState = BotState.TASK_ALREADY_DONE,
                        matchedRuleName = "ALREADY_FOLLOWED",
                        confidence = 0.92f,
                        source = resolveSource(safeNodes, observation.ocrBlocks),
                        targetLabel = alreadyNode?.combinedLabel ?: "Abonné",
                        targetNode = alreadyNode,
                        requiresHumanConfirmation = false,
                        explanation = "${profileResult.reason} Retour pr.social pour vérification.",
                        detectedUrlInfo = primaryUrl,
                        extractedBalance = extractedBalance,
                        extractedTaskHandle = profileResult.detectedHandle ?: extractedHandle
                    )
                }
                ProfileFollowStatus.UNFOLLOWED -> {
                    val followNode = safeNodes.firstOrNull {
                        TextNormalizer.isUnfollowedActionLabel(it.combinedLabel) && it.isEnabled
                    }
                    RecognitionDecision(
                        detectedState = BotState.ACTION_REQUIRES_CONFIRMATION,
                        matchedRuleName = "UNFOLLOWED_ACTION",
                        confidence = 0.91f,
                        source = resolveSource(safeNodes, observation.ocrBlocks),
                        targetLabel = followNode?.combinedLabel ?: "S'abonner",
                        targetNode = followNode,
                        requiresHumanConfirmation = true,
                        explanation = "${profileResult.reason} Validation humaine requise sur Instagram.",
                        detectedUrlInfo = primaryUrl,
                        extractedBalance = extractedBalance,
                        extractedTaskHandle = profileResult.detectedHandle ?: extractedHandle
                    )
                }
                ProfileFollowStatus.UNAVAILABLE -> {
                    RecognitionDecision(
                        detectedState = BotState.TASK_UNAVAILABLE,
                        matchedRuleName = "INSTAGRAM_UNAVAILABLE",
                        confidence = 0.88f,
                        source = resolveSource(safeNodes, observation.ocrBlocks),
                        targetLabel = null,
                        targetNode = null,
                        requiresHumanConfirmation = false,
                        explanation = profileResult.reason,
                        detectedUrlInfo = primaryUrl,
                        extractedBalance = extractedBalance,
                        extractedTaskHandle = profileResult.detectedHandle ?: extractedHandle
                    )
                }
                ProfileFollowStatus.UNKNOWN -> {
                    RecognitionDecision(
                        detectedState = BotState.PAGE_LOADING,
                        matchedRuleName = "INSTAGRAM_WAIT",
                        confidence = 0.55f,
                        source = RecognitionSource.DOMAIN_HEURISTIC,
                        targetLabel = null,
                        targetNode = null,
                        requiresHumanConfirmation = false,
                        explanation = profileResult.reason,
                        detectedUrlInfo = primaryUrl,
                        extractedBalance = extractedBalance,
                        extractedTaskHandle = profileResult.detectedHandle ?: extractedHandle
                    )
                }
            }
        }

        // 4. pr.social/tasks Multi-signal detection
        // Check explicit "Vérification..." disabled button first
        if (normalizedAll.contains("verification...") ||
            normalizedAll.contains("verifying...") ||
            normalizedAll.contains("checking...")
        ) {
            return RecognitionDecision(
                detectedState = BotState.ACTION_VERIFYING,
                matchedRuleName = "PR_TASK_VERIFYING",
                confidence = 0.93f,
                source = resolveSource(safeNodes, observation.ocrBlocks),
                targetLabel = null,
                targetNode = null,
                requiresHumanConfirmation = false,
                explanation = "Vérification côté pr.social en cours ; bouton désactivé détecté.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // Check "Toutes les places sont prises"
        if (normalizedAll.contains("toutes les places sont prises") ||
            normalizedAll.contains("quelqu'un vient de prendre la derniere place") ||
            normalizedAll.contains("all spots are taken") ||
            normalizedAll.contains("no spots left")
        ) {
            val nextNode = findActionNode(safeNodes, listOf("tache suivante", "next task"))
            return RecognitionDecision(
                detectedState = BotState.TASK_UNAVAILABLE,
                matchedRuleName = "PR_TASK_UNAVAILABLE",
                confidence = 0.95f,
                source = resolveSource(safeNodes, observation.ocrBlocks),
                targetLabel = nextNode?.combinedLabel ?: "Tâche suivante",
                targetNode = nextNode,
                requiresHumanConfirmation = false,
                explanation = "Bannière places épuisées détectée sur pr.social : passage à la tâche suivante.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // Check "En cours" + "Vérifier mon abonnement" (avoiding "Annuler cette tâche ?")
        if (normalizedAll.contains("verifier mon abonnement") ||
            normalizedAll.contains("verify my follow") ||
            (normalizedAll.contains("en cours") && normalizedAll.contains("confirmez votre abonnement"))
        ) {
            val verifyNode = findActionNode(
                safeNodes,
                listOf("verifier mon abonnement", "verify my follow"),
                excludes = listOf("oui, annuler", "annuler la tache")
            )
            return RecognitionDecision(
                detectedState = BotState.TASK_IN_PROGRESS,
                matchedRuleName = "PR_TASK_IN_PROGRESS_VERIFY",
                confidence = 0.92f,
                source = resolveSource(safeNodes, observation.ocrBlocks),
                targetLabel = verifyNode?.combinedLabel ?: "Vérifier mon abonnement",
                targetNode = verifyNode,
                requiresHumanConfirmation = false,
                explanation = "Modale En cours détectée avec lien Instagram ${primaryUrl?.normalizedUrl ?: "en attente"}.",
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // Check "Commencer · $..." modal ready to start
        if ((normalizedAll.contains("commencer") || normalizedAll.contains("start")) &&
            (normalizedAll.contains("places restantes") || normalizedAll.contains("recompense") || normalizedAll.contains("spots left"))
        ) {
            val startNode = findActionNode(
                safeNodes,
                listOf("commencer", "start"),
                excludes = listOf("toutes les places", "verifier")
            )
            val isStartEnabled = startNode?.isEnabled ?: true
            return if (!isStartEnabled) {
                RecognitionDecision(
                    detectedState = BotState.TASK_RESERVED,
                    matchedRuleName = "PR_TASK_STARTING_DISABLED",
                    confidence = 0.85f,
                    source = resolveSource(safeNodes, observation.ocrBlocks),
                    targetLabel = startNode?.combinedLabel,
                    targetNode = startNode,
                    requiresHumanConfirmation = false,
                    explanation = "Bouton Commencer désactivé (réservation en cours) : attente de transition.",
                    detectedUrlInfo = primaryUrl,
                    extractedBalance = extractedBalance,
                    extractedTaskHandle = extractedHandle
                )
            } else {
                RecognitionDecision(
                    detectedState = BotState.TASK_AVAILABLE,
                    matchedRuleName = "PR_TASK_AVAILABLE_START",
                    confidence = 0.90f,
                    source = resolveSource(safeNodes, observation.ocrBlocks),
                    targetLabel = startNode?.combinedLabel ?: "Commencer",
                    targetNode = startNode,
                    requiresHumanConfirmation = false,
                    explanation = "Tâche disponible prête à démarrer sur pr.social.",
                    detectedUrlInfo = primaryUrl,
                    extractedBalance = extractedBalance,
                    extractedTaskHandle = extractedHandle
                )
            }
        }

        // Check completion transition when returning from ACTION_VERIFYING to TASK_LIST or balance increment
        val isTaskListScreen = normalizedAll.contains("abonnement sur instagram") ||
            normalizedAll.contains("follow on instagram") ||
            normalizedAll.contains("les mieux payees") ||
            (normalizedAll.contains("taches") && (normalizedAll.contains("portefeuille") || normalizedAll.contains("accueil")))

        if (isTaskListScreen) {
            val balanceIncreased = previousBalance != null &&
                extractedBalance != null &&
                parseUsd(extractedBalance) > parseUsd(previousBalance)

            if (currentState == BotState.ACTION_VERIFYING || balanceIncreased) {
                return RecognitionDecision(
                    detectedState = BotState.TASK_COMPLETED,
                    matchedRuleName = "PR_TASK_COMPLETED_CONFIRMED",
                    confidence = 0.94f,
                    source = resolveSource(safeNodes, observation.ocrBlocks),
                    targetLabel = null,
                    targetNode = null,
                    requiresHumanConfirmation = false,
                    explanation = if (balanceIncreased) {
                        "Preuve confirmée : solde augmenté de $previousBalance à $extractedBalance."
                    } else {
                        "Preuve confirmée : retour propre sur la liste des tâches après vérification."
                    },
                    detectedUrlInfo = primaryUrl,
                    extractedBalance = extractedBalance,
                    extractedTaskHandle = extractedHandle
                )
            }

            val continueNode = findActionNode(safeNodes, listOf("continuer", "continue"))
            val firstTaskNode = safeNodes.firstOrNull { node ->
                val norm = TextNormalizer.normalize(node.combinedLabel)
                (norm.contains("abonnement sur instagram") || norm.contains("follow on instagram") || norm.startsWith("@")) &&
                    node.isClickable
            }
            return RecognitionDecision(
                detectedState = BotState.TASK_LIST,
                matchedRuleName = "PR_TASK_LIST",
                confidence = 0.88f,
                source = resolveSource(safeNodes, observation.ocrBlocks),
                targetLabel = continueNode?.combinedLabel ?: firstTaskNode?.combinedLabel,
                targetNode = continueNode ?: firstTaskNode,
                requiresHumanConfirmation = false,
                explanation = if (continueNode != null) {
                    "Liste pr.social avec bannière Tâche en cours (bouton Continuer détecté)."
                } else {
                    "Liste des tâches pr.social/tasks détectée."
                },
                detectedUrlInfo = primaryUrl,
                extractedBalance = extractedBalance,
                extractedTaskHandle = extractedHandle
            )
        }

        // Dynamic fallback over configured JSON rules
        val bestRuleDecision = evaluateConfiguredRules(safeNodes, observation.ocrBlocks, normalizedAll, currentState, primaryUrl, extractedBalance, extractedHandle)
        if (bestRuleDecision != null) return bestRuleDecision

        return RecognitionDecision(
            detectedState = BotState.PAGE_LOADING,
            matchedRuleName = "PAGE_LOADING_FALLBACK",
            confidence = 0.50f,
            source = RecognitionSource.DOMAIN_HEURISTIC,
            targetLabel = null,
            targetNode = null,
            requiresHumanConfirmation = false,
            explanation = "Page pr.social en chargement ou en attente d'éléments reconnaissables.",
            detectedUrlInfo = primaryUrl,
            extractedBalance = extractedBalance,
            extractedTaskHandle = extractedHandle
        )
    }

    private fun resolveEffectiveDomain(observation: ScreenObservation, normalizedAll: String): TargetDomainType {
        val byUrl = InstagramUrlAnalyzer.classifyDomain(observation.domainUrl)
        if (byUrl != TargetDomainType.UNKNOWN) return byUrl

        val pkg = observation.packageName.lowercase()
        if (pkg == "com.instagram.android") return TargetDomainType.INSTAGRAM

        if (normalizedAll.contains("pr.social") ||
            normalizedAll.contains("abonnement sur instagram") ||
            normalizedAll.contains("verifier mon abonnement") ||
            normalizedAll.contains("toutes les places sont prises")
        ) {
            return TargetDomainType.PR_SOCIAL_TASKS
        }
        if (normalizedAll.contains("instagram.com") ||
            (normalizedAll.contains("publications") && normalizedAll.contains("abonnes"))
        ) {
            return TargetDomainType.INSTAGRAM
        }
        return TargetDomainType.UNKNOWN
    }

    private fun evaluateConfiguredRules(
        safeNodes: List<UiNodeSnapshot>,
        ocrBlocks: List<OcrBlockSnapshot>,
        normalizedAll: String,
        currentState: BotState,
        primaryUrl: InstagramUrlInfo?,
        extractedBalance: String?,
        extractedHandle: String?
    ): RecognitionDecision? {
        var bestScore = 0f
        var bestRule: RecognitionRule? = null

        for (rule in rulesConfig.rules) {
            if (rule.targetBotState == BotState.CAPTCHA_OR_SECURITY_CHECK) continue
            val matchedCount = rule.textPatterns.count { pattern ->
                TextNormalizer.matchesPattern(normalizedAll, pattern)
            }
            if (matchedCount == 0) continue

            val hasExcluded = rule.excludePatterns.any { ex ->
                TextNormalizer.matchesPattern(normalizedAll, ex)
            }
            if (hasExcluded) continue

            var score = 0.55f + (matchedCount.coerceAtMost(3) * 0.1f)
            val neighborHits = rule.expectedNeighbors.count { n ->
                normalizedAll.contains(TextNormalizer.normalize(n))
            }
            score += (neighborHits.coerceAtMost(2) * 0.08f)
            if (rule.previousStates.isEmpty() || currentState in rule.previousStates) {
                score += 0.07f
            }
            score = score.coerceAtMost(0.99f)

            if (score >= rule.minConfidence && score > bestScore) {
                bestScore = score
                bestRule = rule
            }
        }

        val winner = bestRule ?: return null
        val targetNode = findActionNode(safeNodes, winner.textPatterns, winner.excludePatterns)
        return RecognitionDecision(
            detectedState = winner.targetBotState,
            matchedRuleName = winner.name,
            confidence = bestScore,
            source = resolveSource(safeNodes, ocrBlocks),
            targetLabel = targetNode?.combinedLabel,
            targetNode = targetNode,
            requiresHumanConfirmation = winner.targetBotState == BotState.ACTION_REQUIRES_CONFIRMATION,
            explanation = "Règle '${winner.name}' validée (confiance ${(bestScore * 100).toInt()}%).",
            detectedUrlInfo = primaryUrl,
            extractedBalance = extractedBalance,
            extractedTaskHandle = extractedHandle
        )
    }

    private fun matchesSecurityRule(rule: RecognitionRule, normalizedAll: String): Boolean {
        return rule.textPatterns.any { pattern ->
            TextNormalizer.matchesPattern(normalizedAll, pattern)
        }
    }

    private fun findActionNode(
        nodes: List<UiNodeSnapshot>,
        patterns: List<String>,
        excludes: List<String> = emptyList()
    ): UiNodeSnapshot? {
        return nodes.firstOrNull { node ->
            val label = node.combinedLabel
            if (label.isBlank()) return@firstOrNull false
            val matches = patterns.any { p -> TextNormalizer.matchesPattern(label, p) }
            val excluded = excludes.any { e -> TextNormalizer.matchesPattern(label, e) }
            matches && !excluded
        }
    }

    private fun extractTargetHandle(text: String, fallback: String?): String? {
        val matches = handleRegex.findAll(text)
            .map { TextNormalizer.normalizeHandle(it.groupValues[1]) }
            .filter { it.isNotBlank() && it != "joh_nah_308" } // avoid picking own account badge if target handle exists
            .toList()
        return matches.firstOrNull() ?: fallback?.let { TextNormalizer.normalizeHandle(it) }
    }

    private fun parseUsd(raw: String): Double {
        return raw.replace("$", "").replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    }

    private fun resolveSource(
        nodes: List<UiNodeSnapshot>,
        ocrBlocks: List<OcrBlockSnapshot>
    ): RecognitionSource {
        return when {
            nodes.isNotEmpty() && ocrBlocks.isNotEmpty() -> RecognitionSource.HYBRID_FUSION
            nodes.isNotEmpty() -> RecognitionSource.ACCESSIBILITY_PLUS_CONTEXT
            ocrBlocks.isNotEmpty() -> RecognitionSource.OCR_FALLBACK
            else -> RecognitionSource.NONE
        }
    }

    companion object {
        fun defaultRules(): RecognitionRulesConfig {
            return RecognitionRulesConfig(
                rules = listOf(
                    RecognitionRule(
                        name = "SECURITY_OR_LOGIN_STOP",
                        targetBotState = BotState.CAPTCHA_OR_SECURITY_CHECK,
                        textPatterns = listOf(
                            "captcha", "controle de securite", "security check",
                            "je ne suis pas un robot", "i'm not a robot", "challenge",
                            "mot de passe", "password", "se connecter", "session expiree", "session expired"
                        ),
                        minConfidence = 0.60f
                    )
                )
            )
        }
    }
}
