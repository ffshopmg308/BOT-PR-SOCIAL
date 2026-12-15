package com.example.domain.recognition

import com.example.domain.model.BotState
import com.example.domain.model.RecognitionDecision
import com.example.domain.model.RecognitionSource
import com.example.domain.model.ScreenObservation
import com.example.domain.model.UiNodeSnapshot
import com.example.domain.url.InstagramUrlAnalyzer
import com.example.domain.url.TargetDomainType

enum class ProfileFollowStatus {
    UNFOLLOWED,
    ALREADY_FOLLOWED,
    UNAVAILABLE,
    UNKNOWN
}

data class ProfileVerificationResult(
    val status: ProfileFollowStatus,
    val targetHandle: String?,
    val detectedHandle: String?,
    val handleMatches: Boolean,
    val isDuplicate: Boolean,
    val reason: String
)

class ProfileVerifier {

    fun verify(
        observation: ScreenObservation,
        expectedTaskHandle: String?,
        confirmedUrls: Set<String> = emptySet(),
        confirmedHandles: Set<String> = emptySet()
    ): ProfileVerificationResult {
        val normalizedExpected = expectedTaskHandle
            ?.let { TextNormalizer.normalizeHandle(it) }
            ?.takeIf { it.isNotBlank() }

        val allTexts = buildList {
            observation.nodes.filter { it.isVisible && !it.isPassword }.forEach {
                if (it.combinedLabel.isNotBlank()) add(it.combinedLabel)
            }
            observation.ocrBlocks.forEach {
                if (it.text.isNotBlank()) add(it.text)
            }
        }

        val joined = allTexts.joinToString("\n")
        val normalizedJoined = TextNormalizer.normalize(joined)

        if (normalizedJoined.contains("utilisateur introuvable") ||
            normalizedJoined.contains("page isn't available") ||
            normalizedJoined.contains("cette page n'est pas disponible") ||
            normalizedJoined.contains("sorry, this page isn't available")
        ) {
            return ProfileVerificationResult(
                status = ProfileFollowStatus.UNAVAILABLE,
                targetHandle = normalizedExpected,
                detectedHandle = null,
                handleMatches = false,
                isDuplicate = false,
                reason = "Profil Instagram introuvable ou indisponible."
            )
        }

        val detectedHandle = extractProfileHandle(observation, normalizedExpected)
        val handleMatches = normalizedExpected == null ||
            (detectedHandle != null && detectedHandle == normalizedExpected)

        val candidateUrls = InstagramUrlAnalyzer.extractAndClassify(
            rawText = "${observation.domainUrl}\n$joined",
            fallbackHandle = detectedHandle ?: normalizedExpected
        )
        val isDuplicate = candidateUrls.any {
            InstagramUrlAnalyzer.isDuplicateDestination(it, confirmedUrls, confirmedHandles)
        } || (normalizedExpected != null &&
            confirmedHandles.any { TextNormalizer.normalizeHandle(it) == normalizedExpected })

        val suggestedY = findSuggestedSectionTopY(observation)
        val candidateNodes = observation.nodes.filter { node ->
            node.isVisible &&
                !node.isPassword &&
                (suggestedY == null || node.bottom <= suggestedY) &&
                !isInExcludedSection(node)
        }

        for (node in candidateNodes) {
            val label = node.combinedLabel
            if (TextNormalizer.isAlreadyFollowedLabel(label)) {
                return ProfileVerificationResult(
                    status = ProfileFollowStatus.ALREADY_FOLLOWED,
                    targetHandle = normalizedExpected,
                    detectedHandle = detectedHandle,
                    handleMatches = handleMatches,
                    isDuplicate = isDuplicate,
                    reason = "Bouton principal déjà en état suivi/abonné ('$label')."
                )
            }
            if (TextNormalizer.isUnfollowedActionLabel(label) && node.isEnabled) {
                return ProfileVerificationResult(
                    status = ProfileFollowStatus.UNFOLLOWED,
                    targetHandle = normalizedExpected,
                    detectedHandle = detectedHandle,
                    handleMatches = handleMatches,
                    isDuplicate = isDuplicate,
                    reason = "Bouton principal en attente d'abonnement ('$label')."
                )
            }
        }

        // Fallback OCR blocks above "Comptes à découvrir"
        for (block in observation.ocrBlocks) {
            if (suggestedY != null && block.bottom > suggestedY) continue
            if (TextNormalizer.isAlreadyFollowedLabel(block.text)) {
                return ProfileVerificationResult(
                    status = ProfileFollowStatus.ALREADY_FOLLOWED,
                    targetHandle = normalizedExpected,
                    detectedHandle = detectedHandle,
                    handleMatches = handleMatches,
                    isDuplicate = isDuplicate,
                    reason = "OCR confirme un état déjà suivi ('${block.text}')."
                )
            }
            if (TextNormalizer.isUnfollowedActionLabel(block.text)) {
                return ProfileVerificationResult(
                    status = ProfileFollowStatus.UNFOLLOWED,
                    targetHandle = normalizedExpected,
                    detectedHandle = detectedHandle,
                    handleMatches = handleMatches,
                    isDuplicate = isDuplicate,
                    reason = "OCR détecte un bouton d'action non suivi ('${block.text}')."
                )
            }
        }

        return ProfileVerificationResult(
            status = ProfileFollowStatus.UNKNOWN,
            targetHandle = normalizedExpected,
            detectedHandle = detectedHandle,
            handleMatches = handleMatches,
            isDuplicate = isDuplicate,
            reason = "Impossible de confirmer le statut d'abonnement sans ambiguïté."
        )
    }

