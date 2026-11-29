// ============================================================================
// QUIZZ HISTOIRE - Mythologies : divinités et personnages, avec une image chacun
// Une mythologie = un fichier JSON (myth_<id>.json) + des images dans assets/mythes/<dossier>/
// ============================================================================

package com.example.quizzhistoire

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class Divinite(
    val id: String,
    val nom: String,
    val acceptes: List<String>,     // autres orthographes acceptées
    val titre: String,              // « Dieu du soleil »
    val feminin: Boolean,
    val groupe: String,
    val domaines: List<String>,
    val rep: String,                // description de la représentation
    val symboles: List<String>,
    val epoux: String,
    val pere: String,
    val mere: String,
    val enfants: List<String>,
    val cultes: List<String>,
    val notes: List<String>
)

data class Pantheon(val id: String, val titre: String, val dossier: String, val items: List<Divinite>) {
    val groupes: List<String> get() = items.map { it.groupe }.distinct()
}

private fun JSONArray?.textes(): List<String> =
    if (this == null) emptyList() else List(length()) { getString(it) }

fun chargerPantheon(ctx: Context, fichier: String): Pantheon {
    val o = JSONObject(ctx.assets.open(fichier).bufferedReader().use { it.readText() })
    val a = o.getJSONArray("items")
    val items = List(a.length()) { i ->
        val e = a.getJSONObject(i)
        Divinite(
            id = e.getString("id"),
            nom = e.getString("n"),
            acceptes = e.optJSONArray("na").textes(),
            titre = e.getString("t"),
            feminin = e.optString("x", "") == "F",
            groupe = e.getString("g"),
            domaines = e.optJSONArray("dom").textes(),
            rep = e.optString("rep", ""),
            symboles = e.optJSONArray("sym").textes(),
            epoux = e.optString("ep", ""),
            pere = e.optString("pe", ""),
            mere = e.optString("me", ""),
            enfants = e.optJSONArray("en").textes(),
            cultes = e.optJSONArray("cu").textes(),
            notes = e.optJSONArray("fa").textes()
        )
    }
    return Pantheon(o.getString("id"), o.getString("titre"), o.getString("dossier"), items)
}

object PantheonCache {
    private val cache = HashMap<String, Pantheon>()
    fun obtenir(ctx: Context, fichier: String): Pantheon =
        cache.getOrPut(fichier) { chargerPantheon(ctx.applicationContext, fichier) }
}

/** Image d'une divinité (assets/mythes/<dossier>/<id>.png). */
@Composable
fun ImageDivinite(p: Pantheon, d: Divinite, modifier: Modifier = Modifier, hauteurMax: Dp = 300.dp) {
    val ctx = LocalContext.current
    val bitmap = remember(p.dossier, d.id) {
        try {
            ctx.assets.open("mythes/${p.dossier}/${d.id}.png").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.fillMaxWidth().heightIn(max = hauteurMax)
        )
    }
}

// ----------------------------------------------------------------------------
// QUESTIONS
// ----------------------------------------------------------------------------

enum class ModeM {
    IMAGE, IMAGE_TEXTE, ROLE, DOMAINE, SYMBOLE, FAMILLE, CULTE, GROUPE
}

fun libelleModeM(m: ModeM): String = when (m) {
    ModeM.IMAGE -> "Qui est représenté ? (image, QCM)"
    ModeM.IMAGE_TEXTE -> "Qui est représenté ? (image, à écrire)"
    ModeM.ROLE -> "Quel est son rôle ? (QCM)"
    ModeM.DOMAINE -> "Quelle divinité pour tel domaine ? (QCM)"
    ModeM.SYMBOLE -> "Symbole ou animal associé (QCM)"
    ModeM.FAMILLE -> "Famille : époux, parents, enfants (QCM)"
    ModeM.CULTE -> "Lieu de culte (QCM)"
    ModeM.GROUPE -> "Groupe de divinités (QCM)"
}

/**
 * Une question. `enonce` est le texte déjà composé ; pour les QCM, `choix` et `bonne`.
 * `idx` = divinité concernée (dont on montre l'image).
 */
data class QM(
    val mode: ModeM,
    val idx: Int,
    val enonce: String,
    val choix: List<String> = emptyList(),
    val bonne: String = ""
)

private const val GROUPE_VAGUE = "Autres divinités"

private fun pn(s: String) = normaliser(s)

