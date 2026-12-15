package com.example.domain.security

object LogSanitizer {

    private val bearerRegex = Regex("""(?i)(bearer\s+)[a-z0-9\-._~+/]+=*""")
    private val keyValueSecretRegex = Regex("""(?i)\b(password|passwd|mot\s*de\s*passe|token|secret|cookie|sessionid|authorization|api[_-]?key)\s*[:=]\s*([^\s,;]+)""")

    fun sanitize(message: String): String {
        if (message.isBlank()) return ""
        var cleaned = bearerRegex.replace(message, "$1[MASQUÉ]")
        cleaned = keyValueSecretRegex.replace(cleaned) { match ->
            "${match.groupValues[1]}=[MASQUÉ]"
        }
        return cleaned
    }
}
