package tj.techcom.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

private val TechcomRed = Color(0xFFC8102E)
private val PageBackground = Color(0xFFFAF8FA)
private val TileBackground = Color(0xFFE9E4E9)
private val MutedText = Color(0xFF777277)

private enum class AppPage(val title: String, val subtitle: String) {
    HOME("КП-Techcom", "Коммерческие предложения"),
    NEW_QUOTATION("Новое КП", "Создание коммерческого предложения"),
    HISTORY("История КП", "Ранее созданные предложения"),
    CATALOG("Каталог", "Оборудование и цены Techcom"),
    SETTINGS("Настройки", "Валюта и параметры документа")
}

fun main() = application {
    var page by remember { mutableStateOf(AppPage.HOME) }
    var editingQuotationJson by remember { mutableStateOf<String?>(null) }

    Window(
        onCloseRequest = ::exitApplication,
        title = if (page == AppPage.HOME) "КП-Techcom Desktop" else "${page.title} | КП-Techcom"
    ) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = TechcomRed,
                onPrimary = Color.White,
                background = PageBackground,
                surface = Color.White,
                onSurface = Color(0xFF333033)
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = PageBackground
            ) {
                when (page) {
                    AppPage.HOME -> HomeScreen(onNavigate = {
                        if (it == AppPage.NEW_QUOTATION) editingQuotationJson = null
                        page = it
                    })
                    AppPage.NEW_QUOTATION -> NewQuotationScreen(
                        onBack = { page = AppPage.HOME },
                        initialQuotationJson = editingQuotationJson
                    )
                    AppPage.HISTORY -> QuotationHistoryScreen(
                        onBack = { page = AppPage.HOME },
                        onOpen = {
                            editingQuotationJson = it
                            page = AppPage.NEW_QUOTATION
                        }
                    )
                    AppPage.CATALOG -> CatalogScreen(onBack = { page = AppPage.HOME })
                    AppPage.SETTINGS -> SectionScreen(page = page, onBack = { page = AppPage.HOME })
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onNavigate: (AppPage) -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp)
    ) {
        val compact = maxWidth < 680.dp
        Column(
            modifier = Modifier.fillMaxWidth().then(
                if (maxWidth > 980.dp) Modifier.width(920.dp) else Modifier
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "КП-Techcom",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color(0xFF555055),
                    fontWeight = FontWeight.Normal
                )
                Text(
                    "Коммерческие предложения",
                    style = MaterialTheme.typography.titleMedium,
                    color = MutedText
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = TechcomRed),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(
                        horizontal = 28.dp,
                        vertical = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Добро пожаловать!",
                        color = Color.White,
                        fontSize = if (compact) 25.sp else 30.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Здесь продавец сможет быстро собрать оборудование и подготовить PDF для клиента.",
                        color = Color.White,
                        fontSize = 16.sp,
                        lineHeight = 23.sp
                    )
                }
            }

            Text(
                "Рабочие разделы",
                style = MaterialTheme.typography.titleLarge,
                color = MutedText,
                fontWeight = FontWeight.Medium
            )

            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HomeTile("Новое КП", "Создать коммерческое предложение", Icons.Default.Add) {
                        onNavigate(AppPage.NEW_QUOTATION)
                    }
                    HomeTile("История КП", "Ранее созданные предложения", Icons.Default.History) {
                        onNavigate(AppPage.HISTORY)
                    }
                    HomeTile("Каталог", "Оборудование и цены Techcom", Icons.Default.Inventory2) {
                        onNavigate(AppPage.CATALOG)
                    }
                    HomeTile("Настройки", "Валюта и параметры документа", Icons.Default.Settings) {
                        onNavigate(AppPage.SETTINGS)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        HomeTile("Новое КП", "Создать коммерческое предложение", Icons.Default.Add) {
                            onNavigate(AppPage.NEW_QUOTATION)
                        }
                        HomeTile("Каталог", "Оборудование и цены Techcom", Icons.Default.Inventory2) {
                            onNavigate(AppPage.CATALOG)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        HomeTile("История КП", "Ранее созданные предложения", Icons.Default.History) {
                            onNavigate(AppPage.HISTORY)
                        }
                        HomeTile("Настройки", "Валюта и параметры документа", Icons.Default.Settings) {
                            onNavigate(AppPage.SETTINGS)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTile(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().height(174.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TileBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TechcomRed,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                title,
                color = Color(0xFF686268),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                description,
                color = MutedText,
                fontSize = 14.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun SectionScreen(page: AppPage, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.clickable(onClick = onBack)
        ) {
            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "На главную",
                tint = TechcomRed,
                modifier = Modifier.size(26.dp)
            )
            Text(
                "На главную",
                color = TechcomRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            page.title,
            style = MaterialTheme.typography.headlineLarge,
            color = Color(0xFF555055)
        )
        Text(
            page.subtitle,
            style = MaterialTheme.typography.titleMedium,
            color = MutedText
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = TileBackground)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Раздел открыт",
                    color = Color(0xFF555055),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Навигация работает. Функциональность этого раздела подключим следующим этапом, используя данные и правила существующего Android-приложения.",
                    color = MutedText,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}
