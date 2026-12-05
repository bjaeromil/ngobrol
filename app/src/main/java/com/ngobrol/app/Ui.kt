package com.ngobrol.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Red = Color(0xFFD7263D)
val Indigo = Color(0xFF1F2A44)
val Gold = Color(0xFFF4B400)
val Good = Color(0xFF1E8A5A)
val Bad = Color(0xFFC0392B)

@Composable
fun NgobrolTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Red, onPrimary = Color.White, secondary = Color(0xFF9FB0E0), tertiary = Gold,
        background = Color(0xFF121722), surface = Color(0xFF121722), surfaceVariant = Color(0xFF1C2331),
        onBackground = Color(0xFFEEF0F5), onSurface = Color(0xFFEEF0F5), onSurfaceVariant = Color(0xFFA7AEC0),
        outlineVariant = Color(0xFF2A3242),
    ) else lightColorScheme(
        primary = Red, onPrimary = Color.White, secondary = Indigo, tertiary = Gold,
        background = Color.White, surface = Color.White, surfaceVariant = Color(0xFFF6F4F1),
        onBackground = Color(0xFF1B1E26), onSurface = Color(0xFF1B1E26), onSurfaceVariant = Color(0xFF5C6272),
        outlineVariant = Color(0xFFE6E2DC),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

enum class Section { LEARN, PHRASES, PRACTICE, BASICS }

@Composable
fun NgobrolApp(state: AppState, speaker: Speaker) {
    var section by rememberSaveable { mutableStateOf(Section.LEARN) }
    var lessonId by rememberSaveable { mutableStateOf<String?>(null) }
    var scenarioKey by rememberSaveable { mutableStateOf<String?>(null) }
    var practiceScope by rememberSaveable { mutableStateOf("all") }
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    val lesson = LESSONS.firstOrNull { it.id == lessonId }
    val ctx = LocalContext.current
    val photo = remember(state.bgVersion) { Background.load(ctx) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (photo != null) {
            Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = .78f)))
        }
        if (lesson != null) {
            key(lesson.id) {
                LessonScreen(lesson, state, speaker, onClose = { lessonId = null },
                    onNext = { lessonId = if (it.id == lessonId) null else it.id })
            }
        } else {
            BackHandler(enabled = section != Section.LEARN || scenarioKey != null) {
                if (section == Section.PHRASES && scenarioKey != null && !wide) scenarioKey = null
                else section = Section.LEARN
            }
            Column(Modifier.fillMaxSize()) {
                Header(state, speaker, section) { section = it }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (section) {
                        Section.LEARN -> LearnScreen(state, wide) { lessonId = it.id }
                        Section.PHRASES -> PhrasebookScreen(state, speaker, wide, scenarioKey,
                            onOpen = { scenarioKey = it },
                            onPractice = { practiceScope = it; section = Section.PRACTICE })
                        Section.PRACTICE -> PracticeScreen(state, speaker, practiceScope) { practiceScope = it }
                        Section.BASICS -> BasicsScreen(state, speaker)
                    }
                }
            }
        }
    }
}

/* ---------- Header ---------- */

@Composable
fun Header(state: AppState, speaker: Speaker, section: Section, onSection: (Section) -> Unit) {
    val s = state.s
    Column(Modifier.fillMaxWidth().background(Red).statusBarsPadding().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ngobrol", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                if (LocalConfiguration.current.screenWidthDp >= 420)
                    Text(s["sub"], color = Color.White.copy(alpha = .9f), fontSize = 13.sp)
            }
            Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .18f)).padding(3.dp)) {
                Lang.entries.forEach { l ->
                    val on = state.lang == l
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(if (on) Color.White else Color.Transparent)
                            .clickable { state.setLanguage(l) }.sizeIn(minWidth = 44.dp, minHeight = 36.dp)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(l.name, color = if (on) Red else Color.White, fontWeight = FontWeight.ExtraBold) }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .18f))
                    .clickable { state.toggleSlow() }.sizeIn(minHeight = 42.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (state.slow) s["slow"] else s["normal"], color = Color.White, fontWeight = FontWeight.Bold) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp, top = 8.dp)) {
            Section.entries.forEach { sec ->
                val on = sec == section
                val label = when (sec) {
                    Section.LEARN -> s["learn"]; Section.PHRASES -> s["sit"]
                    Section.PRACTICE -> s["quiz"]; Section.BASICS -> s["guida"]
                }
                Row(
                    Modifier.clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .background(if (on) MaterialTheme.colorScheme.background else Color.Transparent)
                        .clickable { onSection(sec) }.sizeIn(minHeight = 44.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = if (on) MaterialTheme.colorScheme.onBackground else Color.White, fontWeight = FontWeight.Bold)
                    if (sec == Section.LEARN && !state.doneToday) {
                        Spacer(Modifier.width(6.dp)); Box(Modifier.size(9.dp).clip(CircleShape).background(Gold))
                    }
                }
            }
        }
        BatikStripe()
    }
    if (!speaker.hasIndonesian) {
        Text(s["noTts"], Modifier.fillMaxWidth().background(Color(0xFFFFF6DA)).padding(12.dp), color = Color(0xFF5A4300), fontSize = 14.sp)
    }
}

