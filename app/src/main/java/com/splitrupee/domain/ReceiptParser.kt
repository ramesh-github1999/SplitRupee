package com.splitrupee.domain

/** What we could work out from the text of a payment screenshot or bill. Any field can be null. */
data class ParsedReceipt(
    val amountPaise: Long?,
    /** What the payment was for: usually the shop or person paid, or a note from the screenshot. */
    val description: String?,
    /** Name text found next to "paid by" / "from" etc. Matched against group members by the caller. */
    val payerName: String?,
) {
    /** We need at least an amount to be useful; otherwise tell the user to fill things in by hand. */
    val understood: Boolean get() = amountPaise != null
}

/**
 * Reads the text found in a screenshot (UPI apps like GPay, PhonePe, Paytm; food-delivery or shop
 * receipts) and guesses amount, what it was for, and who paid. It only guesses: the user always
 * checks and edits the result.
 */
object ReceiptParser {

    private val currencyAmount = Regex(
        """(?:₹|\bRs\.?|\bINR|\bRupees?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )
    private val bareAmount = Regex("""^\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)\s*$""")
    private val amountKeywords = Regex(
        """total|amount|paid|payable|debited|grand|bill|to pay|net|sent""",
        RegexOption.IGNORE_CASE,
    )
    private val notAmountLine = Regex(
        """transaction|txn|upi|ref|utr|order id|id:|phone|mobile|a/c|account|\bdate\b|invoice|gst|tax|discount|saved|cashback|reward|fee""",
        RegexOption.IGNORE_CASE,
    )

    private val payeePatterns = listOf(
        Regex("""^(?:paid|sent|payment|money sent|transferred)\s+to\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^(?:paid\s+at|payment\s+at|order(?:ed)?\s+from|from\s+restaurant|restaurant|merchant|store)\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^to\s*:\s*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^to\s+([A-Za-z].*)$""", RegexOption.IGNORE_CASE),
    )
    private val payerPatterns = listOf(
        Regex("""^(?:paid|sent|payment|debited)\s+(?:by|from)\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^from\s*:\s*(.*)$""", RegexOption.IGNORE_CASE),
        Regex("""^from\s+([A-Za-z].*)$""", RegexOption.IGNORE_CASE),
        Regex("""^(?:payer|sender)\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE),
    )
    private val notePatterns = listOf(
        Regex("""^(?:note|remarks?|message|description|for|payment\s+for|purpose)\s*:\s*(.*)$""", RegexOption.IGNORE_CASE),
    )

    /** Lines that never name a person or shop. */
    private val junkName = Regex(
        """^(?:completed|successful|success|payment|paid|sent|received|google pay|gpay|phonepe|paytm|upi|bhim|pay again|share|done|view details|split|details|bank|powered by|banking name|transaction.*|upi (?:id|ref).*|\d[\d\s-]*)$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String): ParsedReceipt {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ParsedReceipt(null, null, null)

        val amount = findAmount(lines)
        val payer = findByPatterns(lines, payerPatterns)
        val note = findByPatterns(lines, notePatterns)
        val payee = findByPatterns(lines, payeePatterns)
        val description = (note ?: payee)?.let(::cleanName)
        return ParsedReceipt(amount, description, payer?.let(::cleanName))
    }

    private fun findAmount(lines: List<String>): Long? {
        data class Candidate(val paise: Long, val score: Int, val order: Int)
        val found = mutableListOf<Candidate>()

        lines.forEachIndexed { i, line ->
            if (notAmountLine.containsMatchIn(line) && !line.contains('₹')) return@forEachIndexed
            val context = line + " " + (lines.getOrNull(i - 1) ?: "")
            val keywordBoost = if (amountKeywords.containsMatchIn(context)) 3 else 0

            for (m in currencyAmount.findAll(line)) {
                Money.parse(m.groupValues[1])?.takeIf { it > 0 }?.let {
                    found += Candidate(it, 2 + keywordBoost + (if (line.trim().length <= 14) 2 else 0), i)
                }
            }
            // A screenshot often shows the amount big on its own line, e.g. "₹ 450" got read as "450".
            bareAmount.matchEntire(line)?.let { m ->
                val digits = m.groupValues[1].replace(",", "")
                if (digits.length <= 7) {
                    Money.parse(digits)?.takeIf { it > 0 }?.let {
                        found += Candidate(it, keywordBoost + (if (line.contains('.')) 1 else 0), i)
                    }
                }
            }
        }
        if (found.isEmpty()) return null
        return found.sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.order }).first().paise
    }

    private fun findByPatterns(lines: List<String>, patterns: List<Regex>): String? {
        for (pattern in patterns) {
            lines.forEachIndexed { i, line ->
                val m = pattern.matchEntire(line) ?: return@forEachIndexed
                val sameLine = cleanName(m.groupValues[1])
                if (sameLine.isNotEmpty() && !junkName.matches(sameLine)) return sameLine
                // Name is on the next line ("Paid to" / "Rahul Sharma").
                val next = lines.getOrNull(i + 1)?.let(::cleanName)
                if (next != null && next.isNotEmpty() && !junkName.matches(next) &&
                    !currencyAmount.containsMatchIn(next) && !bareAmount.matches(next)
                ) return next
            }
        }
        return null
    }

    private fun cleanName(s: String): String =
        s.replace(Regex("""\s*[|•·]\s*.*$"""), "")      // "Swiggy • 9876543210"
            .replace(Regex("""\s*\(.*?\)\s*"""), " ")    // "(UPI ID)"
            .replace(Regex("""\S+@\S+"""), "")            // UPI ids like name@oksbi
            .replace(Regex("""\+?\d[\d\s-]{7,}"""), "")   // phone numbers
            .replace(Regex("""[^\p{L}\p{N}&'.\- ]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(60)

    /** Finds the group member whose name best matches text like "RAHUL SHARMA". */
    fun matchMember(name: String?, members: List<Member>): Member? {
        if (name.isNullOrBlank()) return null
        val n = name.lowercase()
        members.firstOrNull { it.name.lowercase() == n }?.let { return it }
        return members.firstOrNull { m ->
            val first = m.name.lowercase().trim().substringBefore(' ')
            first.length >= 2 && (n.split(' ').contains(first) || n.contains(m.name.lowercase()))
        }
    }
}
