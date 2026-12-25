package com.fabio.cashcontrol.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.Category
import com.fabio.cashcontrol.domain.TxType
import com.fabio.cashcontrol.ui.components.CategoryBadge
import com.fabio.cashcontrol.ui.components.inkFor

/**
 * "Escolha a categoria": lista de pílulas no estilo do Ivy. Ao tocar numa categoria
 * com subcategorias, elas aparecem logo abaixo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySheet(
    categories: List<Category>,
    type: TxType,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onNew: (parentId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val parents = categories.filter { it.type == type && it.parentId == null }
    var openId by remember {
        mutableStateOf(categories.firstOrNull { it.id == selectedId }?.let { it.parentId ?: it.id })
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            "Escolha a categoria",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
        )
        LazyColumn(
            Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(parents, key = { it.id }) { parent ->
                val children = categories.filter { it.parentId == parent.id }
                val open = openId == parent.id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(parent, selected = selectedId == parent.id) {
                        // Sem subcategorias: já escolhe. Com: abre as opções abaixo
                        if (children.isEmpty() || open) onSelect(parent.id) else openId = parent.id
                    }
                    if (open && children.isNotEmpty()) {
                        Column(Modifier.padding(start = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            children.forEach { child -> Pill(child, selectedId == child.id) { onSelect(child.id) } }
                            TextButton(onClick = { onSelect(parent.id) }) { Text("Usar só ${parent.name}") }
                            TextButton(onClick = { onNew(parent.id) }) { Text("+ Nova subcategoria") }
                        }
                    }
                }
            }
            item { TextButton(onClick = { onNew(null) }) { Text("+ Nova categoria") } }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onDismiss) { Text("Fechar") }
            OutlinedButton(onClick = { onSelect(null) }) { Text("Pular") }
        }
    }
}

@Composable
private fun Pill(category: Category, selected: Boolean, onClick: () -> Unit) {
    val color = Color(category.color)
    Row(
        Modifier.clip(CircleShape)
            .background(if (selected) color else Color.Transparent)
            .border(2.dp, if (selected) color else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadge(category, 36.dp)
        Text(
            category.name,
            color = if (selected) inkFor(color) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
