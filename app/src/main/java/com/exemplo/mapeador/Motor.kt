package com.exemplo.mapeador

import android.content.Context
import android.content.pm.PackageManager
import android.util.DisplayMetrics
import android.view.WindowManager
import rikka.shizuku.Shizuku
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.math.hypot

private const val SENSIBILIDADE_MIRA = 1.5f

/**
 * Motor do mapeador. Roda como shell do Shizuku (sem root):
 * - lê teclado, mouse e controle com `getevent -l`, em qualquer app;
 * - injeta toques com `sendevent` na tela de toque (protocolo multitoque B).
 * Todo estado de toque é alterado só na thread do executor, em ordem.
 */
object Motor {

    @Volatile
    var ativo = false
        private set

    @Volatile
    var erro: String? = null
        private set

    @Volatile
    var mapeamentos: List<Mapeamento> = emptyList()

    /** Sensibilidade horizontal e vertical da mira (1f = 100%). */
    @Volatile
    var sensX = 1f

    @Volatile
    var sensY = 1f

    /** Taxa de envio da mira em Hz: 125, 250, 500, ou 1000 para sem limite. */
    @Volatile
    private var taxaHz = 125

    /** Define a taxa de envio e reagenda o envio se o mapeador estiver ativo. */
    fun definirTaxa(hz: Int) {
        taxaHz = hz
        exec.execute {
            if (sessao == null) return@execute
            descarga?.cancel(false)
            descarga = exec.scheduleAtFixedRate(Runnable { descarregarMira() }, periodoMs(), periodoMs(), TimeUnit.MILLISECONDS)
        }
    }

    private fun periodoMs(): Long = (1000L / taxaHz).coerceAtLeast(1L)

    /** Pausado: o mapeamento fica desligado, mas o serviço e a bolinha continuam ativos. */
    @Volatile
    var pausado = false
        private set

    /** Se não for nulo, o próximo botão pressionado vai para esta função (captura). */
    @Volatile
    var capturar: ((String) -> Unit)? = null

    private class Sessao(val shell: BufferedWriter, val processos: List<Process>, val dispositivo: String)
    private data class Toque(val slot: Int, val x: Float, val y: Float)

    private val exec = Executors.newSingleThreadScheduledExecutor()
    @Volatile
    private var sessao: Sessao? = null
    private val toques = HashMap<String, Toque>()
    private val joystick = LinkedHashMap<String, Mapeamento>()
    private var miraAtiva = false
    private var miraDx = 0f
    private var miraDy = 0f
    private var descarga: ScheduledFuture<*>? = null
    private var maxX = 1
    private var maxY = 1
    private var telaW = 1
    private var telaH = 1
    private var rotacao = 0
    private val reEvento = Regex("""(/dev/input/event\d+):\s+(EV_KEY|EV_REL)\s+(\S+)\s+(-?\w+)""")

    fun iniciar(ctx: Context): Boolean = exec.submit(Callable { iniciarNoExecutor(ctx) }).get()

    fun parar() {
        exec.submit(Runnable { pararNoExecutor() }).get()
    }

    fun definirPausa(p: Boolean) {
        pausado = p
        exec.execute {
            if (p) {
                toques.keys.toList().forEach { soltar(it) }
                joystick.clear()
                miraAtiva = false
                miraDx = 0f
                miraDy = 0f
            }
        }
    }

