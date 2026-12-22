package com.brainingai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Back = Color(0xFF09090D)
private val Panel = Color(0xFF15151D)
private val Red = Color(0xFFEF3348)
private val White = Color(0xFFF4F4F7)
private val Muted = Color(0xFF9B9BA8)

data class ChatMessage(val fromUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BrainingApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrainingApp() {
    var selectedModel by remember { mutableStateOf("Выберите модель") }
    var prompt by remember { mutableStateOf("") }
    var showModels by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val models = listOf("OpenAI", "Anthropic Claude", "Google Gemini", "Локальная модель")

    MaterialTheme(colorScheme = darkColorScheme(primary = Red, background = Back, surface = Panel, onBackground = White, onSurface = White)) {
        Scaffold(
            containerColor = Back,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Braining AI", color = Red, fontWeight = FontWeight.Bold)
                            Text("MULTI-MODEL AI", color = Muted, fontSize = 10.sp)
                        }
                    },
                    actions = { IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Настройки", tint = White) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Back)
                )
            },
            bottomBar = {
                Row(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier.weight(1f).background(Color(0xFF22222C), RoundedCornerShape(14.dp)).padding(14.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(color = White, fontSize = 15.sp),
                        decorationBox = { inner -> if (prompt.isEmpty()) Text("Напишите сообщение…", color = Muted); inner() }
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = {
                        if (prompt.isNotBlank()) {
                            messages.add(ChatMessage(true, prompt.trim()))
                            messages.add(ChatMessage(false, "Это демонстрационный режим. Для реальных ответов подключите официальный API выбранного провайдера."))
                            prompt = ""
                        }
                    }, modifier = Modifier.background(Red, RoundedCornerShape(12.dp))) {
                        Icon(Icons.Default.Send, "Отправить", tint = White)
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(12.dp))
                Card(onClick = { showModels = true }, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("АКТИВНАЯ НЕЙРОСЕТЬ", color = Muted, fontSize = 10.sp)
                            Text(selectedModel, color = White, fontWeight = FontWeight.SemiBold)
                        }
                        Text("СМЕНИТЬ  ▾", color = Red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (messages.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("✦", color = Red, fontSize = 42.sp)
                            Text("Чем займёмся сегодня?", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("Один чат для разных ИИ-моделей", color = Muted, fontSize = 13.sp)
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(messages) { msg ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start) {
                                Surface(color = if (msg.fromUser) Color(0xFF38202A) else Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.widthIn(max = 310.dp)) {
                                    Text(msg.text, color = White, modifier = Modifier.padding(13.dp), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
                Text("Демо-интерфейс: реальные ИИ-ответы пока не подключены.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 8.dp))
            }
        }
        if (showModels) {
            AlertDialog(onDismissRequest = { showModels = false }, title = { Text("Выбрать ИИ-модель") },
                text = { Column { models.forEach { model -> TextButton(onClick = { selectedModel = model; showModels = false }) { Text(model, color = White) } } } },
                confirmButton = { TextButton(onClick = { showModels = false }) { Text("Закрыть") } }, containerColor = Panel, titleContentColor = White)
        }
        if (showSettings) {
            AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("Настройки подключения") },
                text = { Text("Следующий этап — добавить безопасное подключение к API OpenAI, Anthropic и Google. Нужны собственные разрешённые учётные данные. Не публикуйте секретные ключи в GitHub.", color = White) },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Понятно") } }, containerColor = Panel, titleContentColor = White)
        }
    }
}
