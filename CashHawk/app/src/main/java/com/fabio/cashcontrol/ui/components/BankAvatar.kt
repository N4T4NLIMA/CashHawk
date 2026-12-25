package com.fabio.cashcontrol.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.fabio.cashcontrol.domain.BANKS
import com.fabio.cashcontrol.domain.Bank
import com.fabio.cashcontrol.domain.bankOf

/** Ícone oficial do app do banco, se ele estiver instalado. */
private fun installedIcon(context: Context, bank: Bank): ImageBitmap? = bank.packages.firstNotNullOfOrNull { pkg ->
    runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap() }.getOrNull()
}

/** Ícone do banco; sem o app instalado, um círculo com a cor e as iniciais. */
@Composable
fun BankAvatar(bankKey: String?, size: Dp = 40.dp) {
    val context = LocalContext.current
    val bank = bankOf(bankKey)
    val icon = remember(bank.key) { installedIcon(context, bank) }
    if (icon != null) {
        Image(icon, bank.name, Modifier.size(size).clip(CircleShape))
    } else {
        val color = Color(bank.color)
        Box(Modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(bank.initials, color = inkFor(color), fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.34f).sp)
        }
    }
}

/** Escolha do banco. Os que têm app instalado aparecem primeiro. */
@Composable
fun BankPicker(selected: String, onSelect: (Bank) -> Unit) {
    val context = LocalContext.current
    val banks = remember { BANKS.sortedBy { if (installedIcon(context, it) != null) 0 else 1 } }
    var open by remember { mutableStateOf(false) }

    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            BankAvatar(selected, 24.dp)
            Spacer(Modifier.width(8.dp))
            Text("Banco: ${bankOf(selected).name}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            banks.forEach { bank ->
                DropdownMenuItem(
                    text = { Text(bank.name) },
                    leadingIcon = { BankAvatar(bank.key, 28.dp) },
                    onClick = { onSelect(bank); open = false }
                )
            }
        }
    }
}
