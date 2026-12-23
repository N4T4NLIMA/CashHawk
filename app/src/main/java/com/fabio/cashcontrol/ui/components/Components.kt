package com.fabio.cashcontrol.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import com.fabio.cashcontrol.domain.TxType
import com.fabio.cashcontrol.ui.theme.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.fabio.cashcontrol.domain.formatMoney
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Peças reutilizadas pelas telas. */

private val ptBr = Locale("pt", "BR")
private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", ptBr)

fun LocalDate.label(): String = format(dayFormat)
fun YearMonth.label(): String = format(monthFormat).replaceFirstChar { it.uppercase() }

/** Mostra o valor ou esconde, conforme a preferência de privacidade. */
fun money(cents: Long, hidden: Boolean) = if (hidden) "R$ ••••" else formatMoney(cents)

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
                .padding(vertical = 8.dp),
            content = content
        )
    }
}

/** Linha padrão: título e detalhe à esquerda, valor à direita. */
@Composable
fun ItemRow(
    title: String,
    detail: String = "",
    value: String = "",
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(value, color = valueColor, fontFamily = NumberFont, fontWeight = FontWeight.Bold)
    }
}

/** Etiqueta em formato de pílula (categoria, conta ou cartão). */
@Composable
fun Tag(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (color.luminance() > 0.35f) Color(0xFF111114) else Color.White,
        maxLines = 1,
        modifier = Modifier.background(color, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/** Cartão de lançamento: etiquetas, descrição e o valor com um ícone redondo. */
@Composable
fun TransactionCard(
    title: String,
    date: String,
    tags: List<Pair<String, Color>>,
    value: String,
    type: TxType,
    onClick: () -> Unit
) {
    val (icon, color) = when (type) {
        TxType.INCOME -> Icons.Default.ArrowDownward to IncomeColor
        TxType.REPAYMENT -> Icons.Default.ArrowDownward to IncomeColor
        TxType.EXPENSE -> Icons.Default.ArrowUpward to MaterialTheme.colorScheme.onSurface
        else -> Icons.Default.SwapHoriz to Purple
    }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { (text, tagColor) -> Tag(text, tagColor) }
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(date, style = MaterialTheme.typography.bodySmall, color = Gray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon, null,
                tint = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(32.dp).background(color, CircleShape).padding(7.dp)
            )
            Text(
                value,
                color = if (type == TxType.INCOME) IncomeColor else MaterialTheme.colorScheme.onSurface,
                fontFamily = NumberFont,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = NumberFont),
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
fun EmptyText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

/** Seletor de mês em formato de pílula com borda. */
@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(2.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Mês anterior")
        }
        Text(
            month.label(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        IconButton(onClick = { onChange(month.plusMonths(1)) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo mês")
        }
    }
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Picker(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == selected }?.second ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false })
            }
        }
    }
}

@Composable
fun DateInput(date: LocalDate, onChange: (LocalDate) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            DatePickerDialog(
                context,
                { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day)) },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).show()
        }
    ) { Text("Data: ${date.label()}") }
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
