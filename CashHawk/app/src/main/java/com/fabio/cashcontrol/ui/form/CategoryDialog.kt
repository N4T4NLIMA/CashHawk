package com.fabio.cashcontrol.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.Category
import com.fabio.cashcontrol.ui.components.*

/** Criar ou editar categoria/subcategoria: nome, ícone e cor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryDialog(category: Category, onSave: (Category) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.icon) }
    var color by remember { mutableStateOf(category.color) }

    FormDialog(
        title = if (category.parentId == null) "Categoria" else "Subcategoria",
        canSave = name.isNotBlank(),
        onSave = { onSave(category.copy(name = name.trim(), icon = icon, color = color)) },
        onDelete = onDelete,
        onDismiss = onDismiss
    ) {
        TextInput("Nome", name, { name = it })
        Text("Cor", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORY_COLORS.forEach { option ->
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Color(option))
                        .border(
                            3.dp,
                            if (color == option) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            CircleShape
                        )
                        .clickable { color = option }
                )
            }
        }
        Text("Ícone", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORY_ICONS.forEach { (key, image) ->
                Box(Modifier.clip(CircleShape).clickable { icon = key }) {
                    IconCircle(image, if (icon == key) Color(color) else MaterialTheme.colorScheme.background, 40.dp)
                }
            }
        }
    }
}
