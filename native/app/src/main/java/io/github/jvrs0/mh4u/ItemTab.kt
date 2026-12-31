package io.github.jvrs0.mh4u

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val CATS get() = listOf("" to tx("Semua", "All"), "k" to tx("Konsumsi", "Consumables"), "a" to tx("Amunisi", "Ammo"), "m" to "Material", "j" to "Jewel", "t" to tx("Tiket", "Tickets"))

@Composable
private fun ItemIcon(name: String) {
    val assets = LocalContext.current.assets
    val image = Cache.image(assets, "icons/$name.webp")
    if (image != null) Image(image, null, Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label -> Pill(selected == i, { onSelect(i) }, label = { Text(label) }) }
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
        val n = amount ?: run { message = tx("Jumlah harus 1-99.", "Amount must be 1-99."); return }
        val next = if (page == 0) ItemBox.add(d, id, n)
            else ItemBox.set(d, target, id, n, ItemBox.POUCHES[page - 1])
        if (next == null) message = tx("Item Box penuh.", "Item Box is full.")
        else { onChange(next); message = "${items.name(id)} × $n" }
    }

    @Composable
    fun Line(s: ItemBox.Slot, label: String, selected: Boolean, base: Int) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(items.icon(s.id))
            Text(label, Modifier.weight(1f).padding(start = 8.dp))
            if (page > 0) RadioButton(selected, { target = s.index })
            if (s.id != 0) {
                TextButton({ amount?.let { onChange(ItemBox.set(d, s.index, s.id, it, base)) } }) { Text(tx("Ubah", "Edit")) }
                TextButton({ onChange(ItemBox.set(d, s.index, 0, 0, base)) }) { Text("✕") }
            }
        }
    }

    Chips(listOf("Item Box", "Pouch 1", "Pouch 2", "Pouch 3", "Gunner"), page) { page = it; message = "" }
    Field(tx("Cari item", "Search items"), query) { query = it }
    Field(tx("Jumlah (1-99)", "Amount (1-99)"), count, true) { count = it }
    if (page == 0) Chips(CATS.map { it.second }, cat) { cat = it }
    else Text(tx("Pilih slot, lalu cari item untuk mengisinya.", "Pick a slot, then search an item to fill it."))
    if (q.isNotEmpty()) items.valid.asSequence().filter { items.name(it).contains(q, true) }.take(8).forEach { id ->
        OutlinedButton({ pick(id) }, Modifier.fillMaxWidth()) {
            ItemIcon(items.icon(id)); Text(" + ${items.name(id)}")
        }
    }
    if (message.isNotEmpty()) Text(message)

    if (page == 0) {
        Button({ onChange(ItemBox.fill(d, ::inCat)) ; message = tx("Jumlah jadi 99: ${CATS[cat].second}", "Amount set to 99: ${CATS[cat].second}") },
            Modifier.fillMaxWidth(), enabled = code.isNotEmpty()) { Text(tx("99 untuk kategori ini", "99 for this category")) }
        OutlinedButton({ onChange(ItemBox.merge(d)); message = tx("Item ganda digabung.", "Duplicates merged.") }, Modifier.fillMaxWidth()) { Text(tx("Gabungkan item ganda", "Merge duplicate items")) }
        Text(tx("Preset (pakai kolom Jumlah)", "Presets (uses Amount field)"))
        listOf("Starter" to { STARTER.map { items.names.indexOf(it) }.filter { it > 0 } },
            tx("Semua amunisi", "All ammo") to { items.valid.filter { items.cat(it) == "a" } },
            tx("Semua jewel", "All jewels") to { items.valid.filter { items.cat(it) == "j" } }).forEach { (label, ids) ->
            OutlinedButton({
                val n = amount ?: run { message = tx("Jumlah harus 1-99.", "Amount must be 1-99."); return@OutlinedButton }
                val (next, failed) = ItemBox.addAll(d, ids(), n)
                onChange(next)
                message = if (failed == 0) tx("Preset $label ditambahkan.", "Preset $label added.") else tx("Item Box penuh, $failed item tidak muat.", "Item Box full, $failed items did not fit.")
            }, Modifier.fillMaxWidth()) { Text(label) }
        }
        val owned = ItemBox.read(d).filter { inCat(it.id) && items.name(it.id).contains(q, true) }
        Text(tx("${owned.size} slot terisi", "${owned.size} slots used") + if (owned.size > 50) tx(" (tampil 30)", " (showing 30)") else "")
        owned.take(30).forEach { Line(it, "${items.name(it.id)} × ${it.count}", false, ItemBox.START) }
        TextButton({ confirm = tx("Kosongkan Item Box?", "Empty the Item Box?") to { onChange(ItemBox.clearBox(d)) } }) { Text(tx("Kosongkan Item Box", "Empty Item Box")) }
    } else {
        val base = ItemBox.POUCHES[page - 1]
        repeat(ItemBox.POUCH_SLOTS) {
            val s = ItemBox.slot(d, it, base)
            Line(s, "${it + 1}. " + if (s.id == 0) tx("kosong", "empty") else "${items.name(s.id)} × ${s.count}", target == it, base)
        }
        TextButton({ confirm = tx("Kosongkan pouch ini?", "Empty this pouch?") to { onChange(ItemBox.clearPouches(d, listOf(page - 1))) } }) { Text(tx("Kosongkan pouch ini", "Empty this pouch")) }
        TextButton({ confirm = tx("Kosongkan semua pouch?", "Empty all pouches?") to { onChange(ItemBox.clearPouches(d)) } }) { Text(tx("Kosongkan semua pouch", "Empty all pouches")) }
    }
    confirm?.let { (title, action) ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(title) },
            confirmButton = { TextButton({ action(); confirm = null }) { Text(tx("Kosongkan", "Empty")) } },
            dismissButton = { TextButton({ confirm = null }) { Text(tx("Batal", "Cancel")) } })
    }
}
