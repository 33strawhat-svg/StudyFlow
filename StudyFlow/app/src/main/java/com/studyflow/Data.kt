package com.studyflow

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile

@Entity
data class Doc(@PrimaryKey val id: String, val name: String, val type: String,
    val imported: Long, val opened: Long = 0, val position: Int = 0, val total: Int = 1)

@Dao
interface DocDao {
    @Query("SELECT * FROM Doc ORDER BY opened DESC, imported DESC") fun all(): Flow<List<Doc>>
    @Upsert suspend fun save(d: Doc)
    @Delete suspend fun delete(d: Doc)
    @Query("UPDATE Doc SET position = :p WHERE id = :id") suspend fun position(id: String, p: Int)
}

@Database(entities = [Doc::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() { abstract fun docs(): DocDao }

private val Context.prefs by preferencesDataStore("settings")
private val KEY = stringPreferencesKey("api_key")

class Repository(private val context: Context) {
    val dao = Room.databaseBuilder(context, Db::class.java, "studyflow.db").build().docs()
    val apiKey = context.prefs.data.map { it[KEY].orEmpty() }
    suspend fun setKey(k: String) { context.prefs.edit { it[KEY] = k.trim() } }
    private fun textFile(id: String) = File(context.filesDir, "$id.txt")

    suspend fun text(id: String): List<String> = withContext(Dispatchers.IO) {
        textFile(id).readText().split("\n").filter { it.isNotBlank() }
    }

    suspend fun import(uri: Uri) = withContext(Dispatchers.IO) {
        val name = context.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        } ?: "Document"
        val type = name.substringAfterLast('.', "").lowercase()
        require(type == "pdf" || type == "docx") { "Only PDF and DOCX files are supported." }
        val temp = File.createTempFile("import", type, context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
            val text = if (type == "pdf") pdf(temp) else docx(temp)
            require(text.lineSequence().any { it.isNotBlank() && !it.startsWith("— Page ") }) {
                "No text found. Scanned documents need OCR, which isn't supported yet."
            }
            val id = UUID.randomUUID().toString()
            textFile(id).writeText(text)
            dao.save(Doc(id, name, type.uppercase(), System.currentTimeMillis(), total = text.split("\n").count { it.isNotBlank() }))
        } finally { temp.delete() }
    }

    suspend fun delete(d: Doc) { dao.delete(d); textFile(d.id).delete() }

    private fun pdf(file: File): String {
        PDFBoxResourceLoader.init(context)
        return PDDocument.load(file).use { doc ->
            val stripper = PDFTextStripper()
            buildString {
                for (page in 1..doc.numberOfPages) {
                    stripper.startPage = page; stripper.endPage = page
                    appendLine("— Page $page —"); appendLine(stripper.getText(doc))
                }
            }
        }
    }

    private fun docx(file: File): String = ZipFile(file).use { zip ->
        val entry = requireNotNull(zip.getEntry("word/document.xml")) { "This Word file is damaged." }
        zip.getInputStream(entry).use { stream ->
            val xml = Xml.newPullParser().apply { setInput(stream, null) }
            val out = StringBuilder()
            while (xml.next() != XmlPullParser.END_DOCUMENT) {
                if (xml.eventType == XmlPullParser.START_TAG) when (xml.name) {
                    "w:t" -> out.append(xml.nextText())
                    "w:tab" -> out.append(' ')
                    "w:br" -> out.append('\n')
                } else if (xml.eventType == XmlPullParser.END_TAG && xml.name == "w:p") out.append('\n')
            }
            out.toString()
        }
    }
}
