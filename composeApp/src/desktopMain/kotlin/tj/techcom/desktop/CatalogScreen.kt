package tj.techcom.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import tj.techcom.shared.model.CatalogProduct
import java.io.File

private val CatalogRed = Color(0xFFC8102E)
private val CatalogMuted = Color(0xFF777277)

@Composable
fun CatalogScreen(onBack: () -> Unit) {
    var products by remember { mutableStateOf<List<CatalogProduct>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Все") }
    var selectedSubcategory by remember { mutableStateOf("Все") }
    var selectedProduct by remember { mutableStateOf<CatalogProduct?>(null) }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { CatalogRepository.load() }
        products = result.products
        error = result.error
        loading = false
    }

    val categories = listOf("Все") + products.map { it.category }.distinct().sorted()
    val subcategories = listOf("Все") + products
        .filter { selectedCategory == "Все" || it.category == selectedCategory }
        .map { it.subcategory }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    val filtered = products.filter { product ->
        val query = search.trim()
        val matchesSearch = query.isBlank() ||
            product.model.contains(query, ignoreCase = true) ||
            product.searchName.contains(query, ignoreCase = true)
        val matchesCategory = selectedCategory == "Все" || product.category == selectedCategory
        val matchesSubcategory = selectedSubcategory == "Все" || product.subcategory == selectedSubcategory
        matchesSearch && matchesCategory && matchesSubcategory
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = CatalogRed)
                Spacer(Modifier.width(6.dp))
                Text("На главную", color = CatalogRed)
            }
            Text("Каталог оборудования", style = MaterialTheme.typography.headlineSmall)
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Поиск по модели или поисковому названию") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )

        if (products.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = category
                            selectedSubcategory = "Все"
                        },
                        label = { Text(category) }
                    )
                }
            }
            if (subcategories.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    subcategories.forEach { subcategory ->
                        FilterChip(
                            selected = selectedSubcategory == subcategory,
                            onClick = { selectedSubcategory = subcategory },
                            label = { Text(subcategory) }
                        )
                    }
                }
            }
            Text(
                "Найдено: ${filtered.size} из ${products.size}",
                color = CatalogMuted,
                style = MaterialTheme.typography.labelLarge
            )
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CatalogRed)
                    Text("Загружаем каталог и фотографии…", modifier = Modifier.padding(top = 12.dp))
                }
            }
            error != null -> Text("Ошибка загрузки каталога: $error", color = CatalogRed)
            filtered.isEmpty() -> Text("Ничего не найдено. Попробуй изменить запрос.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { product ->
                    CatalogProductCard(product) { selectedProduct = product }
                }
            }
        }
    }

    selectedProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { selectedProduct = null },
            title = { Text(product.model) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    product.imagePath?.let { path ->
                        CatalogProductImage(path, Modifier.fillMaxWidth().height(190.dp))
                    }
                    Text(product.description.ifBlank { "Описание отсутствует" })
                    Text("Категория: ${product.category} / ${product.subcategory}")
                    Text("Единица измерения: ${product.unit}")
                    Text("Дилер: ${formatCatalogPrice(product.dealerPriceUsd)}")
                    Text("Монтажник: ${formatCatalogPrice(product.installerPriceUsd)}")
                    Text("Розничная: ${formatCatalogPrice(product.retailPriceUsd)}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedProduct = null }) { Text("Закрыть") }
            }
        )
    }
}

@Composable
private fun CatalogProductCard(product: CatalogProduct, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val imagePath = product.imagePath
            if (imagePath != null) {
                CatalogProductImage(imagePath, Modifier.size(104.dp))
            } else {
                Box(
                    Modifier.size(104.dp).background(Color(0xFFF0EDF0), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("Нет фото", color = CatalogMuted, fontSize = 12.sp) }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(product.model, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOf(product.category, product.subcategory).filter { it.isNotBlank() }.joinToString(" • "),
                    color = CatalogMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Монтажник: ${formatCatalogPrice(product.installerPriceUsd)}", color = CatalogRed)
            }
        }
    }
}

@Composable
private fun CatalogProductImage(path: String, modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        runCatching {
            SkiaImage.makeFromEncoded(File(path).readBytes()).toComposeImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = modifier)
    } else {
        Box(
            modifier.background(Color(0xFFF0EDF0), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) { Text("Нет фото", color = CatalogMuted, fontSize = 12.sp) }
    }
}

private fun formatCatalogPrice(value: String?): String =
    value?.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString()?.let { "$$it" } ?: "не указана"
