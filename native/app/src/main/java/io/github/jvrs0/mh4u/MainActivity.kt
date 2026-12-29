package io.github.jvrs0.mh4u

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen() }
            }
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

        Column(Modifier.safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("MH4U Save Editor", style = MaterialTheme.typography.headlineSmall)
            Button({ open.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Buka save") }
            Text(if (busy) "Memproses..." else status)
            save?.let { s ->
                // nama 12 karakter UTF-16 mulai byte 8; HR di 0x2C, Zenny di 0x34
                val hunter = String(s.data, 8, 24, Charsets.UTF_16LE).substringBefore('\u0000')
                Text("Hunter: $hunter\nHR: ${Codec.u32(s.data, 8 + 0x2C)}\nZenny: ${Codec.u32(s.data, 8 + 0x34)}")
                OutlinedButton({ backup.launch("$name.bak") }, enabled = !busy) { Text("Simpan backup asli") }
                Button({ overwrite() }, enabled = !busy && backedUp) { Text("Timpa save asli") }
            }
        }
    }
}