@Composable
fun BatikStripe() {
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val u = size.height / 8f * 1.75f
        var x = 0f
        drawRect(Indigo, size = size)
        while (x < size.width) {
            drawRect(Gold, topLeft = Offset(x + 14 * u / 1.75f, 0f), size = Size(4 * u / 1.75f, size.height))
            drawRect(Color.White, topLeft = Offset(x + 32 * u / 1.75f, 0f), size = Size(2 * u / 1.75f, size.height))
            x += 34 * u / 1.75f
        }
    }
}

@Composable
fun Flame(modifier: Modifier) {
    Canvas(modifier) {
        val k = size.width / 48f
        fun p(block: Path.() -> Unit) = Path().apply(block)
        val outer = p {
            moveTo(24 * k, 2 * k); cubicTo(28 * k, 12 * k, 40 * k, 18 * k, 40 * k, 34 * k)
            cubicTo(40 * k, 46 * k, 32 * k, 54 * k, 24 * k, 54 * k); cubicTo(16 * k, 54 * k, 8 * k, 46 * k, 8 * k, 34 * k)
            cubicTo(8 * k, 26 * k, 12 * k, 21 * k, 16 * k, 17 * k); cubicTo(16 * k, 23 * k, 19 * k, 26 * k, 22 * k, 26 * k)
            cubicTo(20 * k, 17 * k, 22 * k, 9 * k, 24 * k, 2 * k); close()
        }
        val inner = p {
            moveTo(24 * k, 26 * k); cubicTo(27 * k, 32 * k, 33 * k, 35 * k, 33 * k, 43 * k)
            cubicTo(33 * k, 48 * k, 29 * k, 52 * k, 24 * k, 52 * k); cubicTo(19 * k, 52 * k, 15 * k, 48 * k, 15 * k, 43 * k)
            cubicTo(15 * k, 38 * k, 18 * k, 35 * k, 20 * k, 33 * k); cubicTo(20 * k, 36 * k, 22 * k, 38 * k, 24 * k, 38 * k)
            cubicTo(23 * k, 33 * k, 23 * k, 29 * k, 24 * k, 26 * k); close()
        }
        drawPath(outer, Gold)
        drawPath(inner, Red)
    }
}

fun scenarioColor(key: String): Color = when (key) {
    "pasar" -> Gold; "resto" -> Red; "dasar" -> Indigo; "jalan" -> Good; "angka" -> Color(0xFFFF8A3D); else -> Color(0xFFE9E5DF)
}

@Composable
fun ScenarioBadge(key: String, size: Int = 48) {
    val bg = scenarioColor(key)
    val fg = if (key == "sehat") Red else Color.White
    val icon: ImageVector? = when (key) {
        "dasar" -> Icons.Filled.Face; "pasar" -> Icons.Filled.ShoppingCart; "resto" -> Icons.Filled.Favorite
        "jalan" -> Icons.Filled.Place; "sehat" -> Icons.Filled.Add; else -> null
    }
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp)).background(bg), contentAlignment = Alignment.Center) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size((size * 0.55f).dp))
        else Text("123", color = fg, fontWeight = FontWeight.ExtraBold, fontSize = (size / 3.4f).sp)
    }
}

@Composable
fun PlayButton(text: String, state: AppState, speaker: Speaker, big: Boolean = false) {
    val sz = if (big) 72.dp else 44.dp
    Box(
        Modifier.size(sz).clip(CircleShape).background(if (big) Indigo else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { speaker.say(text, state.slow) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, state.s["listen"], tint = if (big) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(if (big) 36.dp else 24.dp))
    }
}

@Composable
fun Pill(text: String, color: Color = Indigo, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(color).clickable(onClick = onClick)
            .sizeIn(minHeight = 40.dp).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun Title(text: String, size: Int = 26) {
    Text(text, fontSize = size.sp, fontWeight = FontWeight.ExtraBold, lineHeight = (size * 1.1f).sp, color = MaterialTheme.colorScheme.onBackground)
}

/* ---------- Lessons home ---------- */

@Composable
fun LearnScreen(state: AppState, wide: Boolean, onStart: (Lesson) -> Unit) {
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(0.45f).fillMaxHeight(), contentPadding = PaddingValues(16.dp)) { courseItems(state, onStart) }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp)) {
                StreakPanel(state, onStart)
            }
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item { StreakPanel(state, onStart); Spacer(Modifier.height(20.dp)) }
            courseItems(state, onStart)
        }
    }
}

