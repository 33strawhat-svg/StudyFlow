package com.studyflow

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class FlashCard(@PrimaryKey(autoGenerate = true) val id: Long = 0, val docId: String,
    val front: String, val back: String, val box: Int = 0, val due: Long = 0)
@Entity data class Score(@PrimaryKey(autoGenerate = true) val id: Long = 0, val docId: String,
    val correct: Int, val total: Int, val time: Long = System.currentTimeMillis())
data class Question(val text: String, val options: List<String>, val answer: Int, val why: String)

@Dao interface StudyDao {
    @Query("SELECT * FROM FlashCard WHERE docId = :doc ORDER BY due, id") fun cards(doc: String): Flow<List<FlashCard>>
    @Query("SELECT * FROM Score WHERE docId = :doc ORDER BY time DESC") fun scores(doc: String): Flow<List<Score>>
    @Insert suspend fun add(cards: List<FlashCard>)
    @Update suspend fun update(card: FlashCard)
    @Insert suspend fun add(score: Score)
    @Query("DELETE FROM FlashCard WHERE docId = :doc") suspend fun deleteCards(doc: String)
    @Query("DELETE FROM Score WHERE docId = :doc") suspend fun deleteScores(doc: String)
}
@Database(entities = [FlashCard::class, Score::class], version = 1, exportSchema = false)
abstract class StudyDb : RoomDatabase() { abstract fun dao(): StudyDao }

private val DAYS = listOf(0, 1, 3, 7, 14, 30)
fun reviewed(c: FlashCard, known: Boolean): FlashCard {
    val box = if (known) minOf(c.box + 1, 5) else 0
    return c.copy(box = box, due = System.currentTimeMillis() + DAYS[box] * 86_400_000L)
}

@Composable
fun ColumnScope.StudyScreen(vm: MainViewModel, doc: Doc, mode: String, close: () -> Unit) {
    BackHandler(onBack = close)
    val body = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content)
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = close) { Text("Back to document") }
        if (mode == "quiz") Quiz(vm, doc, body) else Cards(vm, doc, body)
    }
}

@Composable
private fun Quiz(vm: MainViewModel, doc: Doc, body: androidx.compose.ui.text.TextStyle) {
    val scores by remember(doc.id) { vm.study.scores(doc.id) }.collectAsState(emptyList())
    val quiz = vm.quiz
    var index by remember(quiz) { mutableIntStateOf(0) }
    var picked by remember(quiz) { mutableStateOf<Int?>(null) }
    var missed by remember(quiz) { mutableStateOf(emptyList<Question>()) }
    val q = quiz.getOrNull(index)
    if (q == null) {
        if (quiz.isNotEmpty()) {
            Text("Score: ${quiz.size - missed.size} / ${quiz.size}", style = MaterialTheme.typography.headlineMedium)
            missed.forEach { Text("${it.text}\nAnswer: ${it.options[it.answer]}\n${it.why}", style = body) }
        }
        Text("New quiz")
        listOf("Easy", "Medium", "Hard").forEach { level ->
            Button(enabled = !vm.busy, onClick = { vm.makeQuiz(level) }, modifier = Modifier.fillMaxWidth()) { Text(level) }
        }
        scores.take(5).forEach { Text("Past result: ${it.correct}/${it.total}") }
        return
    }
    LinearProgressIndicator(progress = { (index + 1f) / quiz.size }, modifier = Modifier.fillMaxWidth())
    Text(q.text, style = body, modifier = Modifier.fillMaxWidth())
    q.options.forEachIndexed { i, option ->
        val mark = if (picked == null) "" else if (i == q.answer) "✓ " else if (i == picked) "✗ " else ""
        OutlinedButton(onClick = { if (picked == null) picked = i }, modifier = Modifier.fillMaxWidth()) { Text(mark + option, style = body) }
    }
    if (picked != null) {
        Text(q.why, style = body)
        Button(onClick = {
            val wrong = if (picked == q.answer) missed else missed + q
            missed = wrong
            if (index == quiz.lastIndex) vm.saveScore(doc.id, quiz.size - wrong.size, quiz.size)
            index++; picked = null
        }) { Text("Next") }
    }
}

@Composable
private fun Cards(vm: MainViewModel, doc: Doc, body: androidx.compose.ui.text.TextStyle) {
    val cards by remember(doc.id) { vm.study.cards(doc.id) }.collectAsState(emptyList())
    val due = cards.filter { it.due <= System.currentTimeMillis() }
    Text("${due.size} due · ${cards.count { it.box >= 3 }} of ${cards.size} mastered")
    val card = due.firstOrNull()
    if (card != null) key(card.id, card.due) {
        var flipped by remember { mutableStateOf(false) }
        val angle by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
        Card(onClick = { flipped = !flipped }, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp)
            .graphicsLayer { rotationY = angle; cameraDistance = 12 * density }) {
            Box(Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(20.dp)
                .graphicsLayer { if (angle > 90f) rotationY = 180f }, contentAlignment = Alignment.Center) {
                Text(if (angle > 90f) card.back else card.front, style = body)
            }
        }
        if (flipped) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { vm.review(card, false) }) { Text("Unknown") }
            Button(onClick = { vm.review(card, true) }) { Text("Known") }
        } else Text("Tap the card to flip it.")
    }
    Button(enabled = !vm.busy, onClick = vm::makeCards) { Text("Generate new cards") }
}
