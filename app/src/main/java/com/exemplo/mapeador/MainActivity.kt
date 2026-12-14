package com.exemplo.mapeador

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.SeekBar
import android.widget.Toast
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private val REQ_SHIZUKU = 1001
    private lateinit var perfis: Perfis
    private var codigoCapturado: String? = null

    private lateinit var txtStatus: TextView
    private lateinit var txtCaptura: TextView
    private lateinit var btnIniciar: Button
    private lateinit var spPerfil: Spinner
    private lateinit var spTipo: Spinner
    private lateinit var lista: ListView
    private lateinit var listaAdapter: ArrayAdapter<String>
    private lateinit var perfilAdapter: ArrayAdapter<String>
    private lateinit var txtSens: TextView
    private lateinit var sbSens: SeekBar

    private val ouvintePermissao = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { atualizarStatus() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        perfis = Armazenamento.carregar(this)

        txtStatus = findViewById(R.id.txtStatus)
        txtCaptura = findViewById(R.id.txtCaptura)
        btnIniciar = findViewById(R.id.btnIniciar)
        spPerfil = findViewById(R.id.spPerfil)
        spTipo = findViewById(R.id.spTipo)
        lista = findViewById(R.id.lista)

        perfilAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, ArrayList<String>())
        spPerfil.adapter = perfilAdapter
        spPerfil.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(pai: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                val nome = perfilAdapter.getItem(pos) ?: return
                if (nome != perfis.ativo && perfis.mapas.containsKey(nome)) {
                    perfis.ativo = nome
                    salvar()
                    atualizarLista()
                }
            }

            override fun onNothingSelected(pai: AdapterView<*>?) {}
        }

        listaAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList<String>())
        lista.adapter = listaAdapter
        lista.setOnItemLongClickListener { _, _, pos, _ ->
            perfis.atual().removeAt(pos)
            salvar()
            atualizarLista()
            true
        }

        findViewById<Button>(R.id.btnShizuku).setOnClickListener {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(REQ_SHIZUKU)
            else toast("Abra o app Shizuku e ative-o primeiro")
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener { pedirSobreposicao() }
        btnIniciar.setOnClickListener { alternarMapeador() }
        findViewById<Button>(R.id.btnNovoPerfil).setOnClickListener { novoPerfil() }
        findViewById<Button>(R.id.btnExcluirPerfil).setOnClickListener { excluirPerfil() }
        findViewById<Button>(R.id.btnEditor).setOnClickListener { abrirEditor() }
        findViewById<Button>(R.id.btnCapturar).setOnClickListener { capturar() }
        findViewById<Button>(R.id.btnAdicionar).setOnClickListener { adicionar() }

        txtSens = findViewById(R.id.txtSens)
        sbSens = findViewById(R.id.sbSens)
        sbSens.progress = ((Armazenamento.lerSensibilidade(this) * 100).toInt() - 25).coerceIn(0, 275)
        atualizarSensibilidade()
        sbSens.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar?, progresso: Int, doUsuario: Boolean) {
                atualizarSensibilidade()
            }

            override fun onStartTrackingTouch(seek: SeekBar?) {}

            override fun onStopTrackingTouch(seek: SeekBar?) {
                Armazenamento.salvarSensibilidade(this@MainActivity, Motor.sensibilidade)
            }
        })

        Shizuku.addRequestPermissionResultListener(ouvintePermissao)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        }
    }

    override fun onResume() {
        super.onResume()
        perfis = Armazenamento.carregar(this)
        atualizarTudo()
    }

    override fun onPause() {
        Motor.capturar = null
        super.onPause()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(ouvintePermissao)
        super.onDestroy()
    }

    private fun atualizarTudo() {
        perfilAdapter.clear()
        perfilAdapter.addAll(perfis.mapas.keys.toList())
        spPerfil.setSelection(perfis.mapas.keys.toList().indexOf(perfis.ativo))
        atualizarLista()
        atualizarStatus()
    }

    private fun atualizarLista() {
        listaAdapter.clear()
        listaAdapter.addAll(perfis.atual().map { "${it.origem} → ${it.descricao()}" })
    }

    private fun atualizarStatus() {
        val shizuku = when {
            !Shizuku.pingBinder() -> "Shizuku: não está rodando"
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> "Shizuku: sem permissão"
            else -> "Shizuku: OK"
        }
        val sobreposicao = if (Settings.canDrawOverlays(this)) "Sobreposição: OK" else "Sobreposição: não permitida"
        val erro = Motor.erro?.let { "\nErro: $it" } ?: ""
        txtStatus.text = "$shizuku\n$sobreposicao\nMapeador: ${if (Motor.ativo) "ativo" else "parado"}$erro"
        btnIniciar.text = if (Motor.ativo) "Parar mapeador" else "Iniciar mapeador"
    }

    private fun salvar() {
        Armazenamento.persistir(this, perfis)
    }

    private fun alternarMapeador() {
        val i = Intent(this, MapperService::class.java)
        if (Motor.ativo) {
            stopService(i)
        } else if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(i)
        } else {
            startService(i)
        }
        if (!Motor.ativo) toast("Iniciando. A bolinha aparece sobre a tela.")
        txtStatus.postDelayed({ atualizarStatus() }, 1500)
    }

    private fun pedirSobreposicao() {
        if (Settings.canDrawOverlays(this)) {
            toast("Permissão de sobreposição já concedida")
            return
        }
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun abrirEditor() {
        if (!Settings.canDrawOverlays(this)) {
            pedirSobreposicao()
            return
        }
        val i = Intent(this, EditorService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    private fun novoPerfil() {
        val campo = EditText(this)
        campo.hint = "Nome do perfil (ex.: Valorant)"
        AlertDialog.Builder(this)
            .setTitle("Novo perfil")
            .setView(campo)
            .setPositiveButton("Criar") { _, _ ->
                val nome = campo.text.toString().trim()
                when {
                    nome.isEmpty() -> toast("Dê um nome ao perfil")
                    perfis.mapas.containsKey(nome) -> toast("Já existe um perfil com esse nome")
                    else -> {
                        perfis.mapas[nome] = mutableListOf()
                        perfis.ativo = nome
                        salvar()
                        atualizarTudo()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun excluirPerfil() {
        if (perfis.mapas.size <= 1) {
            toast("Mantenha pelo menos um perfil")
            return
        }
        val nome = perfis.ativo
        AlertDialog.Builder(this)
            .setMessage("Excluir o perfil \"$nome\"?")
            .setPositiveButton("Excluir") { _, _ ->
                perfis.mapas.remove(nome)
                perfis.ativo = perfis.mapas.keys.first()
                salvar()
                atualizarTudo()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun capturar() {
        if (!Motor.ativo) {
            toast("Inicie o mapeador primeiro")
            return
        }
        codigoCapturado = null
        txtCaptura.text = "Pressione a tecla ou clique no botão..."
        Motor.capturar = { codigo ->
            runOnUiThread {
                codigoCapturado = codigo
                txtCaptura.text = "Capturado: $codigo"
            }
        }
    }

    private fun adicionar() {
        val origem = codigoCapturado
        if (origem == null) {
            toast("Capture uma tecla ou botão primeiro")
            return
        }
        val tipo = Tipo.values()[spTipo.selectedItemPosition]
        val (dx, dy) = if (tipo == Tipo.JOYSTICK) direcaoDaTecla(origem) else 0 to 0
        if (tipo == Tipo.JOYSTICK && dx == 0 && dy == 0) {
            toast("Joystick: use W, A, S, D ou as setas")
            return
        }
        val lista = perfis.atual()
        lista.removeAll { it.origem == origem }
        lista.add(Mapeamento(origem, tipo, 0.5f, 0.5f, dx, dy))
        codigoCapturado = null
        txtCaptura.text = "Nenhum"
        salvar()
        atualizarLista()
        if (tipo.temPosicao) toast("Adicionado. Ajuste a posição no editor visual.")
    }

    private fun atualizarSensibilidade() {
        val valor = (sbSens.progress + 25) / 100f
        Motor.sensibilidade = valor
        txtSens.text = "Sensibilidade da mira: ${(valor * 100).toInt()}%"
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
