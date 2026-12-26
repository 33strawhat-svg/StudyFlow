package com.studyflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private val Ink = Color(0xFF090D1B)
private val Panel = Color(0xFF141B30)
private val Panel2 = Color(0xFF1B2540)
private val Lavender = Color(0xFFAAA5FF)
private val Mint = Color(0xFF83E4C1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scheme = darkColorScheme(
                primary = Lavender, onPrimary = Color(0xFF17152D),
                secondary = Mint, background = Ink, surface = Panel,
                surfaceVariant = Panel2, onBackground = Color(0xFFF2F3FA),
                onSurface = Color(0xFFF2F3FA), onSurfaceVariant = Color(0xFFB6BED2),
                error = Color(0xFFFF8F9B)
            )
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151A36), Ink, Ink)))) {
                        App(viewModel())
                    }
                }
            }
        }
    }
}

@Composable
fun App(vm: MainViewModel) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Lavender, trackColor = Panel2)
    vm.error?.let { ErrorBanner(it) }
    val doc = vm.open
    if (doc == null) Library(vm) else key(doc.id) { Reader(vm, doc) }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(color = Color(0xFF3A202C), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Text(message, color = Color(0xFFFFC2C8), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun Library(vm: MainViewModel) {
    val docs by vm.docs.collectAsState(emptyList())
    val saved by vm.apiKey.collectAsState("")
    var search by remember { mutableStateOf("") }
    var settings by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Doc?>(null) }
    var deleting by remember { mutableStateOf<Doc?>(null) }
    var input by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(OpenDocument()) { it?.let(vm::import) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("STUDYFLOW", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("Your personal learning space", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { input = saved; settings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Lavender)
            }
        }
        Surface(shape = RoundedCornerShape(24.dp), color = Panel, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.background(Brush.linearGradient(listOf(Color(0xFF282B59), Color(0xFF182C43)))).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Make every study session count", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("Bring your notes. Understand them better.", color = Color(0xFFC4C9DF), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { picker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) }, enabled = !vm.busy, colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF17152D))) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Import a document", fontWeight = FontWeight.SemiBold)
                    }
                }
                Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFFD5D2FF), modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${docs.size} files", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search your documents") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Panel2, focusedBorderColor = Lavender))
        Spacer(Modifier.height(12.dp))
        if (docs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, null, tint = Lavender, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your study space is ready", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Import a PDF or Word document to get started.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 22.dp)) {
                items(docs.filter { it.name.contains(search, true) }, key = { it.id }) { d ->
                    DocumentCard(d, onOpen = { vm.open(d) }, onRename = { input = d.name; editing = d }, onDelete = { deleting = d })
                }
            }
        }
    }
    if (settings || editing != null) {
        val dismiss = { settings = false; editing = null }
        AlertDialog(onDismissRequest = dismiss,
            title = { Text(if (settings) "AI provider key" else "Rename document") },
            text = {
                Column {
                    OutlinedTextField(input, { input = it }, singleLine = true,
                        visualTransformation = if (settings) PasswordVisualTransformation() else VisualTransformation.None,
                        label = { Text(if (settings) "Anthropic API key" else "Document name") })
                    if (settings) Text("Your key is stored in this app's private storage. AI requests send the selected document text to Anthropic.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
                }
            },
            confirmButton = { TextButton(onClick = { editing?.let { vm.rename(it, input) } ?: vm.setKey(input); dismiss() }) { Text("Save") } },
            dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
    }
    deleting?.let { d ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete document?") }, text = { Text("${d.name} and its extracted text will be removed from this device.") },
            confirmButton = { TextButton(onClick = { vm.delete(d); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}

@Composable
private fun DocumentCard(d: Doc, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = if (d.type == "PDF") Color(0xFF3C2943) else Color(0xFF26385A), modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(if (d.type == "PDF") Icons.Default.PictureAsPdf else Icons.Default.Description, null, tint = if (d.type == "PDF") Color(0xFFFFA6B4) else Color(0xFF9BC5FF), modifier = Modifier.size(25.dp)) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("${d.type}  ·  ${date(d.imported)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { ((d.position + 1).toFloat() / d.total.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)), color = Mint, trackColor = Panel2)
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

private fun date(t: Long) = java.text.DateFormat.getDateInstance().format(java.util.Date(t))

@Composable
fun ColumnScope.Reader(vm: MainViewModel, doc: Doc) {
    var tutor by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    val state = rememberLazyListState(doc.position)
    val body = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content, lineHeight = 26.sp)
    BackHandler { if (tutor) tutor = false else vm.close() }
    LaunchedEffect(state) { snapshotFlow { state.firstVisibleItemIndex }.collect { if (search.isEmpty()) vm.position(doc.id, it) } }

    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = vm::close) { Icon(Icons.Default.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) {
            Text(doc.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, fontWeight = FontWeight.Bold)
            Text("${doc.type} · Personal study", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { tutor = !tutor; mode = null }) { Icon(if (tutor) Icons.Default.MenuBook else Icons.Default.AutoAwesome, null); Spacer(Modifier.width(5.dp)); Text(if (tutor) "Read" else "AI Tutor") }
    }
    mode?.let { StudyScreen(vm, doc, it) { mode = null }; return }
    if (!tutor) {
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(bottom = 10.dp), placeholder = { Text("Find text in this document") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(14.dp))
        val shown = if (search.isBlank()) vm.lines else vm.lines.filter { it.contains(search, true) }
        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), state = if (search.isBlank()) state else rememberLazyListState(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(shown) { line -> Text(line, style = body, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { tutor = true; vm.ask("Summarize this document in clear, organized study notes.") }, label = { Text("Summarize") }, leadingIcon = { Icon(Icons.Default.Subject, null) })
            AssistChip(onClick = { mode = "quiz" }, label = { Text("Quiz") }, leadingIcon = { Icon(Icons.Default.Quiz, null) })
            AssistChip(onClick = { mode = "cards" }, label = { Text("Flashcards") }, leadingIcon = { Icon(Icons.Default.Style, null) })
        }
    } else {
        if (vm.lines.sumOf { it.length + 1 } > AI_LIMIT) Text("This is a long document. AI context is limited to the first ${AI_LIMIT / 1000}k characters.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 10.dp)) {
                if (vm.chat.isEmpty()) item { Text("Ask anything about this document. The tutor will use its contents as context.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(vm.chat) { turn ->
                    Surface(color = Color(0xFF25264B), shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        Text(turn.question, color = Lavender, modifier = Modifier.padding(13.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Text(turn.answer, style = body, modifier = Modifier.padding(14.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Short summary" to "Summarize the document briefly.", "Key terms" to "List key terms and definitions.").forEach { (label, prompt) ->
                TextButton(enabled = !vm.busy, onClick = { vm.ask(prompt) }) { Text(label, maxLines = 1) }
            }
        }
        OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth(), label = { Text("Ask about your document") }, maxLines = 3, shape = RoundedCornerShape(16.dp))
        Button(enabled = !vm.busy && question.isNotBlank(), onClick = { vm.ask(question); question = "" }, modifier = Modifier.align(Alignment.End).padding(top = 8.dp, bottom = 10.dp), colors = ButtonDefaults.buttonColors(containerColor = Lavender, contentColor = Color(0xFF17152D))) {
            Icon(Icons.Default.Send, null); Spacer(Modifier.width(6.dp)); Text("Ask tutor")
        }
    }
}
