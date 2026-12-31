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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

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
        val prefs = remember { getSharedPreferences("app", MODE_PRIVATE) }
        var full by remember { mutableStateOf(prefs.getBoolean("full", false)) }
        LaunchedEffect(full) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (full) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
        }
        var form by remember { mutableStateOf(Profile("", "", "", "")) }
        var confirm by remember { mutableStateOf(false) }
        var work by remember { mutableStateOf<ByteArray?>(null) }
        val items = remember {
            fun lines(f: String) = assets.open(f).bufferedReader().readLines()
            ItemData(lines("items.txt"), lines("item-meta.txt"))
        }
        val history = remember { mutableStateListOf<ByteArray>() }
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
                work = null
                history.clear()
                tab = 0
                backedUp = false
                val (bytes, decoded) = withContext(Dispatchers.IO) {
                    val b = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                    b to Codec.decrypt(b)
                }
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) name = it.getString(0) }
                source = uri
                if (decoded != null) Backups.add(this@MainActivity, name, bytes)
                raw = bytes
                save = decoded
                work = decoded?.data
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
            val data = Equip.syncWorn(form.applyTo(work ?: current.data) ?: error("isian tidak valid"))
            val next = Codec.Save(data, current.tail, current.mode, current.key)
            val (ok, same) = withContext(Dispatchers.IO) {
                val out = Codec.encrypt(next)
                writeVerified(target, out) to out.contentEquals(raw)
            }
            check(ok) { "verifikasi gagal, pulihkan dari file backup" }
            save = next
            form = Profile.read(data)
            work = data
            history.clear()
            status = "Tersimpan. Identik dengan file asli: " + if (same) "ya." else "tidak."
        }

        val tabs = listOf("👤" to "Profil", "🎒" to "Item", "🛡️" to "Equipment", "☰" to "Lainnya")
        fun openSave() = open.launch(arrayOf("*/*"))

        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E2C45), Navy)))
                .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MH4U Save Editor", style = MaterialTheme.typography.headlineSmall, color = Accent)
                    Text(if (save == null) "Monster Hunter 4 Ultimate · 3DS" else name, color = Muted)
                }
                OutlinedButton({ about = true }) { Text("⚙") }
            }
            Button({ openSave() }, Modifier.fillMaxWidth(), enabled = !busy) { Text("📂 Buka Save") }
            if (busy || source != null || status.startsWith("Gagal") || status.startsWith("Bukan"))
                Text(if (busy) "Memproses..." else status, color = Muted)
            val s = save
            val data = work
            if (s == null || data == null) {
                Glass { Text("Buka user1, user2, atau user3 untuk membuka menu.", textAlign = TextAlign.Center) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEachIndexed { index, (icon, label) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .background(if (tab == index) Accent else Color.White.copy(alpha = 0.09f))
                                .clickable { tab = index }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(icon, fontSize = 22.sp)
                            Text(label, fontSize = 11.sp, maxLines = 1, color = if (tab == index) Navy else Muted)
                        }
                    }
                }
                fun edit(next: ByteArray) {
                    if (next.contentEquals(data)) return
                    history.add(data)
                    if (history.size > 30) history.removeAt(0)
                    work = next
                }
                Glass {
                    if (tab == 0) {
                        Field("Nama (maks 10)", form.name) { form = form.copy(name = it.take(10)) }
                        Field("Zenny", form.zenny, true) { form = form.copy(zenny = it) }
                        Field("HR (1-999)", form.hr, true) { form = form.copy(hr = it) }
                        Field("HR Points", form.hrp, true) { form = form.copy(hrp = it) }
                        if (form.applyTo(data) == null) Text("Ada isian tidak valid.", color = Warn)
                    } else if (tab == 1) ItemTab(data, items) { edit(it) }
                    else if (tab == 2) EquipTab(data) { edit(it) }
                    else OutlinedButton({ about = true }) { Text("Pengaturan") }
                }
                Glass {
                    OutlinedButton({ work = history.removeAt(history.lastIndex) }, Modifier.fillMaxWidth(),
                        enabled = !busy && history.isNotEmpty()) { Text("↶ Urungkan") }
                    OutlinedButton({ history.clear(); work = s.data; form = Profile.read(s.data) }, Modifier.fillMaxWidth(),
                        enabled = !busy) { Text("Reset semua perubahan") }
                    OutlinedButton({ backup.launch("$name.bak") }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Simpan backup asli") }
                    Button({ confirm = true }, Modifier.fillMaxWidth(),
                        enabled = !busy && backedUp && form.applyTo(data) != null) { Text("Timpa save asli") }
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
                val data = work ?: s.data
                val slots = (0 until ItemBox.SLOTS).count { ItemBox.slot(data, it) != ItemBox.slot(s.data, it) }
                val pouch = ItemBox.POUCHES.sumOf { base ->
                    (0 until ItemBox.POUCH_SLOTS).count { ItemBox.slot(data, it, base) != ItemBox.slot(s.data, it, base) }
                }
                val gear = (0 until Equip.SLOTS).count { i ->
                    (Equip.at(i) until Equip.at(i) + Equip.SIZE).any { data[it] != s.data[it] }
                }
                val summary = listOf(changes, if (gear > 0) "Equipment: $gear slot berubah" else "",
                    if ((Equip.WORN until Equip.WORN + 14).any { data[it] != s.data[it] }) "Loadout diubah" else "", if (slots > 0) "Item Box: $slots slot berubah" else "",
                    if (pouch > 0) "Pouch: $pouch slot berubah" else "")
                    .filter { it.isNotEmpty() }.joinToString("\n")
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text("Timpa save asli?") },
                    text = { Text(summary.ifEmpty { "Tidak ada perubahan." }) },
                    confirmButton = { TextButton({ confirm = false; overwrite() }) { Text("Timpa") } },
                    dismissButton = { TextButton({ confirm = false }) { Text("Batal") } }
                )
            }
        }
        if (about) SettingsDialog(full, { full = it; prefs.edit().putBoolean("full", it).apply() }) { about = false }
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

}

@Composable
fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) {
        OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text))
}

private val Warn = Color(0xFFFFB454)
private val Navy = Color(0xFF071521)
private val Accent = Color(0xFF5FE3FF)
private val Ink = Color(0xFFEAF3FF)
private val Muted = Color(0xFF9DB4CC)
