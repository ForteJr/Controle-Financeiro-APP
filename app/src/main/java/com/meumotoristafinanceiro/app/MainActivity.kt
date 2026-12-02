package com.meumotoristafinanceiro.app

import android.os.Bundle
import com.google.firebase.auth.FirebaseAuth
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Azul = Color(0xFF123B70)
private val AzulClaro = Color(0xFF2878CF)
private val Verde = Color(0xFF16834A)
private val Vermelho = Color(0xFFCB4040)
private val Fundo = Color(0xFFF3F6FA)

private val moeda =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

private fun dataAtual(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        .format(Date())
}

private fun formatarData(data: String): String {
    return try {
        val formatoEntrada =
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val formatoSaida =
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

        formatoSaida.format(formatoEntrada.parse(data)!!)
    } catch (e: Exception) {
        data
    }
}

data class Lancamento(
    val id: Long,
    val data: String,
    val tipo: String,
    val veiculo: String,
    val plataforma: String,
    val valor: Double,
    val km: Double,
    val observacao: String,
    val descricao: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val contexto = androidx.compose.ui.platform.LocalContext.current
            val preferencias = remember {
                contexto.getSharedPreferences("financeiro", 0)
            }
            var temaEscuro by remember {
                mutableStateOf(preferencias.getBoolean("tema_escuro", false))
            }
            MaterialTheme(
                colorScheme = if (temaEscuro) darkColorScheme(
                    primary = Color(0xFF80B7F3),
                    secondary = Color(0xFF65C995),
                    background = Color(0xFF101820),
                    surface = Color(0xFF1B2632)
                ) else lightColorScheme(
                    primary = Azul,
                    secondary = Verde,
                    background = Fundo
                )
            ) {
                AplicativoFinanceiro(
                    temaEscuro = temaEscuro,
                    onTemaChange = {
                        temaEscuro = it
                        preferencias.edit().putBoolean("tema_escuro", it).apply()
                    }
                )
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class
)
@Composable
fun AplicativoFinanceiro(
    temaEscuro: Boolean,
    onTemaChange: (Boolean) -> Unit
) {

    val contexto = androidx.compose.ui.platform.LocalContext.current

    val prefs = remember {
        contexto.getSharedPreferences("financeiro", 0)
    }

    val lancamentos = remember {
        mutableStateListOf<Lancamento>().apply {
            val dados = JSONArray(
                prefs.getString("dados", "[]") ?: "[]"
            )

            for (i in 0 until dados.length()) {
                val item = dados.getJSONObject(i)

                add(
                    Lancamento(
                        id = item.optLong("id", i.toLong() + 1),
                        data = item.optString("data", dataAtual()),
                        tipo = item.optString("tipo"),
                        veiculo = item.optString("veiculo"),
                        plataforma = item.optString("plataforma"),
                        valor = item.optDouble("valor"),
                        km = item.optDouble("km"),
                        observacao = item.optString("observacao"),
                        descricao = item.optString("descricao", "")
                    )
                )
            }
        }
    }

    var dialogo by remember { mutableStateOf(false) }
    var editarMeta by remember { mutableStateOf(false) }
    var abrirConfiguracoes by remember { mutableStateOf(false) }
    var metaMensal by remember { mutableStateOf(prefs.getFloat("meta_mensal", 6000f).toString()) }
    var usuarioAcesso by remember { mutableStateOf(prefs.getString("usuario_acesso", "") ?: "") }
    var senhaAcesso by remember { mutableStateOf("") }
    var emailDigitado by remember { mutableStateOf("") }
    var cadastroFirebase by remember { mutableStateOf(false) }
    var usarAcessoAntigo by remember { mutableStateOf(false) }
    var dialogoSenhaLocal by remember { mutableStateOf(false) }
    var senhaLocalConfiguracao by remember { mutableStateOf("") }
    var confirmarSenhaLocal by remember { mutableStateOf("") }
    var carregandoAuth by remember { mutableStateOf(false) }
    val firebaseAuth = remember { FirebaseAuth.getInstance() }
    var usuarioDigitado by remember { mutableStateOf("") }
    var senhaDigitada by remember { mutableStateOf("") }
    var exigirSenhaAbertura by remember { mutableStateOf(prefs.getBoolean("exigir_senha_abertura", false)) }
    var tipoSenhaAbertura by remember { mutableStateOf("local") }
    var autenticado by remember { mutableStateOf(!prefs.getBoolean("exigir_senha_abertura", false)) }
    var exigirLoginAposSair by remember { mutableStateOf(false) }
    var bloqueado by remember { mutableStateOf(false) }
    var senhaDesbloqueio by remember { mutableStateOf("") }
    var bloqueioAutomatico by remember { mutableStateOf(prefs.getBoolean("bloqueio_automatico", false)) }
    var tipoSenhaBloqueio by remember { mutableStateOf("local") }
    var erroAcesso by remember { mutableStateOf("") }
    var cadastroInicial by remember { mutableStateOf(!prefs.getBoolean("acesso_configurado", false)) }
    var confirmarExclusao by remember { mutableStateOf(false) }
    var secaoConfiguracoes by remember { mutableStateOf("Geral") }
    var dialogoRecuperacao by remember { mutableStateOf(false) }
    var emailRecuperacao by remember { mutableStateOf("") }
    var materialSelecionado by remember { mutableStateOf("") }
    var codigosRecuperacaoExibidos by remember { mutableStateOf<List<String>>(emptyList()) }
    var dialogoCodigosRecuperacao by remember { mutableStateOf(false) }

    val atividade = contexto as? ComponentActivity
    DisposableEffect(atividade, autenticado, bloqueioAutomatico) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP && autenticado && bloqueioAutomatico) {
                bloqueado = true
                senhaDesbloqueio = ""
            }
        }
        atividade?.lifecycle?.addObserver(observador)
        onDispose { atividade?.lifecycle?.removeObserver(observador) }
    }

    var itemSelecionado by remember {
        mutableStateOf<Lancamento?>(null)
    }

    var meta by remember {
        mutableStateOf(
            prefs.getFloat("meta", 300f).toString()
        )
    }

    var tipo by remember { mutableStateOf("Ganho") }
    var veiculo by remember { mutableStateOf("Carro") }
    var plataforma by remember { mutableStateOf("Uber") }
    var valor by remember { mutableStateOf("") }
    var km by remember { mutableStateOf("") }
    var observacao by remember { mutableStateOf("") }

    // NOVO CAMPO PARA OPÇÃO OUTROS
    var descricaoOutro by remember {
        mutableStateOf("")
    }

    fun hashCodigoRecuperacao(codigo: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(codigo.trim().uppercase(Locale.ROOT).toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun validarCodigoRecuperacao(codigo: String): Boolean {
        return try {
            val armazenados = JSONArray(prefs.getString("codigos_recuperacao_hash", "[]") ?: "[]")
            val hash = hashCodigoRecuperacao(codigo)
            val indice = (0 until armazenados.length()).firstOrNull { armazenados.optString(it) == hash } ?: return false
            val restantes = JSONArray()
            for (i in 0 until armazenados.length()) if (i != indice) restantes.put(armazenados.getString(i))
            prefs.edit().putString("codigos_recuperacao_hash", restantes.toString()).apply()
            true
        } catch (_: Exception) { false }
    }

    fun validarSenhaLocal(senha: String): Boolean {
        return try {
            val saltString = prefs.getString("senha_local_salt", null)
            val hashString = prefs.getString("senha_local_hash", null)
            val salt = saltString?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
            val esperado = hashString?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
            val calculado = if (salt != null && senha.isNotBlank()) SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(senha.toCharArray(), salt, 120000, 256)).encoded else byteArrayOf()
            esperado != null && MessageDigest.isEqual(esperado, calculado)
        } catch (_: Exception) { false }
    }

    fun salvarDados() {
        val dados = JSONArray()

        lancamentos.forEach {
            dados.put(
                JSONObject()
                    .put("id", it.id)
                    .put("data", it.data)
                    .put("tipo", it.tipo)
                    .put("veiculo", it.veiculo)
                    .put("plataforma", it.plataforma)
                    .put("valor", it.valor)
                    .put("km", it.km)
                    .put("observacao", it.observacao)
                    .put("descricao", it.descricao)
            )
        }

        prefs.edit()
            .putString("dados", dados.toString())
            .apply()
    }

    fun novoLancamento() {
        itemSelecionado = null
        tipo = "Ganho"
        veiculo = "Carro"
        plataforma = "Uber"
        valor = ""
        km = ""
        observacao = ""
        descricaoOutro = ""
        dialogo = true
    }

    fun editarLancamento(item: Lancamento) {
        itemSelecionado = item
        tipo = item.tipo
        veiculo = item.veiculo
        plataforma = item.plataforma
        valor = item.valor.toString()
        km = item.km.toString()
        observacao = item.observacao
        descricaoOutro = item.descricao
        dialogo = true
    }

    fun salvarLancamento() {

        val numero = valor.replace(",", ".").toDoubleOrNull()

        val precisaDescricao =
            (tipo == "Ganho" && plataforma == "Outra") ||
            tipo == "Outra despesa"

        if (numero == null || numero <= 0) {
            return
        }

        if (precisaDescricao && descricaoOutro.isBlank()) {
            return
        }

        val novo = Lancamento(
            id = itemSelecionado?.id ?: System.currentTimeMillis(),
            data = itemSelecionado?.data ?: dataAtual(),
            tipo = tipo,
            veiculo = veiculo,
            plataforma = if (tipo == "Ganho") plataforma else "",
            valor = numero,
            km = km.replace(",", ".").toDoubleOrNull() ?: 0.0,
            observacao = observacao,
            descricao = if (precisaDescricao) {
                descricaoOutro.trim()
            } else {
                ""
            }
        )

        val indice = lancamentos.indexOfFirst {
            it.id == novo.id
        }

        if (indice >= 0) {
            lancamentos[indice] = novo
        } else {
            lancamentos.add(novo)
        }

        salvarDados()
        dialogo = false
        itemSelecionado = null
    }

    val ganhos = lancamentos
        .filter { it.tipo == "Ganho" }
        .sumOf { it.valor }

    val mesAtual = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    val ganhosHoje = lancamentos.filter { it.tipo == "Ganho" && it.data == dataAtual() }.sumOf { it.valor }
    val ganhosMes = lancamentos.filter { it.tipo == "Ganho" && it.data.startsWith(mesAtual) }.sumOf { it.valor }
    val despesasMes = lancamentos.filter { it.tipo != "Ganho" && it.data.startsWith(mesAtual) }.sumOf { it.valor }
    val lucroMes = ganhosMes - despesasMes
    val metaMensalValor = metaMensal.replace(",", ".").toDoubleOrNull() ?: 6000.0

    val despesas = lancamentos
        .filter { it.tipo != "Ganho" }
        .sumOf { it.valor }

    val quilometros = lancamentos.sumOf { it.km }
    val lucro = ganhos - despesas

    val metaValor = meta.replace(",", ".")
        .toDoubleOrNull() ?: 300.0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "DriverPro",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "CONTROLE FINANCEIRO",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { abrirConfiguracoes = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Azul,
                    titleContentColor = Color.White
                )
            )
        },

        floatingActionButton = {
            FloatingActionButton(
                onClick = { novoLancamento() },
                containerColor = Verde,
                contentColor = Color.White
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Adicionar"
                )
            }
        }

    ) { espaco ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(espaco)
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Azul
                    )
                ) {
                    Column(Modifier.padding(22.dp)) {
                        Text(
                            "SEU LUCRO REGISTRADO",
                            color = Color.White.copy(alpha = .8f)
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            moeda.format(lucro),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Ganhos menos despesas",
                            color = Color.White.copy(alpha = .8f)
                        )
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Resumo(
                        "Ganhos",
                        moeda.format(ganhos),
                        Verde,
                        Modifier.weight(1f)
                    )

                    Resumo(
                        "Despesas",
                        moeda.format(despesas),
                        Vermelho,
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Resumo(
                        "Quilômetros",
                        "%.1f km".format(quilometros),
                        AzulClaro,
                        Modifier.weight(1f)
                    )

                    Resumo(
                        "Lucro por KM",
                        if (quilometros > 0)
                            moeda.format(lucro / quilometros)
                        else "—",
                        AzulClaro,
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Meta diária", fontWeight = FontWeight.Bold)
                        Text("Hoje: ${moeda.format(ganhosHoje)} de ${moeda.format(metaValor)}")
                        LinearProgressIndicator(
                            progress = { (ganhosHoje / metaValor.coerceAtLeast(1.0)).coerceIn(0.0, 1.0).toFloat() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = { editarMeta = true }) { Text("Editar meta diária") }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Meta mensal", fontWeight = FontWeight.Bold)
                        Text("Este mês: ${moeda.format(ganhosMes)} de ${moeda.format(metaMensalValor)}")
                        LinearProgressIndicator(
                            progress = { (ganhosMes / metaMensalValor.coerceAtLeast(1.0)).coerceIn(0.0, 1.0).toFloat() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Lucro do mês: ${moeda.format(lucroMes)}")
                        TextButton(onClick = { abrirConfiguracoes = true }) { Text("Configurar metas") }
                    }
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Meus lançamentos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "${lancamentos.size} registros",
                        color = AzulClaro,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (lancamentos.isEmpty()) {
                item {
                    Card {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(25.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = AzulClaro,
                                modifier = Modifier.size(40.dp)
                            )

                            Text("Nenhum lançamento cadastrado")

                            Text(
                                "Toque em + para começar",
                                color = Color.Gray
                            )
                        }
                    }
                }
            } else {
                items(
                    lancamentos.reversed(),
                    key = { it.id }
                ) { item ->

                    Card(shape = RoundedCornerShape(17.dp)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.tipo,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    formatarData(item.data),
                                    color = AzulClaro,
                                    style = MaterialTheme.typography.labelSmall
                                )

                                Text(
                                    if (item.plataforma.isNotBlank())
                                        "${item.veiculo} • ${item.plataforma}"
                                    else item.veiculo,
                                    color = Color.Gray,
                                    style = MaterialTheme.typography.bodySmall
                                )

                                // EXIBE A DESCRIÇÃO DE OUTROS
                                if (item.descricao.isNotBlank()) {
                                    Text(
                                        item.descricao,
                                        color = AzulClaro,
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                if (item.observacao.isNotBlank()) {
                                    Text(
                                        item.observacao,
                                        color = Color.Gray,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                if (item.km > 0) {
                                    Text(
                                        "${item.km} km",
                                        color = AzulClaro,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }

                                Text(
                                    moeda.format(
                                        if (item.tipo == "Ganho")
                                            item.valor
                                        else -item.valor
                                    ),
                                    color = if (item.tipo == "Ganho")
                                        Verde else Vermelho,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            IconButton(
                                onClick = { editarLancamento(item) }
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Editar",
                                    tint = AzulClaro
                                )
                            }

                            IconButton(
                                onClick = {
                                    itemSelecionado = item
                                    confirmarExclusao = true
                                }
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Excluir",
                                    tint = Vermelho
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "DriverPro • Versão 1.4",
                    color = Color.Gray,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }

    // CONFIGURAÇÕES, AUTENTICAÇÃO E RELATÓRIO
    val criarPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val documento = PdfDocument()
                val titulo = Paint().apply { textSize = 18f; isFakeBoldText = true }
                val texto = Paint().apply { textSize = 10f }
                var numeroPagina = 1
                var pagina = documento.startPage(PdfDocument.PageInfo.Builder(595, 842, numeroPagina).create())
                var canvas = pagina.canvas
                fun cabecalho() {
                    canvas.drawText("DriverPro - Relatorio financeiro", 40f, 48f, titulo)
                    canvas.drawText("Gerado em: ${formatarData(dataAtual())}  |  Pagina $numeroPagina", 40f, 72f, texto)
                }
                cabecalho()
                val resumo = listOf(
                    "Ganhos totais: ${moeda.format(ganhos)}",
                    "Despesas totais: ${moeda.format(despesas)}",
                    "Lucro total: ${moeda.format(lucro)}",
                    "Ganhos no mes: ${moeda.format(ganhosMes)}",
                    "Despesas no mes: ${moeda.format(despesasMes)}",
                    "Quilometros registrados: ${"%.1f".format(quilometros)} km"
                )
                var y = 108f
                resumo.forEach { linha -> canvas.drawText(linha, 40f, y, texto); y += 20f }
                canvas.drawText("Lancamentos:", 40f, y + 10f, titulo)
                y += 34f
                lancamentos.sortedByDescending { it.data }.forEach { lanc ->
                    if (y > 810f) {
                        documento.finishPage(pagina)
                        numeroPagina++
                        pagina = documento.startPage(PdfDocument.PageInfo.Builder(595, 842, numeroPagina).create())
                        canvas = pagina.canvas
                        cabecalho()
                        y = 108f
                    }
                    val linha = "${formatarData(lanc.data)} | ${lanc.tipo} | ${lanc.veiculo} | ${lanc.plataforma} | ${moeda.format(if (lanc.tipo == "Ganho") lanc.valor else -lanc.valor)}"
                    canvas.drawText(linha.take(105), 40f, y, texto)
                    y += 17f
                }
                documento.finishPage(pagina)
                contexto.contentResolver.openOutputStream(uri)?.use { documento.writeTo(it) }
                documento.close()
                android.widget.Toast.makeText(contexto, "Relatorio PDF salvo.", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(contexto, "Erro ao gerar PDF: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    if (abrirConfiguracoes) {
        Dialog(
            onDismissRequest = { abrirConfiguracoes = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Configurações", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("DriverPro", color = AzulClaro)
                        }
                        IconButton(onClick = { abrirConfiguracoes = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar")
                        }
                    }
                    HorizontalDivider()
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val secoes = listOf("Geral", "Metas financeiras", "Segurança e acesso", "Relatórios", "Documentos e materiais", "Apoie o DriverPro")
                        secoes.forEach { secao ->
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(secao, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        IconButton(onClick = { secaoConfiguracoes = if (secaoConfiguracoes == secao) "" else secao }) {
                                            Icon(if (secaoConfiguracoes == secao) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = "Abrir submenu")
                                        }
                                    }
                                    if (secaoConfiguracoes == secao) {
                                        Spacer(Modifier.height(8.dp))
                                        when (secao) {
                                            "Geral" -> {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Tema escuro", modifier = Modifier.weight(1f))
                                                    Switch(checked = temaEscuro, onCheckedChange = onTemaChange)
                                                }
                                            }
                                            "Metas financeiras" -> {
                                                OutlinedTextField(value = meta, onValueChange = { meta = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Meta diária (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                                                OutlinedTextField(value = metaMensal, onValueChange = { metaMensal = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Meta mensal (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                                                Button(onClick = {
                                                    val diaria = meta.replace(",", ".").toFloatOrNull()
                                                    val mensal = metaMensal.replace(",", ".").toFloatOrNull()
                                                    if (diaria != null && diaria > 0 && mensal != null && mensal > 0) {
                                                        prefs.edit().putFloat("meta", diaria).putFloat("meta_mensal", mensal).apply()
                                                        erroAcesso = ""
                                                        android.widget.Toast.makeText(contexto, "Metas salvas.", android.widget.Toast.LENGTH_SHORT).show()
                                                    } else erroAcesso = "Informe metas válidas maiores que zero."
                                                }, modifier = Modifier.fillMaxWidth()) { Text("Salvar metas") }
                                            }
                                            "Segurança e acesso" -> {
                                                Text("Senha ao abrir o aplicativo", fontWeight = FontWeight.SemiBold)
                                                Text("Escolha como deseja proteger a abertura do aplicativo.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                Text("Autenticação por senha local. Funciona sem internet.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text("Exigir senha ao abrir")
                                                        Text(if (exigirSenhaAbertura) "Ativado: será solicitada na próxima abertura" else "Desativado: abrir diretamente", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                    }
                                                    Switch(checked = exigirSenhaAbertura, onCheckedChange = { ativar ->
                                                        val credencialDisponivel = if (tipoSenhaAbertura == "local") prefs.contains("senha_local_hash") else firebaseAuth.currentUser?.email?.isNotBlank() == true
                                                        if (ativar && tipoSenhaAbertura == "local" && !credencialDisponivel) {
                                                            erroAcesso = "Cadastre uma senha local antes de ativar essa opção."
                                                            senhaLocalConfiguracao = ""; confirmarSenhaLocal = ""; dialogoSenhaLocal = true
                                                        } else if (ativar && tipoSenhaAbertura == "email" && !credencialDisponivel) {
                                                            erroAcesso = "Entre ou crie uma conta com e-mail antes de ativar essa opção."
                                                            android.widget.Toast.makeText(contexto, erroAcesso, android.widget.Toast.LENGTH_LONG).show()
                                                        } else {
                                                            exigirSenhaAbertura = ativar
                                                            prefs.edit().putBoolean("exigir_senha_abertura", ativar).apply()
                                                            if (!ativar) autenticado = true
                                                            else { autenticado = false; usarAcessoAntigo = tipoSenhaAbertura == "local"; cadastroFirebase = false; senhaDigitada = ""; erroAcesso = "" }
                                                            android.widget.Toast.makeText(contexto, if (ativar) "Proteção ativada para a próxima abertura." else "O aplicativo abrirá sem solicitar senha.", android.widget.Toast.LENGTH_LONG).show()
                                                        }
                                                    })
                                                }
                                                HorizontalDivider()
                                                Text("Conta: " + (firebaseAuth.currentUser?.email ?: if (usuarioAcesso.isBlank()) "Conta local" else usuarioAcesso))
                                                OutlinedButton(onClick = {
                                                    senhaLocalConfiguracao = ""; confirmarSenhaLocal = ""; dialogoSenhaLocal = true
                                                }, modifier = Modifier.fillMaxWidth()) {
                                                    Icon(Icons.Default.Key, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(if (prefs.contains("senha_local_hash")) "Alterar senha local" else "Cadastrar senha local")
                                                }
                                                Text("A senha local permite acessar este aparelho sem internet.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                OutlinedButton(
                                                    onClick = {
                                                        val codigos = List(8) {
                                                            ByteArray(6).also { SecureRandom().nextBytes(it) }
                                                                .joinToString("") { byte -> "%02X".format(byte) }
                                                        }
                                                        val hashes = JSONArray()
                                                        codigos.forEach { hashes.put(hashCodigoRecuperacao(it)) }
                                                        prefs.edit().putString("codigos_recuperacao_hash", hashes.toString()).apply()
                                                        codigosRecuperacaoExibidos = codigos
                                                        dialogoCodigosRecuperacao = true
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    enabled = prefs.contains("senha_local_hash")
                                                ) {
                                                    Icon(Icons.Default.VpnKey, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Gerar códigos de recuperação")
                                                }
                                                Text("Cada código só pode ser usado uma vez. Gerar novos códigos invalida os anteriores.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text("Tela de bloqueio")
                                                        Text("Solicitar senha ao sair ou minimizar o aplicativo", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                    }
                                                    Switch(checked = bloqueioAutomatico, onCheckedChange = {
                                                        if (it && tipoSenhaBloqueio == "local" && !prefs.contains("senha_local_hash")) {
                                                            senhaLocalConfiguracao = ""; confirmarSenhaLocal = ""; dialogoSenhaLocal = true
                                                            erroAcesso = "Cadastre uma senha local antes de ativar o bloqueio."
                                                        } else {
                                                            bloqueioAutomatico = it
                                                            prefs.edit().putBoolean("bloqueio_automatico", it).apply()
                                                        }
                                                    })
                                                }
                                                if (bloqueioAutomatico) {
                                                    Text("O desbloqueio utilizará sua senha local.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                                    Button(onClick = {
                                                        abrirConfiguracoes = false; senhaDesbloqueio = ""; erroAcesso = ""; bloqueado = true
                                                    }, modifier = Modifier.fillMaxWidth()) {
                                                        Icon(Icons.Default.Lock, contentDescription = null)
                                                        Spacer(Modifier.width(8.dp))
                                                        Text("Bloquear aplicativo agora")
                                                    }
                                                }
                                                OutlinedButton(onClick = {
                                                    firebaseAuth.signOut(); autenticado = false; bloqueado = false; exigirLoginAposSair = true
                                                    emailDigitado = ""; senhaDigitada = ""; abrirConfiguracoes = false; erroAcesso = ""
                                                }, modifier = Modifier.fillMaxWidth()) {
                                                    Icon(Icons.Default.Logout, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Sair da conta")
                                                }
                                            }
                                            "Relatórios" -> {
                                                Button(onClick = { criarPdf.launch("DriverPro-relatorio-${dataAtual()}.pdf") }, modifier = Modifier.fillMaxWidth()) {
                                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Gerar relatório financeiro em PDF")
                                                }
                                            }
                                            "Documentos e materiais" -> {
                                                Text("Acesse os materiais de apoio do DriverPro.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                                OutlinedButton(onClick = { materialSelecionado = "Manual do usuário" }, modifier = Modifier.fillMaxWidth()) {
                                                    Icon(Icons.Default.MenuBook, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Manual do usuário")
                                                }
                                                OutlinedButton(onClick = { materialSelecionado = "Apresentação e catálogo" }, modifier = Modifier.fillMaxWidth()) {
                                                    Icon(Icons.Default.CollectionsBookmark, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Apresentação e catálogo")
                                                }
                                            }
                                            "Apoie o DriverPro" -> {
                                                Text(
                                                    "Ajude a manter o projeto e contribuir para o desenvolvimento de melhorias e novas funcionalidades.",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Button(
                                                    onClick = {
                                                        val endereco = "https://www.doativa.com/driverpro-apoie-o-desenvolvimento"
                                                        try {
                                                            contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(endereco)))
                                                        } catch (_: Exception) {
                                                            android.widget.Toast.makeText(contexto, "Não foi possível abrir a página de apoio.", android.widget.Toast.LENGTH_LONG).show()
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Default.Favorite, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Apoiar o projeto")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        val mensagem = "Conheça o DriverPro e ajude a manter o projeto! Apoie o desenvolvimento: https://www.doativa.com/driverpro-apoie-o-desenvolvimento"
                                                        val compartilhar = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_TEXT, mensagem)
                                                        }
                                                        contexto.startActivity(Intent.createChooser(compartilhar, "Compartilhar DriverPro"))
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null)
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Compartilhar campanha")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    TextButton(onClick = { abrirConfiguracoes = false }, modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("Fechar configurações")
                    }
                }
            }
        }
    }

    if (materialSelecionado.isNotBlank()) {
        val manual = materialSelecionado == "Manual do usuário"
        AlertDialog(
            onDismissRequest = { materialSelecionado = "" },
            title = { Text(if (manual) "DriverPro - Manual do usuário" else "DriverPro - Apresentação e catálogo") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (manual) {
                        Text("PRIMEIROS PASSOS", fontWeight = FontWeight.Bold, color = Azul)
                        Text("1. Entre com seu e-mail e senha ou use a senha local cadastrada neste aparelho.")
                        Text("2. Na tela inicial, confira o lucro registrado, ganhos, despesas e quilometragem.")
                        Text("3. Toque no botão + para adicionar um ganho ou uma despesa.")
                        Text("4. Informe valor, veículo, plataforma, quilômetros e observações; depois salve.")
                        Text("5. Em Configurações, ajuste metas, segurança, bloqueio automático e relatórios.")
                        Text("SEGURANÇA", fontWeight = FontWeight.Bold, color = Azul)
                        Text("Cadastre uma senha local em Configurações > Segurança e acesso. Mantenha seus dados de acesso protegidos.")
                    } else {
                        Text("CONTROLE FINANCEIRO PARA MOTORISTAS", fontWeight = FontWeight.Bold, color = Azul)
                        Text("O DriverPro reúne em um só lugar os registros financeiros da atividade de motorista.")
                        Text("RECURSOS PRINCIPAIS", fontWeight = FontWeight.Bold, color = Azul)
                        Text("• Registro de ganhos por plataforma ou origem.")
                        Text("• Controle de combustível, manutenção e outras despesas.")
                        Text("• Acompanhamento de carro, moto ou bicicleta.")
                        Text("• Registro de quilometragem e cálculo de lucro por quilômetro.")
                        Text("• Metas diárias e mensais.")
                        Text("• Relatório financeiro em PDF com resumo e lançamentos.")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { materialSelecionado = "" }) { Text("Fechar") }
            }
        )
    }

    if (dialogoSenhaLocal) {
        AlertDialog(
            onDismissRequest = { dialogoSenhaLocal = false },
            title = { Text("Senha local do aparelho") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Crie uma senha com pelo menos 6 caracteres. Ela será armazenada neste aparelho.")
                    OutlinedTextField(value = senhaLocalConfiguracao, onValueChange = { senhaLocalConfiguracao = it }, label = { Text("Nova senha local") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(value = confirmarSenhaLocal, onValueChange = { confirmarSenhaLocal = it }, label = { Text("Confirme a senha local") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (senhaLocalConfiguracao.length < 6) {
                        erroAcesso = "A senha local deve ter pelo menos 6 caracteres."
                    } else if (senhaLocalConfiguracao != confirmarSenhaLocal) {
                        erroAcesso = "As senhas não conferem."
                    } else {
                        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(senhaLocalConfiguracao.toCharArray(), salt, 120000, 256)).encoded
                        prefs.edit().putString("senha_local_salt", android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)).putString("senha_local_hash", android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP)).apply()
                        senhaLocalConfiguracao = ""
                        confirmarSenhaLocal = ""
                        erroAcesso = ""
                        dialogoSenhaLocal = false
                        android.widget.Toast.makeText(contexto, "Senha local cadastrada neste aparelho.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }) { Text("Salvar senha") }
            },
            dismissButton = { TextButton(onClick = { dialogoSenhaLocal = false }) { Text("Cancelar") } }
        )
    }

    if (dialogoCodigosRecuperacao) {
        AlertDialog(
            onDismissRequest = { dialogoCodigosRecuperacao = false; codigosRecuperacaoExibidos = emptyList() },
            title = { Text("Seus códigos de recuperação") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Guarde estes códigos em local seguro. Eles aparecem somente agora. Cada código pode ser usado uma única vez.")
                    codigosRecuperacaoExibidos.forEach { codigo ->
                        Text(codigo, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Ao gerar novos códigos, os anteriores deixam de funcionar.", color = Vermelho, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val texto = codigosRecuperacaoExibidos.joinToString("\n")
                    val clipboard = contexto.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Códigos DriverPro", texto))
                    android.widget.Toast.makeText(contexto, "Códigos copiados.", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Copiar códigos") }
            },
            dismissButton = {
                TextButton(onClick = { dialogoCodigosRecuperacao = false; codigosRecuperacaoExibidos = emptyList() }) { Text("Fechar") }
            }
        )
    }

    // TELA DE BLOQUEIO EM TELA CHEIA
    if (bloqueado) {
        Dialog(
            onDismissRequest = { },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Azul) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(painter = painterResource(id = R.mipmap.ic_launcher), contentDescription = "Ícone do DriverPro", modifier = Modifier.size(84.dp))
                    Spacer(Modifier.height(22.dp))
                    Text("DriverPro", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("APLICATIVO BLOQUEADO", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(28.dp))
                    Text(firebaseAuth.currentUser?.email ?: usuarioAcesso.ifBlank { "Usuário conectado" }, color = Color.White)
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = senhaDesbloqueio,
                        onValueChange = { senhaDesbloqueio = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (tipoSenhaBloqueio == "local") "Digite sua senha local" else "Digite sua senha do e-mail") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = Color.White,
                            unfocusedLabelColor = Color.White.copy(alpha = .8f),
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = .7f)
                        )
                    )
                    if (erroAcesso.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(erroAcesso, color = Color(0xFFFFB4AB))
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = {
                            if (senhaDesbloqueio.isBlank()) {
                                erroAcesso = "Digite sua senha para desbloquear."
                            } else if (tipoSenhaBloqueio == "local") {
                                if (validarSenhaLocal(senhaDesbloqueio) || validarCodigoRecuperacao(senhaDesbloqueio)) {
                                    bloqueado = false; senhaDesbloqueio = ""; erroAcesso = ""
                                } else erroAcesso = "Senha ou código inválido. Tente novamente."
                            } else {
                                val email = firebaseAuth.currentUser?.email
                                if (email.isNullOrBlank()) erroAcesso = "Não foi possível localizar o e-mail da conta."
                                else {
                                    carregandoAuth = true
                                    firebaseAuth.signInWithEmailAndPassword(email, senhaDesbloqueio).addOnCompleteListener { tarefa ->
                                        carregandoAuth = false
                                        if (tarefa.isSuccessful) {
                                            bloqueado = false; senhaDesbloqueio = ""; erroAcesso = ""
                                        } else erroAcesso = "Senha incorreta. Tente novamente."
                                    }
                                }
                            }
                        },
                        enabled = !carregandoAuth && senhaDesbloqueio.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Azul)
                    ) {
                        if (carregandoAuth) CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        else Text("DESBLOQUEAR", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        firebaseAuth.signOut()
                        autenticado = false
                        bloqueado = false
                        exigirLoginAposSair = true
                        senhaDesbloqueio = ""
                        emailDigitado = ""
                        senhaDigitada = ""
                        erroAcesso = ""
                    }) {
                        Text("Sair da conta", color = Color.White)
                    }
                }
            }
        }
    }

    if ((exigirSenhaAbertura || exigirLoginAposSair) && !autenticado) {
        usarAcessoAntigo = tipoSenhaAbertura == "local"
        Dialog(
            onDismissRequest = { },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Azul) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Color.White, modifier = Modifier.size(68.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("DriverPro", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("SEU CONTROLE FINANCEIRO", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(30.dp))
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(if (usarAcessoAntigo) "Acesso local" else if (cadastroFirebase) "Criar conta" else "Bem-vindo de volta", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (usarAcessoAntigo) {
                                Text("Entre com a senha local cadastrada neste aparelho. Não precisa de internet.")
                                OutlinedTextField(value = senhaDigitada, onValueChange = { senhaDigitada = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Senha local") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
                                TextButton(onClick = { usarAcessoAntigo = false; senhaDigitada = ""; erroAcesso = "" }) { Text("Entrar com e-mail e senha") }
                            } else {
                                Text(if (cadastroFirebase) "Use um e-mail válido para criar sua conta." else "Acesse sua conta com e-mail e senha.")
                                OutlinedTextField(value = emailDigitado, onValueChange = { emailDigitado = it.trim() }, modifier = Modifier.fillMaxWidth(), label = { Text("E-mail") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                                OutlinedTextField(value = senhaDigitada, onValueChange = { senhaDigitada = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Senha") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
                                TextButton(onClick = { cadastroFirebase = !cadastroFirebase; erroAcesso = "" }) {
                                    Text(if (cadastroFirebase) "Já tenho uma conta. Entrar" else "Criar nova conta")
                                }
                                if (!cadastroFirebase) {
                                    TextButton(onClick = { emailRecuperacao = emailDigitado; dialogoRecuperacao = true; erroAcesso = "" }, modifier = Modifier.align(Alignment.Start)) {
                                        Text("Esqueci minha senha")
                                    }
                                }
                                if (prefs.contains("senha_local_hash")) {
                                    TextButton(onClick = { usarAcessoAntigo = true; senhaDigitada = ""; erroAcesso = "" }, modifier = Modifier.align(Alignment.Start)) {
                                        Text("Entrar com senha local deste aparelho")
                                    }
                                } else {
                                    TextButton(onClick = { abrirConfiguracoes = true; erroAcesso = "" }, modifier = Modifier.align(Alignment.Start)) {
                                        Text("Configurar senha local")
                                    }
                                }
                            }
                            if (carregandoAuth) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            if (erroAcesso.isNotBlank()) Text(erroAcesso, color = Vermelho)
                            Button(
                                enabled = !carregandoAuth,
                                onClick = {
                                    if (usarAcessoAntigo) {
                                        val saltString = prefs.getString("senha_local_salt", null)
                                        val hashString = prefs.getString("senha_local_hash", null)
                                        val salt = saltString?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
                                        val esperado = hashString?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) }
                                        val calculado = if (salt != null && senhaDigitada.isNotBlank()) SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(senhaDigitada.toCharArray(), salt, 120000, 256)).encoded else byteArrayOf()
                                        if (esperado != null && MessageDigest.isEqual(esperado, calculado)) {
                                            autenticado = true; exigirLoginAposSair = false; bloqueado = false; senhaDigitada = ""; erroAcesso = ""
                                        } else erroAcesso = "Senha local incorreta."
                                    } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailDigitado).matches()) {
                                        erroAcesso = "Informe um endereço de e-mail válido."
                                    } else if (senhaDigitada.length < 6) {
                                        erroAcesso = "A senha deve ter pelo menos 6 caracteres."
                                    } else {
                                        carregandoAuth = true; erroAcesso = ""
                                        val operacao = if (cadastroFirebase) firebaseAuth.createUserWithEmailAndPassword(emailDigitado, senhaDigitada) else firebaseAuth.signInWithEmailAndPassword(emailDigitado, senhaDigitada)
                                        operacao.addOnCompleteListener { tarefa ->
                                            carregandoAuth = false
                                            if (tarefa.isSuccessful) { autenticado = true; exigirLoginAposSair = false; bloqueado = false; senhaDigitada = ""; erroAcesso = "" }
                                            else erroAcesso = when (tarefa.exception) {
                                                is com.google.firebase.auth.FirebaseAuthUserCollisionException -> "Este e-mail já possui uma conta. Faça login."
                                                is com.google.firebase.auth.FirebaseAuthInvalidUserException -> "Conta não encontrada. Confira o e-mail ou crie uma conta."
                                                is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> "E-mail ou senha inválidos."
                                                else -> tarefa.exception?.localizedMessage ?: "Não foi possível autenticar. Verifique sua conexão."
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(if (usarAcessoAntigo) "ENTRAR" else if (cadastroFirebase) "CRIAR CONTA" else "ENTRAR") }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Seus dados financeiros em um só lugar.", color = Color.White.copy(alpha = .8f))
                }
            }
        }
    }

    if (dialogoRecuperacao) {
        AlertDialog(
            onDismissRequest = { if (!carregandoAuth) dialogoRecuperacao = false },
            title = { Text("Recuperar senha") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Digite o e-mail cadastrado no DriverPro. Enviaremos um link para redefinir sua senha.")
                    OutlinedTextField(
                        value = emailRecuperacao,
                        onValueChange = { emailRecuperacao = it.trim() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Seu e-mail") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    if (erroAcesso.isNotBlank()) Text(erroAcesso, color = Vermelho)
                    if (carregandoAuth) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = !carregandoAuth, onClick = {
                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(emailRecuperacao).matches()) {
                        erroAcesso = "Digite um endereço de e-mail válido."
                    } else {
                        carregandoAuth = true
                        erroAcesso = ""
                        firebaseAuth.setLanguageCode("pt-BR")
                        firebaseAuth.sendPasswordResetEmail(emailRecuperacao)
                            .addOnCompleteListener { tarefa ->
                                carregandoAuth = false
                                erroAcesso = if (tarefa.isSuccessful) {
                                    "Solicitação enviada. Verifique a caixa de entrada e a pasta de spam."
                                } else {
                                    when (tarefa.exception) {
                                        is com.google.firebase.auth.FirebaseAuthInvalidUserException -> "Não encontramos uma conta com esse e-mail."
                                        is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> "O endereço de e-mail é inválido."
                                        else -> tarefa.exception?.localizedMessage ?: "Falha ao enviar. Verifique a internet e as configurações de e-mail do Firebase."
                                    }
                                }
                            }
                    }
                }) { Text("Enviar link") }
            },
            dismissButton = {
                TextButton(enabled = !carregandoAuth, onClick = { dialogoRecuperacao = false; erroAcesso = "" }) { Text("Fechar") }
            }
        )
    }

    // TELA DE LANÇAMENTO
    if (dialogo) {
        Dialog(
            onDismissRequest = {
                dialogo = false
                itemSelecionado = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Fundo
            ) {
                Column(Modifier.fillMaxSize()) {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                dialogo = false
                                itemSelecionado = null
                            }
                        ) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Azul
                            )
                        }

                        Column {
                            Text(
                                if (itemSelecionado == null)
                                    "Novo lançamento"
                                else "Editar lançamento",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                color = Azul
                            )

                            Text(
                                "Gerencie seus ganhos e despesas",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                    }

                    HorizontalDivider(color = Color.LightGray)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(17.dp)
                    ) {

                        // TIPO
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Tipo de lançamento",
                                    fontWeight = FontWeight.Bold,
                                    color = Azul
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Ganho",
                                        "Combustível",
                                        "Manutenção",
                                        "Outra despesa"
                                    ).forEach { opcao ->
                                        FilterChip(
                                            selected = tipo == opcao,
                                            onClick = {
                                                tipo = opcao
                                            },
                                            label = { Text(opcao) },
                                            leadingIcon = {
                                                if (tipo == opcao) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // VALOR
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Valor do lançamento",
                                    fontWeight = FontWeight.Bold,
                                    color = Azul
                                )

                                OutlinedTextField(
                                    value = valor,
                                    onValueChange = { valor = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Valor em R$") },
                                    placeholder = { Text("0,00") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.AttachMoney,
                                            contentDescription = null
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }

                        // VEÍCULO
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Veículo utilizado",
                                    fontWeight = FontWeight.Bold,
                                    color = Azul
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Carro", "Moto", "Bike").forEach { opcao ->
                                        FilterChip(
                                            selected = veiculo == opcao,
                                            onClick = { veiculo = opcao },
                                            label = { Text(opcao) },
                                            leadingIcon = {
                                                if (veiculo == opcao) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // PLATAFORMA
                        if (tipo == "Ganho") {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Plataforma ou origem",
                                        fontWeight = FontWeight.Bold,
                                        color = Azul
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            "Uber",
                                            "99",
                                            "InDrive",
                                            "Particular",
                                            "Outra"
                                        ).forEach { opcao ->
                                            FilterChip(
                                                selected = plataforma == opcao,
                                                onClick = {
                                                    plataforma = opcao
                                                },
                                                label = { Text(opcao) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // CAMPO DE TEXTO PARA OUTROS
                        if (
                            (tipo == "Ganho" && plataforma == "Outra") ||
                            tipo == "Outra despesa"
                        ) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        if (tipo == "Ganho")
                                            "Informe a plataforma ou origem"
                                        else
                                            "Descreva a despesa",
                                        fontWeight = FontWeight.Bold,
                                        color = Azul
                                    )

                                    OutlinedTextField(
                                        value = descricaoOutro,
                                        onValueChange = {
                                            descricaoOutro = it
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Digite aqui") },
                                        placeholder = {
                                            Text(
                                                if (tipo == "Ganho")
                                                    "Ex.: Entrega particular"
                                                else
                                                    "Ex.: Estacionamento"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.EditNote,
                                                contentDescription = null
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        isError = descricaoOutro.isBlank()
                                    )

                                    if (descricaoOutro.isBlank()) {
                                        Text(
                                            "A descrição é obrigatória.",
                                            color = Vermelho,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        // INFORMAÇÕES ADICIONAIS
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "Informações adicionais",
                                    fontWeight = FontWeight.Bold,
                                    color = Azul
                                )

                                OutlinedTextField(
                                    value = km,
                                    onValueChange = { km = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Quilômetros percorridos") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Speed,
                                            contentDescription = null
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp)
                                )

                                OutlinedTextField(
                                    value = observacao,
                                    onValueChange = { observacao = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Observações") },
                                    placeholder = {
                                        Text("Adicione detalhes, se necessário")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Notes,
                                            contentDescription = null
                                        )
                                    },
                                    minLines = 2,
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }

                    // BOTÃO SALVAR
                    Surface(
                        shadowElevation = 8.dp,
                        color = Color.White
                    ) {
                        Button(
                            onClick = { salvarLancamento() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 18.dp,
                                    vertical = 14.dp
                                )
                                .height(54.dp),
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Verde
                            )
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                if (itemSelecionado == null)
                                    "SALVAR LANÇAMENTO"
                                else "SALVAR ALTERAÇÕES",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // CONFIRMAÇÃO DE EXCLUSÃO
    if (confirmarExclusao) {
        AlertDialog(
            onDismissRequest = {
                confirmarExclusao = false
            },

            title = {
                Text("Excluir lançamento?")
            },

            text = {
                Text("Esta ação removerá o registro selecionado.")
            },

            confirmButton = {
                TextButton(
                    onClick = {
                        itemSelecionado?.let { item ->
                            lancamentos.removeAll {
                                it.id == item.id
                            }
                            salvarDados()
                        }

                        itemSelecionado = null
                        confirmarExclusao = false
                    }
                ) {
                    Text("Excluir", color = Vermelho)
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        confirmarExclusao = false
                        itemSelecionado = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // EDIÇÃO DA META
    if (editarMeta) {
        AlertDialog(
            onDismissRequest = {
                editarMeta = false
            },

            title = {
                Text("Editar meta diária")
            },

            text = {
                OutlinedTextField(
                    value = meta,
                    onValueChange = { meta = it },
                    label = { Text("Meta em R$") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    )
                )
            },

            confirmButton = {
                TextButton(
                    onClick = {
                        val novaMeta =
                            meta.replace(",", ".").toFloatOrNull()

                        if (novaMeta != null && novaMeta > 0) {
                            prefs.edit()
                                .putFloat("meta", novaMeta)
                                .apply()

                            editarMeta = false
                        }
                    }
                ) {
                    Text("Salvar")
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        editarMeta = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun Resumo(
    titulo: String,
    valor: String,
    cor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(17.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(15.dp)
        ) {
            Text(
                titulo,
                color = Color.Gray,
                style = MaterialTheme.typography.labelMedium
            )

            Spacer(Modifier.height(5.dp))

            Text(
                valor,
                color = cor,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