@Composable
fun StreakPanel(state: AppState, onStart: (Lesson) -> Unit) {
    val s = state.s
    val streak = state.streak
    val done = state.doneToday
    val next = state.nextLesson
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Indigo).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Flame(Modifier.size(52.dp, 60.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text("$streak", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 52.sp)
                Text("${if (streak == 1) s["day1"] else s["days"]} · ${state.xp} ${s["xp"]}", color = Color.White.copy(alpha = .85f), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val monday = java.time.LocalDate.now().minusDays((java.time.LocalDate.now().dayOfWeek.value - 1).toLong())
            for (i in 0..6) {
                val d = monday.plusDays(i.toLong()).toString()
                val on = state.days.contains(d)
                val isToday = d == todayKey()
                Box(
                    Modifier.size(36.dp)
                        .then(if (isToday) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                        .padding(if (isToday) 3.dp else 0.dp).clip(CircleShape)
                        .background(if (on) Gold else Color.White.copy(alpha = .14f)),
                    contentAlignment = Alignment.Center,
                ) { Text(s.week[i], color = if (on) Color(0xFF1B1E26) else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        if (done) s["todayDone"] else if (state.days.isNotEmpty()) s["todayTodo"] else s["todayTodo0"],
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (done) Good.copy(alpha = .14f) else Red.copy(alpha = .10f)).padding(14.dp),
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Red).clickable { onStart(next) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(if (done) s["contMore"] else s["cont"], color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("${next.scenario.title.of(state.lang)} · ${s["lesson"]} ${next.n} — ${next.phrases.first().id}…",
            color = Color.White.copy(alpha = .9f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(14.dp))
    ReminderCard(state)
    Spacer(Modifier.height(14.dp))
    BackgroundCard(state)
    Spacer(Modifier.height(14.dp))
    Text(s["how"], color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
}

@Composable
fun ReminderCard(state: AppState) {
    val s = state.s
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, null, tint = Red)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s["remT"], fontWeight = FontWeight.ExtraBold)
                Text(s["remOn"], fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = state.reminderOn, onCheckedChange = { state.setReminder(it, state.reminderHour) })
        }
        if (state.reminderOn) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s["remAt"], Modifier.weight(1f), fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { state.setReminder(true, (state.reminderHour + 23) % 24) }) { Text("−") }
                Text("%02d:00".format(state.reminderHour), Modifier.padding(horizontal = 12.dp), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                OutlinedButton(onClick = { state.setReminder(true, (state.reminderHour + 1) % 24) }) { Text("+") }
            }
        }
    }
}

@Composable
fun BackgroundCard(state: AppState) {
    val s = state.s
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val hasPhoto = remember(state.bgVersion) { Background.load(ctx) != null }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) { Background.save(ctx, uri) }
                busy = false
                state.backgroundChanged()
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Face, null, tint = Red)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(s["bgT"], fontWeight = FontWeight.ExtraBold)
                Text(s["bgSub"], fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Red),
            ) { Text(if (busy) "…" else if (hasPhoto) s["bgChange"] else s["bgPick"]) }
            if (hasPhoto) OutlinedButton(onClick = { Background.clear(ctx); state.backgroundChanged() }) { Text(s["bgRemove"]) }
        }
    }
}

