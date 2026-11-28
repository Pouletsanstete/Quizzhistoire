// ============================================================================
// QUIZZ HISTOIRE - Données et logique commune à toutes les listes de dirigeants
// (rois, présidents, souverains...). Une catégorie = un fichier JSON dans assets/.
// ============================================================================

package com.example.quizzhistoire

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

const val ANNEE_COURANTE = 2026

/** Année lisible : les années négatives sont avant Jésus-Christ. */
fun anneeTxt(a: Int): String = if (a < 0) "${-a} av. J.-C." else a.toString()

data class Dirigeant(
    val nom: String,
    val debut: Int,
    val fin: Int?,                 // null = toujours en fonction
    val groupe: String,
    val surnoms: List<String>,     // le premier est affiché, les autres sont acceptés
    val feminin: Boolean,
    val notes: List<String>
) {
    val finEff: Int get() = fin ?: ANNEE_COURANTE

    val periode: String
        get() = when {
            fin == null -> "depuis ${anneeTxt(debut)}"
            fin == debut -> anneeTxt(debut)
            debut < 0 && fin < 0 -> "${-debut}-${-fin} av. J.-C."
            debut < 0 -> "${anneeTxt(debut)} - $fin"
            else -> "$debut-$fin"
        }
}

data class Serie(
    val id: String,
    val titre: String,
    val groupeLabel: String,        // « Dynastie », « Parti »...
    val debutLabel: String,         // « Début de règne (année) »
    val finLabel: String,
    val qAnnee: String,             // « Qui régnait en %d ? »
    val qSucc: String,              // « Qui a succédé à %s ? »
    val qPred: String,
    val qGroupe: String,            // « À quelle dynastie appartient %s ? »
    val qSurnom: String,            // « Quel roi est surnommé « %s » ? »
    val qOrdre: String,
    val bandeau: Boolean,           // false : le groupe n'est pas une période (pas de bandeau sur la frise)
    val complet: Boolean,           // false : liste partielle (pas de questions successeur/prédécesseur)
    val items: List<Dirigeant>
) {
    val groupes: List<String> get() = items.map { it.groupe }.distinct()
}

private fun JSONArray?.textes(): List<String> =
    if (this == null) emptyList() else List(length()) { getString(it) }

fun chargerSerie(ctx: Context, fichier: String): Serie {
    val texte = ctx.assets.open(fichier).bufferedReader().use { it.readText() }
    val o = JSONObject(texte)
    val a = o.getJSONArray("items")
    val items = List(a.length()) { i ->
        val e = a.getJSONObject(i)
        Dirigeant(
            nom = e.getString("n"),
            debut = e.getInt("d"),
            fin = if (e.has("f") && !e.isNull("f")) e.getInt("f") else null,
            groupe = e.getString("g"),
            surnoms = e.optString("s", "").split("|").map { it.trim() }.filter { it.isNotEmpty() },
            feminin = e.optString("x", "") == "F",
            notes = e.optJSONArray("fa").textes()
        )
    }
    return Serie(
        id = o.getString("id"),
        titre = o.getString("titre"),
        groupeLabel = o.optString("groupeLabel", "Groupe"),
        debutLabel = o.optString("debutLabel", "Début (année)"),
        finLabel = o.optString("finLabel", "Fin (année)"),
        qAnnee = o.optString("qAnnee", "Qui était au pouvoir en %d ?"),
        qSucc = o.optString("qSucc", "Qui a succédé à %s ?"),
        qPred = o.optString("qPred", "Qui a précédé %s ?"),
        qGroupe = o.optString("qGroupe", "À quel groupe appartient %s ?"),
        qSurnom = o.optString("qSurnom", "Qui est surnommé « %s » ?"),
        qOrdre = o.optString("qOrdre", "Lequel est arrivé en premier ?"),
        bandeau = o.optBoolean("bandeau", true),
        complet = o.optBoolean("complet", true),
        items = items
    )
}

object SeriesCache {
    private val cache = HashMap<String, Serie>()
    fun obtenir(ctx: Context, fichier: String): Serie =
        cache.getOrPut(fichier) { chargerSerie(ctx.applicationContext, fichier) }
}

// ----------------------------------------------------------------------------
// CORRECTION SOUPLE
// ----------------------------------------------------------------------------

