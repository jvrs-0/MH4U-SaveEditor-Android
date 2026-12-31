package io.github.jvrs0.mh4u

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

var english by mutableStateOf(false)
fun tx(id: String, en: String) = if (english) en else id

@Composable
fun Pill(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, leadingIcon: @Composable (() -> Unit)? = null) {
    FilterChip(selected, onClick, label, leadingIcon = leadingIcon, shape = CircleShape)
}

/** Ikon garis: 0 folder, 1 simpan, 2 pengaturan, 3 profil, 4 item, 5 equipment, 6 lainnya. */
@Composable
fun Ico(kind: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val u = size.width / 24f
        val pen = Stroke(2 * u, cap = StrokeCap.Round)
        fun line(vararg p: Int, close: Boolean = false) {
            val path = Path()
            path.moveTo(p[0] * u, p[1] * u)
            for (i in 2 until p.size step 2) path.lineTo(p[i] * u, p[i + 1] * u)
            if (close) path.close()
            drawPath(path, color, style = pen)
        }
        fun dot(x: Int, y: Int, r: Int) = drawCircle(color, r * u, Offset(x * u, y * u), style = pen)
        when (kind) {
            0 -> line(3, 6, 9, 6, 12, 9, 21, 9, 21, 19, 3, 19, close = true)
            1 -> { line(4, 4, 17, 4, 20, 7, 20, 20, 4, 20, close = true); line(8, 4, 8, 9, 15, 9, 15, 4); line(8, 20, 8, 14, 16, 14, 16, 20) }
            2 -> { line(3, 8, 21, 8); line(3, 16, 21, 16); dot(9, 8, 2); dot(15, 16, 2) }
            3 -> { dot(12, 8, 4); line(4, 21, 6, 16, 12, 14, 18, 16, 20, 21) }
            4 -> { line(3, 8, 21, 8, 21, 20, 3, 20, close = true); line(8, 8, 8, 4, 16, 4, 16, 8); line(3, 13, 21, 13) }
            5 -> line(12, 3, 20, 6, 19, 15, 12, 21, 5, 15, 4, 6, close = true)
            else -> { line(4, 7, 20, 7); line(4, 12, 20, 12); line(4, 17, 20, 17) }
        }
    }
}
