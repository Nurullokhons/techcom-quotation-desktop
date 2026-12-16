package tj.techcom.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HistoryRed = Color(0xFFC8102E)
private val HistoryMuted = Color(0xFF777277)

@Composable
fun QuotationHistoryScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit
) {
    var quotations by remember { mutableStateOf(QuotationStorage.readHistory()) }
    var deleting by remember { mutableStateOf<StoredQuotation?>(null) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onBack) { Text("← На главную", color = HistoryRed) }
            Column {
                Text("История коммерческих предложений", style = MaterialTheme.typography.headlineSmall)
                Text("Сохранённые КП на этом компьютере", color = HistoryMuted, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (quotations.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("История пока пуста", style = MaterialTheme.typography.titleLarge)
                    Text("Создайте коммерческое предложение и нажмите «Сохранить КП». Оно появится в этом разделе.", color = HistoryMuted)
                }
            }
        } else {
            Text("Всего предложений: ${quotations.size}", color = HistoryMuted)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quotations, key = { it.quoteId }) { quote ->
                    val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(quote.updatedAt))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(quote.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                                Text("$date • Позиций: ${quote.itemCount}", color = HistoryMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onOpen(quote.json) }) { Text("Открыть") }
                                TextButton(onClick = { onOpen(QuotationStorage.duplicateQuotation(quote.json)) }) { Text("Копия") }
                                TextButton(onClick = {
                                    scope.launch {
                                        try {
                                            val products = withContext(Dispatchers.IO) { CatalogRepository.load().products }
                                            val draft = QuotationStorage.draftFromJson(quote.json, products)
                                            val file = withContext(Dispatchers.IO) { QuotationPdf.create(draft, products) }
                                            QuotationPdf.preview(file)
                                            actionMessage = "PDF создан: ${file.name}"
                                        } catch (error: Exception) {
                                            actionMessage = "Ошибка PDF: ${error.message}"
                                        }
                                    }
                                }) { Text("PDF") }
                                TextButton(onClick = {
                                    scope.launch {
                                        try {
                                            val products = withContext(Dispatchers.IO) { CatalogRepository.load().products }
                                            val draft = QuotationStorage.draftFromJson(quote.json, products)
                                            val file = withContext(Dispatchers.IO) { QuotationPdf.create(draft, products) }
                                            QuotationPdf.print(file)
                                            actionMessage = "Документ отправлен на печать."
                                        } catch (error: Exception) {
                                            actionMessage = "Ошибка печати: ${error.message}"
                                        }
                                    }
                                }) { Text("Печать") }
                                TextButton(onClick = { deleting = quote }) { Text("Удалить", color = HistoryRed) }
                            }
                        }
                    }
                }
            }
        }
    }

    actionMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { actionMessage = null },
            title = { Text("Коммерческое предложение") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { actionMessage = null }) { Text("OK") } }
        )
    }

    deleting?.let { quote ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Удалить КП?") },
            text = { Text("Предложение «${quote.title}» будет удалено из истории.") },
            confirmButton = {
                TextButton(onClick = {
                    QuotationStorage.deleteQuotation(quote.quoteId)
                    quotations = QuotationStorage.readHistory()
                    deleting = null
                }) { Text("Удалить", color = HistoryRed) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } }
        )
    }
}
