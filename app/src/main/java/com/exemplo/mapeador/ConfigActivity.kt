package com.exemplo.mapeador

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** Tela de configuração: ponteiro, sensibilidade horizontal e vertical, taxa de envio. */
class ConfigActivity : Activity() {

    private val neon = 0xFF00E5FF.toInt()
    private val cinza = 0xFF8A94A6.toInt()
    private val branco = 0xFFE5E7EB.toInt()
    private val fundoEscuro = 0xFF0A0E17.toInt()
    private val fundoCartao = 0xFF111827.toInt()
    private val taxas = listOf(125, 250, 500, 1000)
    private val taxasRotulo = listOf("125 Hz", "250 Hz", "500 Hz", "Sem limite")
    private val estilos = listOf("Cruz", "Anel", "Ponto")

    private val segEstilo = ArrayList<TextView>()
    private val segTaxa = ArrayList<TextView>()
    private lateinit var lblSensX: TextView
    private lateinit var lblSensY: TextView
    private lateinit var lblTam: TextView
    private lateinit var swVinculo: Switch
    private lateinit var swPonto: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lblSensX = valorLabel()
        lblSensY = valorLabel()
        lblTam = valorLabel()

        swPonto = Switch(this)
        swPonto.text = "Mostrar ponto de contato ao iniciar"
        swPonto.setTextColor(branco)
        swPonto.isChecked = Preferencias.mostrarPonto(this)
        swPonto.setOnCheckedChangeListener { _, marcado -> Preferencias.salvarMostrarPonto(this, marcado) }

        swVinculo = Switch(this)
        swVinculo.text = "Vincular horizontal e vertical"
        swVinculo.setTextColor(branco)
        swVinculo.isChecked = Preferencias.vinculado(this)
        swVinculo.setOnCheckedChangeListener { _, marcado ->
            Preferencias.salvarVinculado(this, marcado)
            if (marcado) {
                Preferencias.salvarSensY(this, Preferencias.sensX(this))
                atualizarTudo()
            }
        }

        val conteudo = LinearLayout(this)
        conteudo.orientation = LinearLayout.VERTICAL
        conteudo.setPadding(dp(16), dp(16), dp(16), dp(24))
        conteudo.addView(titulo("Configuração"))
        conteudo.addView(secao("BÁSICAS"))
        conteudo.addView(cartao(
            swPonto,
            linhaValor("Tamanho do ponteiro", lblTam, { mudarTamanho(-2) }, { mudarTamanho(2) }),
            subsecao("Estilo do ponteiro"),
            segmentado(estilos, segEstilo) { Preferencias.salvarEstilo(this, it); atualizarTudo() }
        ))
        conteudo.addView(secao("MOUSE"))
        conteudo.addView(cartao(
            swVinculo,
            linhaValor("Sensibilidade horizontal", lblSensX, { mudarSens(true, -25) }, { mudarSens(true, 25) }),
            linhaValor("Sensibilidade vertical", lblSensY, { mudarSens(false, -25) }, { mudarSens(false, 25) }),
            subsecao("Taxa de envio (polling)"),
            segmentado(taxasRotulo, segTaxa) { Preferencias.salvarTaxa(this, taxas[it]); atualizarTudo() }
        ))
        conteudo.addView(botaoFechar())

