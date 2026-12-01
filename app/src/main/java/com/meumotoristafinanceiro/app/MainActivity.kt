
package com.meumotoristafinanceiro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private val Azul = Color(0xFF1456A0)
private val Verde = Color(0xFF16834A)
private val moeda = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

data class Lancamento(
    val tipo: String,
    val veiculo: String,
    val plataforma: String,
    val valor: Double,
    val km: Double,
    val observacao: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(primary = Azul)
            ) {
                AplicativoFinanceiro()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AplicativoFinanceiro() {
    val contexto = LocalContext.current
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
                        item.optString("tipo"),
                        item.optString("veiculo"),
                        item.optString("plataforma"),
                        item.optDouble("valor"),
                        item.optDouble("km"),
                        item.optString("observacao")
                    )
                )
            }
        }
    }

    var dialogo by remember { mutableStateOf(false) }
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
    var editarMeta by remember { mutableStateOf(false) }

    fun salvar() {
        val dados = JSONArray()
        lancamentos.forEach {
            dados.put(
                JSONObject()
                    .put("tipo", it.tipo)
                    .put("veiculo", it.veiculo)
                    .put("plataforma", it.plataforma)
                    .put("valor", it.valor)
                    .put("km", it.km)
                    .put("observacao", it.observacao)
            )
        }
        prefs.edit().putString("dados", dados.toString()).apply()
    }

    val ganhos = lancamentos
        .filter { it.tipo == "Ganho" }
        .sumOf { it.valor }

    val despesas = lancamentos
        .filter { it.tipo != "Ganho" }
        .sumOf { it.valor }

    val quilometros = lancamentos.sumOf { it.km }
    val lucro = ganhos - despesas
    val metaValor = meta.replace(",", ".").toDoubleOrNull() ?: 300.0

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Meu Motorista", fontWeight = FontWeight.Bold)
                        Text("Financeiro 1.0")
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
                onClick = {
                    tipo = "Ganho"
                    valor = ""
                    km = ""
                    observacao = ""
                    dialogo = true
                },
                containerColor = Verde
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar")
            }
        }
    ) { espaco ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(espaco)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Azul
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("LUCRO REGISTRADO", color = Color.White)
                        Text(
                            moeda.format(lucro),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Ganhos menos despesas",
                            color = Color.White
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Resumo("Ganhos", moeda.format(ganhos), Verde, Modifier.weight(1f))
                    Resumo("Despesas", moeda.format(despesas), Color.Red, Modifier.weight(1f))
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Resumo("Quilômetros", "%.1f km".format(quilometros), Azul, Modifier.weight(1f))
                    Resumo(
                        "Lucro por KM",
                        if (quilometros > 0) moeda.format(lucro / quilometros) else "—",
                        Azul,
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                Card {
                    Column(Modifier.padding(14.dp)) {
                        Text("Meta financeira diária", fontWeight = FontWeight.Bold)
                        Text("Meta: ${moeda.format(metaValor)}")
                        LinearProgressIndicator(
                            progress = {
                                (ganhos / metaValor.coerceAtLeast(1.0))
                                    .coerceIn(0.0, 1.0).toFloat()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = { editarMeta = true }) {
                            Text("Alterar meta")
                        }
                    }
                }
            }

            item {
                Text(
                    "Últimos lançamentos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (lancamentos.isEmpty()) {
                item {
                    Text("Toque no botão + para registrar seu primeiro lançamento.")
                }
            } else {
                items(lancamentos.reversed()) { item ->
                    Card {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${item.tipo} • ${item.veiculo}", fontWeight = FontWeight.Bold)
                                Text(
                                    "${item.plataforma} ${item.observacao} ${item.km} km",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                moeda.format(
                                    if (item.tipo == "Ganho") item.valor else -item.valor
                                ),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (dialogo) {
        AlertDialog(
            onDismissRequest = { dialogo = false },
            title = { Text("Novo lançamento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tipo de lançamento")
                    listOf("Ganho", "Combustível", "Manutenção", "Outra despesa").forEach {
                        FilterChip(
                            selected = tipo == it,
                            onClick = { tipo = it },
                            label = { Text(it) }
                        )
                    }

                    Text("Veículo")
                    Row {
                        listOf("Carro", "Moto").forEach {
                            FilterChip(
                                selected = veiculo == it,
                                onClick = { veiculo = it },
                                label = { Text(it) }
                            )
                        }
                    }

                    if (tipo == "Ganho") {
                        Text("Plataforma")
                        listOf("Uber", "99", "InDrive", "Particular", "Outra").forEach {
                            FilterChip(
                                selected = plataforma == it,
                                onClick = { plataforma = it },
                                label = { Text(it) }
                            )
                        }
                    }

                    OutlinedTextField(
                        valor,
                        { valor = it },
                        label = { Text("Valor em R$") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    OutlinedTextField(
                        km,
                        { km = it },
                        label = { Text("Quilômetros rodados") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    OutlinedTextField(
                        observacao,
                        { observacao = it },
                        label = { Text("Observação") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val numero = valor.replace(",", ".").toDoubleOrNull()
                    if (numero != null && numero > 0) {
                        lancamentos.add(
                            Lancamento(
                                tipo,
                                veiculo,
                                if (tipo == "Ganho") plataforma else "",
                                numero,
                                km.replace(",", ".").toDoubleOrNull() ?: 0.0,
                                observacao
                            )
                        )
                        salvar()
                        dialogo = false
                    }
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogo = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (editarMeta) {
        AlertDialog(
            onDismissRequest = { editarMeta = false },
            title = { Text("Meta diária") },
            text = {
                OutlinedTextField(
                    meta,
                    { meta = it },
                    label = { Text("Valor da meta em R$") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putFloat(
                        "meta",
                        meta.replace(",", ".").toFloatOrNull() ?: 300f
                    ).apply()
                    editarMeta = false
                }) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editarMeta = false }) {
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
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(titulo, color = Color.Gray)
            Text(valor, color = cor, fontWeight = FontWeight.Bold)
        }
    }
}
