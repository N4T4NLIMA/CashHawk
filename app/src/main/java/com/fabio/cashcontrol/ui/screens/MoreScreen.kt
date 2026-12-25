package com.fabio.cashcontrol.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabio.cashcontrol.domain.*
import com.fabio.cashcontrol.ui.*
import com.fabio.cashcontrol.ui.components.*
import java.time.LocalDate

/** Atalhos para as áreas do app e os ajustes: notificações, limite e backup. */
@Composable
fun MoreScreen(state: UiState, viewModel: AppViewModel, nav: Nav) {
    val context = LocalContext.current
    var limit by remember(state.prefs.limitCents) {
        mutableStateOf(state.prefs.limitCents?.let(::editMoney) ?: "")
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
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Panel {
            Shortcut("Categorias", Icons.Default.Category, 0xFFF29F30) { nav.push(Screen.Categories) }
            Shortcut("Contas", Icons.Default.AccountBalance, 0xFF14CC9E) { nav.push(Screen.Accounts) }
            Shortcut("Quem me deve", Icons.Default.Group, 0xFFF27AA2) { nav.push(Screen.People) }
            Shortcut("Contas fixas", Icons.Default.Repeat, 0xFF4CC3FF) { nav.push(Screen.Recurring) }
            Shortcut("Despesas", Icons.Default.ArrowUpward, 0xFFFF4060) { nav.push(Screen.Flow(TxType.EXPENSE)) }
            Shortcut("Receitas", Icons.Default.ArrowDownward, 0xFF81C784) { nav.push(Screen.Flow(TxType.INCOME)) }
        }

        Panel("Notificações dos bancos") {
            ListRow(
                if (allowed) "Leitura ativada" else "Ativar leitura",
                "Lido só no aparelho. Nada é enviado para fora.",
                onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            )

            state.prefs.seenApps.sorted().forEach { pkg ->
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pkg, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = pkg in state.prefs.enabledApps, onCheckedChange = { viewModel.setAppEnabled(pkg, it) })
                }
            }
        }

        Panel("Limite mensal de gastos") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                TextInput("Valor (R$), vazio para desligar", limit, { limit = it }, number = true)
                TextButton(
                    enabled = limit.isBlank() || parseMoney(limit) != null,
                    onClick = { viewModel.setLimit(parseMoney(limit)) }
                ) { Text("Salvar limite") }
            }
        }

        Panel("Backup") {
            ListRow(
                "Salvar backup", "O arquivo não tem senha: guarde em local seguro.",
                onClick = { exporter.launch("cashhawk-${LocalDate.now()}.json") }
            )
            ListRow("Restaurar backup", "Substitui os dados atuais.", onClick = { importer.launch(arrayOf("*/*")) })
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
}

@Composable
private fun Shortcut(label: String, icon: ImageVector, color: Long, onClick: () -> Unit) {
    ListRow(label, onClick = onClick, leading = { IconCircle(icon, Color(color), 36.dp) })
}
