package ir.darsyar.domain

private fun digits(s: String) =
    s.map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")

private val start =
    Regex("""(?im)^\s*(?:(?:question|q|سوال|سؤال)\s*)?([0-9]{1,3})[.)\-:٫‌]\s*(?=\S)""")
private val answer = Regex("""(?i)(?:^|\s)(?:answer|ans|پاسخ(?: صحیح)?|جواب)\s*[:：]\s*""")
private val keyHeader =
    Regex("""(?im)^\s*(?:answer\s*key|answers|پاسخنامه|پاسخ‌نامه|کلید پاسخ)\s*[:：]?\s*$""")

fun parseSheet(raw: String): List<Entry> {
    val parts = digits(raw).replace("\r", "").split(keyHeader, limit = 2)
    fun blocks(s: String): List<Pair<String, String>> {
        val marks = start.findAll(s).toList()
        return marks.mapIndexed { i, m ->
            m.groupValues[1] to
                s.substring(m.range.last + 1, marks.getOrNull(i + 1)?.range?.first ?: s.length)
                    .trim()
        }
    }
    val questions =
        blocks(parts.first()).ifEmpty {
            parts
                .first()
                .lines()
                .filter { it.substringBefore("Answer:").trim().lastOrNull() in listOf('?', '؟') }
                .map { "" to it }
        }
    val keys = blocks(parts.getOrNull(1).orEmpty()).groupBy({ it.first }, { it.second })
    val counts = questions.groupingBy { it.first }.eachCount()
    return questions.mapNotNull { (number, text) ->
        val pair = text.split(answer, limit = 2)
        val front = pair.first().trim()
        val back =
            pair.getOrNull(1)?.trim()
                ?: keys[number]?.singleOrNull()?.takeIf { counts[number] == 1 }.orEmpty()
        if (front.isEmpty()) null
        else
            Entry(
                kind = Kind.QUESTION,
                front = front,
                back = back,
                status = if (back.isEmpty()) 0 else 1,
            )
    }
}

fun answerMatches(input: String, key: String): Boolean {
    fun clean(s: String) =
        digits(s)
            .trim()
            .lowercase()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('’', '\'')
            .replace(Regex("""\s+"""), " ")
    return input.isNotBlank() && key.split("||").any { clean(input) == clean(it) }
}

fun grade(correct: Int, count: Int): String {
    require(count > 0 && correct in 0..count)
    return java.math
        .BigDecimal(correct * 20L)
        .divide(java.math.BigDecimal(count), 2, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}
