package dev.shareflow.app

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal data class LinkUrl(val value: String, val host: String) {
    companion object {
        const val MAX_LENGTH = 4096
        private const val MAX_SHARE_LENGTH = 16_384
        private const val MAX_CHOICES = 12
        private val webLink = Regex("""(?i)(?<![\p{L}\p{N}_+.:/@%\\-])https?://[^\s<>"“”]+""")
        private val dnsLabel = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
        private val ipv4Octet = Regex("0|[1-9][0-9]{0,2}")
        private val authority = Regex("([A-Za-z0-9.-]+)(?::([0-9]{1,5}))?")

        fun parse(input: String): LinkUrl? {
            if (input.length > MAX_LENGTH) return null
            val text = input.trim()
            if (text.isEmpty() || text.any { it !in '!'..'~' || it == '\\' }) {
                return null
            }

            val uri = try {
                URI(text)
            } catch (_: URISyntaxException) {
                return null
            }
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if (scheme != "http" && scheme != "https") return null
            val parts = authority.matchEntire(uri.rawAuthority.orEmpty()) ?: return null
            val host = parts.groupValues[1].lowercase(Locale.ROOT)
            if (!isSupportedHost(host)) return null

            val port = parts.groups[2]?.value?.toInt()
            if (port != null && port !in 1..65535) return null
            val defaultPort = if (scheme == "https") 443 else 80
            val normalized = buildString {
                append(scheme).append("://").append(host)
                if (port != null && port != defaultPort) append(':').append(port)
                append(uri.rawPath.orEmpty().ifEmpty { "/" })
                uri.rawQuery?.let { append('?').append(it) }
                uri.rawFragment?.let { append('#').append(it) }
            }
            return normalized.takeIf { it.length <= MAX_LENGTH }?.let { LinkUrl(it, host) }
        }

        fun fromSharedText(input: CharSequence): List<LinkUrl> {
            val text = input.take(MAX_SHARE_LENGTH).toString()
            if (input.length <= MAX_SHARE_LENGTH) {
                parse(text)?.let { return listOf(it) }
            }
            return webLink.findAll(text)
                // A token cut at the input limit could point somewhere different.
                .filter { input.length <= MAX_SHARE_LENGTH || it.range.last < text.lastIndex }
                .mapNotNull { parse(trimProsePunctuation(it.value)) }
                .distinctBy { it.value }
                .take(MAX_CHOICES)
                .toList()
        }

        private fun isSupportedHost(host: String): Boolean {
            val labels = host.split('.')
            if (host.length > 253 || labels.size < 2) return false
            if (labels.all { label -> label.isNotEmpty() && label.all(Char::isDigit) }) {
                return labels.size == 4 && labels.all { ipv4Octet.matches(it) && it.toInt() <= 255 }
            }
            return labels.all(dnsLabel::matches) && labels.last().first() in 'a'..'z'
        }

        private fun trimProsePunctuation(token: String): String {
            var excessParens = token.count { it == ')' } - token.count { it == '(' }
            var excessBrackets = token.count { it == ']' } - token.count { it == '[' }
            var end = token.length
            while (end > 0) {
                when (token[end - 1]) {
                    ')' -> if (excessParens > 0) excessParens-- else break
                    ']' -> if (excessBrackets > 0) excessBrackets-- else break
                    '.', ',', ';', ':', '!', '?', '\'', '\u2019', '\u201d' -> Unit
                    else -> break
                }
                end--
            }
            return token.substring(0, end)
        }
    }
}
