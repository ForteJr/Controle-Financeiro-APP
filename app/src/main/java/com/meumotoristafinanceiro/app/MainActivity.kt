package com.meumotoristafinanceiro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Azul,
                    secondary = Verde,
                    background = Fundo
                )
            ) {
                AplicativoFinanceiro()
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class
)
@Composable
fun AplicativoFinanceiro() {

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
    var confirmarExclusao by remember { mutableStateOf(false) }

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

    val despesas = lancamentos
        .filter { it.tipo != "Ganho" }
        .sumOf { it.valor }

    val quilometros = lancamentos.sumOf { it.km }
    val lucro = ganhos - despesas

    val metaValor = meta.replace(",", ".")
        .toDoubleOrNull() ?: 300.0

    Scaffold(
        containerColor = Fundo,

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
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Flag,
                                contentDescription = null,
                                tint = AzulClaro
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                "Meta financeira diária",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text("Meta: ${moeda.format(metaValor)}")

                        LinearProgressIndicator(
                            progress = {
                                (ganhos / metaValor.coerceAtLeast(1.0))
                                    .coerceIn(0.0, 1.0).toFloat()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        TextButton(
                            onClick = { editarMeta = true }
                        ) {
                            Text("Editar meta")
                        }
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
