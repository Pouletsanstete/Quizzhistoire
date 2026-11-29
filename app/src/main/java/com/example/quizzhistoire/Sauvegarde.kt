// ============================================================================
// Sauvegarde des parties en pause (SharedPreferences) + boîte « Quitter ? »
// ============================================================================

package com.example.quizzhistoire

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class PartieH(val questions: List<QH>, val index: Int, val reponses: List<Boolean>)

private fun prefs(ctx: Context) =
    ctx.applicationContext.getSharedPreferences("parties", Context.MODE_PRIVATE)

fun sauverPartieH(ctx: Context, id: String, questions: List<QH>, index: Int, reponses: List<Boolean>) {
    val q = JSONArray()
    questions.forEach { x ->
        q.put(
            JSONObject()
                .put("m", x.mode.name)
                .put("i", x.idx)
                .put("a", x.annee)
                .put("c", JSONArray(x.choix))
                .put("b", x.bonne)
        )
    }
    val r = JSONArray()
    reponses.forEach { r.put(it) }
    val o = JSONObject().put("q", q).put("i", index).put("r", r)
    prefs(ctx).edit().putString(id, o.toString()).apply()
}

fun effacerPartieH(ctx: Context, id: String) {
    prefs(ctx).edit().remove(id).apply()
}

fun lirePartieH(ctx: Context, id: String, serie: Serie): PartieH? {
    try {
        val s = prefs(ctx).getString(id, null) ?: return null
        val o = JSONObject(s)
        val q = o.getJSONArray("q")
        val r = o.getJSONArray("r")
        val questions = List(q.length()) { i ->
            val e = q.getJSONObject(i)
            val c = e.getJSONArray("c")
            val idx = e.getInt("i")
            if (idx !in serie.items.indices) return null
            QH(
                ModeH.valueOf(e.getString("m")),
                idx,
                e.getInt("a"),
                List(c.length()) { k -> c.getString(k) },
                e.getString("b")
            )
        }
        val index = o.getInt("i")
        if (questions.isEmpty() || index !in questions.indices) return null
        return PartieH(questions, index, List(r.length()) { r.getBoolean(it) })
    } catch (e: Exception) {
        return null
    }
}

// ---------------------------------------------------------------- mythologies

data class PartieM(val questions: List<QM>, val index: Int, val reponses: List<Boolean>)

fun sauverPartieM(ctx: Context, cle: String, questions: List<QM>, index: Int, reponses: List<Boolean>) {
    val q = JSONArray()
    questions.forEach { x ->
        q.put(
            JSONObject()
                .put("m", x.mode.name)
                .put("i", x.idx)
                .put("e", x.enonce)
                .put("c", JSONArray(x.choix))
                .put("b", x.bonne)
        )
    }
    val r = JSONArray()
    reponses.forEach { r.put(it) }
    prefs(ctx).edit().putString(cle, JSONObject().put("q", q).put("i", index).put("r", r).toString()).apply()
}

fun effacerPartieM(ctx: Context, cle: String) {
    prefs(ctx).edit().remove(cle).apply()
}

fun lirePartieM(ctx: Context, cle: String, p: Pantheon): PartieM? {
    try {
        val s = prefs(ctx).getString(cle, null) ?: return null
        val o = JSONObject(s)
        val q = o.getJSONArray("q")
        val r = o.getJSONArray("r")
        val questions = List(q.length()) { k ->
            val e = q.getJSONObject(k)
            val c = e.getJSONArray("c")
            val idx = e.getInt("i")
            if (idx !in p.items.indices) return null
            QM(ModeM.valueOf(e.getString("m")), idx, e.getString("e"), List(c.length()) { j -> c.getString(j) }, e.getString("b"))
        }
        val index = o.getInt("i")
        if (questions.isEmpty() || index !in questions.indices) return null
        return PartieM(questions, index, List(r.length()) { r.getBoolean(it) })
    } catch (e: Exception) {
        return null
    }
}

@Composable
fun DialogQuitter(onContinuer: () -> Unit, onPause: () -> Unit, onAbandonner: () -> Unit) {
    AlertDialog(
        onDismissRequest = onContinuer,
        title = { Text("Quitter la partie ?") },
        text = { Text("Tu peux la mettre en pause : elle sera sauvegardée et tu pourras la reprendre depuis l'écran des paramètres du quiz.") },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onContinuer) { Text("Continuer la partie") }
                TextButton(onClick = onPause) { Text("Mettre en pause") }
                TextButton(onClick = onAbandonner) { Text("Abandonner") }
            }
        }
    )
}

@Composable
fun CarteReprise(texte: String, onReprendre: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Partie en pause", fontWeight = FontWeight.Bold)
            Text(texte)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onReprendre) { Text("Reprendre la partie") }
        }
    }
}
