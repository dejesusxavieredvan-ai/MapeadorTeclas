package com.exemplo.mapeador

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/** Editor visual: mostra os pontos do perfil ativo sobre a tela, para arrastar e posicionar. */
class EditorService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var raiz: FrameLayout
    private lateinit var lblStatus: TextView
    private lateinit var btnTipo: Button
    private lateinit var perfis: Perfis
    private val marcadores = HashMap<String, TextView>()
    private var selecionado: String? = null
    private var tipoNovo = Tipo.TOQUE
    private var larguraTela = 1
    private var alturaTela = 1
    private val ui = Handler(Looper.getMainLooper())
    private val tam by lazy { dp(44) }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        primeiroPlano(2, "Editor visual aberto", "Arraste os pontos sobre o jogo")
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!::raiz.isInitialized) {
            try {
                mostrar()
            } catch (e: Exception) {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Motor.capturar = null
        if (::raiz.isInitialized) {
            try {
                wm.removeView(raiz)
            } catch (e: Exception) {
                // a janela já tinha sido removida
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun mostrar() {
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        perfis = Armazenamento.carregar(this)
        raiz = FrameLayout(this)
        raiz.addOnLayoutChangeListener { _, esquerda, cima, direita, baixo, _, _, _, _ ->
            larguraTela = direita - esquerda
            alturaTela = baixo - cima
            reposicionarTodos()
        }

        lblStatus = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            setBackgroundColor(0x99000000.toInt())
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        btnTipo = botao("") { ciclarTipo() }
        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xCC000000.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(4))
            addView(botao("Adicionar") { novoPonto() })
            addView(btnTipo)
            addView(botao("Excluir") { excluirSelecionado() })
            addView(botao("Salvar") { mostrarStatus("Salvo automaticamente") })
            addView(botao("Sair") { stopSelf() })
        }
        val painel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(barra)
            addView(lblStatus)
        }
        raiz.addView(
            painel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )
        perfis.atual().filter { it.tipo.temPosicao }.forEach { adicionarMarcador(it) }

        wm.addView(
            raiz,
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                tipoJanela(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
        )
        atualizarBotoes()
        mostrarStatus("Arraste os pontos. Toque para selecionar. + Novo adiciona uma tecla.")
    }

    @Suppress("DEPRECATION")
    private fun tipoJanela(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun botao(texto: String, acao: () -> Unit): Button = Button(this).apply {
        text = texto
        textSize = 11f
        isAllCaps = false
        setOnClickListener { acao() }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun mostrarStatus(msg: String) {
        lblStatus.text = msg
    }

    private fun corDoTipo(t: Tipo): Int = when (t) {
        Tipo.TOQUE -> 0xCC1E88E5.toInt()
        Tipo.SEGURAR -> 0xCC43A047.toInt()
        Tipo.JOYSTICK -> 0xCCFB8C00.toInt()
        Tipo.MIRA -> 0xCCE53935.toInt()
        else -> 0xCC757575.toInt()
    }

    private fun posicionar(v: View, x: Float, y: Float) {
        val lp = v.layoutParams as FrameLayout.LayoutParams
        lp.leftMargin = (x * larguraTela - tam / 2f).toInt()
        lp.topMargin = (y * alturaTela - tam / 2f).toInt()
        v.layoutParams = lp
    }

    private fun reposicionarTodos() {
        perfis.atual().forEach { m -> marcadores[m.origem]?.let { posicionar(it, m.x, m.y) } }
    }

    private fun adicionarMarcador(m: Mapeamento) {
        removerMarcador(m.origem)
        var inicioX = 0f
        var inicioY = 0f
        var esqIni = 0f
        var topoIni = 0f
        var moveu = false
        val v = TextView(this).apply {
            text = rotuloCurto(m.origem)
            gravity = Gravity.CENTER
            textSize = 11f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(corDoTipo(m.tipo))
            }
            layoutParams = FrameLayout.LayoutParams(tam, tam)
        }
        v.setOnTouchListener { view, ev ->
            val lp = view.layoutParams as FrameLayout.LayoutParams
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    inicioX = ev.rawX
                    inicioY = ev.rawY
                    esqIni = lp.leftMargin.toFloat()
                    topoIni = lp.topMargin.toFloat()
                    moveu = false
                    selecionar(m.origem)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - inicioX
                    val dy = ev.rawY - inicioY
                    if (abs(dx) + abs(dy) > dp(4)) moveu = true
                    if (moveu) {
                        lp.leftMargin = (esqIni + dx).toInt()
                        lp.topMargin = (topoIni + dy).toInt()
                        view.layoutParams = lp
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moveu) {
                        val nx = ((lp.leftMargin + tam / 2f) / larguraTela).coerceIn(0f, 1f)
                        val ny = ((lp.topMargin + tam / 2f) / alturaTela).coerceIn(0f, 1f)
                        moverMarcador(m.origem, nx, ny)
                    }
                }
            }
            true
        }
        raiz.addView(v)
        marcadores[m.origem] = v
        posicionar(v, m.x, m.y)
    }

    private fun removerMarcador(origem: String) {
        marcadores.remove(origem)?.let { raiz.removeView(it) }
    }

    /** Move o ponto; todos os pontos de joystick andam juntos, porque compartilham o centro. */
    private fun moverMarcador(origem: String, nx: Float, ny: Float) {
        val lista = perfis.atual()
        val alvo = lista.firstOrNull { it.origem == origem } ?: return
        val ddx = nx - alvo.x
        val ddy = ny - alvo.y
        for (i in lista.indices) {
            val m = lista[i]
            val pertence = m.origem == origem || (alvo.tipo == Tipo.JOYSTICK && m.tipo == Tipo.JOYSTICK)
            if (!pertence) continue
            val novo = m.copy(x = (m.x + ddx).coerceIn(0f, 1f), y = (m.y + ddy).coerceIn(0f, 1f))
            lista[i] = novo
            marcadores[novo.origem]?.let { posicionar(it, novo.x, novo.y) }
        }
        salvar()
    }

    private fun substituir(m: Mapeamento) {
        val lista = perfis.atual()
        val i = lista.indexOfFirst { it.origem == m.origem }
        if (i >= 0) lista[i] = m else lista.add(m)
    }

    private fun selecionar(origem: String?) {
        selecionado = origem
        atualizarDestaque()
        atualizarBotoes()
        val m = perfis.atual().firstOrNull { it.origem == origem }
        if (m != null) mostrarStatus("${rotuloCurto(m.origem)} · ${m.tipo.rotulo}. Arraste para mover.")
    }

    private fun atualizarDestaque() {
        marcadores.forEach { (k, v) -> v.alpha = if (k == selecionado) 1f else 0.55f }
    }

    private fun atualizarBotoes() {
        val sel = perfis.atual().firstOrNull { it.origem == selecionado }
        btnTipo.text = "Tipo: ${(sel?.tipo ?: tipoNovo).rotulo}"
    }

    private fun proximo(t: Tipo): Tipo = Tipo.values()[(t.ordinal + 1) % Tipo.values().size]

    /** Com um ponto selecionado, muda o tipo dele; sem seleção, muda o tipo do próximo ponto criado. */
    private fun ciclarTipo() {
        val sel = perfis.atual().firstOrNull { it.origem == selecionado }
        if (sel == null) {
            tipoNovo = proximo(tipoNovo)
        } else {
            alterarTipo(sel, proximo(sel.tipo))
        }
        atualizarBotoes()
    }

    private fun alterarTipo(m: Mapeamento, novo: Tipo) {
        val (dx, dy) = if (novo == Tipo.JOYSTICK) direcaoDaTecla(m.origem) else 0 to 0
        val atualizado = m.copy(tipo = novo, dirX = dx, dirY = dy)
        substituir(atualizado)
        if (novo.temPosicao) adicionarMarcador(atualizado) else removerMarcador(m.origem)
        atualizarDestaque()
        salvar()
    }

    private fun novoPonto() {
        if (!Motor.ativo) {
            mostrarStatus("Inicie o mapeador na tela principal para capturar teclas")
            return
        }
        mostrarStatus("Pressione a tecla ou botão para adicionar (${tipoNovo.rotulo})...")
        val cb: (String) -> Unit = { codigo -> ui.post { criarNovo(codigo) } }
        Motor.capturar = cb
        // cancela a captura se nada for pressionado, para não capturar teclas do jogo sem querer
        ui.postDelayed({
            if (Motor.capturar === cb) {
                Motor.capturar = null
                mostrarStatus("Captura cancelada")
            }
        }, 10000)
    }

    private fun criarNovo(codigo: String) {
        val tipo = tipoNovo
        val (dx, dy) = if (tipo == Tipo.JOYSTICK) direcaoDaTecla(codigo) else 0 to 0
        val m = Mapeamento(codigo, tipo, 0.5f, 0.5f, dx, dy)
        substituir(m)
        if (tipo.temPosicao) adicionarMarcador(m) else removerMarcador(codigo)
        selecionar(codigo)
        when {
            tipo == Tipo.JOYSTICK && dx == 0 && dy == 0 -> mostrarStatus("Joystick: use W, A, S, D ou as setas")
            tipo.temPosicao -> mostrarStatus("${rotuloCurto(codigo)} adicionado. Arraste para posicionar.")
            else -> mostrarStatus("${tipo.rotulo} adicionado.")
        }
        salvar()
    }

    private fun excluirSelecionado() {
        val sel = selecionado
        if (sel == null) {
            mostrarStatus("Toque em um ponto para selecioná-lo")
            return
        }
        perfis.atual().removeAll { it.origem == sel }
        removerMarcador(sel)
        selecionado = null
        atualizarDestaque()
        atualizarBotoes()
        salvar()
        mostrarStatus("Ponto excluído")
    }

    private fun salvar() {
        Armazenamento.persistir(this, perfis)
    }
}
