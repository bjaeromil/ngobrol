package com.ngobrol.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class Kind { NEW, LISTEN, READ, BUILD, TYPE, DICT, SPEAK, GAP }
enum class Phase { ASK, RESULT, FINISHED }

data class Step(val kind: Kind, val p: Phrase? = null, val line: Int = -1, val again: Boolean = false)

class StepData(
    val opts: List<Phrase> = emptyList(),
    val tiles: List<String> = emptyList(),
    val gapTarget: String = "",
    val gapOpts: List<String> = emptyList(),
    val gapShown: String = "",
)

private val PUNCT = Regex("[!?.,…/]")
private val SPACES = Regex("\\s+")

private fun words(s: String) = s.replace(PUNCT, " ").split(SPACES).filter { it.isNotBlank() }

/** New phrases first, then every phrase again in a different kind of exercise, then a dialogue to complete. */
fun buildSteps(l: Lesson): List<Step> {
    val steps = mutableListOf<Step>()
    fun wc(p: Phrase) = norm(p.id).split(" ").size
    l.phrases.forEach { steps += Step(Kind.NEW, it) }
    val kinds = listOf(Kind.LISTEN, Kind.BUILD, Kind.READ, Kind.TYPE, Kind.SPEAK, Kind.DICT)
    l.phrases.shuffled().forEachIndexed { i, p ->
        var k = kinds[i % kinds.size]
        if (k == Kind.BUILD && wc(p) < 2) k = Kind.LISTEN
        if ((k == Kind.TYPE || k == Kind.DICT) && wc(p) > 5) k = Kind.BUILD
        steps += Step(k, p)
    }
    steps += Step(Kind.SPEAK, l.phrases.last())
    val mine = l.scenario.dialog.withIndex().filter { it.value.isMe && norm(it.value.id).split(" ").size > 1 }
    if (mine.isNotEmpty()) steps += Step(Kind.GAP, line = mine[(l.n - 1) % mine.size].index)
    return steps
}

private fun others(p: Phrase, sc: Scenario, k: Int = 3): List<Phrase> {
    var pool = sc.phrases.filter { it != p }
    if (pool.size < k) pool = pool + ALL_PHRASES.filter { it != p && it !in pool }
    return pool.shuffled().take(k)
}

