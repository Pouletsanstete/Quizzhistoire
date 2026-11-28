// ============================================================================
// QUIZZ HISTOIRE - Paramètres, questions, résultats (communs à toutes les catégories)
// ============================================================================

package com.example.quizzhistoire

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val VERT = Color(0xFF2E7D32)
private val ROUGE = Color(0xFFC62828)

@Composable
fun QuizSerie(categorie: Categorie, onRetour: () -> Unit) {
    val ctx = LocalContext.current
    val serie = remember(categorie) { SeriesCache.obtenir(ctx, categorie.fichier) }
    var phase by remember { mutableStateOf(0) }
    var nbQuestions by remember { mutableStateOf(20f) }
    var modes by remember(serie) { mutableStateOf(modesDisponibles(serie)) }
    var questions by remember { mutableStateOf(listOf<QH>()) }
    var index by remember { mutableStateOf(0) }
    var reponses by remember { mutableStateOf(listOf<Boolean>()) }
    var sauvee by remember { mutableStateOf(lirePartieH(ctx, categorie.id, serie)) }
    var confirmer by remember { mutableStateOf(false) }

    // Retour : confirmation pendant la partie, sinon on remonte d'un écran.
    BackHandler(enabled = true) {
        if (phase == 1) confirmer = true else onRetour()
    }

    fun demarrer() {
        questions = genererQuestionsH(serie, nbQuestions.toInt(), modes)
        if (questions.isEmpty()) return
        index = 0
        reponses = emptyList()
        effacerPartieH(ctx, categorie.id)
        sauvee = null
        phase = 1
    }

    if (confirmer) {
        DialogQuitter(
            onContinuer = { confirmer = false },
            onPause = {
                sauverPartieH(ctx, categorie.id, questions, index, reponses)
                sauvee = lirePartieH(ctx, categorie.id, serie)
                confirmer = false
                phase = 0
                onRetour()
            },
            onAbandonner = {
                effacerPartieH(ctx, categorie.id)
                sauvee = null
                confirmer = false
                phase = 0
                onRetour()
            }
        )
    }

    when (phase) {
        0 -> EcranParamsH(
            serie, nbQuestions, { nbQuestions = it }, modes, { modes = it },
            onDemarrer = { demarrer() },
            partie = sauvee,
            onReprendre = { p ->
                questions = p.questions
                index = p.index
                reponses = p.reponses
                phase = 1
            }
        )
        1 -> EcranQuestionH(
            serie = serie,
            q = questions[index],
            index = index,
            total = questions.size,
            onRepondu = { correct ->
                reponses = reponses + correct
                if (index + 1 < questions.size) {
                    index++
                    sauverPartieH(ctx, categorie.id, questions, index, reponses)
                } else {
                    effacerPartieH(ctx, categorie.id)
                    sauvee = null
                    phase = 2
                }
            },
            onAbandon = { confirmer = true }
        )
        else -> EcranResultatsH(serie, questions, reponses, onRef = { demarrer() }, onMenu = onRetour)
    }
}

