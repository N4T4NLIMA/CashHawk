package com.fabio.cashcontrol.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.time.LocalDate
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.AppViewModel
import com.fabio.cashcontrol.ui.UiState
import com.fabio.cashcontrol.ui.components.*

/** Cadastros e ajustes: notificações, limite, contas e categorias. */
@Composable
fun MoreScreen(state: UiState, viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var account by remember { mutableStateOf<Account?>(null) }
    var category by remember { mutableStateOf<Category?>(null) }
    var limit by remember(state.prefs.limitCents) {
        mutableStateOf(state.prefs.limitCents?.let { "%d,%02d".format(it / 100, it % 100) } ?: "")
    }

    // Backup: o próprio Android pergunta onde salvar ou qual arquivo abrir
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(viewModel::exportBackup)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreUri = it }

    // Revalida a permissão sempre que o usuário volta das configurações
    var allowed by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Section("Notificações dos bancos") {
            ItemRow(
                if (allowed) "Leitura ativada" else "Ativar leitura",
                "Lido só no aparelho. Nada é enviado para fora."
            ) { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

            state.prefs.seenApps.sorted().forEach { pkg ->
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pkg, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = pkg in state.prefs.enabledApps, onCheckedChange = { viewModel.setAppEnabled(pkg, it) })
                }
            }
        }

        Section("Limite mensal de gastos") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                TextInput("Valor (R$), vazio para desligar", limit, { limit = it }, number = true)
                TextButton(
                    enabled = limit.isBlank() || parseMoney(limit) != null,
                    onClick = { viewModel.setLimit(parseMoney(limit)) }
                ) { Text("Salvar limite") }
            }
        }

        RecurringSection(state, viewModel)

        Section("Contas") {
            state.accounts.forEach { a ->
                ItemRow(a.name, "Saldo inicial", money(a.initialCents, state.prefs.hideValues)) { account = a }
            }
            TextButton(onClick = { account = Account(name = "") }) { Text("Adicionar conta") }
        }

        Section("Categorias") {
            state.categories.filter { it.parentId == null }.forEach { parent ->
                val kind = if (parent.type == TxType.INCOME) "Receita" else "Despesa"
                ItemRow(parent.name, kind) { category = parent }
                state.categories.filter { it.parentId == parent.id }.forEach { child ->
                    ItemRow("    ${child.name}") { category = child }
                }
                TextButton(
                    onClick = { category = Category(name = "", type = parent.type, parentId = parent.id) },
                    modifier = Modifier.padding(start = 16.dp)
                ) { Text("+ subcategoria em ${parent.name}") }
            }
            TextButton(onClick = { category = Category(name = "", type = TxType.EXPENSE) }) { Text("Adicionar categoria") }
        }

        Section("Backup") {
            ItemRow("Salvar backup", "O arquivo não tem senha: guarde em local seguro.") {
                exporter.launch("cashhawk-${LocalDate.now()}.json")
            }
            ItemRow("Restaurar backup", "Substitui os dados atuais.") { importer.launch(arrayOf("*/*")) }
            viewModel.backupMessage?.let { EmptyText(it) }
        }

    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Todos os dados atuais do app serão substituídos pelos do arquivo.") },
            confirmButton = {
                TextButton(onClick = { viewModel.importBackup(uri); restoreUri = null }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancelar") } }
        )
    }

    account?.let { current ->
        val used = state.transactions.any { it.accountId == current.id || it.toAccountId == current.id } ||
            state.recurring.any { it.accountId == current.id }
        val exists = state.accounts.any { it.id == current.id }
        AccountDialog(
            current,
            onSave = viewModel::save,
            onDelete = if (exists && !used) ({ viewModel.delete(current) }) else null,
            onDismiss = { account = null }
        )
    }

    category?.let { current ->
        CategoryDialog(
            current,
            all = state.categories,
            onSave = viewModel::save,
            onDelete = if (state.categories.any { it.id == current.id }) ({ viewModel.delete(current) }) else null,
            onDismiss = { category = null }
        )
    }
}

@Composable
private fun AccountDialog(account: Account, onSave: (Account) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(account.name) }
    var initial by remember { mutableStateOf("%.2f".format(account.initialCents / 100.0).replace('.', ',')) }

    FormDialog("Conta", name.isNotBlank() && parseMoney(initial) != null,
        onSave = { onSave(account.copy(name = name.trim(), initialCents = parseMoney(initial)!!)) },
        onDelete = onDelete, onDismiss = onDismiss
    ) {
        TextInput("Nome (ex.: Inter)", name, { name = it })
        TextInput("Saldo inicial (R$)", initial, { initial = it }, number = true)
    }
}

@Composable
private fun CategoryDialog(
    category: Category,
    all: List<Category>,
    onSave: (Category) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var type by remember { mutableStateOf(category.type) }
    var parent by remember { mutableStateOf(category.parentId) }
    // Tipo e categoria principal só podem ser escolhidos na criação
    val isNew = onDelete == null

    FormDialog("Categoria", name.isNotBlank(),
        onSave = { onSave(category.copy(name = name.trim(), type = type, parentId = parent)) },
        onDelete = onDelete, onDismiss = onDismiss
    ) {
        TextInput("Nome", name, { name = it })
        if (isNew) {
            Picker("Tipo", listOf(TxType.EXPENSE to "Despesa", TxType.INCOME to "Receita"), type) {
                type = it
                parent = null
            }
            val parents = listOf<Pair<String?, String>>(null to "Nenhuma (é principal)") +
                all.filter { it.parentId == null && it.type == type }.map { it.id to it.name }
            Picker("Subcategoria de", parents, parent) { parent = it }
        }
    }
}
