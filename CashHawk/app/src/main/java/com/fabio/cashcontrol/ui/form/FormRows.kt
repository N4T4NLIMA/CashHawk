package com.fabio.cashcontrol.ui.form

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/* Linhas do formulário: ícone à esquerda, conteúdo e uma divisória. */

@Composable
fun FormRow(
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    Column {
        Row(
            Modifier.fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (leading != null) leading()
                else if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}

/** Campo de texto sem borda, para dentro de uma linha. */
@Composable
fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    singleLine: Boolean = true
) {
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        modifier = modifier
    )
}

/** Título pequeno em cima do valor escolhido. */
@Composable
fun RowScope.LabeledValue(label: String, value: String) {
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

/** Linha que abre um menu de opções. */
@Composable
fun <T> SelectRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    optionIcon: (@Composable (T) -> Unit)? = null
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FormRow(icon = icon, leading = leading, onClick = { open = true }) {
            LabeledValue(label, options.firstOrNull { it.first == selected }?.second ?: "Escolher")
            Icon(Icons.Default.KeyboardArrowDown, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    leadingIcon = optionIcon?.let { draw -> { draw(value) } },
                    onClick = { onSelect(value); open = false }
                )
            }
        }
    }
}

@Composable
fun SwitchRow(icon: ImageVector, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FormRow(icon = icon, onClick = { onChange(!checked) }) {
        Text(text, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
