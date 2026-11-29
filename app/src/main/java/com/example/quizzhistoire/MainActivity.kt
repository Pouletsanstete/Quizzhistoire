// ============================================================================
// QUIZZ HISTOIRE - Activité, navigation, menus
// ============================================================================

package com.example.quizzhistoire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

/** dispo = false : catégorie en chantier, cachée. type : "serie" (dirigeants) ou "mythe" (divinités). */
data class Categorie(
    val id: String,
    val titre: String,
    val fichier: String,
    val dispo: Boolean,
    val section: String,
    val type: String = "serie"
)

val CATEGORIES = listOf(
    Categorie("rois", "Rois de France", "rois.json", true, "France"),
    Categorie("republique3", "3e République", "republique3.json", true, "France"),
    Categorie("republique4", "4e République", "republique4.json", true, "France"),
    Categorie("republique5", "5e République", "republique5.json", true, "France"),
    Categorie("souverains_anglais", "Souverains anglais", "souverains_anglais.json", true, "Monde"),
    Categorie("presidents_us", "Présidents américains", "presidents_us.json", true, "Monde"),
    Categorie("pm_britanniques", "Premiers ministres britanniques", "pm_britanniques.json", true, "Monde"),
    Categorie("chanceliers", "Chanceliers allemands", "chanceliers.json", true, "Monde"),
    Categorie("empereurs", "Empereurs romains", "empereurs.json", true, "Antiquité et religion"),
    Categorie("papes", "Papes depuis 1800", "papes.json", true, "Antiquité et religion"),
    Categorie("egypte", "Mythologie égyptienne", "myth_egypte.json", true, "Mythologies", "mythe")
)

enum class Ecran { MENU, LISTE_QUIZ, QUIZ, FICHES_CHOIX, FICHES }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QuizzHistoireApp() }
    }
}

@Composable
fun QuizzHistoireApp() {
    var ecran by remember { mutableStateOf(Ecran.MENU) }
    var categorie by remember { mutableStateOf(CATEGORIES[0]) }

    // Le quiz gère lui-même son bouton retour (confirmation pendant une partie).
    BackHandler(enabled = ecran == Ecran.LISTE_QUIZ || ecran == Ecran.FICHES_CHOIX || ecran == Ecran.FICHES) {
        ecran = when (ecran) {
            Ecran.FICHES -> Ecran.FICHES_CHOIX
            else -> Ecran.MENU
        }
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            // marges : rien ne passe sous la barre de navigation ni sous le clavier
            Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                when (ecran) {
                    Ecran.MENU -> EcranMenu(
                        onJouer = { ecran = Ecran.LISTE_QUIZ },
                        onFiches = { ecran = Ecran.FICHES_CHOIX }
                    )
                    Ecran.LISTE_QUIZ -> EcranListe("Choisis un quiz") { c ->
                        categorie = c
                        ecran = Ecran.QUIZ
                    }
                    Ecran.QUIZ ->
                        if (categorie.type == "mythe") QuizMythe(categorie, onRetour = { ecran = Ecran.LISTE_QUIZ })
                        else QuizSerie(categorie, onRetour = { ecran = Ecran.LISTE_QUIZ })
                    Ecran.FICHES_CHOIX -> EcranListe("Fiches") { c ->
                        categorie = c
                        ecran = Ecran.FICHES
                    }
                    Ecran.FICHES ->
                        if (categorie.type == "mythe") EcranFichesMythe(categorie) else EcranFichesH(categorie)
                }
            }
        }
    }
}

@Composable
fun EcranMenu(onJouer: () -> Unit, onFiches: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Quizz Histoire", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Entraînement aux quiz d'histoire", fontSize = 15.sp, color = Color.Gray)
        Spacer(Modifier.height(48.dp))
        Button(onClick = onJouer, Modifier.fillMaxWidth().height(64.dp)) { Text("Jouer", fontSize = 22.sp) }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onFiches, Modifier.fillMaxWidth().height(64.dp)) { Text("Fiches", fontSize = 22.sp) }
    }
}

@Composable
fun EcranListe(titre: String, onChoix: (Categorie) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(titre, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        CATEGORIES.filter { it.dispo }.groupBy { it.section }.forEach { (section, liste) ->
            Spacer(Modifier.height(16.dp))
            Text(section, fontSize = 15.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            liste.forEach { c ->
                Button(onClick = { onChoix(c) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text(c.titre, fontSize = 17.sp)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
