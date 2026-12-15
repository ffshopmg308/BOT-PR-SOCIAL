package com.example.domain.url

import com.example.domain.recognition.TextNormalizer
import java.net.URI
import java.util.Locale

enum class TargetDomainType {
    PR_SOCIAL_TASKS,
    INSTAGRAM,
    UNKNOWN
}

enum class InstagramDestinationType {
    PROFILE,
    POST,
    REEL,
    STORY,
    OTHER
}

data class InstagramUrlInfo(
    val rawUrl: String,
    val normalizedUrl: String,
    val destinationType: InstagramDestinationType,
    val username: String?,
    val associatedTaskId: String?
)

object InstagramUrlAnalyzer {

    const val PR_SOCIAL_TASKS_URL = "https://pr.social/tasks"
    private val urlExtractRegex = Regex(
        pattern = """(https?://(?:www\.|m\.)?instagram\.com/[^\s"'<>]+|(?:www\.|m\.)?instagram\.com/[^\s"'<>]+)""",
        option = RegexOption.IGNORE_CASE
    )
    private val reservedPaths = setOf(
        "p", "reel", "reels", "tv", "stories", "explore", "accounts", "direct", "about", "legal"
    )

    fun classifyDomain(urlOrText: String): TargetDomainType {
        val lower = urlOrText.lowercase(Locale.ROOT).trim()
        return when {
            lower.contains("pr.social/tasks") || lower.contains("pr.social") -> TargetDomainType.PR_SOCIAL_TASKS
            lower.contains("instagram.com") || lower.contains("instagr.am") -> TargetDomainType.INSTAGRAM
            else -> TargetDomainType.UNKNOWN
        }
    }

    fun isSupportedTargetDomain(urlOrText: String): Boolean {
        return classifyDomain(urlOrText) != TargetDomainType.UNKNOWN
    }

    fun extractAndClassify(
        rawText: String,
        associatedTaskId: String? = null,
        fallbackHandle: String? = null
    ): List<InstagramUrlInfo> {
        val results = mutableListOf<InstagramUrlInfo>()
        val seenNormalized = mutableSetOf<String>()

        urlExtractRegex.findAll(rawText).forEach { match ->
            val raw = match.value.trimEnd('.', ',', ';', ')', ']')
            val parsed = parseInstagramUrl(raw, associatedTaskId, fallbackHandle)
            if (parsed != null && seenNormalized.add(parsed.normalizedUrl)) {
                results.add(parsed)
            }
        }
        return results
    }

    fun parseInstagramUrl(
        rawUrl: String,
        associatedTaskId: String? = null,
        fallbackHandle: String? = null
    ): InstagramUrlInfo? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host != "instagram.com" && host != "www.instagram.com" && host != "m.instagram.com") {
            return null
        }

        val segments = (uri.path ?: "")
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val first = segments.firstOrNull()?.lowercase(Locale.ROOT)
        val destinationType: InstagramDestinationType
        val extractedUsername: String?

        when {
            first == null -> {
                destinationType = InstagramDestinationType.OTHER
                extractedUsername = null
            }
            first == "p" && segments.size >= 2 -> {
                destinationType = InstagramDestinationType.POST
                extractedUsername = fallbackHandle?.let { TextNormalizer.normalizeHandle(it) }?.ifBlank { null }
            }
            (first == "reel" || first == "reels") && segments.size >= 2 -> {
                destinationType = InstagramDestinationType.REEL
                extractedUsername = fallbackHandle?.let { TextNormalizer.normalizeHandle(it) }?.ifBlank { null }
            }
            first == "stories" && segments.size >= 2 -> {
                destinationType = InstagramDestinationType.STORY
                extractedUsername = TextNormalizer.normalizeHandle(segments[1])
            }
            first in reservedPaths -> {
                destinationType = InstagramDestinationType.OTHER
                extractedUsername = null
            }
            else -> {
                destinationType = InstagramDestinationType.PROFILE
                extractedUsername = TextNormalizer.normalizeHandle(segments[0])
            }
        }

        val cleanPath = if (segments.isEmpty()) "/" else "/" + segments.joinToString("/") + "/"
        val normalizedUrl = "https://www.instagram.com$cleanPath"

        return InstagramUrlInfo(
            rawUrl = rawUrl,
            normalizedUrl = normalizedUrl,
            destinationType = destinationType,
            username = extractedUsername,
            associatedTaskId = associatedTaskId
        )
    }

    fun isDuplicateDestination(
        candidate: InstagramUrlInfo,
        confirmedUrls: Set<String>,
        confirmedHandles: Set<String>
    ): Boolean {
        if (candidate.normalizedUrl.lowercase(Locale.ROOT) in confirmedUrls.map { it.lowercase(Locale.ROOT) }) {
            return true
        }
        val user = candidate.username ?: return false
        return TextNormalizer.normalizeHandle(user) in confirmedHandles.map { TextNormalizer.normalizeHandle(it) }
    }
}