        val rolagem = ScrollView(this)
        rolagem.setBackgroundColor(fundoEscuro)
        rolagem.addView(conteudo)
        setContentView(rolagem)
        atualizarTudo()
    }

    private fun atualizarTudo() {
        Preferencias.aplicarAoMotor(this)
        lblSensX.text = "${(Preferencias.sensX(this) * 100).toInt()}%"
        lblSensY.text = "${(Preferencias.sensY(this) * 100).toInt()}%"
        lblTam.text = "${Preferencias.ponteiroTamanho(this)} dp"
        destacar(segEstilo, Preferencias.ponteiroEstilo(this))
        destacar(segTaxa, taxas.indexOf(Preferencias.taxaHz(this)))
    }

    private fun mudarSens(eixoX: Boolean, delta: Int) {
        if (eixoX || Preferencias.vinculado(this)) {
            val novo = passo(Preferencias.sensX(this), delta)
            Preferencias.salvarSensX(this, novo)
            if (Preferencias.vinculado(this)) Preferencias.salvarSensY(this, novo)
        } else {
            Preferencias.salvarSensY(this, passo(Preferencias.sensY(this), delta))
        }
        atualizarTudo()
    }

    private fun passo(v: Float, delta: Int): Float = ((v * 100).toInt() + delta).coerceIn(25, 300) / 100f

    private fun mudarTamanho(delta: Int) {
        Preferencias.salvarTamanho(this, (Preferencias.ponteiroTamanho(this) + delta).coerceIn(12, 48))
        atualizarTudo()
    }

    private fun destacar(lista: List<TextView>, idx: Int) {
        lista.forEachIndexed { i, tv ->
            val ativo = i == idx
            tv.setTextColor(if (ativo) fundoEscuro else neon)
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(if (ativo) neon else fundoEscuro)
                setStroke(dp(1), neon)
            }
        }
    }

    private fun cartao(vararg views: View): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(14), dp(12), dp(14), dp(12))
        c.background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(fundoCartao)
            setStroke(dp(1), 0x3300E5FF.toInt())
        }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, dp(6), 0, dp(6))
        c.layoutParams = lp
        views.forEach { v ->
            val vlp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            vlp.setMargins(0, dp(8), 0, 0)
            v.layoutParams = vlp
            c.addView(v)
        }
        return c
    }

    private fun linhaValor(texto: String, valorView: TextView, menos: () -> Unit, mais: () -> Unit): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.HORIZONTAL
        l.gravity = Gravity.CENTER_VERTICAL
        val lbl = TextView(this)
        lbl.text = texto
        lbl.setTextColor(branco)
        lbl.textSize = 14f
        lbl.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        l.addView(lbl)
        l.addView(botaoPasso("−", menos))
        l.addView(valorView)
        l.addView(botaoPasso("+", mais))
        return l
    }

    private fun segmentado(opcoes: List<String>, lista: ArrayList<TextView>, aoEscolher: (Int) -> Unit): LinearLayout {
        val linhaSeg = LinearLayout(this)
        linhaSeg.orientation = LinearLayout.HORIZONTAL
        linhaSeg.setPadding(0, dp(8), 0, 0)
        opcoes.forEachIndexed { i, rotulo ->
            val tv = TextView(this)
            tv.text = rotulo
            tv.gravity = Gravity.CENTER
            tv.textSize = 12f
            tv.setPadding(dp(4), dp(10), dp(4), dp(10))
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(dp(2), 0, dp(2), 0)
            tv.layoutParams = lp
            tv.setOnClickListener { aoEscolher(i) }
            lista.add(tv)
            linhaSeg.addView(tv)
        }
        return linhaSeg
    }

    private fun botaoPasso(texto: String, acao: () -> Unit): TextView = TextView(this).apply {
        text = texto
        gravity = Gravity.CENTER
        textSize = 18f
        setTextColor(neon)
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(fundoEscuro)
            setStroke(dp(1), neon)
        }
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { leftMargin = dp(6) }
        setOnClickListener { acao() }
    }

    private fun valorLabel(): TextView = TextView(this).apply {
        setTextColor(neon)
        textSize = 14f
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    private fun titulo(texto: String): TextView = TextView(this).apply {
        text = texto
        setTextColor(neon)
        textSize = 22f
        setPadding(0, dp(4), 0, dp(8))
    }

    private fun secao(texto: String): TextView = TextView(this).apply {
        text = texto
        setTextColor(cinza)
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(18), 0, dp(6))
    }

    private fun subsecao(texto: String): TextView = TextView(this).apply {
        text = texto
        setTextColor(cinza)
        textSize = 13f
        setPadding(0, dp(12), 0, 0)
    }

    private fun botaoFechar(): TextView = TextView(this).apply {
        text = "FECHAR"
        gravity = Gravity.CENTER
        setTextColor(fundoEscuro)
        textSize = 15f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(14), 0, dp(14))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(neon)
        }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(18) }
        setOnClickListener { finish() }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
