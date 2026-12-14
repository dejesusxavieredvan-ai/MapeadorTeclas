package com.exemplo.mapeador

import android.content.Context

/** Configurações do mapeador (tela Configuração): sensibilidade, taxa de envio e ponteiro. */
object Preferencias {
    private const val PREFS = "config_v7"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sensX(ctx: Context): Float = prefs(ctx).getFloat("sensX", 1f)
    fun sensY(ctx: Context): Float = prefs(ctx).getFloat("sensY", 1f)
    fun vinculado(ctx: Context): Boolean = prefs(ctx).getBoolean("vinculado", true)
    fun taxaHz(ctx: Context): Int = prefs(ctx).getInt("taxaHz", 125)
    fun ponteiroTamanho(ctx: Context): Int = prefs(ctx).getInt("ponteiroTamanho", 24)
    fun ponteiroEstilo(ctx: Context): Int = prefs(ctx).getInt("ponteiroEstilo", 0)
    fun mostrarPonto(ctx: Context): Boolean = prefs(ctx).getBoolean("mostrarPonto", false)

    fun salvarSensX(ctx: Context, v: Float) { prefs(ctx).edit().putFloat("sensX", v).apply() }
    fun salvarSensY(ctx: Context, v: Float) { prefs(ctx).edit().putFloat("sensY", v).apply() }
    fun salvarVinculado(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("vinculado", v).apply() }
    fun salvarTaxa(ctx: Context, v: Int) { prefs(ctx).edit().putInt("taxaHz", v).apply() }
    fun salvarTamanho(ctx: Context, v: Int) { prefs(ctx).edit().putInt("ponteiroTamanho", v).apply() }
    fun salvarEstilo(ctx: Context, v: Int) { prefs(ctx).edit().putInt("ponteiroEstilo", v).apply() }
    fun salvarMostrarPonto(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("mostrarPonto", v).apply() }

    /** Envia as configurações atuais para o motor. Vale na hora, mesmo com o mapeador ligado. */
    fun aplicarAoMotor(ctx: Context) {
        Motor.sensX = sensX(ctx)
        Motor.sensY = sensY(ctx)
        Motor.definirTaxa(taxaHz(ctx))
    }
}
