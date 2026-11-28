package com.trinitybytes.minka.features.exchanges.domain

/** What kind of contact data a chat draft seems to contain (D12). */
enum class ContactKind {
    PHONE,
    EMAIL,
}

/**
 * Spots a phone number or an email address in a chat draft, so the chat can warn gently before sending (D12,
 * Figma 7.07). It only warns: sending stays allowed. Times ("10:00"), dates, prices and counts are not phones,
 * so a phone needs at least [MIN_PHONE_DIGITS] digits in one run.
 */
object ContactData {
    const val MIN_PHONE_DIGITS = 7

    private val email = Regex("""[\p{L}\d._%+-]+@[\p{L}\d-]+(\.[\p{L}\d-]+)+""")

    /** Digits joined by spaces, dots, dashes or parentheses, optionally after "+". */
    private val digitRun = Regex("""\+?\(?\d(?:[\s.()-]{0,2}\d)+""")

    /** The first contact data in [text], by position; null when there is none. */
    fun detect(text: String): ContactKind? {
        val mail = email.find(text)
        val phone = digitRun.findAll(text).firstOrNull { run -> run.value.count(Char::isDigit) >= MIN_PHONE_DIGITS }
        return when {
            mail == null && phone == null -> null
            phone == null -> ContactKind.EMAIL
            mail == null -> ContactKind.PHONE
            mail.range.first <= phone.range.first -> ContactKind.EMAIL
            else -> ContactKind.PHONE
        }
    }
}
