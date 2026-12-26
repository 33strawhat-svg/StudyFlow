package com.studyflow

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val ai: AiProvider = ClaudeProvider()
    val docs = repo.dao.all()
    val apiKey = repo.apiKey
    var open by mutableStateOf<Doc?>(null); private set
    var lines by mutableStateOf(emptyList<String>()); private set
    var chat by mutableStateOf(emptyList<Turn>()); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    private var job: Job? = null
    val study = androidx.room.Room.databaseBuilder(app, StudyDb::class.java, "study.db").build().dao()
    var quiz by mutableStateOf(emptyList<Question>()); private set

    private suspend fun generate(prompt: String): org.json.JSONArray {
        val key = repo.apiKey.first()
        require(key.isNotEmpty()) { "Add your API key in the library's settings first." }
        val reply = ai.ask(key, lines.joinToString("\n"), emptyList(), "$prompt Use the document's language. Reply with a JSON array only.")
        return try { org.json.JSONArray(reply.substring(reply.indexOf('['), reply.lastIndexOf(']') + 1)) }
        catch (e: Exception) { error("The AI reply couldn't be read. Please try again.") }
    }
    fun makeQuiz(level: String) = run {
        val a = generate("Write 8 $level questions, mixing multiple choice and true/false. Each item: {\"q\":string,\"options\":[string],\"answer\":zero-based index,\"why\":string}.")
        quiz = (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val opts = o.getJSONArray("options")
            val answer = o.getInt("answer")
            require(answer in 0 until opts.length()) { "The AI returned an invalid quiz. Please try again." }
            Question(o.getString("q"), (0 until opts.length()).map { opts.getString(it) }, answer, o.getString("why"))
        }
    }
    fun makeCards() = run {
        val a = generate("Write 12 flashcards. Each item: {\"front\":string,\"back\":string}.")
        val id = requireNotNull(open).id
        study.add((0 until a.length()).map { a.getJSONObject(it).let { o -> FlashCard(docId = id, front = o.getString("front"), back = o.getString("back")) } })
    }
    fun review(c: FlashCard, known: Boolean) = viewModelScope.launch { study.update(reviewed(c, known)) }
    fun saveScore(doc: String, correct: Int, total: Int) = viewModelScope.launch { study.add(Score(docId = doc, correct = correct, total = total)) }

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        job = viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Throwable) { error = e.message ?: "Something went wrong." }
            finally { busy = false }
        }
    }
    fun import(uri: Uri) = run { repo.import(uri) }
    fun open(d: Doc) = run {
        lines = repo.text(d.id); chat = emptyList(); quiz = emptyList()
        val opened = d.copy(opened = System.currentTimeMillis())
        repo.dao.save(opened); open = opened
    }
    fun close() { job?.cancel(); busy = false; open = null; error = null }
    fun position(id: String, p: Int) = viewModelScope.launch { repo.dao.position(id, p) }
    fun rename(d: Doc, name: String) = viewModelScope.launch { if (name.isNotBlank()) repo.dao.save(d.copy(name = name.trim())) }
    fun delete(d: Doc) = viewModelScope.launch { repo.delete(d); study.deleteCards(d.id); study.deleteScores(d.id) }
    fun setKey(k: String) = viewModelScope.launch { repo.setKey(k) }
    fun ask(q: String) = run {
        val key = repo.apiKey.first()
        require(key.isNotEmpty()) { "Add your API key in the library's settings first." }
        chat = chat + Turn(q, ai.ask(key, lines.joinToString("\n"), chat, q))
    }
}