fun LazyListScope.courseItems(state: AppState, onStart: (Lesson) -> Unit) {
    item { Title(state.s["course"]); Spacer(Modifier.height(6.dp)) }
    SCENARIOS.forEach { sc ->
        item(key = "u-" + sc.key) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ScenarioBadge(sc.key, 34); Spacer(Modifier.width(10.dp))
                Text(sc.title.of(state.lang), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
        items(LESSONS.filter { it.scenario == sc }, key = { it.id }) { l -> LessonRow(l, state, onStart) }
    }
}

@Composable
fun LessonRow(l: Lesson, state: AppState, onStart: (Lesson) -> Unit) {
    val s = state.s
    val done = l.id in state.done
    val isNext = l == state.nextLesson
    Row(
        Modifier.padding(bottom = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(if (isNext) 2.dp else 1.dp, if (isNext) Red else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clickable { onStart(l) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (done) Good else MaterialTheme.colorScheme.background)
                .border(2.dp, if (done) Good else MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, null, tint = Color.White) else Text("${l.n}", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${s["lesson"]} ${l.n}", fontWeight = FontWeight.Bold)
            Text(l.phrases.take(3).joinToString(" · ") { it.id }, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (done) s["redo"] else s["startL"], color = Red, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}

/* ---------- Phrasebook ---------- */

@Composable
fun PhrasebookScreen(
    state: AppState, speaker: Speaker, wide: Boolean, selectedKey: String?,
    onOpen: (String?) -> Unit, onPractice: (String) -> Unit,
) {
    val sc = SCENARIOS.firstOrNull { it.key == selectedKey }
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            ScenarioList(state, selectedKey, Modifier.weight(0.4f).fillMaxHeight()) { onOpen(it) }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.weight(0.6f).fillMaxHeight()) {
                if (sc != null) key(sc.key) { ScenarioDetail(sc, state, speaker, null, onPractice) }
                else Column(Modifier.padding(24.dp)) {
                    Title(state.s["welT"], 32); Spacer(Modifier.height(8.dp))
                    Text(state.s["welP"], color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else {
        if (sc == null) ScenarioList(state, null, Modifier.fillMaxSize()) { onOpen(it) }
        else key(sc.key) { ScenarioDetail(sc, state, speaker, { onOpen(null) }, onPractice) }
    }
}

@Composable
fun ScenarioList(state: AppState, selected: String?, modifier: Modifier, onOpen: (String) -> Unit) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(SCENARIOS, key = { it.key }) { sc ->
            val learned = sc.phrases.count { it.id in state.learned }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(if (sc.key == selected) 2.dp else 1.dp, if (sc.key == selected) Red else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .clickable { onOpen(sc.key) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScenarioBadge(sc.key); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(sc.title.of(state.lang), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Text(sc.sub.of(state.lang), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("$learned/${sc.phrases.size}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenarioDetail(sc: Scenario, state: AppState, speaker: Speaker, onBack: (() -> Unit)?, onPractice: (String) -> Unit) {
    val s = state.s
    val lang = state.lang
    var playing by remember { mutableIntStateOf(-1) }
    fun playFrom(i: Int) {
        if (i >= sc.dialog.size) { playing = -1; return }
        playing = i
        speaker.say(sc.dialog[i].id, state.slow) { if (playing == i) playFrom(i + 1) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        if (onBack != null) item {
            TextButton(onClick = onBack) { Text(s["all"], color = Red, fontWeight = FontWeight.ExtraBold) }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScenarioBadge(sc.key, 64); Spacer(Modifier.width(14.dp))
                Column {
                    Title(sc.title.of(lang), 30)
                    Text(sc.sub.of(lang), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(rich(sc.tip.of(lang)), Modifier.padding(vertical = 14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Gold.copy(alpha = .16f)).padding(14.dp), fontSize = 15.sp)
            Row(Modifier.padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Title(s["phr"], 22); Spacer(Modifier.width(10.dp)); Pill(s["train"]) { onPractice(sc.key) }
            }
        }
        items(sc.phrases, key = { "p-" + it.id }) { p ->
            val on = p.id in state.learned
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.id, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text(p.tr(lang), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PlayButton(p.id, state, speaker)
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(if (on) Gold else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { state.setLearned(p.id, !on) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Star, s["mark"], tint = if (on) Color(0xFF1B1E26) else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (sc.dialog.isNotEmpty()) {
            item {
                Row(Modifier.padding(top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Title(s["dlg"], 22); Spacer(Modifier.width(10.dp)); Pill(s["playAll"]) { playFrom(0) }
                }
            }
            items(sc.dialog.size) { i ->
                Bubble(sc.dialog[i], lang, s, playing == i) { playing = -1; speaker.say(sc.dialog[i].id, state.slow) }
                Spacer(Modifier.height(10.dp))
            }
        }
        item {
            Title(s["words"], 22)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sc.vocab.forEach { v ->
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { speaker.say(v.id, state.slow) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(v.id, fontWeight = FontWeight.ExtraBold)
                        Text(v.tr(lang), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun Bubble(line: Line, lang: Lang, s: Strings, highlight: Boolean, text: String = line.id, onClick: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (line.isMe) Alignment.CenterEnd else Alignment.CenterStart) {
        val shape = RoundedCornerShape(18.dp, 18.dp, if (line.isMe) 6.dp else 18.dp, if (line.isMe) 18.dp else 6.dp)
        Column(
            Modifier.fillMaxWidth(0.85f).wrapContentWidth(if (line.isMe) Alignment.End else Alignment.Start)
                .clip(shape).background(if (line.isMe) Indigo else MaterialTheme.colorScheme.surfaceVariant)
                .then(if (highlight) Modifier.border(3.dp, Gold, shape) else Modifier)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val c = if (line.isMe) Color.White else MaterialTheme.colorScheme.onSurface
            Text(if (line.isMe) s["you"] else line.who, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = c.copy(alpha = .75f))
            Text(text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = c)
            Text(line.tr(lang), fontSize = 14.sp, color = c.copy(alpha = .8f))
        }
    }
}

/* ---------- Practice quiz ---------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(state: AppState, speaker: Speaker, scope: String, onScope: (String) -> Unit) {
    val s = state.s
    val lang = state.lang
    var toId by rememberSaveable { mutableStateOf(true) }
    var okCount by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    var run by rememberSaveable { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var picked by remember(round, scope) { mutableIntStateOf(-1) }
    val q = remember(round, scope) {
        val pool = if (scope == "all") ALL_PHRASES else SCENARIOS.first { it.key == scope }.phrases
        val a = pool.random()
        val others = (if (pool.size >= 4) pool else ALL_PHRASES).filter { it != a }.shuffled().take(3)
        a to (others + a).shuffled()
    }
    val (answer, opts) = q
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = scope == "all", onClick = { onScope("all") }, label = { Text(s["allSc"]) })
            SCENARIOS.forEach { sc ->
                FilterChip(selected = scope == sc.key, onClick = { onScope(sc.key) }, label = { Text(sc.title.of(lang)) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = toId, onClick = { toId = true; round++ }, label = { Text(s["dir1"]) })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = !toId, onClick = { toId = false; round++ }, label = { Text(s["dir2"]) })
            Spacer(Modifier.weight(1f))
            Text("$okCount/$total · ${s["streak"]} $run", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(20.dp)) {
                Text(if (toId) s["askTo"] else s["askFrom"], fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Title(if (toId) answer.tr(lang) else answer.id, 30)
                if (!toId) { Spacer(Modifier.height(10.dp)); PlayButton(answer.id, state, speaker) }
                Spacer(Modifier.height(16.dp))
                opts.forEachIndexed { i, o ->
                    val st = when { picked < 0 -> 0; o == answer -> 1; i == picked -> 2; else -> 0 }
                    OptionButton(if (toId) o.id else o.tr(lang), st, enabled = picked < 0) {
                        picked = i; total++
                        if (o == answer) { okCount++; run++; state.setLearned(answer.id, true) } else run = 0
                        speaker.say(answer.id, state.slow)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (picked >= 0) {
                    Text(if (opts[picked] == answer) s["right"] else "${s["almost"]} «${answer.id}» = ${answer.tr(lang)}", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { round++ }, colors = ButtonDefaults.buttonColors(containerColor = Red)) { Text(s["next"]) }
                }
            }
        }
    }
}

/** st: 0 neutral, 1 correct, 2 wrong */
@Composable
fun OptionButton(text: String, st: Int, enabled: Boolean, onClick: () -> Unit) {
    val border = when (st) { 1 -> Good; 2 -> Bad; else -> MaterialTheme.colorScheme.outlineVariant }
    val bg = when (st) { 1 -> Good.copy(alpha = .14f); 2 -> Bad.copy(alpha = .14f); else -> MaterialTheme.colorScheme.background }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg)
            .border(BorderStroke(2.dp, border), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick).sizeIn(minHeight = 52.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

/* ---------- Basics ---------- */

@Composable
fun BasicsScreen(state: AppState, speaker: Speaker) {
    val g = state.s.guide
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Title(g.title, 32)
            Spacer(Modifier.height(8.dp))
            Text(g.intro)
            Spacer(Modifier.height(12.dp))
            g.rows.forEach { r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r[0], Modifier.width(76.dp), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(r[1], Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp)
                    Pill(r[2]) { speaker.say(r[2].substringBefore(" →"), state.slow) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Spacer(Modifier.height(24.dp))
            Title(g.grammarTitle, 22)
            g.grammar.forEach { Text(rich("•  $it"), Modifier.padding(top = 10.dp)) }
            Spacer(Modifier.height(24.dp))
            Title(g.mannersTitle, 22)
            g.manners.forEach { Text("•  $it", Modifier.padding(top = 10.dp)) }
            Spacer(Modifier.height(40.dp))
        }
    }
}
