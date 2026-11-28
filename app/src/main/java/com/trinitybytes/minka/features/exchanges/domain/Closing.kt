package com.trinitybytes.minka.features.exchanges.domain

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

/**
 * The closing code of an exchange (D1, finding 16): one per exchange, "MNK-TR-" plus four characters from an
 * alphabet without look-alikes (no 0/O, 1/I/L, 8/B). The prefix is shown, not typed.
 */
object ClosingCodes {
    const val PREFIX = "MNK-TR-"
    const val LENGTH = 4
    const val ALPHABET = "ACDEFGHJKMNPQRSTUVWXYZ2345679"

    /** The format hint of 6.14, never a real code. */
    const val EXAMPLE = "MNK-TR-XXXX"

    fun generate(random: Random): String =
        PREFIX + (1..LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    /**
     * The full code for what someone typed or scanned: case, spaces and dashes are ignored and the prefix is
     * optional. Null when it cannot be a closing code.
     */
    fun normalize(input: String): String? {
        val compact = input.uppercase().filter { it.isLetterOrDigit() }
        val prefix = PREFIX.filter { it.isLetterOrDigit() }
        val variable = if (compact.length == prefix.length + LENGTH && compact.startsWith(prefix)) {
            compact.removePrefix(prefix)
        } else {
            compact
        }
        return if (variable.length == LENGTH && variable.all { it in ALPHABET }) PREFIX + variable else null
    }
}

/**
 * Signs closing codes so a phone can check a scanned one without the server (D3). Both participants receive
 * the exchange's key once it is accepted; the QR carries the code and HMAC-SHA256(key, "exchangeId:code").
 * A typed code has no signature, so it can only be checked online.
 */
object ClosingTokens {
    private const val ALGORITHM = "HmacSHA256"
    private const val KEY_BYTES = 32

    fun newKey(random: Random): String = encode(random.nextBytes(KEY_BYTES))

    fun sign(key: String, exchangeId: String, code: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(SecretKeySpec(decode(key), ALGORITHM))
        return encode(mac.doFinal("$exchangeId:$code".toByteArray(Charsets.UTF_8)))
    }

    /** Constant-time check of [token] against the signature [key] gives for [exchangeId] and [code]. */
    fun verify(key: String, exchangeId: String, code: String, token: String): Boolean {
        val expected = runCatching { sign(key, exchangeId, code) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expected.toByteArray(), token.toByteArray())
    }

    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun decode(text: String) = Base64.getUrlDecoder().decode(text)
}

/** What 6.12 shows: the code as text and the QR [payload] that carries it signed. */
data class ClosingCode(
    val exchangeId: String,
    val code: String,
    val token: String,
) {
    val payload: String get() = listOf(PAYLOAD_TAG, exchangeId, code, token).joinToString(SEPARATOR)

    companion object {
        private const val PAYLOAD_TAG = "MNK1"
        private const val SEPARATOR = "|"

        /** Reads a scanned QR; null when it is not a Mink'a closing code. */
        fun parse(payload: String): ClosingCode? {
            val parts = payload.trim().split(SEPARATOR)
            if (parts.size != 4 || parts[0] != PAYLOAD_TAG) return null
            val code = ClosingCodes.normalize(parts[2]) ?: return null
            return ClosingCode(parts[1], code, parts[3])
        }
    }
}

/** How the viewer got the other person's code: scanned from the QR (6.13) or typed (6.14). */
sealed interface CodeEntry {
    data class Scanned(val payload: String) : CodeEntry

    data class Typed(val text: String) : CodeEntry
}

/** The result of confirming the close. */
sealed interface CloseResult {
    /** The server has the confirmation; [exchange] is [ExchangeStatus.CLOSING] or [ExchangeStatus.COMPLETED]. */
    data class Recorded(val exchange: Exchange) : CloseResult

    /** Confirmed offline with a verified scan (6.15); it is sent when the connection returns. */
    data object PendingSync : CloseResult
}
