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
            val (ok, same) = withContext(Dispatchers.IO) {
                val out = Codec.encrypt(current)
                writeVerified(target, out) to out.contentEquals(raw)
            }
            check(ok) { "verifikasi gagal, pulihkan dari file backup" }
            status = "Tersimpan. Identik dengan file asli: " + if (same) "ya." else "tidak."
        }

        val tabs = listOf("👤" to "Profil", "🎒" to "Item", "🛡️" to "Equipment", "☰" to "Lainnya")
        fun openSave() = open.launch(arrayOf("*/*"))

        Scaffold(
            modifier = Modifier.background(Brush.verticalGradient(listOf(Color(0xFF0F3057), Navy))),
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar {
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
                            // nama 12 karakter UTF-16 mulai byte 8; HR di 0x2C, Zenny di 0x34
                            val hunter = String(s.data, 8, 24, Charsets.UTF_16LE).substringBefore('\u0000')
                            Text(hunter, style = MaterialTheme.typography.titleLarge)
                            Text("HR: ${Codec.u32(s.data, 8 + 0x2C)}\nZenny: ${Codec.u32(s.data, 8 + 0x34)}", textAlign = TextAlign.Center)
                        }
                        if (busy || source != null || status.startsWith("Gagal") || status.startsWith("Bukan"))
                            Text(if (busy) "Memproses..." else status, color = Muted, textAlign = TextAlign.Center)
                        Button({ openSave() }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Buka Save") }
                        if (s != null) {
                            OutlinedButton({ backup.launch("$name.bak") }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Simpan backup asli") }
                            Button({ overwrite() }, Modifier.fillMaxWidth(), enabled = !busy && backedUp) { Text("Timpa save asli") }
                        }
                    }
                    Glass {
                        Text("Fitur editor", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("👤\nProfil & item", "🛡️\nEquipment", "🐱\nPalico").forEach {
                                Box(Modifier.weight(1f)) { Glass { Text("$it\nSegera", textAlign = TextAlign.Center, fontSize = 13.sp) } }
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
        if (about) AlertDialog(
            onDismissRequest = { about = false },
            confirmButton = { TextButton({ about = false }) { Text("Tutup") } },
            title = { Text("MH4U Save Editor") },
            text = { Text("Versi 0.3.0. Berdasarkan mh4edit dan MH4U Database (MIT).") }
        )
    }

    @Composable
    private fun Glass(content: @Composable ColumnScope.() -> Unit) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.08f), contentColor = Ink),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
    }
}

private val Navy = Color(0xFF08111F)
private val Accent = Color(0xFF5BB8FF)
private val Ink = Color(0xFFEAF3FF)
private val Muted = Color(0xFF9DB4CC)
