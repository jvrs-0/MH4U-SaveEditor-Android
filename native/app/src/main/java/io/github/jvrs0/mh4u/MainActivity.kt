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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.border
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Gambar sampai tepi layar, termasuk area notch.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        english = getSharedPreferences("app", MODE_PRIVATE).getBoolean("en", false)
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
        var status by remember { mutableStateOf(tx("Pilih file user1, user2, atau user3.", "Choose user1, user2, or user3.")) }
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
                try { block() } catch (e: Exception) { status = tx("Gagal: ${e.message}", "Failed: ${e.message}") }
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
                status = if (decoded == null) tx("Bukan save userX MH4U, atau checksum tidak cocok.", "Not an MH4U userX save, or checksum mismatch.")
                    else tx("Berhasil dibaca. Buat backup dulu.", "Loaded. Make a backup first.")
            }
        }
        val backup = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) task {
                val original = raw ?: error(tx("buka ulang save", "reopen the save"))
                check(withContext(Dispatchers.IO) { writeVerified(uri, original) }) { tx("backup tidak cocok", "backup does not match") }
                backedUp = true
                status = tx("Backup tersimpan dan terverifikasi.", "Backup saved and verified.")
            }
        }
        fun overwrite() = task {
            val target = source ?: error(tx("buka ulang save", "reopen the save"))
            val current = save ?: error(tx("buka ulang save", "reopen the save"))
            val data = Equip.syncWorn(form.applyTo(work ?: current.data) ?: error(tx("isian tidak valid", "invalid input")))
            val next = Codec.Save(data, current.tail, current.mode, current.key)
            val (ok, same) = withContext(Dispatchers.IO) {
                val out = Codec.encrypt(next)
                writeVerified(target, out) to out.contentEquals(raw)
            }
            check(ok) { tx("verifikasi gagal, pulihkan dari file backup", "verification failed, restore from your backup") }
            save = next
            form = Profile.read(data)
            work = data
            history.clear()
            status = tx("Tersimpan. Identik dengan file asli: ", "Saved. Identical to original file: ") + if (same) tx("ya.", "yes.") else tx("tidak.", "no.")
        }

        val tabs = listOf(3 to tx("Profil", "Profile"), 4 to "Item", 5 to "Equipment", 6 to tx("Lainnya", "More"))
        fun openSave() = open.launch(arrayOf("*/*"))

        val scroll = rememberScrollState()
        LaunchedEffect(tab) { scroll.scrollTo(0) }
        val loaded = save != null && work != null

        Column(Modifier.fillMaxSize().drawBehind {
            drawRect(Navy)
            fun glow(color: Color, x: Float, y: Float) {
                val c = Offset(size.width * x, size.height * y)
                drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), c, size.width), size.width, c)
            }
            glow(Color(0xFF12607A), 0f, 0f)
            glow(Color(0x99A35A1E), 1.05f, 0.27f)
            glow(Color(0xAA12605C), 0.1f, 0.92f)
        }.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().then(if (loaded) Modifier else Modifier.verticalScroll(scroll)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("MH4U", style = MaterialTheme.typography.headlineMedium)
                    Text(if (save == null) "3DS · Save editor" else "3DS · $name · " +
                        if (backedUp) tx("Backup dibuat", "Backup saved") else tx("Belum backup", "No backup yet"),
                        color = Muted, fontSize = 13.sp)
                }
                HeaderButton(0, !busy) { openSave() }
                HeaderButton(1, !busy && save != null, backedUp) {
                    val d = work
                    if (!backedUp) backup.launch("$name.bak")
                    else if (d != null && form.applyTo(d) != null) confirm = true
                }
                HeaderButton(2) { about = true }
            }
            if (busy || source != null || status.startsWith("Gagal") || status.startsWith("Bukan"))
                Text(if (busy) tx("Memproses...", "Processing...") else status, color = Muted)
            val s = save
            val data = work
            if (s == null || data == null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Monster Hunter 4 Ultimate", color = Muted)
                    Text("SAVE EDITOR", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Accent)
                }
                Glass {
                    Text(tx("Belum ada file yang dibuka", "No file opened"), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(tx("Buka user1, user2, atau user3 untuk mulai mengedit profil, item, dan equipment.", "Open user1, user2, or user3 to edit your profile, items, and equipment."),
                        color = Muted, textAlign = TextAlign.Center)
                    Button({ openSave() }, Modifier.fillMaxWidth().height(52.dp), enabled = !busy) { Text(tx("📂  Buka Save", "📂  Open Save")) }
                }
                Glass {
                    Text(tx("Fitur editor", "Editor features"), Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("👤" to tx("Profil & Zenny", "Profile & Zenny"), "🎒" to "Item Box & pouch", "🛡️" to tx("Equipment & set", "Equipment & sets"))
                            .forEach { (icon, label) ->
                                Column(Modifier.weight(1f).height(104.dp).clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.08f)).padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(icon, fontSize = 28.sp)
                                    Text(label, fontSize = 12.sp, textAlign = TextAlign.Center)
                                }
                            }
                    }
                }
            } else {
                fun edit(next: ByteArray) {
                    if (next.contentEquals(data)) return
                    history.add(data)
                    if (history.size > 30) history.removeAt(0)
                    work = next
                }
                // Bingkai diam, isinya yang digulir, jadi kapsul tidak terpotong.
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (tab == 0) Glass {
                        Field(tx("Nama (maks 10)", "Name (max 10)"), form.name) { form = form.copy(name = it.take(10)) }
                        Field("Zenny", form.zenny, true) { form = form.copy(zenny = it) }
                        Field("HR (1-999)", form.hr, true) { form = form.copy(hr = it) }
                        Field("HR Points", form.hrp, true) { form = form.copy(hrp = it) }
                        if (form.applyTo(data) == null) Text(tx("Ada isian tidak valid.", "Some input is invalid."), color = Warn)
                    } else if (tab == 1) ItemTab(data, items) { edit(it) }
                    else if (tab == 2) EquipTab(data) { edit(it) }
                    else OutlinedButton({ about = true }) { Text(tx("Pengaturan", "Settings")) }
                    Glass {
                    OutlinedButton({ work = history.removeAt(history.lastIndex) }, Modifier.fillMaxWidth(),
                        enabled = !busy && history.isNotEmpty()) { Text(tx("↶ Urungkan", "↶ Undo")) }
                    OutlinedButton({ history.clear(); work = s.data; form = Profile.read(s.data) }, Modifier.fillMaxWidth(),
                        enabled = !busy) { Text(tx("Reset semua perubahan", "Reset all changes")) }
                    OutlinedButton({ backup.launch("$name.bak") }, Modifier.fillMaxWidth(), enabled = !busy) { Text(tx("Simpan backup asli", "Save original backup")) }
                    Button({ confirm = true }, Modifier.fillMaxWidth(),
                        enabled = !busy && backedUp && form.applyTo(data) != null) { Text(tx("Timpa save asli", "Overwrite original save")) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).navigationBarsPadding()) {
            tabs.forEachIndexed { index, (icon, label) ->
                val active = loaded && tab == index
                Column(Modifier.weight(1f).clickable(enabled = loaded) { tab = index }.padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(36.dp, 3.dp).background(if (active) Accent else Color.Transparent))
                    Ico(icon, if (active) Accent else Muted, Modifier.padding(top = 8.dp, bottom = 4.dp).alpha(if (loaded) 1f else 0.4f))
                    Text(label, fontSize = 11.sp, maxLines = 1, color = if (active) Accent else Muted)
                }
            }
        }
        }
        save?.let { s ->
            if (confirm) {
                val old = Profile.read(s.data)
                val changes = listOf(tx("Nama", "Name") to (old.name to form.name), "Zenny" to (old.zenny to form.zenny),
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
                val summary = listOf(changes, if (gear > 0) tx("Equipment: $gear slot berubah", "Equipment: $gear slots changed") else "",
                    if ((Equip.WORN until Equip.WORN + 14).any { data[it] != s.data[it] }) tx("Loadout diubah", "Loadout changed") else "", if (slots > 0) tx("Item Box: $slots slot berubah", "Item Box: $slots slots changed") else "",
                    if (pouch > 0) tx("Pouch: $pouch slot berubah", "Pouch: $pouch slots changed") else "")
                    .filter { it.isNotEmpty() }.joinToString("\n")
                AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text(tx("Timpa save asli?", "Overwrite original save?")) },
                    text = { Text(summary.ifEmpty { tx("Tidak ada perubahan.", "No changes.") }) },
                    confirmButton = { TextButton({ confirm = false; overwrite() }) { Text(tx("Timpa", "Overwrite")) } },
                    dismissButton = { TextButton({ confirm = false }) { Text(tx("Batal", "Cancel")) } }
                )
            }
        }
        if (about) SettingsDialog(full, { full = it; prefs.edit().putBoolean("full", it).apply() }) { about = false }
    }

    @Composable
    private fun HeaderButton(icon: Int, enabled: Boolean = true, lit: Boolean = false, onClick: () -> Unit) {
        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.size(48.dp).clip(shape)
            .background(if (lit) Accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, (if (lit) Accent else Color.White).copy(alpha = 0.4f), shape)
            .clickable(enabled = enabled, onClick = onClick).alpha(if (enabled) 1f else 0.4f),
            contentAlignment = Alignment.Center) { Ico(icon, Ink) }
    }

    @Composable
    private fun Glass(modifier: Modifier = Modifier, inner: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        Card(
            modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = Color.Transparent, contentColor = Ink),
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(
                Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Accent.copy(alpha = 0.4f))))
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.05f))))
                    .then(inner).padding(12.dp),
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
