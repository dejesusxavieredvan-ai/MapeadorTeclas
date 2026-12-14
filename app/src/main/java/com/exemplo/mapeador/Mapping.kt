package com.exemplo.mapeador

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Tipo(val rotulo: String, val temPosicao: Boolean) {
    TOQUE("Toque", true),
    SEGURAR("Segurar", true),
    JOYSTICK("Joystick (WASD)", true),
    MIRA("Mira (mouse)", true),
    VOLTAR("Voltar", false),
    HOME("Home", false),
    RECENTES("Recentes", false)
}

/**
 * origem: código do evento Linux (KEY_W, BTN_LEFT, BTN_A...).
 * x, y: posição como fração da tela (0 a 1), para funcionar em qualquer resolução.
 * dirX, dirY: direção do joystick (-1, 0 ou 1), definida pela tecla.
 */
data class Mapeamento(
    val origem: String,
    val tipo: Tipo,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val dirX: Int = 0,
    val dirY: Int = 0
) {
    fun descricao(): String =
        if (!tipo.temPosicao) tipo.rotulo
        else "${tipo.rotulo} (${(x * 100).toInt()}%, ${(y * 100).toInt()}%)"
}

fun direcaoDaTecla(c: String): Pair<Int, Int> = when (c) {
    "KEY_W", "KEY_UP" -> 0 to -1
    "KEY_S", "KEY_DOWN" -> 0 to 1
    "KEY_A", "KEY_LEFT" -> -1 to 0
    "KEY_D", "KEY_RIGHT" -> 1 to 0
    else -> 0 to 0
}

fun rotuloCurto(c: String): String = when (c) {
    "BTN_LEFT" -> "Esq"
    "BTN_RIGHT" -> "Dir"
    "BTN_MIDDLE" -> "Meio"
    "BTN_SIDE" -> "Lat"
    "BTN_EXTRA" -> "Ext"
    else -> c.removePrefix("KEY_").removePrefix("BTN_").take(6)
}

/** Perfis de mapeamento. `ativo` é o nome do perfil que o motor usa. */
class Perfis(var ativo: String, val mapas: LinkedHashMap<String, MutableList<Mapeamento>>) {
    fun atual(): MutableList<Mapeamento> = mapas.getOrPut(ativo) { mutableListOf() }
}

object Armazenamento {
    private const val PREFS = "mapeador"
    private const val CHAVE = "dados_v3"

    fun carregar(ctx: Context): Perfis {
        val json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CHAVE, null)
        val mapa = LinkedHashMap<String, MutableList<Mapeamento>>()
        var ativo = ""
        if (json != null) {
            try {
                val o = JSONObject(json)
                val arr = o.getJSONArray("perfis")
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONObject(i)
                    val lista = p.getJSONArray("mapas")
                    mapa[p.getString("nome")] = MutableList(lista.length()) { lerMapa(lista.getJSONObject(it)) }
                }
                ativo = o.optString("ativo")
            } catch (e: Exception) {
                mapa.clear() // dados corrompidos: começa do zero
            }
        }
        if (mapa.isEmpty()) mapa["Padrão"] = mutableListOf()
        if (!mapa.containsKey(ativo)) ativo = mapa.keys.first()
        return Perfis(ativo, mapa)
    }

    /** Grava todos os perfis e envia o perfil ativo para o motor. */
    fun persistir(ctx: Context, p: Perfis) {
        val arr = JSONArray()
        p.mapas.forEach { (nome, lista) ->
            val a = JSONArray()
            lista.forEach { a.put(escreverMapa(it)) }
            arr.put(JSONObject().put("nome", nome).put("mapas", a))
        }
        val o = JSONObject().put("ativo", p.ativo).put("perfis", arr)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CHAVE, o.toString()).apply()
        Motor.mapeamentos = p.atual().toList()
    }

    fun lerSensibilidade(ctx: Context): Float =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("sensibilidade", 1f)

    fun salvarSensibilidade(ctx: Context, v: Float) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat("sensibilidade", v).apply()
    }

    private fun lerMapa(o: JSONObject) = Mapeamento(
        o.getString("origem"),
        Tipo.valueOf(o.getString("tipo")),
        o.getDouble("x").toFloat(),
        o.getDouble("y").toFloat(),
        o.getInt("dirX"),
        o.getInt("dirY")
    )

    private fun escreverMapa(m: Mapeamento): JSONObject = JSONObject()
        .put("origem", m.origem)
        .put("tipo", m.tipo.name)
        .put("x", m.x.toDouble())
        .put("y", m.y.toDouble())
        .put("dirX", m.dirX)
        .put("dirY", m.dirY)
}
