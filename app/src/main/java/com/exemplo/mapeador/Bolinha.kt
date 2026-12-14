package com.exemplo.mapeador

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/** Bolinha flutuante sobre o jogo: abre o painel com perfil, controles, mira, configuração, editor e pausa. */
class Bolinha(private val servico: Service) {

    private val ctx: Context = servico
    private val wm: WindowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val controles = Controles(ctx)
    private val mira = MiraVirtual(ctx)
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        tipoJanela(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    )
    private var raiz: LinearLayout? = null
    private var menu: LinearLayout? = null
    private var lblStatus: TextView? = null
    private var lblPerfil: TextView? = null
    private var lblControles: TextView? = null
    private var lblMira: TextView? = null
    private var lblPausa: TextView? = null
    private var toqueX = 0f
    private var toqueY = 0f
    private var paramX = 0
    private var paramY = 0
    private var arrastou = false

    private val neon = 0xFF00E5FF.toInt()
    private val cinza = 0xFF8A94A6.toInt()
    private val branco = 0xFFE5E7EB.toInt()

    fun mostrar() {
        if (raiz != null || !Settings.canDrawOverlays(ctx)) return

        val bolha = TextView(ctx).apply {
            text = "M"
            gravity = Gravity.CENTER
            textSize = 18f
            setTextColor(branco)
            background = circulo(0xFF0B1220.toInt(), neon)
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            setOnTouchListener { _, ev -> tratarToque(ev) }
        }

        val cabecalho = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(8))
        }
        cabecalho.addView(TextView(ctx).apply {
            text = "MAPEADOR"
            setTextColor(neon)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
        })
        val status = TextView(ctx).apply {
            setTextColor(cinza)
            textSize = 12f
        }
        lblStatus = status
        cabecalho.addView(status)

        val lPerfil = rotulo("")
        lblPerfil = lPerfil
        val lControles = rotulo("")
        lblControles = lControles
        val lMira = rotulo("")
        lblMira = lMira
        val lPausa = rotulo("")
        lblPausa = lPausa

        val menuLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF00A0E17.toInt())
                setStroke(dp(1), neon)
            }
            layoutParams = LinearLayout.LayoutParams(larguraMenu(), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
            addView(cabecalho)
            addView(linha(android.R.drawable.ic_menu_manage, lPerfil) { trocarPerfil() })
            addView(linha(android.R.drawable.ic_menu_view, lControles) { alternarControles() })
            addView(linha(android.R.drawable.ic_menu_compass, lMira) { alternarMira() })
            addView(linha(android.R.drawable.ic_menu_preferences, rotulo("Configuração")) { abrirConfig() })
            addView(linha(android.R.drawable.ic_menu_edit, rotulo("Editor visual")) { abrirEditor() })
            addView(linha(android.R.drawable.ic_media_pause, lPausa) { alternarPausa() })
            addView(linha(android.R.drawable.ic_menu_close_clear_cancel, rotulo("Fechar mapeador")) {
                servico.stopSelf()
            })
        }
        menu = menuLayout

        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(bolha)
            addView(menuLayout)
        }
        params.gravity = Gravity.TOP or Gravity.START
        params.x = dp(0)
        params.y = dp(160)
        try {
            wm.addView(r, params)
            raiz = r
            if (Preferencias.mostrarPonto(ctx)) mira.mostrar()
            atualizarRotulos()
        } catch (e: Exception) {
            raiz = null
        }
    }

    fun esconder() {
        controles.esconder()
        mira.esconder()
        val r = raiz ?: return
        try {
            wm.removeView(r)
        } catch (e: Exception) {
            // a janela já foi removida
        }
        raiz = null
        menu = null
        lblStatus = null
        lblPerfil = null
        lblControles = null
        lblMira = null
        lblPausa = null
    }

    private fun tratarToque(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                toqueX = ev.rawX
                toqueY = ev.rawY
                paramX = params.x
                paramY = params.y
                arrastou = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - toqueX
                val dy = ev.rawY - toqueY
                if (abs(dx) + abs(dy) > dp(6)) arrastou = true
                if (arrastou) {
                    val largura = if (menu?.visibility == View.VISIBLE) larguraMenu() else dp(56)
                    params.x = (paramX + dx.toInt()).coerceIn(0, (larguraTela() - largura).coerceAtLeast(0))
                    params.y = (paramY + dy.toInt()).coerceIn(0, alturaTela())
                    atualizar()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!arrastou) alternarMenu()
            }
        }
        return true
    }

    private fun alternarMenu() {
        val m = menu ?: return
        val abrir = m.visibility != View.VISIBLE
        if (abrir) {
            atualizarRotulos()
            controles.atualizar()
            mira.atualizar()
            // mantém o menu inteiro dentro da tela
            params.x = params.x.coerceIn(0, (larguraTela() - larguraMenu()).coerceAtLeast(0))
        }
        m.visibility = if (abrir) View.VISIBLE else View.GONE
        atualizar()
    }

    private fun alternarControles() {
        if (controles.visivel) controles.esconder() else controles.mostrar()
        atualizarRotulos()
    }

    private fun alternarMira() {
        if (mira.visivel) mira.esconder() else mira.mostrar()
        atualizarRotulos()
    }

    private fun alternarPausa() {
        Motor.definirPausa(!Motor.pausado)
        atualizarRotulos()
        mensagem(if (Motor.pausado) "Mapeamento pausado" else "Mapeamento ativo")
    }

    private fun trocarPerfil() {
        val p = Armazenamento.carregar(ctx)
        val nomes = p.mapas.keys.toList()
        if (nomes.size <= 1) {
            mensagem("Crie outro perfil no app para trocar")
            return
        }
        val proximo = nomes[(nomes.indexOf(p.ativo) + 1) % nomes.size]
        p.ativo = proximo
        Armazenamento.persistir(ctx, p)
        controles.atualizar()
        atualizarRotulos()
        mensagem("Perfil: $proximo")
    }

    private fun abrirConfig() {
        ctx.startActivity(Intent(ctx, ConfigActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        alternarMenu()
    }

    private fun abrirEditor() {
        val i = Intent(ctx, EditorService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        alternarMenu()
    }

    private fun atualizarRotulos() {
        lblStatus?.text = if (Motor.pausado) "PAUSADO" else "ATIVO"
        lblPerfil?.text = "Perfil: ${Armazenamento.carregar(ctx).ativo}"
        lblControles?.text = if (controles.visivel) "Ocultar controles" else "Mostrar controles"
        lblMira?.text = if (mira.visivel) "Ocultar mira" else "Mira virtual"
        lblPausa?.text = if (Motor.pausado) "Retomar mapeamento" else "Pausar mapeamento"
    }

    private fun atualizar() {
        val r = raiz ?: return
        try {
            wm.updateViewLayout(r, params)
        } catch (e: Exception) {
            // a janela já foi removida
        }
    }

    // ---------- Montagem das linhas do menu ----------

    private fun caixa(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF111827.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
    }

    private fun linha(res: Int, lbl: TextView, acao: () -> Unit): LinearLayout = caixa().apply {
        addView(icone(res))
        addView(lbl)
        setOnClickListener { acao() }
    }

    private fun rotulo(valor: String): TextView = TextView(ctx).apply {
        text = valor
        setTextColor(branco)
        textSize = 14f
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { leftMargin = dp(10) }
    }

    private fun icone(res: Int): ImageView = ImageView(ctx).apply {
        setImageResource(res)
        setColorFilter(neon)
        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
    }

    private fun circulo(fundo: Int, borda: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fundo)
        setStroke(dp(2), borda)
    }

    private fun mensagem(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun larguraMenu(): Int = dp(230)
    private fun larguraTela(): Int = ctx.resources.displayMetrics.widthPixels
    private fun alturaTela(): Int = ctx.resources.displayMetrics.heightPixels

    @Suppress("DEPRECATION")
    private fun tipoJanela(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
}
