// ============================================================================
// QUIZZ HISTOIRE - Quiz des mythologies (paramètres, questions, résultats) et fiches
// ============================================================================

package com.example.quizzhistoire

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
fun QuizMythe(categorie: Categorie, onRetour: () -> Unit) {
    val ctx = LocalContext.current
    val p = remember(categorie) { PantheonCache.obtenir(ctx, categorie.fichier) }
    val cle = "m_" + categorie.id
    var phase by remember { mutableStateOf(0) }
    var nb by remember { mutableStateOf(20f) }
    var modes by remember(p) { mutableStateOf(modesDisponiblesM(p)) }
    var questions by remember { mutableStateOf(listOf<QM>()) }
    var index by remember { mutableStateOf(0) }
    var reponses by remember { mutableStateOf(listOf<Boolean>()) }
    var sauvee by remember { mutableStateOf(lirePartieM(ctx, cle, p)) }
    var confirmer by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { if (phase == 1) confirmer = true else onRetour() }

    fun demarrer() {
        questions = genererQuestionsM(p, nb.toInt(), modes)
        if (questions.isEmpty()) return
        index = 0
        reponses = emptyList()
        effacerPartieM(ctx, cle)
        sauvee = null
        phase = 1
    }

    if (confirmer) {
        DialogQuitter(
            onContinuer = { confirmer = false },
            onPause = {
                sauverPartieM(ctx, cle, questions, index, reponses)
                sauvee = lirePartieM(ctx, cle, p)
                confirmer = false
                phase = 0
                onRetour()
            },
            onAbandonner = {
                effacerPartieM(ctx, cle)
                sauvee = null
                confirmer = false
                phase = 0
                onRetour()
            }
        )
    }

    when (phase) {
        0 -> EcranParamsM(
            p, nb, { nb = it }, modes, { modes = it }, { demarrer() }, sauvee,
            onReprendre = { s ->
                questions = s.questions
                index = s.index
                reponses = s.reponses
                phase = 1
            }
        )
        1 -> EcranQuestionM(
            p, questions[index], index, questions.size,
            onRepondu = { ok ->
                reponses = reponses + ok
                if (index + 1 < questions.size) {
                    index++
                    sauverPartieM(ctx, cle, questions, index, reponses)
                } else {
                    effacerPartieM(ctx, cle)
                    sauvee = null
                    phase = 2
                }
            },
            onAbandon = { confirmer = true }
        )
        else -> EcranResultatsM(p, questions, reponses, onRef = { demarrer() }, onMenu = onRetour)
    }
}

