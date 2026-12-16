package tj.techcom.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "КП-Techcom Desktop"
    ) {
        MaterialTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("КП-Techcom Desktop", style = MaterialTheme.typography.headlineLarge)
                    Text("Windows-версия коммерческих предложений Techcom")
                    Text("Основа приложения создана. Следующий этап: каталог оборудования и редактор КП.")
                    Button(onClick = { }) {
                        Text("Создать КП")
                    }
                    Button(onClick = { }) {
                        Text("Каталог оборудования")
                    }
                    Button(onClick = { }) {
                        Text("История КП")
                    }
                    Button(onClick = { }) {
                        Text("Настройки")
                    }
                }
            }
        }
    }
}
