package tj.techcom.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import tj.techcom.shared.model.CatalogProduct
import tj.techcom.shared.model.QuotationDraft
import tj.techcom.shared.model.QuotationLine
import tj.techcom.shared.pricing.PricingCalculator
import java.util.UUID
import java.io.File

private val QuoteRed = Color(0xFFC8102E)
private val QuoteMuted = Color(0xFF777277)


private fun quantityInput(value: Int): String = value.toString()

@Composable
fun NewQuotationScreen(
    onBack: () -> Unit,
    initialQuotationJson: String? = null
) {
    var products by remember { mutableStateOf<List<CatalogProduct>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var clientOrganization by remember { mutableStateOf("") }
    var clientContact by remember { mutableStateOf("") }
    var clientPhone by remember { mutableStateOf("") }
    var clientAddress by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var priceType by remember { mutableStateOf("Монтажник") }
    var exchangeRate by remember { mutableStateOf("") }
    var taxIncluded by remember { mutableStateOf(false) }
    var showHeader by remember { mutableStateOf(true) }
    var quoteId by remember { mutableStateOf("") }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualModel by remember { mutableStateOf("") }
    var manualUnit by remember { mutableStateOf("шт.") }
    var manualPrice by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pdfBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf<QuotationLine>() }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { CatalogRepository.load() }
        products = result.products
        loadError = result.error
        val saved = initialQuotationJson ?: QuotationStorage.readDraft()
        if (!saved.isNullOrBlank()) {
            runCatching {
                val draft = QuotationStorage.draftFromJson(saved, products)
                quoteId = draft.quoteId
                clientOrganization = draft.clientOrganization
                clientContact = draft.clientContact
                clientPhone = draft.clientPhone
                clientAddress = draft.clientAddress
                currency = draft.currency
                priceType = draft.priceType
                exchangeRate = draft.exchangeRate
                taxIncluded = draft.taxIncluded
                showHeader = draft.showHeader
                lines.clear()
                lines.addAll(draft.lines)
            }.onFailure {
                statusMessage = "Черновик не удалось восстановить: ${it.message}"
            }
        }
        loading = false
    }

    val currentDraft = QuotationDraft(
        quoteId = quoteId,
        clientOrganization = clientOrganization,
        clientContact = clientContact,
        clientPhone = clientPhone,
        clientAddress = clientAddress,
        currency = currency,
        priceType = priceType,
        exchangeRate = exchangeRate,
        taxIncluded = taxIncluded,
        showHeader = showHeader,
        lines = lines.toList()
    )

    LaunchedEffect(currentDraft, loading) {
        if (!loading) withContext(Dispatchers.IO) { QuotationStorage.saveDraft(currentDraft) }
    }

    fun addProduct(product: CatalogProduct) {
        val index = lines.indexOfFirst { it.id == product.id }
        if (index >= 0) {
            lines[index] = lines[index].copy(quantity = lines[index].quantity + 1)
        } else {
            lines.add(
                QuotationLine(
                    id = product.id,
                    model = product.model,
                    unit = product.unit.ifBlank { "шт." },
                    description = product.description,
                    imagePath = product.imagePath,
                    quantity = 1,
                    priceUsd = PricingCalculator.priceFor(product, priceType)
                )
            )
        }
        search = ""
        statusMessage = null
    }

    fun changePriceType(type: String) {
        priceType = type
        lines.indices.forEach { index ->
            val line = lines[index]
            val product = products.firstOrNull { it.id == line.id }
            if (product != null) lines[index] = line.copy(priceUsd = PricingCalculator.priceFor(product, type))
        }
    }

    val matches = if (search.isBlank()) emptyList() else products.filter {
        it.model.contains(search.trim(), ignoreCase = true) ||
            it.searchName.contains(search.trim(), ignoreCase = true)
    }.take(12)

    val total = PricingCalculator.quotationTotalDisplay(lines.toList(), currency, exchangeRate)
    val currencyLabel = if (currency == "TJS") "TJS" else "USD"
    val rateValid = currency == "USD" || PricingCalculator.isValidPositiveRate(exchangeRate)

    suspend fun buildPdf(): File {
        require(lines.isNotEmpty()) { "Добавьте хотя бы одну позицию." }
        require(rateValid) { "Укажите корректный курс валюты." }
        val savedJson = withContext(Dispatchers.IO) { QuotationStorage.saveQuotation(currentDraft) }
        val savedDraft = QuotationStorage.draftFromJson(savedJson, products)
        quoteId = savedDraft.quoteId
        return withContext(Dispatchers.IO) { QuotationPdf.create(savedDraft, products) }
    }

    fun performPdfAction(action: (File) -> Unit, successMessage: String) {
        if (pdfBusy) return
        pdfBusy = true
        statusMessage = "Подготавливаем PDF…"
        scope.launch {
            try {
                val file = buildPdf()
                action(file)
                statusMessage = successMessage + " " + file.name
            } catch (error: Exception) {
                statusMessage = error.message?.let { "Ошибка: $it" } ?: "Не удалось подготовить документ."
            } finally {
                pdfBusy = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onBack) { Text("← На главную", color = QuoteRed) }
                Column {
                    Text("Новое коммерческое предложение", style = MaterialTheme.typography.headlineSmall)
                    Text("Подбор оборудования, цены и итоговая сумма", color = QuoteMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            TextButton(onClick = { showSettingsDialog = true }) {
                Text("Данные клиента и параметры КП", color = QuoteRed)
            }
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Card(
                modifier = Modifier.weight(0.9f).fillMaxSize(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Добавить оборудование", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Поиск по модели или searchName") }
                    )
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = QuoteRed, strokeWidth = 2.dp)
                            Text("Загрузка каталога…", color = QuoteMuted)
                        }
                    } else if (loadError != null) {
                        Text("Не удалось загрузить каталог: $loadError", color = QuoteRed)
                    } else {
                        Text("В каталоге: ${products.size} товаров", color = QuoteMuted, style = MaterialTheme.typography.labelSmall)
                    }

                    if (search.isBlank()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Начните вводить модель. Найденное оборудование появится здесь.", color = QuoteMuted)
                        }
                    } else if (matches.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Совпадений не найдено", color = QuoteMuted)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(matches, key = { it.id }) { product ->
                                Card(
                                    onClick = { addProduct(product) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFAF8FA))
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(product.model, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                listOf(product.category, product.subcategory).filter { it.isNotBlank() }.joinToString(" • "),
                                                color = QuoteMuted,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                PricingCalculator.displayPrice(
                                                    PricingCalculator.priceFor(product, priceType), currency, exchangeRate
                                                ) + " " + currencyLabel,
                                                color = QuoteRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text("+", color = QuoteRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    TextButton(onClick = { showManualDialog = true }) {
                        Text("+ Добавить произвольную позицию")
                    }
                }
            }

            Card(
                modifier = Modifier.weight(1.45f).fillMaxSize(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Позиции в КП (${lines.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOf(clientOrganization, clientContact).filter { it.isNotBlank() }.joinToString(" • ")
                                    .ifBlank { "Клиент не указан" },
                                color = QuoteMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text("Итого: $total $currencyLabel", style = MaterialTheme.typography.titleLarge, color = QuoteRed, fontWeight = FontWeight.Bold)
                    }
                    if (lines.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Добавьте оборудование из каталога слева.", color = QuoteMuted)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(lines.toList(), key = { it.id }) { line ->
                                val lineIndex = lines.indexOfFirst { it.id == line.id }
                                Row(
                                    Modifier.fillMaxWidth().background(Color(0xFFFAF8FA), RoundedCornerShape(10.dp)).padding(9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                        TextButton(
                                            onClick = {
                                                if (lineIndex > 0) {
                                                    val item = lines.removeAt(lineIndex)
                                                    lines.add(lineIndex - 1, item)
                                                }
                                            },
                                            enabled = lineIndex > 0
                                        ) { Text("↑", fontWeight = FontWeight.Bold) }
                                        TextButton(
                                            onClick = {
                                                if (lineIndex >= 0 && lineIndex < lines.lastIndex) {
                                                    val item = lines.removeAt(lineIndex)
                                                    lines.add(lineIndex + 1, item)
                                                }
                                            },
                                            enabled = lineIndex >= 0 && lineIndex < lines.lastIndex
                                        ) { Text("↓", fontWeight = FontWeight.Bold) }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(line.model, fontWeight = FontWeight.SemiBold)
                                        if (line.description.isNotBlank()) {
                                            Text(line.description, color = QuoteMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                        }
                                        Text("Ед.: ${line.unit}", color = QuoteMuted, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Кол-во", color = QuoteMuted, style = MaterialTheme.typography.labelSmall)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = {
                                                val i = lines.indexOfFirst { it.id == line.id }
                                                if (i >= 0 && lines[i].quantity > 1) lines[i] = lines[i].copy(quantity = (lines[i].quantity - 1).coerceAtLeast(0))
                                            }) { Text("−") }
                                            OutlinedTextField(
                                                value = quantityInput(line.quantity),
                                                onValueChange = { value ->
                                                    if (value.matches(Regex("^\\d{0,9}$"))) {
                                                        val i = lines.indexOfFirst { it.id == line.id }
                                                        val parsed = value.toIntOrNull()
                                                        if (i >= 0 && parsed != null) {
                                                            lines[i] = lines[i].copy(quantity = parsed.coerceAtLeast(0))
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.width(84.dp),
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                label = { Text("Кол-во") }
                                            )
                                            TextButton(onClick = {
                                                val i = lines.indexOfFirst { it.id == line.id }
                                                if (i >= 0) lines[i] = lines[i].copy(quantity = lines[i].quantity + 1)
                                            }) { Text("+") }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("Цена за ед.", color = QuoteMuted, style = MaterialTheme.typography.labelSmall)
                                        OutlinedTextField(
                                            value = if (line.priceUsd.isBlank()) "" else PricingCalculator.displayPrice(line.priceUsd, currency, exchangeRate),
                                            onValueChange = { value ->
                                                if (value.matches(Regex("^\\d{0,12}([.,]\\d{0,4})?$"))) {
                                                    val i = lines.indexOfFirst { it.id == line.id }
                                                    if (i >= 0) lines[i] = lines[i].copy(
                                                        priceUsd = if (value.isBlank()) "" else PricingCalculator.enteredPriceToUsd(value, currency, exchangeRate)
                                                    )
                                                }
                                            },
                                            modifier = Modifier.width(130.dp),
                                            singleLine = true,
                                            label = { Text(currencyLabel) }
                                        )
                                        val lineTotal = PricingCalculator.quotationTotalDisplay(listOf(line), currency, exchangeRate)
                                        Text("Сумма: $lineTotal $currencyLabel", color = QuoteRed, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = { lines.removeAll { it.id == line.id } }) {
                                            Text("Удалить", color = QuoteRed)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    statusMessage?.let {
                        Text(it, color = QuoteMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pdfBusy) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = QuoteRed, strokeWidth = 2.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                if (lines.isEmpty()) statusMessage = "Добавьте хотя бы одну позицию."
                                else if (!rateValid) statusMessage = "Укажите корректный курс валюты."
                                else scope.launch {
                                    try {
                                        val saved = withContext(Dispatchers.IO) { QuotationStorage.saveQuotation(currentDraft) }
                                        quoteId = QuotationStorage.draftFromJson(saved, products).quoteId
                                        statusMessage = "КП сохранено в истории."
                                    } catch (error: Exception) {
                                        statusMessage = "Не удалось сохранить КП: ${error.message}"
                                    }
                                }
                            },
                            enabled = !loading && !pdfBusy
                        ) { Text("Сохранить") }
                        Button(
                            onClick = { performPdfAction(QuotationPdf::preview, "PDF создан:") },
                            enabled = !loading && !pdfBusy
                        ) { Text("PDF") }
                        Button(
                            onClick = { performPdfAction(QuotationPdf::print, "Отправлено на печать:") },
                            enabled = !loading && !pdfBusy
                        ) { Text("Печать") }
                        TextButton(
                            onClick = { performPdfAction(QuotationPdf::reveal, "Папка открыта:") },
                            enabled = !loading && !pdfBusy
                        ) { Text("Папка PDF") }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Данные клиента и параметры КП") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    OutlinedTextField(clientOrganization, { clientOrganization = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Организация") }, singleLine = true)
                    OutlinedTextField(clientContact, { clientContact = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Контактное лицо") }, singleLine = true)
                    OutlinedTextField(clientPhone, { clientPhone = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Телефон") }, singleLine = true)
                    OutlinedTextField(clientAddress, { clientAddress = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Адрес") }, singleLine = true)
                    Text("Тип цены", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Дилер", "Монтажник", "Розничный").forEach { type ->
                            FilterChip(selected = priceType == type, onClick = { changePriceType(type) }, label = { Text(type) })
                        }
                    }
                    Text("Валюта КП", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = currency == "USD", onClick = { currency = "USD" }, label = { Text("USD") })
                        FilterChip(selected = currency == "TJS", onClick = { currency = "TJS" }, label = { Text("TJS") })
                    }
                    if (currency == "TJS") {
                        OutlinedTextField(
                            value = exchangeRate,
                            onValueChange = { if (it.matches(Regex("^\\d{0,9}([.,]\\d{0,6})?$"))) exchangeRate = it.replace(',', '.') },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Курс: 1 USD = ? TJS") },
                            singleLine = true
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Checkbox(checked = showHeader, onCheckedChange = { showHeader = it })
                        Text("Шапка TECHCOM в документе", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Checkbox(checked = taxIncluded, onCheckedChange = { taxIncluded = it })
                        Text("Цены с учётом налогов", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Готово") }
            }
        )
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Произвольная позиция") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(manualModel, { manualModel = it }, label = { Text("Название модели") }, singleLine = true)
                    OutlinedTextField(manualUnit, { manualUnit = it }, label = { Text("Единица измерения") }, singleLine = true)
                    OutlinedTextField(manualPrice, { value ->
                        if (value.matches(Regex("^\\d{0,12}([.,]\\d{0,4})?$"))) manualPrice = value
                    }, label = { Text("Цена $currencyLabel") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = manualModel.isNotBlank() && (manualPrice.isBlank() || rateValid),
                    onClick = {
                        lines.add(
                            QuotationLine(
                                id = "manual-${UUID.randomUUID()}",
                                model = manualModel.trim(),
                                unit = manualUnit.trim().ifBlank { "шт." },
                                quantity = 1,
                                priceUsd = if (manualPrice.isBlank()) "" else PricingCalculator.enteredPriceToUsd(manualPrice, currency, exchangeRate)
                            )
                        )
                        manualModel = ""
                        manualUnit = "шт."
                        manualPrice = ""
                        showManualDialog = false
                    }
                ) { Text("Добавить") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("Отмена") } }
        )
    }
}
