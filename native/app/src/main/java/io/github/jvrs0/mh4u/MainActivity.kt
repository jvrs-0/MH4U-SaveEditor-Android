package io.github.jvrs0.mh4u

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Alignment
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colors = darkColorScheme(
                primary = Accent, onPrimary = Navy, background = Navy, onBackground = Ink,
                surface = Navy, onSurface = Ink, onSurfaceVariant = Muted,
                surfaceContainer = Color(0xFF0C1A2E), secondaryContainer = Color(0xFF17406B))
            MaterialTheme(colors) { Surface(Modifier.fillMaxSize()) { Screen() } }
        }
    }

    @Composable
    private fun Screen() {
        var save by remember { mutableStateOf<Codec.Save?>(null) }
        var raw by remember { mutableStateOf<ByteArray?>(null) }
        var name by remember { mutableStateOf("user1") }
        var status by remember { mutableStateOf("Pilih file user1, user2, atau user3.") }
        var source by remember { mutableStateOf<Uri?>(null) }
        var backedUp by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var tab by remember { mutableIntStateOf(0) }
        var about by remember { mutableStateOf(false) }
        var form by remember { mutableStateOf(Profile("", "", "", "")) }
        var confirm by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        fun task(block: suspend () -> Unit) {
            busy = true
            scope.launch {
                try { block() } catch (e: Exception) { status = "Gagal: ${e.message}" }
                busy = false
            }
        }
        // Tulis lalu baca ulang; true hanya kalau isinya sama persis.
        fun writeVerified(uri: Uri, bytes: ByteArray): Boolean {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
            return contentResolver.openInputStream(uri)!!.use { it.readBytes() }.contentEquals(bytes)
        }

        val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null) task {
                save = null
                raw = null
                backedUp = false
                val (bytes, decoded) = withContext(Dispatchers.IO) {
                    val b = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    b to Codec.decrypt(b)
                }
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) name = it.getString(0) }
                source = uri
                raw = bytes
                save = decoded
                decoded?.let { form = Profile.read(it.data) }
                status = if (decoded == null) "Bukan save userX MH4U, atau checksum tidak cocok."
                    else "Berhasil dibaca. Buat backup dulu."
            }
        }
        val backup = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) task {
                val original = raw ?: error("buka ulang save")
                check(withContext(Dispatchers.IO) { writeVerified(uri, original) }) { "backup tidak cocok" }
                backedUp = true
                status = "Backup tersimpan dan terverifikasi."
            }
        }
        fun overwrite() = task {
            val target = source ?: error("buka ulang save")
            val current = save ?: error("buka ulang save")
            val data = form.applyTo(current.data) ?: error("isian tidak valid")
            val next = Codec.Save(data, current.tail, current.mode, current.key)
            val (ok, same) = withContext(Dispatchers.IO) {
                val out = Codec.encrypt(next)
                writeVerified(target, out) to out.contentEquals(raw)
            }
            check(ok) { "verifikasi gagal, pulihkan dari file backup" }
            save = next
            form = Profile.read(data)
            status = "Tersimpan. Identik dengan file asli: " + if (same) "ya." else "tidak."
        }

        val tabs = listOf("👤" to "Profil", "🎒" to "Item", "🛡️" to "Equipment", "☰" to "Lainnya")
        fun openSave() = open.launch(arrayOf("*/*"))

        Scaffold(
            modifier = Modifier.background(Brush.verticalGradient(listOf(Color(0xFF0F3057), Navy))).drawBehind {
                fun orb(x: Float, y: Float, r: Float, c: Color) {
                    val at = Offset(size.width * x, size.height * y)
                    drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), at, size.width * r), size.width * r, at)
                }
                orb(0.95f, 0.18f, 0.55f, Accent.copy(alpha = 0.35f))
                orb(0.0f, 0.55f, 0.6f, Color(0x5530D5C8))
                orb(0.8f, 0.88f, 0.5f, Color(0x553D6BFF))
            },
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(
                    Modifier.padding(12.dp).navigationBarsPadding().clip(RoundedCornerShape(32.dp)),
                    containerColor = Color.White.copy(alpha = 0.1f), windowInsets = WindowInsets(0)
                ) {
                    tabs.forEachIndexed { index, (icon, label) ->
                        NavigationBarItem(tab == index, { tab = index },
                            icon = { Text(icon) }, label = { Text(label) })
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MH4U", style = MaterialTheme.typography.headlineMedium)
                        Text("Editor save · 3DS", color = Muted)
                    }
                    OutlinedButton({ openSave() }, enabled = !busy) { Text("📂") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton({ about = true }) { Text("ⓘ") }
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("MONSTER HUNTER 4 ULTIMATE", color = Muted, textAlign = TextAlign.Center)
                    Text("SAVE EDITOR", color = Accent, fontSize = 34.sp, fontWeight = FontWeight.Black)
                }
                if (tab == 0) {
                    Glass {
                        val s = save
                        if (s == null) {
                            Text("Belum ada file yang dibuka", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                            Text("Buka user1, user2, atau user3 untuk mulai.", color = Muted, textAlign = TextAlign.Center)
                        } else {
                            val saved = Profile.read(s.data)
                            Text(saved.name, style = MaterialTheme.typography.titleLarge)
                            Field("Nama (maks 10)", form.name) { form = form.copy(name = it.take(10)) }
                            Field("Zenny", form.zenny, true) { form = form.copy(zenny = it) }
                            Field("HR (1-999)", form.hr, true) { form = form.copy(hr = it) }
                            Field("HR Points", form.hrp, true) { form = form.copy(hrp = it) }
                            if (form.applyTo(s.data) == null) Text("Ada isian tidak valid.", color = Warn)
                        }
                        if (busy || source != null || status.startsWith("Gagal") || status.startsWith("Bukan"))
                            Text(if (busy) "Memproses..." else status, color = Muted, textAlign = TextAlign.Center)
                        Button({ openSave() }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Buka Save") }
                        if (s != null) {
                            OutlinedButton({ backup.launch("$name.bak") }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Simpan backup asli") }
                            Button({ confirm = true }, Modifier.fillMaxWidth(), enabled = !busy && backedUp && form.applyTo(s.data) != null) { Text("Timpa save asli") }
                        }
                    }
                    Glass {
                        Text("Fitur editor", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("👤\nProfil\nAktif", "🛡️\nEquipment\nSegera", "🐱\nPalico\nSegera").forEach {
                                Box(Modifier.weight(1f)) { Glass { Text(it, textAlign = TextAlign.Center, fontSize = 13.sp) } }
                            }
                        }
                    }
                } else {
                    Glass {
                        Text(tabs[tab].second, style = MaterialTheme.typography.titleLarge)
                        Text("Segera", color = Muted)
                    }
                }
            }
        }
        save?.let { s ->
            if (confirm) {
                val old = Profile.read(s.data)
                val changes = listOf("Nama" to (old.name to form.name), "Zenny" to (old.zenny to form.zenny),
                    "HR" to (old.hr to form.hr), "HR Points" to (old.hrp to form.hrp))
                    .filter { it.second.first != it.second.second }
                    .joinToString("\n") { "${it.first}: ${it.second.first} → ${it.second.second}" }
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text("Timpa save asli?") },
                    text = { Text(changes.ifEmpty { "Tidak ada perubahan." }) },
                    confirmButton = { TextButton({ confirm = false; overwrite() }) { Text("Timpa") } },
                    dismissButton = { TextButton({ confirm = false }) { Text("Batal") } }
                )
            }
        }
        if (about) AlertDialog(
            onDismissRequest = { about = false },
            confirmButton = { TextButton({ about = false }) { Text("Tutup") } },
            title = { Text("MH4U Save Editor") },
            text = { Text("Versi 0.4.0. Berdasarkan mh4edit dan MH4U Database (MIT).") }
        )
    }

    @Composable
    private fun Glass(content: @Composable ColumnScope.() -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        Card(
            Modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = Ink),
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(
                Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Accent.copy(alpha = 0.4f))))
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f))))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
    }

    @Composable
    private fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) {
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text))
    }
}

private val Warn = Color(0xFFFFB454)
private val Navy = Color(0xFF08111F)
private val Accent = Color(0xFF5BB8FF)
private val Ink = Color(0xFFEAF3FF)
private val Muted = Color(0xFF9DB4CC)