    private fun iniciarNoExecutor(ctx: Context): Boolean {
        if (ativo) return true
        erro = null
        try {
            if (!Shizuku.pingBinder()) return falhar("Shizuku não está rodando")
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return falhar("Permissão do Shizuku não concedida")
            }
            medirTela(ctx)
            val disp = acharTelaDeToque() ?: return falhar("Tela de toque não encontrada")
            val sh = novoProcesso("sh")
            val leitor = novoProcesso("getevent", "-l")
            val s = Sessao(BufferedWriter(OutputStreamWriter(sh.outputStream)), listOf(sh, leitor), disp)
            sessao = s
            thread(isDaemon = true, name = "mapeador-leitor") {
                leitor.inputStream.bufferedReader().forEachLine { linha ->
                    // ignora linhas de sessões antigas
                    if (sessao === s) tratar(linha, s.dispositivo)
                }
            }
            descarga = exec.scheduleAtFixedRate(Runnable { descarregarMira() }, periodoMs(), periodoMs(), TimeUnit.MILLISECONDS)
            ativo = true
            return true
        } catch (e: Exception) {
            return falhar(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun pararNoExecutor() {
        ativo = false
        pausado = false
        descarga?.cancel(false)
        descarga = null
        val s = sessao ?: return
        toques.keys.toList().forEach { soltar(it) }
        joystick.clear()
        miraAtiva = false
        miraDx = 0f
        miraDy = 0f
        s.processos.forEach { it.destroy() }
        sessao = null
    }

    private fun falhar(msg: String): Boolean {
        erro = msg
        return false
    }

    @Suppress("DEPRECATION")
    private fun medirTela(ctx: Context) {
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        telaW = dm.widthPixels
        telaH = dm.heightPixels
        rotacao = wm.defaultDisplay.rotation
    }

    /** Executa um processo como shell do Shizuku (método interno da API, acessado por reflexão). */
    private fun novoProcesso(vararg cmd: String): Process {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        return m.invoke(null, arrayOf(*cmd), null, null) as Process
    }

    private fun acharTelaDeToque(): String? {
        val p = novoProcesso("getevent", "-pl")
        val saida = p.inputStream.bufferedReader().readText()
        p.waitFor()
        for (bloco in saida.split("add device")) {
            val caminho = Regex("""/dev/input/event\d+""").find(bloco)?.value ?: continue
            val mx = Regex("""(ABS_MT_POSITION_X|0035)\s*:[^\n]*?max (\d+)""").find(bloco)
            val my = Regex("""(ABS_MT_POSITION_Y|0036)\s*:[^\n]*?max (\d+)""").find(bloco)
            if (mx != null && my != null) {
                maxX = mx.groupValues[2].toInt()
                maxY = my.groupValues[2].toInt()
                return caminho
            }
        }
        return null
    }

    private fun enviar(vararg linhas: String) {
        val w = sessao?.shell ?: return
        try {
            w.write(linhas.joinToString("\n", postfix = "\n"))
            w.flush()
        } catch (e: Exception) {
            erro = "Conexão com o Shizuku perdida. Reinicie o mapeador."
        }
    }

    /** Converte a posição na tela atual para a orientação natural do painel de toque. */
    private fun naturalizar(x: Float, y: Float): Pair<Float, Float> = when (rotacao) {
        1 -> 1f - y to x
        2 -> 1f - x to 1f - y
        3 -> y to 1f - x
        else -> x to y
    }

    private fun rawX(x: Float, y: Float): Int = (naturalizar(x, y).first * maxX).toInt().coerceIn(0, maxX)
    private fun rawY(x: Float, y: Float): Int = (naturalizar(x, y).second * maxY).toInt().coerceIn(0, maxY)

    // ---------- Toques (somente na thread do executor) ----------

    private fun pressionar(chave: String, x: Float, y: Float) {
        val d = sessao?.dispositivo ?: return
        if (toques.containsKey(chave)) return
        val slot = (0..9).firstOrNull { s -> toques.values.none { it.slot == s } } ?: return
        toques[chave] = Toque(slot, x, y)
        enviar(
            "sendevent $d 3 47 $slot",
            "sendevent $d 3 57 ${100 + slot}",
            "sendevent $d 3 58 80",
            "sendevent $d 3 53 ${rawX(x, y)}",
            "sendevent $d 3 54 ${rawY(x, y)}",
            "sendevent $d 1 330 1",
            "sendevent $d 0 0 0"
        )
    }

    private fun mover(chave: String, x: Float, y: Float) {
        val d = sessao?.dispositivo ?: return
        val t = toques[chave] ?: return
        toques[chave] = t.copy(x = x, y = y)
        enviar(
            "sendevent $d 3 47 ${t.slot}",
            "sendevent $d 3 53 ${rawX(x, y)}",
            "sendevent $d 3 54 ${rawY(x, y)}",
            "sendevent $d 0 0 0"
        )
    }

    private fun soltar(chave: String) {
        val t = toques.remove(chave) ?: return
        val d = sessao?.dispositivo ?: return
        val linhas = arrayListOf(
            "sendevent $d 3 47 ${t.slot}",
            "sendevent $d 3 57 4294967295"
        )
        if (toques.isEmpty()) linhas.add("sendevent $d 1 330 0")
        linhas.add("sendevent $d 0 0 0")
        enviar(*linhas.toTypedArray())
    }

    private fun toqueRapido(chave: String, x: Float, y: Float) {
        pressionar(chave, x, y)
        exec.schedule(Runnable { soltar(chave) }, 60, TimeUnit.MILLISECONDS)
    }

    /** Acumula o movimento do mouse; o envio é feito em lotes de ~16 ms para não sobrecarregar o shell. */
    private fun moverMira(eixo: String, delta: Int) {
        if (!miraAtiva) return
        if (eixo == "REL_X") {
            miraDx += delta * SENSIBILIDADE_MIRA * sensX
        } else {
            miraDy += delta * SENSIBILIDADE_MIRA * sensY
        }
    }

    private fun descarregarMira() {
        if (miraDx == 0f && miraDy == 0f) return
        val t = toques["mira"]
        if (t == null) {
            miraDx = 0f
            miraDy = 0f
            return
        }
        val nx = (t.x + miraDx / telaW).coerceIn(0f, 1f)
        val ny = (t.y + miraDy / telaH).coerceIn(0f, 1f)
        miraDx = 0f
        miraDy = 0f
        mover("mira", nx, ny)
    }

    private fun atualizarJoystick() {
        val base = joystick.values.firstOrNull()
        if (base == null) {
            soltar("joy")
            return
        }
        var dx = 0
        var dy = 0
        for (m in joystick.values) {
            dx += m.dirX
            dy += m.dirY
        }
        val mod = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val raio = minOf(telaW, telaH) * 0.12f
        val fx = if (mod == 0f) 0f else dx / mod * raio / telaW
        val fy = if (mod == 0f) 0f else dy / mod * raio / telaH
        if (!toques.containsKey("joy")) pressionar("joy", base.x, base.y)
        mover("joy", (base.x + fx).coerceIn(0f, 1f), (base.y + fy).coerceIn(0f, 1f))
    }

    private fun pressionarMapa(m: Mapeamento) {
        when (m.tipo) {
            Tipo.TOQUE -> toqueRapido(m.origem, m.x, m.y)
            Tipo.SEGURAR -> pressionar(m.origem, m.x, m.y)
            Tipo.MIRA -> {
                miraAtiva = true
                pressionar("mira", m.x, m.y)
            }
            Tipo.JOYSTICK -> {
                joystick[m.origem] = m
                atualizarJoystick()
            }
            Tipo.VOLTAR -> enviar("input keyevent 4")
            Tipo.HOME -> enviar("input keyevent 3")
            Tipo.RECENTES -> enviar("input keyevent 187")
        }
    }

    private fun soltarMapa(m: Mapeamento) {
        when (m.tipo) {
            Tipo.SEGURAR -> soltar(m.origem)
            Tipo.MIRA -> {
                miraAtiva = false
                miraDx = 0f
                miraDy = 0f
                soltar("mira")
            }
            Tipo.JOYSTICK -> {
                joystick.remove(m.origem)
                atualizarJoystick()
            }
            else -> Unit
        }
    }

    // ---------- Entrada (thread de leitura do getevent) ----------

    private fun tratar(linha: String, disp: String) {
        val m = reEvento.find(linha) ?: return
        val (dev, tipo, codigo, valor) = m.destructured
        if (dev == disp) return // ignora o próprio touchscreen
        if (pausado && capturar == null) return

        if (tipo == "EV_REL") {
            if (codigo == "REL_X" || codigo == "REL_Y") {
                val delta = valor.toIntOrNull() ?: return
                exec.execute { moverMira(codigo, delta) }
            }
            return
        }

        if (valor != "DOWN" && valor != "UP") return
        val cb = capturar
        if (valor == "DOWN" && cb != null) {
            capturar = null
            cb(codigo)
            return
        }
        val mapa = mapeamentos.firstOrNull { it.origem == codigo } ?: return
        val desceu = valor == "DOWN"
        exec.execute { if (desceu) pressionarMapa(mapa) else soltarMapa(mapa) }
    }
}