@Composable
fun EcranParamsM(
    p: Pantheon,
    nb: Float,
    onNb: (Float) -> Unit,
    modes: List<ModeM>,
    onModes: (List<ModeM>) -> Unit,
    onDemarrer: () -> Unit,
    partie: PartieM?,
    onReprendre: (PartieM) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text(p.titre, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                Text("${nb.toInt()} questions", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Slider(value = nb, onValueChange = { onNb((it / 5f).toInt() * 5f) }, valueRange = 5f..50f, steps = 8)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Types de questions", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        modesDisponiblesM(p).forEach { mode ->
            val actif = mode in modes
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .clickable { onModes(if (actif) { if (modes.size > 1) modes - mode else modes } else modes + mode) },
                colors = CardDefaults.cardColors(
                    containerColor = if (actif) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (actif) "☑" else "☐", fontSize = 18.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(libelleModeM(mode))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDemarrer, Modifier.fillMaxWidth().height(56.dp)) { Text("Commencer", fontSize = 18.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun EcranQuestionM(p: Pantheon, q: QM, index: Int, total: Int, onRepondu: (Boolean) -> Unit, onAbandon: () -> Unit) {
    val d = p.items[q.idx]
    var choisi by remember(q) { mutableStateOf<String?>(null) }
    var saisie by remember(q) { mutableStateOf("") }
    var valide by remember(q) { mutableStateOf(false) }
    var correct by remember(q) { mutableStateOf(false) }
    val avecImageAvant = q.mode == ModeM.IMAGE || q.mode == ModeM.IMAGE_TEXTE
    val texte = q.mode == ModeM.IMAGE_TEXTE

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Question ${index + 1} / $total", fontWeight = FontWeight.Bold)
            TextButton(onClick = onAbandon) { Text("Quitter") }
        }
        LinearProgressIndicator(progress = { (index + 1f) / total }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Card(Modifier.fillMaxWidth().border(4.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))) {
                Text(q.enonce, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
            }
            Spacer(Modifier.height(8.dp))
            // l'image est donnée d'emblée quand elle EST la question ; sinon on la montre après la réponse
            if (avecImageAvant || valide) {
                ImageDivinite(p, d, hauteurMax = if (avecImageAvant) 300.dp else 200.dp)
                Spacer(Modifier.height(8.dp))
            }
            if (texte) {
                ChampH(
                    libelle = "Nom de la divinité",
                    valeur = saisie,
                    onSaisie = { saisie = it },
                    verrouille = valide,
                    verdict = if (valide) correct else null,
                    attendu = d.nom
                )
            } else {
                q.choix.forEach { option ->
                    val neutre = Color(0xFFBDBDBD)
                    val couleur = when {
                        valide && option == q.bonne -> VERT
                        valide && option == choisi -> ROUGE
                        !valide && option == choisi -> MaterialTheme.colorScheme.primary
                        else -> neutre
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .border(if (couleur == neutre) 1.dp else 4.dp, couleur, RoundedCornerShape(10.dp))
                            .clickable(enabled = !valide) { choisi = option }
                            .padding(14.dp)
                    ) { Text(option, fontSize = 17.sp) }
                }
            }
            if (valide) {
                Spacer(Modifier.height(8.dp))
                Text("${d.nom} : ${d.titre}", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (d.notes.isNotEmpty()) Text("• ${d.notes.first()}", fontSize = 13.sp, color = Color.Gray)
            }
        }

        Spacer(Modifier.height(10.dp))
        if (!valide) {
            val pret = if (texte) saisie.isNotBlank() else choisi != null
            Button(
                onClick = {
                    correct = if (texte) nomJuste(saisie, d) else choisi == q.bonne
                    valide = true
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                enabled = pret
            ) { Text("Valider", fontSize = 18.sp) }
        } else {
            Text(
                if (correct) "Correct !" else "Faux",
                fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (correct) VERT else ROUGE,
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
fun EcranResultatsM(p: Pantheon, questions: List<QM>, reponses: List<Boolean>, onRef: () -> Unit, onMenu: () -> Unit) {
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
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(if (ok) "✔" else "✘", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(q.enonce, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (!ok) Text("Réponse : ${q.bonne}", fontSize = 12.sp, color = Color.Gray)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ----------------------------------------------------------------------------
// FICHES
// ----------------------------------------------------------------------------

@Composable
fun EcranFichesMythe(categorie: Categorie) {
    val ctx = LocalContext.current
    val p = remember(categorie) { PantheonCache.obtenir(ctx, categorie.fichier) }
    val n = p.items.size
    var recherche by remember { mutableStateOf("") }
    var ouvert by remember { mutableStateOf<Int?>(null) }
    BackHandler(enabled = ouvert != null) { ouvert = null }

    val i = ouvert
    if (i != null) {
        val d = p.items[i]
        Column(
            Modifier.fillMaxSize()
                .balayageFiches(onSuivante = { ouvert = (i + 1) % n }, onPrecedente = { ouvert = (i - 1 + n) % n })
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    ImageDivinite(p, d, hauteurMax = 340.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(d.nom, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(d.titre, fontSize = 15.sp, color = Color.Gray)
                    Spacer(Modifier.height(8.dp))
                    LigneFiche("Groupe", d.groupe)
                    if (d.domaines.isNotEmpty()) LigneFiche("Domaines", d.domaines.joinToString(", "))
                    if (d.rep.isNotEmpty()) LigneFiche("Représentation", d.rep)
                    if (d.symboles.isNotEmpty()) LigneFiche("Symboles", d.symboles.joinToString(", "))
                    if (d.epoux.isNotEmpty()) LigneFiche("Époux(se)", d.epoux)
                    if (d.pere.isNotEmpty()) LigneFiche("Père", d.pere)
                    if (d.mere.isNotEmpty()) LigneFiche("Mère", d.mere)
                    if (d.enfants.isNotEmpty()) LigneFiche("Enfants", d.enfants.joinToString(", "))
                    if (d.cultes.isNotEmpty()) LigneFiche("Culte", d.cultes.joinToString(", "))
                    if (d.acceptes.isNotEmpty()) LigneFiche("Autres noms", d.acceptes.joinToString(", "))
                }
            }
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
            Text("Glisse vers la droite : fiche suivante · vers la gauche : fiche précédente", fontSize = 12.sp, color = Color.Gray)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { ouvert = (0 until n).random() }, Modifier.fillMaxWidth().height(52.dp)) { Text("Fiche aléatoire") }
            Spacer(Modifier.height(16.dp))
        }
    } else {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Fiches : ${p.titre}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextField(
                value = recherche, onValueChange = { recherche = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Rechercher") }, singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            val q = normaliser(recherche)
            val filtres = p.items.withIndex().filter { (_, d) ->
                q.isEmpty() || normaliser(d.nom).contains(q) || normaliser(d.titre).contains(q) ||
                    normaliser(d.groupe).contains(q) || d.acceptes.any { normaliser(it).contains(q) }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(filtres) { iv ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { ouvert = iv.index }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(iv.value.nom, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("${iv.value.titre} · ${iv.value.groupe}", fontSize = 13.sp, color = Color.Gray)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { ouvert = (0 until n).random() }, Modifier.fillMaxWidth().height(52.dp)) { Text("Fiche aléatoire") }
        }
    }
}
