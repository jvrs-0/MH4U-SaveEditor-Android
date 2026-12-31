package io.github.jvrs0.mh4u

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    val cheats = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                val name = "cheats/mh4u_cheats_v1.3.0_${if (english) "en" else "id"}.txt"
                context.assets.open(name).use { input ->
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { input.copyTo(it) }
                }
            }.isSuccess
            Toast.makeText(context, if (ok) tx("File cheat disimpan", "Cheat file saved") else tx("Gagal menyimpan", "Save failed"), Toast.LENGTH_SHORT).show()
        }
    }
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    AlertDialog(onDismissRequest = close, title = { Text(tx("Pengaturan", "Settings")) },
        confirmButton = { TextButton(close) { Text(tx("Tutup", "Close")) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row { Text(tx("Layar penuh", "Full screen"), Modifier.weight(1f)); Switch(full, onFull) }
                HorizontalDivider()
                Text(tx("Bahasa", "Language"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Indonesia", true to "English").forEach { (en, label) ->
                        Pill(english == en, {
                            english = en
                            context.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean("en", en).apply()
                        }, label = { Text(label) })
                    }
                }
                HorizontalDivider()
                Text(tx("Backup dibuat otomatis saat file dibuka. 20 terbaru disimpan ($count tersimpan).", "A backup is made when a file is opened. The latest 20 are kept ($count stored)."))
                OutlinedButton({ export.launch("mh4u-backup.zip") }, enabled = count > 0) { Text(tx("Ekspor semua backup (ZIP)", "Export all backups (ZIP)")) }
                TextButton({ Backups.list(context).forEach { it.delete() }; count = 0 }, enabled = count > 0) { Text(tx("Hapus semua backup", "Delete all backups")) }
                HorizontalDivider()
                Text(tx("Cheat untuk MH4U USA 1.3.0 (3DS, Azahar, port 4u-native). Hanya untuk solo, backup save dulu. Sebagian belum dites atau eksperimental.",
                    "Cheats for MH4U USA 1.3.0 (3DS, Azahar, 4u-native port). Solo play only, back up your save first. Some are untested or experimental."))
                OutlinedButton({ cheats.launch("0004000000126300.txt") }) { Text(tx("Unduh file cheat", "Download cheat file")) }
                Text(tx("Kredit cheat: FORT42, khorne-hub (4u-native). Lisensi GPL-3.0.", "Cheat credits: FORT42, khorne-hub (4u-native). GPL-3.0 license."))
                HorizontalDivider()
                Text("MH4U Save Editor $version\nOleh jvrs-0. Format save: mh4edit (Rokumaehn, MIT). Data: MH4U Database (MIT).\n" +
                    "Proyek penggemar, tidak berafiliasi dengan Capcom.")
                TextButton({ links.openUri("$REPO/releases/latest") }) { Text(tx("Cek versi terbaru / unduh", "Check latest version / download")) }
                TextButton({ links.openUri(REPO) }) { Text(tx("Kode sumber di GitHub", "Source code on GitHub")) }
            }
        })
}
