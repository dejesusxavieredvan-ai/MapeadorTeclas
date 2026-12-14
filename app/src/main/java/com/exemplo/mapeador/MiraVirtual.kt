package com.exemplo.mapeador

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

/** Ponto de contato no centro da tela. Estilos: 0 = cruz, 1 = anel, 2 = ponto. Não recebe toques. */
class MiraVirtual(private val ctx: Context) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var raiz: FrameLayout? = null
    private val neon = 0xFF00E5FF.toInt()

    val visivel: Boolean
        get() = raiz != null

    fun mostrar() {
        if (raiz != null || !Settings.canDrawOverlays(ctx)) return
        val tam = dp(Preferencias.ponteiroTamanho(ctx))
        val r = FrameLayout(ctx)
        r.addView(desenho(Preferencias.ponteiroEstilo(ctx), tam), FrameLayout.LayoutParams(tam, tam, Gravity.CENTER))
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

    /** Recria a mira com o tamanho e o estilo atuais, se estiver visível. */
    fun atualizar() {
        if (raiz == null) return
        esconder()
        mostrar()
    }

    private fun desenho(estilo: Int, tam: Int): View = when (estilo) {
        1 -> View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x00000000)
                setStroke(dp(2), neon)
            }
        }
        2 -> View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(neon)
            }
        }
        else -> TextView(ctx).apply {
            text = "+"
            gravity = Gravity.CENTER
            textSize = tam / ctx.resources.displayMetrics.density * 0.9f
            setTextColor(neon)
        }
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun tipoJanela(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
}
