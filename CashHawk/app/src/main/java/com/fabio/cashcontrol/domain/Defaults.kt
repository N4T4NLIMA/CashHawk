package com.fabio.cashcontrol.domain

/* Categorias criadas no primeiro uso. Tudo pode ser editado depois, dentro do app. */

private data class Seed(val name: String, val icon: String, val color: Long, val children: List<Pair<String, String>>)

private fun seed(name: String, icon: String, color: Long, vararg children: Pair<String, String>) =
    Seed(name, icon, color, children.toList())

private val expenses = listOf(
    seed("Alimentação", "Restaurant", 0xFFAE9A91, "Almoço" to "LunchDining", "Família" to "Restaurant",
        "Fim de Semana" to "Fastfood", "Lanche" to "LocalCafe", "Mercado" to "ShoppingCart",
        "Trabalho" to "LocalCafe", "Outros" to "Category"),
    seed("Comidas e Bebidas", "LocalBar", 0xFF14CC9E),
    seed("Compras", "ShoppingBag", 0xFF6B4DFF),
    seed("Entretenimento", "SportsEsports", 0xFFF29F30),
    seed("Guloseimas", "Storefront", 0xFFA8F2E0),
    seed("Transporte", "DirectionsBus", 0xFFFFF799, "Aplicativo" to "DirectionsCar", "Público" to "DirectionsBus"),
    seed("Carro", "DirectionsCar", 0xFF64B5F6, "Combustível" to "LocalGasStation", "Manutenção" to "Build"),
    seed("Moto", "TwoWheeler", 0xFF8DB1E0, "Combustível" to "LocalGasStation", "Manutenção" to "Build"),
    seed("Moradia", "Home", 0xFFA58AD6, "Aluguel" to "Home", "Contas" to "Receipt", "Manutenção" to "Build"),
    seed("Contas e taxas", "Receipt", 0xFFFF4060),
    seed("Cuidados Pessoais", "Face", 0xFF5C93D1, "Corte de Cabelo" to "ContentCut"),
    seed("Presentes", "CardGiftcard", 0xFFFFCCD5),
    seed("Saúde", "MedicalServices", 0xFFD5CCFF, "Farmácia" to "LocalPharmacy", "Consultas" to "MedicalServices"),
    seed("Investimentos", "Savings", 0xFF352784),
    seed("Esportes", "SportsSoccer", 0xFFC34CFF),
    seed("Lazer", "SportsSoccer", 0xFF7986CB),
    seed("Animal de estimação", "Pets", 0xFFFFDC99),
    seed("Educação", "School", 0xFF4CC3FF),
    seed("Roupas", "Checkroom", 0xFF99FFBB),
    seed("Autodesenvolvimento", "SelfImprovement", 0xFFFFF033),
    seed("Viagem", "Flight", 0xFFB3E6FF),
    seed("Família", "Group", 0xFFA58AD6),
    seed("Estornos", "Undo", 0xFF4FC3F7),
    seed("Outros", "Category", 0xFF9E9E9E)
)

private val incomes = listOf(
    seed("Benefícios", "Restaurant", 0xFFA1887F),
    seed("Comissão", "Percent", 0xFFC27DD1),
    seed("Fixa mensal", "Description", 0xFF64B5F6),
    seed("Pagamentos", "Payments", 0xFF4DB6AC, "Salário" to "Work", "Décimo Terceiro" to "Payments"),
    seed("Pessoas", "Group", 0xFF65C3BA),
    seed("Rendimentos", "AccountBalance", 0xFF81C784),
    seed("Serviços", "Build", 0xFFFFE57F),
    seed("Vendas", "Storefront", 0xFF7986CB),
    seed("Outros", "Category", 0xFF9E9E9E)
)

fun defaultCategories(): List<Category> {
    fun build(type: TxType, seeds: List<Seed>) = seeds.flatMap { s ->
        val id = "seed-${type.name}-${s.name}"
        listOf(Category(id, s.name, type, null, s.icon, s.color)) +
            s.children.map { (name, icon) -> Category("$id-$name", name, type, id, icon, s.color) }
    }
    return build(TxType.EXPENSE, expenses) + build(TxType.INCOME, incomes)
}
