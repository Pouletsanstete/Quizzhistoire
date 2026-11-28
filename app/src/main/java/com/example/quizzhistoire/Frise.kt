// ============================================================================
// QUIZZ HISTOIRE - Frise chronologique : situe un dirigeant dans la série
// ============================================================================

package com.example.quizzhistoire

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

private val PALETTE = listOf(
    Color(0xFF64B5F6), Color(0xFFFFB74D), Color(0xFF81C784), Color(0xFFBA68C8),
    Color(0xFFE57373), Color(0xFF4DB6AC), Color(0xFFFFD54F), Color(0xFF90A4AE),
    Color(0xFFA1887F), Color(0xFFF06292)
)
private val ROUGE_FRISE = Color(0xFFD32F2F)
private const val LARGEUR_TOTALE_DP = 1600f

/**
 * Frise défilante : bandeau des groupes (dynasties, partis...), un segment par dirigeant
 * (le courant est entouré en rouge) et une échelle d'années. Elle se centre sur le dirigeant courant.
 */
@Composable
fun Frise(serie: Serie, courant: Int, modifier: Modifier = Modifier, onChoix: ((Int) -> Unit)? = null) {
    val items = serie.items
    val cur = items[courant]
    val anDebut = items.minOf { it.debut } - 2
    val anFin = items.maxOf { it.finEff } + 2
    val span = (anFin - anDebut).toFloat()
    val groupes = remember(serie) { serie.groupes }
    val tm = rememberTextMeasurer()
    val densite = LocalDensity.current
    val scroll = rememberScrollState()

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val vuePx = with(densite) { maxWidth.toPx() }
        val totalPx = with(densite) { LARGEUR_TOTALE_DP.dp.toPx() }
        val kAn = totalPx / span
        val centrePx = ((cur.debut + cur.finEff) / 2f - anDebut) * kAn

        LaunchedEffect(courant, scroll.maxValue) {
            scroll.scrollTo((centrePx - vuePx / 2f).toInt().coerceAtLeast(0))
        }

        Row(Modifier.horizontalScroll(scroll)) {
            Canvas(
                Modifier
                    .width(LARGEUR_TOTALE_DP.dp)
                    .height(118.dp)
                    .pointerInput(items, kAn) {
                        detectTapGestures { off ->
                            if (onChoix != null && off.y <= 72.dp.toPx()) {
                                val an = anDebut + off.x / kAn
                                fun ecart(k: Int): Float {
                                    val d = items[k]
                                    val a0 = d.debut.toFloat()
                                    val a1 = d.finEff.toFloat()
                                    return if (an < a0) a0 - an else if (an > a1) an - a1 else 0f
                                }
                                // le segment touché (ou le plus proche, à 20 dp près) ; à égalité, le plus court
                                val k = items.indices.minByOrNull { ecart(it) * 1000f + (items[it].finEff - items[it].debut) }
                                if (k != null && ecart(k) * kAn <= 20.dp.toPx()) onChoix(k)
                            }
                        }
                    }
            ) {
                val px = 1.dp.toPx()
                fun x(an: Float) = (an - anDebut) * kAn
                val style = TextStyle(fontSize = 11.sp, color = Color(0xFF212121))

                // 1. bandeau des groupes (suites de dirigeants du même groupe)
                var i = 0
                while (serie.bandeau && i < items.size) {
                    var j = i
                    while (j + 1 < items.size && items[j + 1].groupe == items[i].groupe) j++
                    val x0 = x(items[i].debut.toFloat())
                    val x1 = x(items[j].finEff.toFloat())
                    val couleur = PALETTE[groupes.indexOf(items[i].groupe).coerceAtLeast(0) % PALETTE.size]
                    drawRect(couleur, Offset(x0, 0f), Size(max(x1 - x0, 3f * px), 24f * px))
                    val t = tm.measure(AnnotatedString(items[i].groupe), style)
                    if (t.size.width <= x1 - x0 - 6 * px) {
                        drawText(t, topLeft = Offset(x0 + ((x1 - x0) - t.size.width) / 2f, 12f * px - t.size.height / 2f))
                    }
                    i = j + 1
                }

                // 2. un segment par dirigeant
                items.forEachIndexed { k, d ->
                    val x0 = x(d.debut.toFloat())
                    val x1 = max(x(d.finEff.toFloat()), x0 + 3f * px)
                    val base = if (serie.bandeau) PALETTE[groupes.indexOf(d.groupe).coerceAtLeast(0) % PALETTE.size] else Color(0xFF90A4AE)
                    val c = if (k % 2 == 0) base.copy(alpha = 0.55f) else base.copy(alpha = 0.85f)
                    drawRect(c, Offset(x0, 30f * px), Size(x1 - x0, 36f * px))
                    drawRect(Color.White, Offset(x0, 30f * px), Size(x1 - x0, 36f * px), style = Stroke(width = 0.8f * px))
                }
                // le dirigeant courant, entouré en rouge
                val cx0 = x(cur.debut.toFloat())
                val cx1 = max(x(cur.finEff.toFloat()), cx0 + 3f * px)
                drawRect(ROUGE_FRISE, Offset(cx0 - px, 28f * px), Size(cx1 - cx0 + 2 * px, 40f * px), style = Stroke(width = 3f * px))

                // 3. échelle d'années
                val pas = listOf(1, 2, 5, 10, 25, 50, 100).firstOrNull { it * kAn >= 46f * px } ?: 100
                var an = ((anDebut + pas - 1) / pas) * pas
                while (an <= anFin) {
                    val xa = x(an.toFloat())
                    drawLine(Color(0xFF757575), Offset(xa, 70f * px), Offset(xa, 76f * px), strokeWidth = px)
                    val t = tm.measure(AnnotatedString(if (an == 0) "J.-C." else anneeTxt(an)), TextStyle(fontSize = 10.sp, color = Color(0xFF616161)))
                    drawText(t, topLeft = Offset(xa - t.size.width / 2f, 78f * px))
                    an += pas
                }
                drawLine(Color(0xFF757575), Offset(0f, 70f * px), Offset(size.width, 70f * px), strokeWidth = px)

                // 4. nom du dirigeant courant sous l'échelle
                val t = tm.measure(
                    AnnotatedString("${cur.nom} (${cur.periode})"),
                    TextStyle(fontSize = 12.sp, color = ROUGE_FRISE, fontWeight = FontWeight.Bold)
                )
                val cx = (cx0 + cx1) / 2f
                val tx = min(max(cx - t.size.width / 2f, 2f * px), size.width - t.size.width - 2f * px)
                drawText(t, topLeft = Offset(tx, 96f * px))
            }
        }
    }
}

@Composable
fun BlocFrise(serie: Serie, courant: Int, onChoix: ((Int) -> Unit)? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Frise historique", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Frise(serie, courant, onChoix = onChoix)
            Text("Fais défiler la frise horizontalement" + (if (onChoix != null) " et touche un segment pour ouvrir sa fiche." else "."), fontSize = 12.sp, color = Color.Gray)
        }
    }
}