@Composable
fun EcranParamsH(
    serie: Serie,
    nbQuestions: Float,
    onNb: (Float) -> Unit,
    modes: List<ModeH>,
    onModes: (List<ModeH>) -> Unit,
    onDemarrer: () -> Unit,
    partie: PartieH?,
    onReprendre: (PartieH) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text(serie.titre, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        if (partie != null) {
            CarteReprise(
                "Question ${partie.index + 1} / ${partie.questions.size} · ${partie.reponses.count { it }} bonne(s) réponse(s)",
                onReprendre = { onReprendre(partie) }
            )
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("Nombre de questions", fontWeight = FontWeight.Bold)
                Text("${nbQuestions.toInt()} questions", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = nbQuestions,
                    onValueChange = { onNb((it / 5f).toInt() * 5f) },
                    valueRange = 5f..50f,
                    steps = 8
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Types de questions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        modesDisponibles(serie).forEach { mode ->
            val actif = mode in modes
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onModes(if (actif) { if (modes.size > 1) modes - mode else modes } else modes + mode) },
                colors = CardDefaults.cardColors(
                    containerColor = if (actif) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (actif) "☑" else "☐", fontSize = 18.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(libelleMode(mode, serie))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDemarrer, Modifier.fillMaxWidth().height(56.dp)) { Text("Commencer", fontSize = 18.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Enonce(texte: String) {
    Card(Modifier.fillMaxWidth().border(4.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))) {
        Text(texte, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
    }
}

@Composable
fun ChampH(
    libelle: String,
    valeur: String,
    onSaisie: (String) -> Unit,
    verrouille: Boolean,
    verdict: Boolean?,
    attendu: String
) {
    TextField(
        value = valeur,
        onValueChange = { if (!verrouille) onSaisie(it) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        label = { Text(libelle, fontSize = 13.sp) },
        singleLine = true,
        enabled = !verrouille,
        isError = verdict == false,
        supportingText = {
            when (verdict) {
                true -> Text("Juste !", color = VERT, fontSize = 12.sp)
                false -> Text("Faux. Attendu : $attendu", color = ROUGE, fontSize = 12.sp)
                null -> {}
            }
        }
    )
}

private enum class ChampFiche { DEBUT, FIN, GROUPE, SURNOM }

@Composable
fun EcranQuestionH(
    serie: Serie,
    q: QH,
    index: Int,
    total: Int,
    onRepondu: (Boolean) -> Unit,
    onAbandon: () -> Unit
) {
    val d = serie.items[q.idx]
    val champs = remember(q) {
        buildList {
            add(ChampFiche.DEBUT)
            if (d.fin != null) add(ChampFiche.FIN)
            add(ChampFiche.GROUPE)
            if (d.surnoms.isNotEmpty()) add(ChampFiche.SURNOM)
        }
    }
    var saisies by remember(q) { mutableStateOf<Map<ChampFiche, String>>(champs.associateWith { "" }) }
    var verdicts by remember(q) { mutableStateOf<Map<ChampFiche, Boolean>>(emptyMap()) }
    var choisi by remember(q) { mutableStateOf<String?>(null) }
    var valide by remember(q) { mutableStateOf(false) }
    var correct by remember(q) { mutableStateOf(false) }
    var selFrise by remember(q) { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Question ${index + 1} / $total", fontWeight = FontWeight.Bold)
            TextButton(onClick = onAbandon) { Text("Quitter") }
        }
        LinearProgressIndicator(progress = { (index + 1f) / total }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (q.mode == ModeH.FICHE) {
                Enonce("Complète la fiche : ${d.nom}")
                Spacer(Modifier.height(8.dp))
                champs.forEach { c ->
                    val libelle = when (c) {
                        ChampFiche.DEBUT -> serie.debutLabel
                        ChampFiche.FIN -> serie.finLabel
                        ChampFiche.GROUPE -> serie.groupeLabel
                        ChampFiche.SURNOM -> "Surnom"
                    }
                    val attendu = when (c) {
                        ChampFiche.DEBUT -> anneeTxt(d.debut)
                        ChampFiche.FIN -> d.fin?.let { anneeTxt(it) } ?: ""
                        ChampFiche.GROUPE -> d.groupe
                        ChampFiche.SURNOM -> d.surnoms.first()
                    }
                    ChampH(
                        libelle = libelle,
                        valeur = saisies[c] ?: "",
                        onSaisie = { v -> saisies = saisies.toMutableMap().apply { put(c, v) } },
                        verrouille = valide,
                        verdict = verdicts[c],
                        attendu = attendu
                    )
                }
            } else {
                Enonce(enonce(serie, q))
                Spacer(Modifier.height(8.dp))
                q.choix.forEach { option ->
                    val neutre = Color(0xFFBDBDBD)
                    val couleur = when {
                        valide && option == q.bonne -> VERT
                        valide && option == choisi -> ROUGE
                        !valide && option == choisi -> MaterialTheme.colorScheme.primary
                        else -> neutre
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .border(if (couleur == neutre) 1.dp else 4.dp, couleur, RoundedCornerShape(10.dp))
                            .clickable(enabled = !valide) { choisi = option }
                            .padding(14.dp)
                    ) { Text(option, fontSize = 17.sp) }
                }
                if (valide) {
                    val bon = serie.items.first { it.nom == q.bonne }
                    Spacer(Modifier.height(8.dp))
                    Text("${bon.nom} : ${bon.periode} (${bon.groupe})", fontSize = 14.sp, color = Color.Gray)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (valide) {
            // où se situe la bonne réponse dans l'histoire
            val ib = if (q.mode == ModeH.FICHE) q.idx else serie.items.indexOfFirst { it.nom == q.bonne }.coerceAtLeast(0)
            Frise(serie, ib, onChoix = { selFrise = it })
            selFrise?.let { k ->
                val o = serie.items[k]
                Text("${o.nom} : ${o.periode} (${o.groupe})", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
        }
        if (!valide) {
            val pret = if (q.mode == ModeH.FICHE) champs.all { (saisies[it] ?: "").isNotBlank() } else choisi != null
            Button(
                onClick = {
                    if (q.mode == ModeH.FICHE) {
                        val v = champs.associateWith { c ->
                            val s = saisies[c] ?: ""
                            when (c) {
                                ChampFiche.DEBUT -> anneeJuste(s, d.debut)
                                ChampFiche.FIN -> anneeJuste(s, d.fin ?: -1)
                                ChampFiche.GROUPE -> groupeJuste(s, d.groupe)
                                ChampFiche.SURNOM -> surnomJuste(s, d)
                            }
                        }
                        verdicts = v
                        correct = v.values.all { it }
                    } else {
                        correct = choisi == q.bonne
                    }
                    valide = true
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                enabled = pret
            ) { Text("Valider", fontSize = 18.sp) }
        } else {
            Text(
                if (correct) "Correct !" else "Faux",
                fontSize = 24.sp, fontWeight = FontWeight.Bold,
                color = if (correct) VERT else ROUGE,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Button(onClick = { onRepondu(correct) }, Modifier.fillMaxWidth().height(54.dp)) {
                Text(if (index + 1 < total) "Suite" else "Voir les résultats", fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun EcranResultatsH(serie: Serie, questions: List<QH>, reponses: List<Boolean>, onRef: () -> Unit, onMenu: () -> Unit) {
    val score = reponses.count { it }
    val pct = if (reponses.isNotEmpty()) score * 100 / reponses.size else 0
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Quiz terminé !", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text(
            "$score / ${reponses.size}", fontSize = 56.sp, fontWeight = FontWeight.Bold,
            color = when {
                pct >= 80 -> VERT
                pct >= 50 -> Color(0xFFF9A825)
                else -> ROUGE
            }
        )
        Text("$pct % de réussite", fontSize = 18.sp)
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(onClick = onRef, Modifier.weight(1f)) { Text("Refaire") }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(onClick = onMenu, Modifier.weight(1f)) { Text("Menu") }
        }
        Spacer(Modifier.height(20.dp))
        questions.forEachIndexed { i, q ->
            val ok = reponses.getOrNull(i) ?: false
            val d = serie.items[q.idx]
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(if (ok) "✔" else "✘", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        if (q.mode == ModeH.FICHE) "Fiche : ${d.nom}" else enonce(serie, q),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                    if (!ok) {
                        Text(
                            if (q.mode == ModeH.FICHE) "${d.periode} · ${d.groupe}" + (d.surnoms.firstOrNull()?.let { " · $it" } ?: "")
                            else "Réponse : ${q.bonne}",
                            fontSize = 12.sp, color = Color.Gray
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
