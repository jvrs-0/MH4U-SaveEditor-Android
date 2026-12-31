package io.github.jvrs0.mh4u

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val TYPES = listOf("Kosong", "Chest", "Arms", "Waist", "Legs", "Head", "Talisman", "Great Sword",
    "Sword & Shield", "Hammer", "Lance", "Light Bowgun", "Heavy Bowgun", "Long Sword", "Switch Axe",
    "Gunlance", "Bow", "Dual Blades", "Hunting Horn", "Insect Glaive", "Charge Blade")

/** Equipment Box: 1400 slot x 28 byte (tata letak mh4edit). */
object Equip {
    const val START = 8 + 0x173E
    const val SIZE = 28
    const val SLOTS = 1400
    fun at(i: Int) = START + i * SIZE
    fun type(d: ByteArray, i: Int) = d[at(i)].toInt() and 255

    fun put(d: ByteArray, p: Int, v: Int) = d.clone().also { it[p] = v.toByte(); it[p + 1] = (v shr 8).toByte() }

    /** Jenis berubah: field lama dikosongkan supaya tidak tercampur. */
    fun set(d: ByteArray, i: Int, type: Int, id: Int): ByteArray {
        val out = d.clone()
        if (type == 0 || type != type(d, i)) out.fill(0, at(i), at(i) + SIZE)
        if (type == 0) return out
        out[at(i)] = type.toByte()
        return put(out, at(i) + 2, id)
    }

    /** Salin ulang equipment yang sedang dipakai, seperti versi web. */
    fun syncWorn(d: ByteArray): ByteArray {
        val out = d.clone()
        intArrayOf(7, 1, 2, 3, 4, 5, 6).forEachIndexed { i, type ->
            val n = Codec.u16(d, 8 + 0x104 + i * 2)
            val to = 8 + 0x40 + i * SIZE
            if (n < SLOTS) d.copyInto(out, to, at(n), at(n) + SIZE)
            else { out.fill(0, to, to + SIZE); out[to] = type.toByte() }
        }
        return out
    }
}

@Composable
private fun names(file: String): List<String> {
    val assets = LocalContext.current.assets
    return remember(file) { assets.open("$file.txt").bufferedReader().readLines() }
}

@Composable
private fun Ikon(type: Int) {
    val assets = LocalContext.current.assets
    val image = remember(type) {
        runCatching { assets.open("eq/$type.png").use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
    }
    if (image != null) Image(image, null, Modifier.size(32.dp)) else Spacer(Modifier.size(32.dp))
}

/** Isian ringkas; pencarian dibuka di jendela tersendiri. */
@Composable
private fun Picker(label: String, list: List<String>, id: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().clickable { open = true; q = "" }.padding(vertical = 10.dp)) {
        Text(label, Modifier.weight(1f))
        Text(list.getOrNull(id)?.ifEmpty { null } ?: "ID $id", Modifier.weight(2f), color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider()
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text(label) },
        confirmButton = { TextButton({ open = false }) { Text("Tutup") } },
        text = {
            Column {
                Field("Cari nama", q) { q = it }
                val found = list.indices.filter { list[it].isNotEmpty() && list[it].contains(q, true) }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(found) { Text(list[it], Modifier.fillMaxWidth().clickable { onPick(it); open = false }.padding(vertical = 12.dp)) }
                }
            }
        })
}

private val GROUPS = listOf("Armor" to listOf(1, 2, 3, 4, 5), "Senjata" to (7..20).toList(), "Talisman" to listOf(6))

