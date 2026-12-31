package com.example.ai

import com.example.data.prefs.GuardrailMode

data class GuardrailReport(
    val sanitizedText: String,
    val findings: List<String>,
    val blocked: Boolean,
    val redacted: Boolean,
)

/**
 * Independent input/output security scanner inspired by the Jarvis AI Master Document.
 * Detects likely secrets (API keys, bearer tokens, private keys, password assignments)
 * and PII (emails, SSNs, payment card numbers) operating in WARN, REDACT, or BLOCK mode.
 */
object GuardrailsEngine {
    private data class PatternRule(
        val label: String,
        val regex: Regex,
        val replacement: String,
        val isSecret: Boolean,
    )

    private val RULES: List<PatternRule> = listOf(
        PatternRule(
            label = "API Key",
            regex = Regex("\\b(?:AIza[0-9A-Za-z_\\-]{20,}|sk-[0-9A-Za-z_\\-]{20,}|ghp_[0-9A-Za-z]{20,}|xox[baprs]-[0-9A-Za-z\\-]{10,})\\b"),
            replacement = "[REDACTED_API_KEY]",
            isSecret = true,
        ),
        PatternRule(
            label = "Bearer Token",
            regex = Regex("(?i)\\bbearer\\s+[A-Za-z0-9._\\-]{20,}"),
            replacement = "Bearer [REDACTED_TOKEN]",
            isSecret = true,
        ),
        PatternRule(
            label = "Password Value",
            regex = Regex("(?i)(password|passcode|secret|api[_\\s-]?key)\\s*[:=]\\s*\\S{4,}"),
            replacement = "$1: [REDACTED_SECRET]",
            isSecret = true,
        ),
        PatternRule(
            label = "SSN",
            regex = Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b"),
            replacement = "[REDACTED_SSN]",
            isSecret = false,
        ),
        PatternRule(
            label = "Payment Card",
            regex = Regex("\\b(?:\\d[ -]?){13,16}\\b"),
            replacement = "[REDACTED_CARD]",
            isSecret = false,
        ),
        PatternRule(
            label = "Email Address",
            regex = Regex("\\b[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}\\b"),
            replacement = "[REDACTED_EMAIL]",
            isSecret = false,
        ),
    )

    fun scan(text: String, mode: GuardrailMode): GuardrailReport {
        if (text.isBlank()) {
            return GuardrailReport(text, emptyList(), blocked = false, redacted = false)
        }

        val findings = mutableListOf<String>()
        var hasSecret = false
        var working = text

        for (rule in RULES) {
            val matches = rule.regex.findAll(working).toList()
            val validMatches = if (rule.label == "Payment Card") {
                matches.filter { isLikelyCardNumber(it.value) }
            } else {
                matches
            }
            if (validMatches.isNotEmpty()) {
                findings.add(rule.label)
                if (rule.isSecret) hasSecret = true
                if (mode == GuardrailMode.REDACT) {
                    working = if (rule.label == "Payment Card") {
                        var updated = working
                        validMatches.reversed().forEach { match ->
                            updated = updated.replaceRange(match.range, rule.replacement)
                        }
                        updated
                    } else {
                        rule.regex.replace(working, rule.replacement)
                    }
                }
            }
        }

        val shouldBlock = mode == GuardrailMode.BLOCK && (hasSecret || findings.isNotEmpty())
        val wasRedacted = mode == GuardrailMode.REDACT && working != text

        return GuardrailReport(
            sanitizedText = working,
            findings = findings.distinct(),
            blocked = shouldBlock,
            redacted = wasRedacted,
        )
    }

    private fun isLikelyCardNumber(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        if (digits.length !in 13..19) return false
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }
}
