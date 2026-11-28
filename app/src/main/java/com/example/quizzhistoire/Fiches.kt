// ============================================================================
// QUIZZ HISTOIRE - Fiches de révision
// ============================================================================

package com.example.quizzhistoire

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Balayage horizontal : vers la droite = fiche suivante, vers la gauche = précédente. */
fun Modifier.balayageFiches(onSuivante: () -> Unit, onPrecedente: () -> Unit): Modifier =
    this.pointerInput(onSuivante, onPrecedente) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                if (total > 140f) onSuivante() else if (total < -140f) onPrecedente()
                total = 0f
            },
            onDragCancel = { total = 0f },
            onHorizontalDrag = { _, dx -> total += dx }
        )
    }

@Composable
fun LigneFiche(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(libelle, fontSize = 14.sp, color = Color.Gray, modifier = Modifier.width(130.dp))
        Text(valeur, fontSize = 15.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun EcranFichesH(categorie: Categorie) {
    val ctx = LocalContext.current
    val serie = remember(categorie) { SeriesCache.obtenir(ctx, categorie.fichier) }
    val n = serie.items.size
    var recherche by remember { mutableStateOf("") }
    var ouvert by remember { mutableStateOf<Int?>(null) }
    BackHandler(enabled = ouvert != null) { ouvert = null }

    val i = ouvert
    if (i != null) {
        val d = serie.items[i]
        Column(
            Modifier
                .fillMaxSize()
                .balayageFiches(
                    onSuivante = { ouvert = (i + 1) % n },
                    onPrecedente = { ouvert = (i - 1 + n) % n }
                )
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(d.nom, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LigneFiche("Période", d.periode)
                    LigneFiche(serie.groupeLabel, d.groupe)
                    if (d.surnoms.isNotEmpty()) LigneFiche("Surnom", d.surnoms.joinToString(" · "))
                    if (serie.complet && i > 0) LigneFiche("Précédent", serie.items[i - 1].nom)
                    if (serie.complet && i < n - 1) LigneFiche("Suivant", serie.items[i + 1].nom)
                }
            }
            Spacer(Modifier.height(12.dp))
            BlocFrise(serie, i, onChoix = { ouvert = it })
            if (d.notes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("À retenir", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        d.notes.forEach { Text("• $it", fontSize = 15.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Glisse vers la droite : fiche suivante · vers la gauche : fiche précédente",
                fontSize = 12.sp, color = Color.Gray
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { ouvert = (0 until n).random() }, Modifier.fillMaxWidth().height(52.dp)) {
                Text("Fiche aléatoire")
            }
            Spacer(Modifier.height(16.dp))
        }
    } else {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Fiches : ${serie.titre}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextField(
                value = recherche,
                onValueChange = { recherche = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Rechercher") },
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            val q = normaliser(recherche)
            val filtres = serie.items.withIndex().filter { (_, d) ->
                q.isEmpty() || normaliser(d.nom).contains(q) || normaliser(d.groupe).contains(q) ||
                    d.surnoms.any { normaliser(it).contains(q) }
            }
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(filtres) { _, iv ->
                    Card(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { ouvert = iv.index }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(iv.value.nom, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("${iv.value.periode} · ${iv.value.groupe}", fontSize = 13.sp, color = Color.Gray)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { ouvert = (0 until n).random() }, Modifier.fillMaxWidth().height(52.dp)) {
                Text("Fiche aléatoire")
            }
        }
    }
}
