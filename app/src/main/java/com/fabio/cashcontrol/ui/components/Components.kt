package com.fabio.cashcontrol.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.formatMoney
import com.fabio.cashcontrol.ui.theme.NumberFont
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Peças reutilizadas pelas telas. */

val ptBr = Locale("pt", "BR")
private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val shortFormat = DateTimeFormatter.ofPattern("dd/MMM", ptBr)
private val headerFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy '•' EEEE", ptBr)
private val weekFormat = DateTimeFormatter.ofPattern("dd '•' EEE", ptBr)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", ptBr)

fun LocalDate.label(): String = format(dayFormat)
fun LocalDate.shortLabel(): String = format(shortFormat)
fun LocalDate.headerLabel(): String = format(headerFormat)
fun LocalDate.weekLabel(): String = format(weekFormat)
fun LocalTime.label(): String = "%02d:%02d".format(hour, minute)
fun YearMonth.label(): String = format(monthFormat).replaceFirstChar { it.uppercase() }

/** Mostra o valor ou esconde, conforme a preferência de privacidade. */
fun money(cents: Long, hidden: Boolean) = if (hidden) "R$ ••••" else formatMoney(cents)

/** Preto ou branco, o que aparecer melhor sobre [color]. */
fun inkFor(color: Color) = if (color.luminance() > 0.35f) Color(0xFF111114) else Color.White

@Composable
fun MoneyText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text, modifier, color = color, fontFamily = NumberFont, fontWeight = FontWeight.Bold, maxLines = 1)
}

/** Bloco arredondado, com título opcional e um botão à direita. */
@Composable
fun Panel(
    title: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp)
    ) {
        if (title != null) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                action?.invoke()
            }
        }
        content()
    }
}

/** Linha padrão: algo à esquerda, título e detalhe no meio, algo à direita. */
@Composable
fun ListRow(
    title: String,
    detail: String = "",
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(
                    detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** Ícone dentro de um círculo colorido. */
@Composable
fun IconCircle(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.55f), inkFor(color))
    }
}

/** Etiqueta em formato de pílula (categoria, situação). */
@Composable
fun Tag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = inkFor(color),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.background(color, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
fun EmptyText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

/** Cabeçalho das telas internas: voltar, título, subtítulo e botões. */
@Composable
fun TopBar(title: String, subtitle: String = "", onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}

/** "‹ Dezembro 2026 ›" */
@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior")
        }
        Text(month.label(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        IconButton(onClick = { onChange(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês")
        }
    }
}

/** Separador de data nas listas. */
@Composable
fun DayHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

// ---------- Campos de formulário ----------

@Composable
fun TextInput(label: String, value: String, onChange: (String) -> Unit, number: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Lista suspensa genérica. [options] é uma lista de (valor, texto). */
@Composable
fun <T> Picker(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${options.firstOrNull { it.first == selected }?.second ?: "escolher"}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false })
            }
        }
    }
}

/** Abre o calendário do Android. */
@Composable
fun rememberDatePicker(date: LocalDate, onChange: (LocalDate) -> Unit): () -> Unit {
    val context = LocalContext.current
    return {
        DatePickerDialog(
            context,
            { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day)) },
            date.year, date.monthValue - 1, date.dayOfMonth
        ).show()
    }
}

/** Abre o relógio do Android. */
@Composable
fun rememberTimePicker(time: LocalTime, onChange: (LocalTime) -> Unit): () -> Unit {
    val context = LocalContext.current
    return {
        TimePickerDialog(context, { _, hour, minute -> onChange(LocalTime.of(hour, minute)) }, time.hour, time.minute, true)
            .show()
    }
}

/** Diálogo de cadastro com salvar, cancelar e excluir opcional. */
@Composable
fun FormDialog(
    title: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = { onSave(); onDismiss() }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { onDelete(); onDismiss() }) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}