@Composable
fun EquipTab(d: ByteArray, onChange: (ByteArray) -> Unit) {
    var selected by remember { mutableIntStateOf(-1) }
    var filter by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var group by remember { mutableIntStateOf(0) }
    val all = (1..20).map { names("e$it") }
    val jewels = names("jewels")
    val skills = names("skills")
    fun label(i: Int): String {
        val t = Equip.type(d, i)
        if (t !in 1..20) return "${i + 1}. kosong"
        val id = Codec.u16(d, Equip.at(i) + 2)
        return "${i + 1}. ${all[t - 1].getOrNull(id) ?: "ID $id"} (${TYPES[t]})"
    }

    if (selected >= 0) {
        val p = Equip.at(selected)
        val t = Equip.type(d, selected)
        TextButton({ selected = -1 }) { Text("← Daftar") }
        Row(verticalAlignment = Alignment.CenterVertically) { Ikon(t); Text(label(selected), Modifier.padding(start = 8.dp)) }
        Picker("Jenis", TYPES, t) { onChange(Equip.set(d, selected, it, 1)) }
        if (t !in 1..20) return
        Picker("Nama", all[t - 1], Codec.u16(d, p + 2)) { onChange(Equip.set(d, selected, t, it)) }
        // jewel: bit 15 (terkunci) dipertahankan
        (0..2).forEach { j ->
            val raw = Codec.u16(d, p + 6 + j * 2)
            Picker("Jewel ${j + 1}", jewels, raw and 0x7fff) { onChange(Equip.put(d, p + 6 + j * 2, it or (raw and 0x8000))) }
        }
        fun byteAt(o: Int, v: Int) = d.clone().also { it[p + o] = v.toByte() }
        if (t == 6) {
            Picker("Jumlah slot", listOf("0", "1", "2", "3"), d[p + 1].toInt()) { onChange(byteAt(1, it)) }
            listOf(12, 16).forEachIndexed { n, o ->
                Picker("Skill ${n + 1}", skills, Codec.u16(d, p + o)) { onChange(Equip.put(d, p + o, it)) }
                val points = Codec.u16(d, p + o + 2).toShort().toInt()
                Row {
                    TextButton({ onChange(Equip.put(d, p + o + 2, points - 1)) }) { Text("−") }
                    Text("Poin $points", Modifier.padding(12.dp))
                    TextButton({ onChange(Equip.put(d, p + o + 2, points + 1)) }) { Text("+") }
                }
            }
        } else {
            val name = if (t <= 5) "Upgrade (byte)" else "Kinsect level (byte)"
            val v = d[p + 1].toInt() and 255
            Row {
                TextButton({ if (v > 0) onChange(byteAt(1, v - 1)) }) { Text("−") }
                Text("$name: $v", Modifier.padding(12.dp))
                TextButton({ if (v < 255) onChange(byteAt(1, v + 1)) }) { Text("+") }
            }
        }
        TextButton({ onChange(Equip.set(d, selected, 0, 0)); selected = -1 }) { Text("Hapus equipment") }
        return
    }
    val types = GROUPS[group].second
    TabRow(group) {
        GROUPS.forEachIndexed { i, g -> Tab(group == i, { group = i; filter = 0; page = 0 }, text = { Text(g.first) }) }
    }
    if (types.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
        FilterChip(filter == 0, { filter = 0; page = 0 }, label = { Text("Semua") })
        types.forEach { t ->
            FilterChip(filter == t, { filter = t; page = 0 }, label = { Text(TYPES[t]) }, leadingIcon = { Ikon(t) },
                modifier = Modifier.padding(start = 6.dp))
        }
    }
    val used = (0 until Equip.SLOTS).filter { val t = Equip.type(d, it); t in types && (filter == 0 || t == filter) }
    val pages = maxOf(1, (used.size + 29) / 30)
    if (page >= pages) page = pages - 1
    Button({
        val free = (0 until Equip.SLOTS).firstOrNull { Equip.type(d, it) == 0 }
        if (free != null) { onChange(Equip.set(d, free, if (filter == 0) types[0] else filter, 1)); selected = free }
    }, Modifier.fillMaxWidth()) { Text("+ Tambah") }
    Text("${used.size} equipment · halaman ${page + 1}/$pages")
    used.drop(page * 30).take(30).forEach { i ->
        val t = Equip.type(d, i)
        val id = Codec.u16(d, Equip.at(i) + 2)
        Row(Modifier.fillMaxWidth().clickable { selected = i }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Ikon(t)
            Column(Modifier.padding(start = 12.dp)) {
                Text(all[t - 1].getOrNull(id) ?: "ID $id")
                Text("Slot ${i + 1} · ${TYPES[t]}", style = MaterialTheme.typography.bodySmall)
            }
        }
        HorizontalDivider()
    }
    Row {
        TextButton({ page-- }, enabled = page > 0) { Text("Sebelumnya") }
        TextButton({ page++ }, enabled = page + 1 < pages) { Text("Berikutnya") }
    }
}
