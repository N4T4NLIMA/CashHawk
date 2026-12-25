package com.fabio.cashcontrol.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fabio.cashcontrol.domain.Category

/* Ícones e cores que o usuário pode escolher para as categorias. */

val CATEGORY_ICONS: Map<String, ImageVector> = mapOf(
    "Category" to Icons.Default.Category,
    "Restaurant" to Icons.Default.Restaurant,
    "LunchDining" to Icons.Default.LunchDining,
    "Fastfood" to Icons.Default.Fastfood,
    "LocalCafe" to Icons.Default.LocalCafe,
    "LocalBar" to Icons.Default.LocalBar,
    "ShoppingCart" to Icons.Default.ShoppingCart,
    "ShoppingBag" to Icons.Default.ShoppingBag,
    "Storefront" to Icons.Default.Storefront,
    "SportsEsports" to Icons.Default.SportsEsports,
    "Movie" to Icons.Default.Movie,
    "SportsSoccer" to Icons.Default.SportsSoccer,
    "FitnessCenter" to Icons.Default.FitnessCenter,
    "DirectionsBus" to Icons.Default.DirectionsBus,
    "DirectionsCar" to Icons.Default.DirectionsCar,
    "TwoWheeler" to Icons.Default.TwoWheeler,
    "LocalGasStation" to Icons.Default.LocalGasStation,
    "Flight" to Icons.Default.Flight,
    "Home" to Icons.Default.Home,
    "Build" to Icons.Default.Build,
    "Bolt" to Icons.Default.Bolt,
    "WaterDrop" to Icons.Default.WaterDrop,
    "Wifi" to Icons.Default.Wifi,
    "Smartphone" to Icons.Default.Smartphone,
    "Receipt" to Icons.Default.Receipt,
    "Description" to Icons.Default.Description,
    "MedicalServices" to Icons.Default.MedicalServices,
    "LocalPharmacy" to Icons.Default.LocalPharmacy,
    "Face" to Icons.Default.Face,
    "ContentCut" to Icons.Default.ContentCut,
    "SelfImprovement" to Icons.Default.SelfImprovement,
    "Checkroom" to Icons.Default.Checkroom,
    "School" to Icons.Default.School,
    "Pets" to Icons.Default.Pets,
    "CardGiftcard" to Icons.Default.CardGiftcard,
    "Favorite" to Icons.Default.Favorite,
    "Group" to Icons.Default.Group,
    "Work" to Icons.Default.Work,
    "Payments" to Icons.Default.Payments,
    "AccountBalance" to Icons.Default.AccountBalance,
    "Savings" to Icons.Default.Savings,
    "Percent" to Icons.Default.Percent,
    "Undo" to Icons.AutoMirrored.Filled.Undo
)

val CATEGORY_COLORS: List<Long> = listOf(
    0xFF6B4DFF, 0xFFC34CFF, 0xFFA58AD6, 0xFF7986CB, 0xFF352784, 0xFF4CC3FF,
    0xFF64B5F6, 0xFF4DB6AC, 0xFF14CC9E, 0xFF81C784, 0xFF99FFBB, 0xFFFFF033,
    0xFFFFE57F, 0xFFF29F30, 0xFFE67B45, 0xFFFF4060, 0xFFF27AA2, 0xFFFFCCD5,
    0xFFAE9A91, 0xFF9E9E9E
)

fun iconFor(key: String?): ImageVector = CATEGORY_ICONS[key] ?: Icons.Default.Category

@Composable
fun CategoryBadge(category: Category?, size: Dp = 40.dp) {
    IconCircle(iconFor(category?.icon), Color(category?.color ?: 0xFF9E9E9E), size)
}