    private fun extractProfileHandle(
        observation: ScreenObservation,
        expectedHandle: String?
    ): String? {
        val parsedFromUrl = InstagramUrlAnalyzer.parseInstagramUrl(observation.domainUrl)?.username
        if (!parsedFromUrl.isNullOrBlank()) return parsedFromUrl

        val handleRegex = Regex("""@?([a-z0-9._]{2,30})""")
        val topNodes = observation.nodes
            .filter { it.isVisible && !it.isPassword && it.combinedLabel.isNotBlank() }
            .sortedBy { it.top }

        if (expectedHandle != null) {
            val exactNode = topNodes.firstOrNull {
                TextNormalizer.normalize(it.combinedLabel).contains(expectedHandle)
            }
            if (exactNode != null) return expectedHandle
        }

        val headerCandidate = topNodes.take(8).firstOrNull { node ->
            val norm = TextNormalizer.normalize(node.combinedLabel)
            norm.startsWith("@") || (
                !norm.contains("instagram") &&
                    !norm.contains("publications") &&
                    !norm.contains("abonne") &&
                    !norm.contains("suivre") &&
                    !norm.contains("message") &&
                    handleRegex.matches(norm)
                )
        }
        return headerCandidate?.let { TextNormalizer.normalizeHandle(it.combinedLabel) }
    }

    private fun findSuggestedSectionTopY(observation: ScreenObservation): Int? {
        val nodeMatch = observation.nodes.firstOrNull { node ->
            val norm = TextNormalizer.normalize(node.combinedLabel)
            norm.contains("comptes a decouvrir") ||
                norm.contains("suggested for you") ||
                norm.contains("suggestions pour vous") ||
                norm.contains("afficher tout")
        }
        if (nodeMatch != null && nodeMatch.top > 0) return nodeMatch.top

        val ocrMatch = observation.ocrBlocks.firstOrNull { block ->
            val norm = TextNormalizer.normalize(block.text)
            norm.contains("comptes a decouvrir") ||
                norm.contains("suggested for you") ||
                norm.contains("suggestions")
        }
        return ocrMatch?.top?.takeIf { it > 0 }
    }

    private fun isInExcludedSection(node: UiNodeSnapshot): Boolean {
        val hint = TextNormalizer.normalize(node.sectionHint)
        return hint.contains("comptes a decouvrir") ||
            hint.contains("suggested") ||
            hint.contains("suggestions")
    }
}
