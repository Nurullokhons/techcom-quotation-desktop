package tj.techcom.desktop

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import java.awt.Color
import java.awt.Desktop
import java.awt.image.BufferedImage
import java.io.File
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.imageio.ImageIO
import tj.techcom.shared.model.QuotationDraft
import tj.techcom.shared.model.QuotationLine

object QuotationPdf {
    private const val PAGE_WIDTH = 595f
    private const val PAGE_HEIGHT = 842f
    private const val MARGIN = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2
    private val grid = Color(65, 65, 65)
    private val lightGray = Color(235, 235, 235)
    private val red = Color(200, 16, 46)

    fun create(draft: QuotationDraft, products: List<tj.techcom.shared.model.CatalogProduct>): File {
        require(draft.lines.isNotEmpty()) { "Добавьте хотя бы одну позицию." }
        require(draft.currency != "TJS" || tj.techcom.shared.pricing.PricingCalculator.isValidPositiveRate(draft.exchangeRate)) {
            "Укажите корректный курс валюты."
        }

        val outputDirectory = File(System.getProperty("user.home"), ".kp-techcom/quotations")
        outputDirectory.mkdirs()
        val file = File(outputDirectory, "KP_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.pdf")

        PDDocument().use { document ->
            val regular = loadFont(document, false)
            val bold = loadFont(document, true)
            val headerImage = QuotationPdf::class.java.getResourceAsStream("/catalog/quotation_header.png")
                ?.use { input -> runCatching { LosslessFactory.createFromImage(document, ImageIO.read(input)) }.getOrNull() }
            // Catalog images take priority; saved line paths keep historical/custom
            // quotation rows printable even when their catalog entry is unavailable.
            // Resolve images from the current catalog first, then fall back to the
            // imagePath persisted in the quotation line. This also covers custom
            // lines restored from older drafts.
            val productById = products.associateBy { it.id }
            val imageCache = mutableMapOf<String, BufferedImage?>()

            val renderer = Renderer(document, regular, bold, headerImage, draft)
            renderer.startPage(first = true)
            draft.lines.forEachIndexed { index, line ->
                val product = productById[line.id]
                val imagePath = product?.imagePath ?: line.imagePath
                val productImage = imagePath?.let { path ->
                    if (!imageCache.containsKey(path)) imageCache[path] = readImage(path)
                    imageCache[path]
                }
                renderer.drawLine(index + 1, line, productImage)
            }
            renderer.drawFooter()
            renderer.finish()
            document.save(file)
        }
        return file
    }

    fun preview(file: File) {
        check(file.isFile) { "PDF-файл не найден." }
        check(Desktop.isDesktopSupported()) { "Открытие файлов не поддерживается этой системой." }
        Desktop.getDesktop().open(file)
    }

