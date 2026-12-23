package br.com.lumivox.app.feature.braille

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp

private const val BLANK_CELL = 0x2800

// Medidas em relação à distância entre dois pontos, próximas às do Braille impresso.
private const val CELL_WIDTH = 2.4f
private const val LINE_HEIGHT = 4f
private const val DOT_RADIUS = 0.34f
private const val EMPTY_RADIUS = 0.1f

/** Os pontos em relevo de uma cela, de 1 a 6. */
internal fun brailleDots(cell: Char): List<Int> =
    (1..6).filter { dot -> (cell.code - BLANK_CELL) and (1 shl (dot - 1)) != 0 }

/** Coluna e linha de um ponto: 1, 2 e 3 descem à esquerda; 4, 5 e 6, à direita. */
internal fun dotPosition(dot: Int): Pair<Int, Int> = (dot - 1) / 3 to (dot - 1) % 3

/** Divide em linhas de até [columns] celas, de preferência nos espaços. */
internal fun wrapBraille(cells: String, columns: Int): List<String> = buildList {
    cells.split('\n').forEach { paragraph ->
        var start = 0
        while (paragraph.length - start > columns) {
            val space = paragraph.lastIndexOf(' ', start + columns)
            if (space > start) {
                add(paragraph.substring(start, space))
                start = space + 1
            } else {
                add(paragraph.substring(start, start + columns))
                start += columns
            }
        }
        add(paragraph.substring(start))
    }
}

/**
 * Desenha as celas ponto a ponto. Com a fonte do Android, uma cela só com pontos da
 * direita podia aparecer à esquerda, virando outra letra.
 */
@Composable
internal fun BrailleCells(
    cells: String,
    largeText: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val gap = with(LocalDensity.current) { (if (largeText) 13.sp else 10.sp).toDp() }

    BoxWithConstraints(modifier) {
        val columns = (maxWidth / (gap * CELL_WIDTH)).toInt().coerceAtLeast(1)
        val lines = remember(cells, columns) { wrapBraille(cells, columns) }

        LazyColumn(Modifier.fillMaxSize()) {
            items(lines) { line ->
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(gap * LINE_HEIGHT)
                ) {
                    val step = gap.toPx()
                    line.forEachIndexed { index, cell ->
                        if (cell == ' ') return@forEachIndexed
                        val raised = brailleDots(cell)
                        for (dot in 1..6) {
                            val (column, row) = dotPosition(dot)
                            val center = Offset(
                                x = step * (index * CELL_WIDTH + 0.5f + column),
                                y = step * (1f + row)
                            )
                            if (dot in raised) {
                                drawCircle(color, step * DOT_RADIUS, center)
                            } else {
                                drawCircle(color.copy(alpha = 0.45f), step * EMPTY_RADIUS, center)
                            }
                        }
                    }
                }
            }
        }
    }
}
