package com.exemplo.mapeador

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

/**
 * Bolinha flutuante sobre o jogo: arrastar para mover, tocar para abrir o menu
 * (perfil, mostrar controles, editor visual, pausar e fechar).
 */
class Bolinha(private val servico: Service) {

    private val ctx: Context = servico
    private val wm: WindowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val controles = Controles(ctx)
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        tipoJanela(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    )
    private var raiz: LinearLayout? = null
    private var menu: LinearLayout? = null
    private var btnPausa: TextView? = null
    private var btnPerfil: TextView? = null
    private var btnControles: TextView? = null
    private var toqueX = 0f
    private var toqueY = 0f
    private var paramX = 0
    private var paramY = 0
    private var arrastou = false

    fun mostrar() {
        if (raiz != null || !Settings.canDrawOverlays(ctx)) return

        val bolha = TextView(ctx).apply {
            text = "M"
            gravity = Gravity.CENTER
            textSize = 18f
            setTextColor(Color.WHITE)
            background = circulo(0xFF0B1220.toInt(), 0xFF00E5FF.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
            setOnTouchListener { _, ev -> tratarToque(ev) }
        }

        btnPerfil = botao("") { trocarPerfil() }
        btnPausa = botao("") { alternarPausa() }
        btnControles = botao("") { alternarControles() }
        val menuLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(0xEE0B1220.toInt())
                setStroke(dp(1), 0xFF00E5FF.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
            addView(btnPerfil)
            addView(btnControles)
            addView(botao("Editor visual") { abrirEditor() })
            addView(btnPausa)
            addView(botao("Fechar mapeador") { servico.stopSelf() })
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
            atualizarRotulos()
        } catch (e: Exception) {
            raiz = null
        }
    }

    fun esconder() {
        controles.esconder()
        val r = raiz ?: return
        try {
            wm.removeView(r)
        } catch (e: Exception) {
            // a janela já foi removida
        }
        raiz = null
        menu = null
        btnPausa = null
        btnPerfil = null
        btnControles = null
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
                    val largura = if (menu?.visibility == View.VISIBLE) dp(200) else dp(56)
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
            // mantém o menu (200 dp) inteiro dentro da tela
            params.x = params.x.coerceIn(0, (larguraTela() - dp(200)).coerceAtLeast(0))
        }
        m.visibility = if (abrir) View.VISIBLE else View.GONE
        atualizar()
    }

    private fun alternarControles() {
        if (controles.visivel) controles.esconder() else controles.mostrar()
        atualizarRotulos()
    }

    private fun atualizarRotulos() {
        btnPausa?.text = if (Motor.pausado) "Retomar mapeamento" else "Pausar mapeamento"
        btnPerfil?.text = "Perfil: ${Armazenamento.carregar(ctx).ativo}"
        btnControles?.text = if (controles.visivel) "Ocultar controles" else "Mostrar controles"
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

    private fun alternarPausa() {
        Motor.definirPausa(!Motor.pausado)
        atualizarRotulos()
        mensagem(if (Motor.pausado) "Mapeamento pausado" else "Mapeamento ativo")
    }

    private fun abrirEditor() {
        val i = Intent(ctx, EditorService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        alternarMenu()
    }

    private fun atualizar() {
        val r = raiz ?: return
        try {
            wm.updateViewLayout(r, params)
        } catch (e: Exception) {
            // a janela já foi removida
        }
    }

    private fun botao(texto: String, acao: () -> Unit): TextView = TextView(ctx).apply {
        text = texto
        setTextColor(0xFF00E5FF.toInt())
        textSize = 14f
        setPadding(dp(12), dp(10), dp(12), dp(10))
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(0xFF111827.toInt())
            setStroke(dp(1), 0xFF00E5FF.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(6) }
        setOnClickListener { acao() }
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
    private fun larguraTela(): Int = ctx.resources.displayMetrics.widthPixels
    private fun alturaTela(): Int = ctx.resources.displayMetrics.heightPixels

    @Suppress("DEPRECATION")
    private fun tipoJanela(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
}