private fun creerQuestionM(p: Pantheon, mode: ModeM): QM? {
    val items = p.items
    val n = items.size
    if (n < 6) return null
    val i = items.indices.random()
    val d = items[i]
    val autres = items.indices.filter { it != i }

    return when (mode) {
        ModeM.IMAGE -> {
            val c = (autres.shuffled().take(3) + i).shuffled().map { items[it].nom }
            QM(mode, i, "Qui est représenté sur cette image ?", c, d.nom)
        }

        ModeM.IMAGE_TEXTE -> QM(mode, i, "Qui est représenté sur cette image ? (écris son nom)", emptyList(), d.nom)

        ModeM.ROLE -> {
            val titres = autres.map { items[it].titre }.filter { pn(it) != pn(d.titre) }.distinct().shuffled().take(3)
            if (titres.size < 3) null
            else QM(mode, i, "Quel est le rôle de ${d.nom} ?", (titres + d.titre).shuffled(), d.titre)
        }

        ModeM.DOMAINE -> {
            if (d.domaines.isEmpty()) null
            else {
                val dom = d.domaines.random()
                val noms = autres.filter { k -> items[k].domaines.none { pn(it) == pn(dom) } }.shuffled().take(3).map { items[it].nom }
                QM(mode, i, "Quelle divinité est liée à « $dom » ?", (noms + d.nom).shuffled(), d.nom)
            }
        }

        ModeM.SYMBOLE -> {
            if (d.symboles.isEmpty()) null
            else {
                val s = d.symboles.random()
                val interdits = d.symboles.map { pn(it) }.toSet()
                val faux = autres.flatMap { items[it].symboles }.distinct().filter { pn(it) !in interdits }.shuffled().take(3)
                if (faux.size < 3) null
                else QM(mode, i, "Quel symbole ou animal est associé à ${d.nom} ?", (faux + s).shuffled(), s)
            }
        }

        ModeM.FAMILLE -> {
            val rel = buildList {
                if (d.epoux.isNotEmpty()) add("epoux")
                if (d.pere.isNotEmpty()) add("pere")
                if (d.mere.isNotEmpty()) add("mere")
                if (d.enfants.isNotEmpty()) add("enfant")
            }
            if (rel.isEmpty()) null
            else {
                val r = rel.random()
                val (enonce, bonne, exclus) = when (r) {
                    "epoux" -> Triple("Qui est l'époux ou l'épouse de ${d.nom} ?", d.epoux, setOf(d.epoux))
                    "pere" -> Triple("Qui est le père de ${d.nom} ?", d.pere, setOf(d.pere))
                    "mere" -> Triple("Qui est la mère de ${d.nom} ?", d.mere, setOf(d.mere))
                    else -> Triple("Lequel de ces dieux est un enfant de ${d.nom} ?", d.enfants.random(), d.enfants.toSet())
                }
                // les mauvaises réponses sont de préférence du même groupe, donc plausibles
                val candidats = items.filter { it.nom != d.nom && it.nom !in exclus }
                val faux = (candidats.filter { it.groupe == d.groupe }.shuffled() + candidats.shuffled()).map { it.nom }.distinct().take(3)
                QM(mode, i, enonce, (faux + bonne).shuffled(), bonne)
            }
        }

        ModeM.CULTE -> {
            if (d.cultes.isEmpty()) null
            else {
                val bonne = d.cultes.random()
                val interdits = d.cultes.map { pn(it) }.toSet()
                val faux = autres.flatMap { items[it].cultes }.distinct().filter { pn(it) !in interdits }.shuffled().take(3)
                if (faux.size < 3) null
                else QM(mode, i, "Quel lieu de culte est associé à ${d.nom} ?", (faux + bonne).shuffled(), bonne)
            }
        }

        ModeM.GROUPE -> {
            val groupes = p.groupes.filter { it != GROUPE_VAGUE }
            if (d.groupe == GROUPE_VAGUE || groupes.size < 3) null
            else {
                val faux = groupes.filter { it != d.groupe }.shuffled().take(3)
                QM(mode, i, "À quel groupe de divinités appartient ${d.nom} ?", (faux + d.groupe).shuffled(), d.groupe)
            }
        }
    }
}

private val memoModes = HashMap<String, List<ModeM>>()

/** Types de questions réalisables pour ce panthéon (calculé une fois). */
fun modesDisponiblesM(p: Pantheon): List<ModeM> = memoModes.getOrPut(p.id) {
    ModeM.entries.filter { m ->
        m == ModeM.IMAGE || m == ModeM.IMAGE_TEXTE || (0 until 60).any { creerQuestionM(p, m) != null }
    }
}

fun genererQuestionsM(p: Pantheon, nb: Int, modes: List<ModeM>): List<QM> {
    if (modes.isEmpty()) return emptyList()
    val res = mutableListOf<QM>()
    var essais = 0
    while (res.size < nb && essais < nb * 60) {
        essais++
        val q = creerQuestionM(p, modes.random()) ?: continue
        if (essais < nb * 30 && res.any { it.enonce == q.enonce }) continue
        res.add(q)
    }
    return res
}

fun nomJuste(reponse: String, d: Divinite): Boolean =
    (listOf(d.nom) + d.acceptes).any { correspondA(reponse, it) }
