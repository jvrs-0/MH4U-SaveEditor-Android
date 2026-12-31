package io.github.jvrs0.mh4u

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val REPO = "https://github.com/jvrs-0/MH4U-SaveEditor-Android"

/** Backup otomatis di dalam app: 20 terbaru disimpan. */
object Backups {
    fun list(c: Context) = File(c.filesDir, "backups").listFiles().orEmpty().sortedByDescending { it.name }
    fun add(c: Context, name: String, bytes: ByteArray) {
        val dir = File(c.filesDir, "backups").apply { mkdirs() }
        File(dir, "${System.currentTimeMillis()}-${name.replace('/', '_')}").writeBytes(bytes)
        list(c).drop(20).forEach { it.delete() }
    }
}

@Composable
fun SettingsDialog(full: Boolean, onFull: (Boolean) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var count by remember { mutableIntStateOf(Backups.list(context).size) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        if (uri != null) context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            ZipOutputStream(out).use { zip ->
                Backups.list(context).forEach { zip.putNextEntry(ZipEntry(it.name)); zip.write(it.readBytes()); zip.closeEntry() }
            }
        }
    }
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    AlertDialog(onDismissRequest = close, title = { Text("Pengaturan") },
        confirmButton = { TextButton(close) { Text("Tutup") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row { Text("Layar penuh", Modifier.weight(1f)); Switch(full, onFull) }
                HorizontalDivider()
                Text("Backup dibuat otomatis saat file dibuka. 20 terbaru disimpan ($count tersimpan).")
                OutlinedButton({ export.launch("mh4u-backup.zip") }, enabled = count > 0) { Text("Ekspor semua backup (ZIP)") }
                TextButton({ Backups.list(context).forEach { it.delete() }; count = 0 }, enabled = count > 0) { Text("Hapus semua backup") }
                HorizontalDivider()
                Text("MH4U Save Editor $version\nOleh jvrs-0. Format save: mh4edit (Rokumaehn, MIT). Data: MH4U Database (MIT).\n" +
                    "Proyek penggemar, tidak berafiliasi dengan Capcom.")
                TextButton({ links.openUri("$REPO/releases/latest") }) { Text("Cek versi terbaru / unduh") }
                TextButton({ links.openUri(REPO) }) { Text("Kode sumber di GitHub") }
            }
        })
}
