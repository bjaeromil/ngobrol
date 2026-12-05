package com.ngobrol.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import java.text.Normalizer
import kotlin.math.ceil

enum class Lang { EN, IT }

/** A text in English and Italian. */
data class Tr(val en: String, val it: String) {
    fun of(l: Lang) = if (l == Lang.EN) en else it
}

/** An Indonesian phrase with its English and Italian meaning. */
data class Phrase(val id: String, val en: String, val it: String) {
    fun tr(l: Lang) = if (l == Lang.EN) en else it
}

/** One line of a dialogue; who == "me" is the learner. */
data class Line(val who: String, val id: String, val en: String, val it: String) {
    fun tr(l: Lang) = if (l == Lang.EN) en else it
    val isMe get() = who == "me"
}

data class Scenario(
    val key: String,
    val title: Tr,
    val sub: Tr,
    val tip: Tr,
    val phrases: List<Phrase>,
    val dialog: List<Line>,
    val vocab: List<Phrase>,
)

data class Guide(
    val title: String,
    val intro: String,
    val head: List<String>,
    val rows: List<List<String>>,
    val grammarTitle: String,
    val grammar: List<String>,
    val mannersTitle: String,
    val manners: List<String>,
)

data class Lesson(val id: String, val scenario: Scenario, val n: Int, val phrases: List<Phrase>)

/** Each situation is split into lessons of about six phrases. */
val LESSONS: List<Lesson> = SCENARIOS.flatMap { sc ->
    val n = sc.phrases.size
    val parts = ceil(n / 6.0).toInt()
    val size = ceil(n / parts.toDouble()).toInt()
    (0 until parts).map { i -> Lesson("${sc.key}-${i + 1}", sc, i + 1, sc.phrases.drop(i * size).take(size)) }
}

val ALL_PHRASES: List<Phrase> = SCENARIOS.flatMap { it.phrases }

class Strings(val lang: Lang) {
    private val map = if (lang == Lang.EN) UI_EN else UI_IT
    operator fun get(key: String): String = map[key] ?: key
    val week: List<String> = if (lang == Lang.EN) WEEK_EN else WEEK_IT
    val guide: Guide = if (lang == Lang.EN) GUIDE_EN else GUIDE_IT
}

/** Lowercase, no accents, no punctuation: used to compare answers. */
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9 ]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

fun lev(a: String, b: String): Int {
    var prev = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val cur = IntArray(b.length + 1)
        cur[0] = i
        for (j in 1..b.length) {
            cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        prev = cur
    }
    return prev[b.length]
}

/** Turns the little <b> and <i> tags used in the content into styled text. */
fun rich(s: String): AnnotatedString = buildAnnotatedString {
    val re = Regex("<(/?)([bi])>")
    var bold = 0
    var italic = 0
    var last = 0
    fun flush(end: Int) {
        if (end <= last) return
        val text = s.substring(last, end)
        val style = SpanStyle(
            fontWeight = if (bold > 0) FontWeight.Bold else null,
            fontStyle = if (italic > 0) FontStyle.Italic else null,
        )
        if (bold > 0 || italic > 0) {
            pushStyle(style); append(text); pop()
        } else append(text)
    }
    for (m in re.findAll(s)) {
        flush(m.range.first)
        val closing = m.groupValues[1] == "/"
        val d = if (closing) -1 else 1
        if (m.groupValues[2] == "b") bold = maxOf(0, bold + d) else italic = maxOf(0, italic + d)
        last = m.range.last + 1
    }
    flush(s.length)
}
