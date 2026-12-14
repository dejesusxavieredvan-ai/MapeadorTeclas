package com.exemplo.mapeador

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Mostra os botões mapeados sobre o jogo. A janela não recebe toques
 * (FLAG_NOT_TOUCHABLE), então o jogo continua jogável por baixo.
 */
class Controles(private val ctx: Context) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var raiz: FrameLayout? = null
    private var largura = 0
    private var altura = 0

    val visivel: Boolean
        get() = raiz != null

    fun mostrar() {
        if (raiz != null || !Settings.canDrawOverlays(ctx)) return
        val r = FrameLayout(ctx)
        r.addOnLayoutChangeListener { _, esquerda, cima, direita, baixo, _, _, _, _ ->
            largura = direita - esquerda
            altura = baixo - cima
            desenhar()
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            tipoJanela(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        try {
            wm.addView(r, params)
            raiz = r
        } catch (e: Exception) {
            raiz = null
        }
    }

    fun esconder() {
        val r = raiz ?: return
        try {
            wm.removeView(r)
        } catch (e: Exception) {
            // a janela já foi removida
        }
        raiz = null
    }

    /** Redesenha os botões com as teclas e posições atuais do perfil ativo. */
    fun atualizar() {
        desenhar()
    }

    private fun desenhar() {
        val r = raiz ?: return
        if (largura == 0) return
        r.removeAllViews()
        val lado = dp(44)
        for (m in Armazenamento.carregar(ctx).atual()) {
            if (!m.tipo.temPosicao) continue
            val v = TextView(ctx).apply {
                text = rotuloCurto(m.origem)
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(Color.WHITE)
                alpha = 0.85f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(corDoTipo(m.tipo))
                }
            }
            v.layoutParams = FrameLayout.LayoutParams(lado, lado).apply {
                leftMargin = (m.x * largura - lado / 2f).toInt()
                topMargin = (m.y * altura - lado / 2f).toInt()
            }
            r.addView(v)
        }
    }

    private fun corDoTipo(t: Tipo): Int = when (t) {
        Tipo.TOQUE -> 0xCC1E88E5.toInt()
        Tipo.SEGURAR -> 0xCC43A047.toInt()
        Tipo.JOYSTICK -> 0xCCFB8C00.toInt()
        Tipo.MIRA -> 0xCCE53935.toInt()
        else -> 0xCC757575.toInt()
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun tipoJanela(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
}
