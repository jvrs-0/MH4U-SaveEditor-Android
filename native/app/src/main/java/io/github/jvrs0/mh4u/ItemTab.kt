package io.github.jvrs0.mh4u

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class ItemData(val names: List<String>, meta: List<String>) {
    private val icons = meta.map { it.substringBefore('\t') }
    private val cats = meta.map { it.substringAfter('\t') }
    fun name(id: Int) = names.getOrNull(id) ?: "ID $id"
    fun icon(id: Int) = icons.getOrNull(id).orEmpty()
    fun cat(id: Int) = cats.getOrNull(id).orEmpty()
    val valid = names.indices.filter {
        val n = names[it]
        it > 0 && !n.startsWith("dummy", true) && !n.startsWith("Invalid Message") && n != "(None)" && n.any { c -> c != '-' }
    }
}

private val STARTER = listOf("Mega Potion", "Max Potion", "Ancient Potion", "Mega Nutrients", "Mega Dash Juice",
    "Mega Armorskin", "Mega Demondrug", "Immunizer", "Dust of Life", "Lifepowder", "Might Seed", "Adamant Seed",
    "Farcaster", "Flash Bomb", "Sonic Bomb", "Pitfall Trap", "Shock Trap", "Whetstone", "Herbal Medicine",
    "Cool Drink", "Hot Drink")
private val CATS = listOf("" to "Semua", "k" to "Konsumsi", "a" to "Amunisi", "m" to "Material", "j" to "Jewel", "t" to "Tiket")

@Composable
private fun ItemIcon(name: String) {
    val assets = LocalContext.current.assets
    val image = remember(name) {
        runCatching { assets.open("icons/$name.webp").use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
    }
    if (image != null) Image(image, null, Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
}

@Composable
private fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label -> FilterChip(selected == i, { onSelect(i) }, label = { Text(label) }) }
    }
}

@Composable
fun ItemTab(d: ByteArray, items: ItemData, onChange: (ByteArray) -> Unit) {
    var page by remember { mutableIntStateOf(0) } // 0 = Item Box, 1..4 = pouch
    var query by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("99") }
    var cat by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val amount = count.toIntOrNull()?.takeIf { it in 1..99 }
    val q = query.trim()
    val code = CATS[cat].first
    fun inCat(id: Int) = code.isEmpty() || items.cat(id) == code

    fun pick(id: Int) {
        val n = amount ?: run { message = "Jumlah harus 1-99."; return }
        val next = if (page == 0) ItemBox.add(d, id, n)
            else ItemBox.set(d, target, id, n, ItemBox.POUCHES[page - 1])
        if (next == null) message = "Item Box penuh."
        else { onChange(next); message = "${items.name(id)} × $n" }
    }

    @Composable
    fun Line(s: ItemBox.Slot, label: String, selected: Boolean, base: Int) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(items.icon(s.id))
            Text(label, Modifier.weight(1f).padding(start = 8.dp))
            if (page > 0) RadioButton(selected, { target = s.index })
            if (s.id != 0) {
                TextButton({ amount?.let { onChange(ItemBox.set(d, s.index, s.id, it, base)) } }) { Text("Ubah") }
                TextButton({ onChange(ItemBox.set(d, s.index, 0, 0, base)) }) { Text("✕") }
            }
        }
    }

    Chips(listOf("Item Box", "Pouch 1", "Pouch 2", "Pouch 3", "Gunner"), page) { page = it; message = "" }
    Field("Cari item", query) { query = it }
    Field("Jumlah (1-99)", count, true) { count = it }
    if (page == 0) Chips(CATS.map { it.second }, cat) { cat = it }
    else Text("Pilih slot, lalu cari item untuk mengisinya.")
    if (q.isNotEmpty()) items.valid.asSequence().filter { items.name(it).contains(q, true) }.take(8).forEach { id ->
        OutlinedButton({ pick(id) }, Modifier.fillMaxWidth()) {
            ItemIcon(items.icon(id)); Text(" + ${items.name(id)}")
        }
    }
    if (message.isNotEmpty()) Text(message)

    if (page == 0) {
        Button({ onChange(ItemBox.fill(d, ::inCat)) ; message = "Jumlah jadi 99: ${CATS[cat].second}" },
            Modifier.fillMaxWidth(), enabled = code.isNotEmpty()) { Text("99 untuk kategori ini") }
        OutlinedButton({ onChange(ItemBox.merge(d)); message = "Item ganda digabung." }, Modifier.fillMaxWidth()) { Text("Gabungkan item ganda") }
        Text("Preset (pakai kolom Jumlah)")
        listOf("Starter" to { STARTER.map { items.names.indexOf(it) }.filter { it > 0 } },
            "Semua amunisi" to { items.valid.filter { items.cat(it) == "a" } },
            "Semua jewel" to { items.valid.filter { items.cat(it) == "j" } }).forEach { (label, ids) ->
            OutlinedButton({
                val n = amount ?: run { message = "Jumlah harus 1-99."; return@OutlinedButton }
                val (next, failed) = ItemBox.addAll(d, ids(), n)
                onChange(next)
                message = if (failed == 0) "Preset $label ditambahkan." else "Item Box penuh, $failed item tidak muat."
            }, Modifier.fillMaxWidth()) { Text(label) }
        }
        val owned = ItemBox.read(d).filter { inCat(it.id) && items.name(it.id).contains(q, true) }
        Text("${owned.size} slot terisi" + if (owned.size > 50) " (tampil 50)" else "")
        owned.take(50).forEach { Line(it, "${items.name(it.id)} × ${it.count}", false, ItemBox.START) }
        TextButton({ confirm = "Kosongkan Item Box?" to { onChange(ItemBox.clearBox(d)) } }) { Text("Kosongkan Item Box") }
    } else {
        val base = ItemBox.POUCHES[page - 1]
        repeat(ItemBox.POUCH_SLOTS) {
            val s = ItemBox.slot(d, it, base)
            Line(s, "${it + 1}. " + if (s.id == 0) "kosong" else "${items.name(s.id)} × ${s.count}", target == it, base)
        }
        TextButton({ confirm = "Kosongkan pouch ini?" to { onChange(ItemBox.clearPouches(d, listOf(page - 1))) } }) { Text("Kosongkan pouch ini") }
        TextButton({ confirm = "Kosongkan semua pouch?" to { onChange(ItemBox.clearPouches(d)) } }) { Text("Kosongkan semua pouch") }
    }
    confirm?.let { (title, action) ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(title) },
            confirmButton = { TextButton({ action(); confirm = null }) { Text("Kosongkan") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Batal") } })
    }
}
