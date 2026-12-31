package io.github.jvrs0.mh4u

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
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

/** Tombol berisi nama saat ini; ketuk untuk mencari dan memilih. */
@Composable
private fun Picker(label: String, list: List<String>, id: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    OutlinedButton({ open = !open; q = "" }, Modifier.fillMaxWidth()) {
        Text("$label: ${list.getOrNull(id)?.ifEmpty { null } ?: "ID $id"}")
    }
    if (open) {
        Field("Cari nama", q) { q = it }
        list.indices.asSequence().filter { list[it].isNotEmpty() && list[it].contains(q, true) }.take(8).forEach {
            TextButton({ onPick(it); open = false }) { Text(list[it]) }
        }
    }
}

@Composable
fun EquipTab(d: ByteArray, onChange: (ByteArray) -> Unit) {
    var selected by remember { mutableIntStateOf(-1) }
    var filter by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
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
        Text(label(selected))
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
    Picker("Filter jenis", listOf("Semua") + TYPES.drop(1), filter) { filter = it; page = 0 }
    val used = (0 until Equip.SLOTS).filter { Equip.type(d, it) != 0 && (filter == 0 || Equip.type(d, it) == filter) }
    Button({ selected = (0 until Equip.SLOTS).firstOrNull { Equip.type(d, it) == 0 } ?: -1 }, Modifier.fillMaxWidth()) {
        Text("+ Tambah di slot kosong")
    }
    Text("${used.size} equipment · halaman ${page + 1}")
    used.drop(page * 30).take(30).forEach { i -> OutlinedButton({ selected = i }, Modifier.fillMaxWidth()) { Text(label(i)) } }
    Row {
        TextButton({ page-- }, enabled = page > 0) { Text("Sebelumnya") }
        TextButton({ page++ }, enabled = (page + 1) * 30 < used.size) { Text("Berikutnya") }
    }
}