fun normaliser(s: String): String = s
    .lowercase(Locale.FRENCH)
    .replace(Regex("[àáâãäå]"), "a").replace("ç", "c")
    .replace(Regex("[èéêë]"), "e").replace(Regex("[ìíîï]"), "i")
    .replace("ñ", "n").replace(Regex("[òóôõö]"), "o").replace(Regex("[ùúûü]"), "u")
    .replace("œ", "oe").replace("ÿ", "y")
    .replace(Regex("[^a-z0-9]"), "")

fun levenshtein(a: String, b: String): Int {
    var m = IntArray(b.length + 1) { it }
    var n = IntArray(b.length + 1)
    for (i in 1..a.length) {
        n[0] = i
        for (j in 1..b.length) {
            n[j] = minOf(m[j] + 1, n[j - 1] + 1, m[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        val tmp = m; m = n; n = tmp
    }
    return m[b.length]
}

fun correspond(reponse: String, attendu: String): Boolean {
    val r = normaliser(reponse)
    val a = normaliser(attendu)
    if (r.isEmpty()) return false
    val tol = when {
        a.length <= 4 -> 0
        a.length <= 8 -> 1
        else -> 2
    }
    val dist = levenshtein(r, a)
    return dist <= tol ||
        (a.length > 6 && r.length > 6 && (r.contains(a) || a.contains(r)) && dist <= 3)
}

fun sansArticle(s: String): String =
    s.trim().replace(Regex("^(l['’]|le\\s+|la\\s+|les\\s+)", RegexOption.IGNORE_CASE), "").trim()

fun correspondA(reponse: String, attendu: String): Boolean =
    correspond(sansArticle(reponse), sansArticle(attendu))

fun anneeJuste(reponse: String, valeur: Int): Boolean =
    reponse.filter { it.isDigit() }.toIntOrNull() == kotlin.math.abs(valeur)

/** Surnom : un des surnoms acceptés, article facultatif. */
fun surnomJuste(reponse: String, d: Dirigeant): Boolean =
    d.surnoms.any { correspondA(reponse, it) }

/** Groupe : le nom complet ou son premier mot suffit (« Capétiens » pour « Capétiens directs »). */
fun groupeJuste(reponse: String, groupe: String): Boolean =
    correspond(reponse, groupe) || correspond(reponse, groupe.split(" ").first())

// ----------------------------------------------------------------------------
// QUESTIONS
// ----------------------------------------------------------------------------

enum class ModeH {
    FICHE, ANNEE, GROUPE, SUCCESSEUR, PREDECESSEUR, ORDRE, SURNOM
}

fun libelleMode(m: ModeH, s: Serie): String = when (m) {
    ModeH.FICHE -> "Fiche à compléter (dates, ${s.groupeLabel.lowercase(Locale.FRENCH)}, surnom)"
    ModeH.ANNEE -> "Qui était au pouvoir à telle date ? (QCM)"
    ModeH.GROUPE -> "${s.groupeLabel} (QCM)"
    ModeH.SUCCESSEUR -> "Qui lui succède ? (QCM)"
    ModeH.PREDECESSEUR -> "Qui le précède ? (QCM)"
    ModeH.ORDRE -> "Lequel est arrivé en premier ? (QCM)"
    ModeH.SURNOM -> "Qui porte ce surnom ? (QCM)"
}

/**
 * Une question. Pour les QCM, `choix` contient les propositions et `bonne` la bonne.
 * `idx` = rang du dirigeant concerné dans la liste, `annee` pour les questions de date.
 */
data class QH(
    val mode: ModeH,
    val idx: Int,
    val annee: Int = 0,
    val choix: List<String> = emptyList(),
    val bonne: String = ""
)

/**
 * Propositions erronées : de préférence proches dans le temps ; si `memeGenre` est vrai,
 * de préférence du même genre que le dirigeant `centre` (un surnom masculin n'a pas à être proposé à une reine).
 */
private fun distracteurs(s: Serie, exclus: Set<Int>, centre: Int, k: Int, memeGenre: Boolean = false): List<Int> {
    val candidats = s.items.indices.filter { it !in exclus }
    val genre = candidats.filter { !memeGenre || s.items[it].feminin == s.items[centre].feminin }
    val autresGenres = candidats.filter { it !in genre }
    val proches = genre.filter { kotlin.math.abs(it - centre) <= 6 }.shuffled()
    val loin = genre.filter { it !in proches }.shuffled()
    return (proches + loin + autresGenres.shuffled()).take(k)
}

internal fun surnomUnique(s: Serie, d: Dirigeant): Boolean {
    val premier = d.surnoms.firstOrNull() ?: return false
    val n = normaliser(sansArticle(premier))
    return s.items.count { o -> o.surnoms.any { normaliser(sansArticle(it)) == n } } == 1
}

private fun creerQuestion(s: Serie, mode: ModeH): QH? {
    val n = s.items.size
    if (n < 4) return null
    return when (mode) {
        ModeH.FICHE -> QH(mode, s.items.indices.random())

        ModeH.ANNEE -> {
            val i = s.items.indices.random()
            val d = s.items[i]
            val annees = ((d.debut + 1)..(d.finEff - 1)).filter { y ->
                s.items.count { y in it.debut..it.finEff } == 1
            }
            if (annees.isEmpty()) return null
            val autres = distracteurs(s, setOf(i), i, 3)
            val choix = (autres + i).shuffled().map { s.items[it].nom }
            QH(mode, i, annees.random(), choix, d.nom)
        }

        ModeH.GROUPE -> {
            val groupes = s.groupes
            if (groupes.size < 2) return null
            val i = s.items.indices.random()
            val bonne = s.items[i].groupe
            val autres = groupes.filter { it != bonne }.shuffled().take(3)
            QH(mode, i, 0, (autres + bonne).shuffled(), bonne)
        }

        ModeH.SUCCESSEUR -> {
            val i = (0 until n - 1).random()
            val autres = distracteurs(s, setOf(i, i + 1), i, 3)
            QH(mode, i, 0, (autres + (i + 1)).shuffled().map { s.items[it].nom }, s.items[i + 1].nom)
        }

        ModeH.PREDECESSEUR -> {
            val i = (1 until n).random()
            val autres = distracteurs(s, setOf(i, i - 1), i, 3)
            QH(mode, i, 0, (autres + (i - 1)).shuffled().map { s.items[it].nom }, s.items[i - 1].nom)
        }

        ModeH.ORDRE -> {
            val a = s.items.indices.random()
            val b = distracteurs(s, setOf(a), a, 6).randomOrNull() ?: return null
            val premier = minOf(a, b)
            QH(mode, premier, 0, listOf(a, b).shuffled().map { s.items[it].nom }, s.items[premier].nom)
        }

        ModeH.SURNOM -> {
            val possibles = s.items.indices.filter { surnomUnique(s, s.items[it]) }
            if (possibles.isEmpty()) return null
            val i = possibles.random()
            val autres = distracteurs(s, setOf(i), i, 3, memeGenre = true)
            QH(mode, i, 0, (autres + i).shuffled().map { s.items[it].nom }, s.items[i].nom)
        }
    }
}

/** Types de questions possibles pour cette série (pas de question de groupe s'il n'y en a qu'un, etc.). */
fun modesDisponibles(s: Serie): List<ModeH> = ModeH.entries.filter { m ->
    when (m) {
        ModeH.GROUPE -> s.groupes.size >= 2
        ModeH.SURNOM -> s.items.any { surnomUnique(s, it) }
        ModeH.SUCCESSEUR, ModeH.PREDECESSEUR -> s.complet
        else -> true
    }
}

fun genererQuestionsH(s: Serie, nb: Int, modes: List<ModeH>): List<QH> {
    if (modes.isEmpty()) return emptyList()
    val res = mutableListOf<QH>()
    var essais = 0
    while (res.size < nb && essais < nb * 60) {
        essais++
        val q = creerQuestion(s, modes.random()) ?: continue
        // pas deux fois la même question (sauf si le stock est épuisé)
        if (essais < nb * 30 && res.any { it.mode == q.mode && it.idx == q.idx }) continue
        res.add(q)
    }
    return res
}

/** Texte de l'énoncé d'une question QCM. */
fun enonce(s: Serie, q: QH): String {
    val d = s.items[q.idx]
    return when (q.mode) {
        ModeH.ANNEE -> s.qAnnee.replace("%d", anneeTxt(q.annee))
        ModeH.GROUPE -> s.qGroupe.format(d.nom)
        ModeH.SUCCESSEUR -> s.qSucc.format(d.nom)
        ModeH.PREDECESSEUR -> s.qPred.format(d.nom)
        ModeH.SURNOM -> s.qSurnom.format(d.surnoms.first())
        ModeH.ORDRE -> s.qOrdre
        ModeH.FICHE -> "Complète la fiche"
    }
}
