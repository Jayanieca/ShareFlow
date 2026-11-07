package dev.shareflow.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkUrlTest {
    @Test
    fun canonicalizesSchemeHostDefaultPortAndEmptyPath() {
        assertEquals("https://example.com/", LinkUrl.parse(" HTTPS://Example.COM:443 ")?.value)
        assertEquals("http://example.com/?x=1", LinkUrl.parse("http://EXAMPLE.COM:80?x=1")?.value)
        assertEquals("https://example.com:8443/", LinkUrl.parse("https://Example.COM:8443")?.value)
    }

    @Test
    fun keepsPathQueryAndFragmentIncludingEscapes() {
        val original = "https://example.com/Case%2FStudy?q=b%20c&x=1&x=2#Part-1"
        assertEquals(original, LinkUrl.parse(original)?.value)
        assertEquals("https://example.com/a/../b", LinkUrl.parse("https://example.com/a/../b")?.value)
    }

    @Test
    fun acceptsCanonicalIpv4AndAsciiPunycode() {
        assertEquals("192.0.2.5", LinkUrl.parse("http://192.0.2.5/")?.host)
        assertEquals("xn--caf-dma.example", LinkUrl.parse("https://xn--caf-dma.example")?.host)
    }

    @Test
    fun keepsMaximumLengthInvariantAfterAddingRootSlash() {
        val prefix = "https://example.com?"
        val tooLongWhenNormalized = prefix + "q".repeat(LinkUrl.MAX_LENGTH - prefix.length)
        assertNull(LinkUrl.parse(tooLongWhenNormalized))
        val atLimit = LinkUrl.parse(tooLongWhenNormalized.dropLast(1))!!
        assertEquals(LinkUrl.MAX_LENGTH, atLimit.value.length)
        assertEquals(atLimit, LinkUrl.parse(atLimit.value))
    }

    @Test
    fun rejectsUnsafeAndAmbiguousInput() {
        val rejected = listOf(
            "", "example.com", "javascript:alert(1)", "file:///etc/hosts", "content://provider/item",
            "intent://example.com/#Intent;scheme=https;end", "ftp://example.com",
            "https:///example.com", "https://good.example@bad.example",
            "https://good.example\\@bad.example", "https://%65xample.com",
            "https://example.com:", "https://example.com:0", "https://example.com:65536",
            "http://127.1", "http://0x7f.0.0.1", "http://127.0.0.01", "http://127.0.0.999",
            "http://localhost", "http://[::1]", "https://café.example", "https://example.com/a b",
            "https://example.com/" + "x".repeat(LinkUrl.MAX_LENGTH),
        )
        rejected.forEach { assertNull(it.take(120), LinkUrl.parse(it)) }
    }

    @Test
    fun extractsDistinctLinksInOrderAndKeepsBalancedParentheses() {
        val shared = "Read (HTTPS://Example.COM:443/wiki/Thing_(book)), " +
            "then https://docs.example/guide?q=2#top. Repeat https://example.com/wiki/Thing_(book)."
        assertEquals(
            listOf("https://example.com/wiki/Thing_(book)", "https://docs.example/guide?q=2#top"),
            LinkUrl.fromSharedText(shared).map { it.value },
        )
    }

    @Test
    fun preservesPunctuationInAStandaloneValidUrl() {
        assertEquals(
            "https://example.com/exclaim!",
            LinkUrl.fromSharedText("https://example.com/exclaim!").single().value,
        )
    }

    @Test
    fun skipsNonWebSchemesAndTruncatedTokens() {
        assertEquals(
            listOf("https://example.com/"),
            LinkUrl.fromSharedText("javascript:https://fake.example plus https://example.com")
                .map { it.value },
        )
        val partialToken = "x".repeat(16_350) + " https://example.com/" + "x".repeat(100)
        assertEquals(emptyList<LinkUrl>(), LinkUrl.fromSharedText(partialToken))
    }

    @Test
    fun boundsNumberOfLinksInAReview() {
        val shared = (1..30).joinToString(" ") { "https://example.com/$it" }
        assertEquals(12, LinkUrl.fromSharedText(shared).size)
    }
}
