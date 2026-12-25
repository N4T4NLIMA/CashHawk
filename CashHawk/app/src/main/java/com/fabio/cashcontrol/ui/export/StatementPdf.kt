package com.fabio.cashcontrol.ui.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.fabio.cashcontrol.domain.PersonStatement
import com.fabio.cashcontrol.domain.StatementLine
import com.fabio.cashcontrol.domain.formatMoney
import com.fabio.cashcontrol.ui.components.label
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/* Gera o PDF do extrato com as ferramentas do próprio Android (sem biblioteca extra). */

// Folha A4 em pontos
private const val WIDTH = 595
private const val HEIGHT = 842
private const val MARGIN = 28f
private const val ROW = 17f
private const val BOTTOM = HEIGHT - 40f

private const val RED = 0xFFDE4C3F.toInt()
private const val DARK = 0xFF33414E.toInt()
private const val GRAY = 0xFF777777.toInt()
private const val ZEBRA = 0xFFF7F7F7.toInt()
private const val YELLOW = 0xFFFFB300.toInt()
private const val GREEN = 0xFF14CC9E.toInt()

/** Título e largura de cada coluna (somam a largura útil da folha). */
private val COLUMNS = listOf(
    "Descrição" to 135f, "Valor" to 48f, "Lançamento" to 46f, "Vencimento" to 46f, "Efetivação" to 46f,
    "Categoria" to 50f, "Subcategoria" to 50f, "Cartão" to 50f, "Conta" to 46f, "Tags" to 22f
)

private fun cells(line: StatementLine) = listOf(
    line.tx.description, formatMoney(line.cents), line.launched.label(), line.due.label(),
    line.settled?.label() ?: "-", line.category, line.subcategory, line.card, line.account, line.tx.tags
)

private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

private fun Canvas.write(text: String, x: Float, y: Float, size: Float, color: Int = DARK, bold: Boolean = false) {
    paint.textSize = size
    paint.color = color
    paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    drawText(text, x, y, paint)
}

private fun Canvas.box(left: Float, top: Float, right: Float, bottom: Float, color: Int) {
    paint.color = color
    drawRect(left, top, right, bottom, paint)
}

/** Corta o texto que não cabe na coluna. */
private fun fit(text: String, width: Float, size: Float): String {
    paint.textSize = size
    paint.typeface = Typeface.DEFAULT
    if (paint.measureText(text) <= width) return text
    return text.take(paint.breakText(text, true, width - paint.measureText("…"), null)) + "…"
}

/** Cabeçalho da primeira folha: título, totais e nome da pessoa. Retorna onde a tabela começa. */
private fun Canvas.header(data: PersonStatement): Float {
    write("CashHawk", MARGIN, 58f, 18f, DARK, bold = true)
    write("Despesas", MARGIN, 82f, 17f, RED, bold = true)

    val totals = listOf(
        "Valor total" to data.totalCents,
        "Não somadas" to data.ignoredCents,
        "Total com Não somadas" to data.totalCents + data.ignoredCents,
        "Fixas" to data.fixedCents,
        "Parceladas" to data.installmentCents,
        "Variáveis" to data.variableCents,
        "Efetivadas" to data.settledCents,
        "Pendentes" to data.pendingCents
    )
    totals.forEachIndexed { i, (label, cents) ->
        // Três colunas; a última linha começa na coluna do meio, como no modelo
        val cell = if (i >= 6) i + 1 else i
        val x = 280f + (cell % 3) * 98f
        val y = 40f + (cell / 3) * 27f
        write(label, x, y, 7f, GRAY)
        write(formatMoney(cents), x, y + 11f, 9f, DARK, bold = true)
    }
    val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yy HH:mm"))
    write("Gerado em: $now", WIDTH - MARGIN - 100f, 128f, 7f, GRAY)

    box(MARGIN, 140f, WIDTH - MARGIN, 208f, ZEBRA)
    box(MARGIN, 140f, MARGIN + 3f, 208f, RED)
    val x = MARGIN + 14f
    write(data.person.name, x, 156f, 11f, DARK, bold = true)
    write("${data.month.atDay(1).label()} - ${data.month.atEndOfMonth().label()}", x, 170f, 9f, GRAY)
    write("Registros: ${data.lines.size}", x, 183f, 9f, GRAY)
    write(
        "Recebido no período: ${formatMoney(data.receivedCents)}   •   " +
            "Saldo em aberto: ${formatMoney(data.balanceCents)}",
        x, 198f, 9f, DARK, bold = true
    )
    return 224f
}

private fun Canvas.tableHeader(top: Float): Float {
    box(MARGIN, top, WIDTH - MARGIN, top + ROW, RED)
    var x = MARGIN + 4f
    COLUMNS.forEach { (title, width) ->
        write(title, x, top + 11f, 6.5f, 0xFFFFFFFF.toInt(), bold = true)
        x += width
    }
    return top + ROW
}

private fun Canvas.row(line: StatementLine, top: Float, zebra: Boolean) {
    if (zebra) box(MARGIN, top, WIDTH - MARGIN, top + ROW, ZEBRA)
    paint.color = if (line.settled == null) YELLOW else GREEN
    drawCircle(MARGIN + 6f, top + ROW / 2, 2.5f, paint)
    var x = MARGIN + 4f
    cells(line).zip(COLUMNS).forEachIndexed { i, (text, column) ->
        val indent = if (i == 0) 7f else 0f // espaço do ponto colorido
        write(fit(text, column.second - indent - 3f, 6.5f), x + indent, top + 11f, 6.5f)
        x += column.second
    }
}

private fun build(data: PersonStatement): PdfDocument {
    val document = PdfDocument()
    var number = 0
    fun newPage(): PdfDocument.Page {
        number++
        return document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number).create())
    }
    fun finish(page: PdfDocument.Page) {
        page.canvas.write("Página $number", WIDTH - MARGIN - 40f, HEIGHT - 18f, 7f, GRAY)
        document.finishPage(page)
    }

    var page = newPage()
    var y = page.canvas.tableHeader(page.canvas.header(data))
    data.lines.forEachIndexed { i, line ->
        if (y + ROW > BOTTOM) {
            finish(page)
            page = newPage()
            y = page.canvas.tableHeader(MARGIN)
        }
        page.canvas.row(line, y, zebra = i % 2 == 1)
        y += ROW
    }
    if (y + ROW > BOTTOM) {
        finish(page)
        page = newPage()
        y = MARGIN
    }
    page.canvas.write("Total", MARGIN + 4f, y + 13f, 9f, DARK, bold = true)
    page.canvas.write(formatMoney(data.totalCents), MARGIN + 139f, y + 13f, 9f, DARK, bold = true)
    finish(page)
    return document
}

/** Cria o arquivo na pasta de cache e abre o compartilhar (WhatsApp, Drive, imprimir...). */
fun shareStatementPdf(context: Context, data: PersonStatement) {
    val name = data.person.name.replace(Regex("[^\\p{L}\\p{N}]+"), "-")
    val file = File(context.cacheDir, "extrato-$name-${data.month}.pdf")
    val document = build(data)
    try {
        file.outputStream().use { document.writeTo(it) }
    } finally {
        document.close()
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Exportar PDF"))
}