    fun print(file: File) {
        check(file.isFile) { "PDF-файл не найден." }
        check(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.PRINT)) {
            "Печать через Windows недоступна. Откройте PDF и распечатайте его вручную."
        }
        Desktop.getDesktop().print(file)
    }

    fun reveal(file: File) {
        check(file.isFile) { "PDF-файл не найден." }
        if (Desktop.isDesktopSupported()) {
            runCatching { Desktop.getDesktop().browseFileDirectory(file) }
                .getOrElse { Desktop.getDesktop().open(file.parentFile) }
        } else error("Не удалось открыть папку с PDF.")
    }

    private fun loadFont(document: PDDocument, bold: Boolean): PDFont {
        val candidates = if (bold) {
            listOf("C:/Windows/Fonts/arialbd.ttf", "C:/Windows/Fonts/segoeuib.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
                "/System/Library/Fonts/Supplemental/Arial Bold.ttf")
        } else {
            listOf("C:/Windows/Fonts/arial.ttf", "C:/Windows/Fonts/segoeui.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "/System/Library/Fonts/Supplemental/Arial.ttf")
        }
        val fontFile = candidates.asSequence().map(::File).firstOrNull { it.isFile }
            ?: error("Не найден системный шрифт с поддержкой кириллицы.")
        return fontFile.inputStream().use { PDType0Font.load(document, it) }
    }

    private fun readImage(path: String): BufferedImage? =
        runCatching { ImageIO.read(File(path)) }.getOrNull()

    private class Renderer(
        private val document: PDDocument,
        private val regular: PDFont,
        private val bold: PDFont,
        private val headerImage: org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject?,
        private val draft: QuotationDraft
    ) {
        private var page: PDPage? = null
        private var stream: PDPageContentStream? = null
        private var y = 0f
        private var pageNumber = 0
        private var totalUsd = BigDecimal.ZERO
        private val columns = floatArrayOf(0f, 25f, 103f, 205f, 344f, 388f, 430f, 494f, CONTENT_WIDTH)

        fun startPage(first: Boolean) {
            finishPage()
            pageNumber++
            page = PDPage(PDRectangle.A4)
            document.addPage(page)
            stream = PDPageContentStream(document, page)
            y = PAGE_HEIGHT - MARGIN

            if (first && draft.showHeader) {
                val image = headerImage
                if (image != null) {
                    val targetWidth = CONTENT_WIDTH
                    val targetHeight = targetWidth * image.height / image.width.toFloat()
                    drawImage(image, MARGIN, y - targetHeight, targetWidth, targetHeight)
                    y -= targetHeight + 10f
                } else {
                    drawText("TECHCOM  |  HIKVISION", MARGIN, y - 10f, bold, 12f, red)
                    drawText("Коммерческие предложения и оборудование", MARGIN, y - 25f, regular, 8f)
                    y -= 40f
                }
            }
            if (first) {
                drawText("Дата: " + SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date()),
                    MARGIN, y - 2f, regular, 8f)
                drawCentered("КОММЕРЧЕСКОЕ ПРЕДЛОЖЕНИЕ", MARGIN, PAGE_WIDTH - MARGIN, y - 17f, bold, 10f)
                y -= 28f
                listOf(
                    "Организация" to draft.clientOrganization,
                    "Контактное лицо" to draft.clientContact,
                    "Телефон" to draft.clientPhone,
                    "Адрес" to draft.clientAddress
                ).filter { it.second.isNotBlank() }.forEach { (label, value) ->
                    drawText("$label: $value", MARGIN + 2f, y - 9f, regular, 8f)
                    y -= 12f
                }
                y -= 6f
            } else {
                drawText("Коммерческое предложение (продолжение)", MARGIN, y - 10f, bold, 9f)
                y -= 22f
            }
            drawTableHeader()
        }

        fun drawLine(number: Int, line: QuotationLine, image: BufferedImage?) {
            val modelLines = wrap(line.model, bold, columns[3] - columns[2] - 8f, 8f)
            val descriptionLines = wrap(line.description, regular, columns[4] - columns[3] - 8f, 7f)
            val rowHeight = maxOf(58f, 14f + maxOf(modelLines.size, descriptionLines.size) * 9f)
            if (y - rowHeight < 100f) {
                startPage(first = false)
            }
            val top = y
            val bottom = y - rowHeight
            rectangle(MARGIN, bottom, CONTENT_WIDTH, rowHeight, fill = null)
            for (column in 1 until columns.size - 1) lineVertical(MARGIN + columns[column], bottom, top)
            drawCentered(number.toString(), MARGIN + columns[0], MARGIN + columns[1], bottom + rowHeight / 2f, bold, 8f)

            if (image != null) {
                val maxW = columns[2] - columns[1] - 8f
                val maxH = rowHeight - 8f
                val scale = minOf(maxW / image.width, maxH / image.height)
                val w = image.width * scale
                val h = image.height * scale
                val x = MARGIN + columns[1] + (maxW - w) / 2f + 4f
                val bottomY = bottom + (rowHeight - h) / 2f
                val ximage = LosslessFactory.createFromImage(document, image)
                drawImage(ximage, x, bottomY, w, h)
            }
            modelLines.forEachIndexed { i, text -> drawText(text, MARGIN + columns[2] + 4f, top - 13f - i * 9f, bold, 8f) }
            descriptionLines.forEachIndexed { i, text -> drawText(text, MARGIN + columns[3] + 4f, top - 13f - i * 9f, regular, 7f) }
            drawCentered(line.unit.take(9), MARGIN + columns[4], MARGIN + columns[5], bottom + rowHeight / 2f, regular, 7f)
            drawCentered(formatQuantity(line.quantity), MARGIN + columns[5], MARGIN + columns[6], bottom + rowHeight / 2f, regular, 8f)

            val unitPrice = amount(line.priceUsd)
            val lineTotal = (line.priceUsd.toBigDecimalOrNull() ?: BigDecimal.ZERO)
                .multiply(BigDecimal.valueOf(line.quantity.coerceAtLeast(0.0)))
            totalUsd = totalUsd.add(lineTotal)
            drawCentered("$unitPrice ${currencyShort()}", MARGIN + columns[6], MARGIN + columns[7], bottom + rowHeight / 2f, regular, 7f)
            drawCentered(amount(lineTotal.toPlainString()) + " " + currencyShort(),
                MARGIN + columns[7], MARGIN + columns[8], bottom + rowHeight / 2f, bold, 7f)
            y = bottom
        }

        fun drawFooter() {
            if (y < 150f) startPage(first = false)
            y -= 22f
            drawText("ИТОГО ПО СМЕТЕ: " + amount(totalUsd.toPlainString()) + " " + currencyShort(),
                PAGE_WIDTH - MARGIN - 205f, y, bold, 11f, red)
            y -= 22f
            drawText("* Цены указаны в " + if (draft.currency == "TJS") "сомони" else "долларах США", MARGIN, y, regular, 8f)
            y -= 12f
            drawText(if (draft.taxIncluded) "* Цены указаны с учётом налогов" else "* Цены указаны без учёта налогов", MARGIN, y, regular, 8f)
            y -= 12f
            drawText("* Данное коммерческое предложение действует 14 дней с даты выдачи.", MARGIN, y, regular, 8f)
            y -= 12f
            drawText("* Гарантия на оборудование 12 месяцев.", MARGIN, y, regular, 8f)
            y -= 12f
            drawText("* Расходные материалы считаются по факту.", MARGIN, y, regular, 8f)
            drawText("TECHCOM", PAGE_WIDTH - MARGIN - 45f, 24f, bold, 8f, red)
        }

        private fun drawTableHeader() {
            val top = y
            val height = 22f
            rectangle(MARGIN, top - height, CONTENT_WIDTH, height, fill = Color(235, 235, 235))
            for (column in 1 until columns.size - 1) lineVertical(MARGIN + columns[column], top - height, top)
            val labels = listOf("№", "Фото", "Модель", "Описание", "Ед.", "Кол-во", "Цена", "Сумма")
            labels.forEachIndexed { index, label ->
                drawCentered(label, MARGIN + columns[index], MARGIN + columns[index + 1], top - height / 2f, bold, 7f)
            }
            y -= height
        }

        private fun drawText(text: String, x: Float, y: Float, font: PDFont, size: Float, color: Color = Color.BLACK) {
            val current = stream ?: return
            current.beginText()
            current.setFont(font, size)
            current.setNonStrokingColor(color)
            current.newLineAtOffset(x, y)
            current.showText(safeText(text))
            current.endText()
        }

        private fun drawCentered(text: String, left: Float, right: Float, centerY: Float, font: PDFont, size: Float) {
            val safe = safeText(text)
            val width = runCatching { font.getStringWidth(safe) / 1000f * size }.getOrDefault(0f)
            drawText(safe, left + ((right - left) - width) / 2f, centerY - size / 3f, font, size)
        }

        private fun wrap(text: String, font: PDFont, maxWidth: Float, size: Float): List<String> {
            if (text.isBlank()) return listOf("")
            val result = mutableListOf<String>()
            var current = ""
            text.split(Regex("\\s+")).forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                val width = runCatching { font.getStringWidth(safeText(candidate)) / 1000f * size }.getOrDefault(maxWidth + 1)
                if (width <= maxWidth || current.isEmpty()) current = candidate
                else { result.add(current); current = word }
            }
            if (current.isNotEmpty()) result.add(current)
            return result
        }

        private fun rectangle(x: Float, y: Float, width: Float, height: Float, fill: Color?) {
            val current = stream ?: return
            if (fill != null) {
                current.setNonStrokingColor(fill)
                current.addRect(x, y, width, height)
                current.fill()
            }
            current.setStrokingColor(grid)
            current.setLineWidth(0.55f)
            current.addRect(x, y, width, height)
            current.stroke()
        }

        private fun lineVertical(x: Float, bottom: Float, top: Float) {
            val current = stream ?: return
            current.setStrokingColor(grid)
            current.setLineWidth(0.45f)
            current.moveTo(x, bottom)
            current.lineTo(x, top)
            current.stroke()
        }

        private fun drawImage(image: org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject, x: Float, y: Float, width: Float, height: Float) {
            stream?.drawImage(image, x, y, width, height)
        }

        fun finish() = finishPage()

        private fun finishPage() {
            stream?.close()
            stream = null
        }

        private fun amount(value: String): String =
            tj.techcom.shared.pricing.PricingCalculator.displayPrice(value, draft.currency, draft.exchangeRate)

        private fun currencyShort(): String = if (draft.currency == "TJS") "смн" else "USD"

        private fun formatQuantity(value: Double): String =
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

        private fun safeText(value: String): String =
            value.replace("\\u0000", "").replace("\\r", " ").replace("\\n", " ")
    }
}