fun makeData(step: Step, l: Lesson): StepData {
    val sc = l.scenario
    val p = step.p
    return when (step.kind) {
        Kind.LISTEN, Kind.READ -> StepData(opts = (others(p!!, sc) + p).shuffled())
        Kind.BUILD -> {
            val w = words(p!!.id)
            val have = w.map { norm(it) }.toSet()
            val extra = others(p, sc, 6).flatMap { words(it.id) }
                .filter { it.length > 1 && norm(it) !in have }.distinct().shuffled().take(2)
            StepData(tiles = (w + extra).shuffled())
        }
        Kind.GAP -> {
            val line = sc.dialog[step.line]
            val ws = line.id.split(SPACES)
            val gi = ws.indices.maxBy { norm(ws[it]).length }
            val target = ws[gi].replace(PUNCT, "")
            val pool = sc.dialog.flatMap { it.id.split(SPACES) }.map { it.replace(PUNCT, "") }
                .filter { it.length > 2 && norm(it) != norm(target) }.distinct()
            val shown = ws.mapIndexed { i, w -> if (i == gi) "____" + w.replace(target, "") else w }.joinToString(" ")
            StepData(gapTarget = target, gapOpts = (pool.shuffled().take(2) + target).shuffled(), gapShown = shown)
        }
        else -> StepData()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonScreen(lesson: Lesson, state: AppState, speaker: Speaker, onClose: () -> Unit, onNext: (Lesson) -> Unit) {
    val s = state.s
    val lang = state.lang
    val sc = lesson.scenario
    val steps = remember { mutableStateListOf<Step>().apply { addAll(buildSteps(lesson)) } }
    val retried = remember { mutableSetOf<Int>() }
    var index by remember { mutableIntStateOf(0) }
    var ok by remember { mutableIntStateOf(0) }
    var tot by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(Phase.ASK) }
    var fbOk by remember { mutableStateOf(false) }
    var fbTypo by remember { mutableStateOf(false) }
    var fbText by remember { mutableStateOf("") }

    val step = steps[index]
    val data = remember(index) { makeData(steps[index], lesson) }
    var picked by remember(index) { mutableIntStateOf(-1) }
    val answer = remember(index) { mutableStateListOf<Int>() }
    var typed by remember(index) { mutableStateOf("") }
    var micMsg by remember(index) { mutableStateOf("") }
    var micGood by remember(index) { mutableStateOf(false) }

    BackHandler { speaker.stop(); onClose() }

    LaunchedEffect(index) {
        val st = steps[index]
        if (st.kind == Kind.NEW || st.kind == Kind.LISTEN || st.kind == Kind.DICT || st.kind == Kind.SPEAK) {
            var waited = 0
            while (!speaker.ready && waited < 3000) { delay(150); waited += 150 }
            st.p?.let { speaker.say(it.id, state.slow) }
        }
    }

    fun result(right: Boolean, shown: String, typo: Boolean = false) {
        val st = steps[index]
        if (!st.again) { tot++; if (right) ok++ }
        if (!right && !st.again && index !in retried) { retried += index; steps += st.copy(again = true) }
        if (right) st.p?.let { state.setLearned(it.id, true) }
        fbOk = right; fbTypo = typo; fbText = shown; phase = Phase.RESULT
        val audio = st.p?.id ?: if (st.kind == Kind.GAP) sc.dialog[st.line].id else null
        if (audio != null) speaker.say(audio, state.slow)
    }

    fun advance() {
        val st = steps[index]
        if (phase == Phase.ASK && (st.kind == Kind.NEW || st.kind == Kind.SPEAK)) {
            if (st.kind == Kind.SPEAK && !st.again) { tot++; ok++ }
            st.p?.let { state.setLearned(it.id, true) }
        }
        if (index + 1 >= steps.size) {
            speaker.stop()
            state.finishLesson(lesson.id, ok)
            phase = Phase.FINISHED
        } else {
            index++
            phase = Phase.ASK
        }
    }

    fun check() {
        val st = steps[index]
        val p = st.p ?: return
        when (st.kind) {
            Kind.BUILD -> result(norm(answer.joinToString(" ") { data.tiles[it] }) == norm(p.id), p.id)
            Kind.TYPE, Kind.DICT -> {
                val a = norm(typed)
                val t = norm(p.id)
                when {
                    a == t -> result(true, p.id)
                    lev(a, t) <= maxOf(1, t.length / 8) -> result(true, p.id, typo = true)
                    else -> result(false, p.id)
                }
            }
            else -> {}
        }
    }

    val recognizer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val alts = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val target = norm(steps[index].p?.id ?: "").split(" ")
        if (alts.isNullOrEmpty() || target.isEmpty()) return@rememberLauncherForActivityResult
        val best = alts.maxOf { a ->
            val heard = norm(a).split(" ").toSet()
            target.count { it in heard }.toDouble() / target.size
        }
        if (best >= 0.6) { micGood = true; micMsg = s["micGood"] }
        else { micGood = false; micMsg = s["micTry"] + " «" + alts.first() + "»" }
    }

    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, s["micPrompt"])
        try {
            speaker.stop()
            recognizer.launch(intent)
        } catch (e: ActivityNotFoundException) {
            micMsg = s["noMic"]
        }
    }

    val progress = if (phase == Phase.FINISHED) 1f else index.toFloat() / steps.size

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        // top bar: close + progress
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { speaker.stop(); onClose() }) { Icon(Icons.Filled.Close, s["close"]) }
                Spacer(Modifier.width(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(50)),
                    color = Gold, trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }

        // body
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp)) {
                if (phase == Phase.FINISHED) {
                    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Flame(Modifier.size(90.dp, 104.dp))
                        Spacer(Modifier.height(10.dp))
                        Title(s["fin"], 34)
                        Text("${state.streak}", color = Red, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
                        Text(if (state.streak == 1) s["day1"] else s["days"], fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("$ok/$tot ${s["finAcc"]} · +${10 + ok} ${s["xp"]}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 18.sp)
                    }
                } else {
                    val kindLabel = when (step.kind) {
                        Kind.NEW -> "kNew"; Kind.LISTEN -> "kListen"; Kind.READ -> "kRead"; Kind.BUILD -> "kBuild"
                        Kind.TYPE -> "kType"; Kind.DICT -> "kDict"; Kind.SPEAK -> "kSpeak"; Kind.GAP -> "kGap"
                    }
                    Text(s[kindLabel], fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    Spacer(Modifier.height(14.dp))
                    val p = step.p
                    when (step.kind) {
                        Kind.NEW -> if (p != null) {
                            BigId(p.id); Translation(p.tr(lang))
                            AudioRow(p.id, state, speaker)
                            Text(s["sayIt"], fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Kind.LISTEN, Kind.READ -> if (p != null) {
                            if (step.kind == Kind.LISTEN) AudioRow(p.id, state, speaker) else { BigId(p.id); Spacer(Modifier.height(18.dp)) }
                            data.opts.forEachIndexed { i, o ->
                                val st = when { picked < 0 -> 0; o == p -> 1; i == picked -> 2; else -> 0 }
                                OptionButton(o.tr(lang), st, enabled = phase == Phase.ASK) {
                                    picked = i; result(o == p, "${p.id} = ${p.tr(lang)}")
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        Kind.BUILD -> if (p != null) {
                            Text(p.tr(lang), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            FlowRow(
                                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                answer.forEachIndexed { j, ti ->
                                    Tile(data.tiles[ti], enabled = phase == Phase.ASK) { answer.removeAt(j) }
                                }
                            }
                            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(Modifier.height(18.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                data.tiles.forEachIndexed { i, w ->
                                    Tile(w, enabled = phase == Phase.ASK && i !in answer, faded = i in answer) { answer.add(i) }
                                }
                            }
                        }
                        Kind.TYPE, Kind.DICT -> if (p != null) {
                            if (step.kind == Kind.TYPE) { Text(p.tr(lang), fontSize = 22.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(16.dp)) }
                            else AudioRow(p.id, state, speaker)
                            OutlinedTextField(
                                value = typed, onValueChange = { typed = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = phase == Phase.ASK,
                                placeholder = { Text(s["typeHere"]) },
                                textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) check() }),
                            )
                        }
                        Kind.SPEAK -> if (p != null) {
                            BigId(p.id); Translation(p.tr(lang))
                            AudioRow(p.id, state, speaker)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(72.dp).clip(CircleShape).background(Red).clickable { listen() },
                                    contentAlignment = Alignment.Center,
                                ) { Text(s["mic"], color = Color.White, fontWeight = FontWeight.ExtraBold) }
                                Spacer(Modifier.width(14.dp))
                                Text(micMsg.ifEmpty { s["sayIt"] }, fontWeight = FontWeight.Bold,
                                    color = if (micGood) Good else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Kind.GAP -> {
                            val from = maxOf(0, step.line - 2)
                            for (i in from..step.line) {
                                val ln = sc.dialog[i]
                                Bubble(ln, lang, s, false, text = if (i == step.line) data.gapShown else ln.id)
                                Spacer(Modifier.height(10.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                data.gapOpts.forEachIndexed { i, w ->
                                    val st = when { picked < 0 -> 0; w == data.gapTarget -> 1; i == picked -> 2; else -> 0 }
                                    Box(Modifier.widthIn(min = 120.dp)) {
                                        OptionButton(w, st, enabled = phase == Phase.ASK) {
                                            picked = i; result(w == data.gapTarget, sc.dialog[step.line].id)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        // footer
        val footBg = when {
            phase == Phase.RESULT && fbOk -> Good.copy(alpha = .14f)
            phase == Phase.RESULT -> Bad.copy(alpha = .14f)
            else -> MaterialTheme.colorScheme.background
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.fillMaxWidth().background(footBg), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 684.dp).fillMaxWidth().padding(16.dp)) {
                when (phase) {
                    Phase.FINISHED -> {
                        BigButton(s["finNext"]) { onNext(state.nextLesson) }
                        Spacer(Modifier.height(10.dp))
                        BigButton(s["finBack"], secondary = true) { onClose() }
                    }
                    Phase.RESULT -> {
                        Text(
                            (if (fbOk) (if (fbTypo) s["typo"] else s["ok"]) else s["wrong"]) + "  " + fbText,
                            color = if (fbOk) Good else Bad, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        BigButton(s["goOn"]) { advance() }
                    }
                    Phase.ASK -> when (step.kind) {
                        Kind.NEW -> BigButton(s["goOn"]) { advance() }
                        Kind.SPEAK -> BigButton(if (micGood) s["goOn"] else s["saidIt"]) { advance() }
                        Kind.BUILD -> BigButton(s["check"], enabled = answer.isNotEmpty()) { check() }
                        Kind.TYPE, Kind.DICT -> BigButton(s["check"], enabled = typed.isNotBlank()) { check() }
                        else -> Spacer(Modifier.height(54.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BigId(text: String) {
    Text(text, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
}

@Composable
private fun Translation(text: String) {
    Text(text, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun AudioRow(text: String, state: AppState, speaker: Speaker) {
    Row(Modifier.padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        PlayButton(text, state, speaker, big = true)
        Spacer(Modifier.width(12.dp))
        Pill(state.s["slowBtn"]) { speaker.say(text, slow = true) }
    }
}

@Composable
private fun Tile(text: String, enabled: Boolean, faded: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (faded) .3f else 1f))
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .sizeIn(minHeight = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (faded) .3f else 1f))
    }
}

@Composable
private fun BigButton(text: String, secondary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = if (secondary) ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface,
        ) else ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White),
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
}
