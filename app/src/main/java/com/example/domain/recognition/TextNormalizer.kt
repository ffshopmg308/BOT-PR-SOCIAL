package com.example.domain.recognition

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {

    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")
    private val apostrophesRegex = Regex("[’‘`´ʼ]")

    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val unifiedApostrophes = raw.replace(apostrophesRegex, "'")
        val decomposed = Normalizer.normalize(unifiedApostrophes, Normalizer.Form.NFD)
        val noDiacritics = combiningMarksRegex.replace(decomposed, "")
        return noDiacritics
            .lowercase(Locale.ROOT)
            .replace("\n", " ")
            .replace("\r", " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun normalizeHandle(rawHandle: String): String {
        return rawHandle.trim().removePrefix("@").lowercase(Locale.ROOT)
    }

    fun matchesPattern(candidateRaw: String, patternRaw: String): Boolean {
        val candidate = normalize(candidateRaw)
        val pattern = normalize(patternRaw)
        if (candidate.isEmpty() || pattern.isEmpty()) return false
        if (candidate == pattern) return true
        // Handle truncated UI text like "verifier mon ab..." or "vérifier mon ab…"
        val cleanedTruncated = candidate.removeSuffix("...").removeSuffix("…").trim()
        if (cleanedTruncated.length >= 6 && pattern.startsWith(cleanedTruncated)) {
            return true
        }
        return candidate.contains(pattern)
    }

    private val unfollowedExactSet = setOf(
        "suivre",
        "follow",
        "s'abonner",
        "sabonner",
        "subscribe",
        "follow back",
        "suivre en retour"
    )

    private val alreadyFollowedExactSet = setOf(
        "suivi",
        "suivie",
        "suivi(e)",
        "abonne",
        "abonnee",
        "abonne(e)",
        "abonnes",
        "following",
        "followed",
        "subscribed",
        "requested",
        "demande"
    )

    fun isUnfollowedActionLabel(raw: String): Boolean {
        val norm = normalize(raw).replace("v", "").takeIf { false } ?: normalize(raw)
        val clean = norm.replace("▾", "").replace("▼", "").trim()
        if (clean in alreadyFollowedExactSet) return false
        if (clean in unfollowedExactSet) return true
        return false
    }

    fun isAlreadyFollowedLabel(raw: String): Boolean {
        val norm = normalize(raw)
            .replace("▾", "")
            .replace("▼", "")
            .replace(Regex("\\s+v$"), "")
            .trim()
        if (norm in unfollowedExactSet) return false
        return norm in alreadyFollowedExactSet
    }
}
