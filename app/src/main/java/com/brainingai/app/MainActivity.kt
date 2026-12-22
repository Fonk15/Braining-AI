package com.brainingai.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private val Bg = Color(0xFF212121)
private val Sidebar = Color(0xFF171717)
private val SurfaceDark = Color(0xFF2F2F2F)
private val TextMain = Color(0xFFECECEC)
private val TextMuted = Color(0xFF9B9B9B)
private val Accent = Color(0xFF10A37F)

private data class AiModel(val name: String, val provider: String, val id: String, val detail: String)
private data class ChatMessage(val user: Boolean, val text: String)
private data class AppUpdate(val version: String, val url: String, val notes: String)

private val aiModels = listOf(
    AiModel("GPT-6.3 Astra", "OpenAI", "gpt-6.3-astra", "Максимум для сложных задач"),
    AiModel("GPT-6.2 Sol", "OpenAI", "gpt-6.2-sol", "Универсальная модель"),
    AiModel("Claude Fable 5.2", "Anthropic", "claude-fable-5-2", "Сложные рассуждения"),
    AiModel("Claude Opus 5.6", "Anthropic", "claude-opus-5-6", "Сильная модель для работы"),
    AiModel("Claude Sonnet 5.6", "Anthropic", "claude-sonnet-5-6", "Баланс скорости и качества"),
    AiModel("Gemini 4 Argon", "Google", "gemini-4-argon", "Модель Google"),
    AiModel("Gemini 3.8 Flash", "Google", "gemini-3.8-flash", "Быстрые ответы")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BrainingApp(this) }
    }
}

private suspend fun checkLatestUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
    val connection = (URL("https://api.github.com/repos/Fonk15/Braining-AI/releases/latest").openConnection() as HttpURLConnection)
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "BrainingAI-Android")
        if (connection.responseCode != 200) return@withContext null
        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val tag = json.optString("tag_name").removePrefix("v")
        val remoteVersion = tag.split(".").mapNotNull { it.toIntOrNull() }
        val localVersion = BuildConfig.VERSION_NAME.split(".").mapNotNull { it.toIntOrNull() }
        val newer = remoteVersion.isNotEmpty() &&
            (remoteVersion + List((localVersion.size - remoteVersion.size).coerceAtLeast(0)) { 0 })
                .zip(localVersion + List((remoteVersion.size - localVersion.size).coerceAtLeast(0)) { 0 })
                .let { pairs -> pairs.firstOrNull { it.first != it.second }?.let { it.first > it.second } ?: false }
        if (!newer) return@withContext null
        val assets = json.optJSONArray("assets") ?: return@withContext null
        var apkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name") == "Braining-AI.apk") apkUrl = asset.optString("browser_download_url")
        }
        val downloadUrl = apkUrl ?: return@withContext null
        AppUpdate(tag, downloadUrl, json.optString("body", "Исправления и улучшения"))
    } finally {
        connection.disconnect()
    }
}

private suspend fun downloadUpdate(context: MainActivity, update: AppUpdate): Uri = withContext(Dispatchers.IO) {
    val connection = (URL(update.url).openConnection() as HttpURLConnection)
    try {
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.setRequestProperty("User-Agent", "BrainingAI-Android")
        val file = File(context.cacheDir, "Braining-AI-update.apk")
        connection.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
        connection.disconnect()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrainingApp(activity: MainActivity) {
    var selectedModel by remember { mutableStateOf(aiModels[0]) }
    var prompt by remember { mutableStateOf("") }
    var modelMenu by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var settingsOpen by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    var checking by remember { mutableStateOf(false) }
    var updating by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("Проверяем обновления…") }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        checking = true
        update = try { checkLatestUpdate() } catch (_: Exception) { null }
        checking = false
        updateMessage = if (update == null) "Установлена последняя версия" else "Доступно обновление ${update!!.version}"
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = SurfaceDark, onBackground = TextMain, onSurface = TextMain)) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(drawerContainerColor = Sidebar, modifier = Modifier.width(300.dp)) {
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Braining AI", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { scope.launch { drawerState.close() } }) { Text("×", color = TextMuted, fontSize = 25.sp) }
                    }
                    Spacer(Modifier.height(14.dp))
                    NavigationDrawerItem(
                        label = { Text("Новый чат") },
                        selected = false,
                        onClick = { messages.clear(); scope.launch { drawerState.close() } },
                        icon = { Icon(Icons.Default.Add, null) },
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent, unselectedTextColor = TextMain, unselectedIconColor = TextMain)
                    )
                    Spacer(Modifier.height(22.dp))
                    Text("Недавние чаты", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(10.dp))
                    if (messages.isNotEmpty()) Text("Текущий диалог", color = TextMain, modifier = Modifier.fillMaxWidth().clickable { scope.launch { drawerState.close() } }.padding(horizontal = 18.dp, vertical = 12.dp))
                    Spacer(Modifier.weight(1f))
                    NavigationDrawerItem(
                        label = { Text("Настройки") }, selected = false, onClick = { settingsOpen = true; scope.launch { drawerState.close() } },
                        icon = { Icon(Icons.Default.Settings, null) },
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent, unselectedTextColor = TextMain, unselectedIconColor = TextMain)
                    )
                    Spacer(Modifier.height(14.dp))
                }
            },
            gesturesEnabled = true
        ) {
            Scaffold(
                containerColor = Bg,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Braining AI", color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                                Spacer(Modifier.width(10.dp))
                                Box {
                                    TextButton(onClick = { modelMenu = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                        Text(selectedModel.name + " ▾", color = TextMuted, fontSize = 13.sp)
                                    }
                                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }, modifier = Modifier.background(SurfaceDark)) {
                                        aiModels.forEach { model ->
                                            DropdownMenuItem(
                                                text = { Column { Text(model.name, color = TextMain); Text(model.provider + " · " + model.detail, color = TextMuted, fontSize = 11.sp) } },
                                                onClick = { selectedModel = model; modelMenu = false }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        navigationIcon = { IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "Меню", tint = TextMain) } },
                        actions = { IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, "Настройки", tint = TextMain) } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
                    )
                },
                bottomBar = {
                    Column(Modifier.fillMaxWidth().background(Bg).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Surface(color = SurfaceDark, shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                BasicTextField(
                                    value = prompt, onValueChange = { prompt = it },
                                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 15.sp),
                                    decorationBox = { inner -> if (prompt.isEmpty()) Text("Спросите что-нибудь…", color = TextMuted); inner() }
                                )
                                IconButton(onClick = {
                                    if (prompt.isNotBlank()) {
                                        messages.add(ChatMessage(true, prompt.trim()))
                                        messages.add(ChatMessage(false, "Интерфейс обновлён. Для настоящего ответа ${selectedModel.name} нужно подключить официальный API и учётные данные провайдера."))
                                        prompt = ""
                                    }
                                }, modifier = Modifier.size(42.dp).background(Accent, CircleShape)) {
                                    Icon(Icons.Default.Send, "Отправить", tint = Color.White)
                                }
                            }
                        }
                        Text("Braining AI может ошибаться. Проверяйте важную информацию.", color = TextMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 7.dp, bottom = 2.dp))
                    }
                }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if (update != null) {
                        Surface(color = Color(0xFF173B33), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SystemUpdate, null, tint = Accent)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Доступно обновление ${update!!.version}", color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("Нажмите, чтобы скачать и установить", color = TextMuted, fontSize = 11.sp)
                                }
                                TextButton(enabled = !updating, onClick = {
                                    val newUpdate = update ?: return@TextButton
                                    if (android.os.Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
                                        activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
                                    } else {
                                        updating = true
                                        scope.launch {
                                            try {
                                                val apkUri = downloadUpdate(activity, newUpdate)
                                                val install = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                activity.startActivity(install)
                                            } catch (e: Exception) {
                                                updateMessage = "Не удалось скачать обновление: ${e.message ?: "ошибка"}"
                                            } finally { updating = false }
                                        }
                                    }
                                }) { Text(if (updating) "Скачивание…" else "Установить", color = Accent) }
                            }
                        }
                    }
                    if (messages.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
                                Box(Modifier.size(54.dp).background(Accent, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                Spacer(Modifier.height(20.dp))
                                Text("С чего начнём?", color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                Text("Выберите модель и задайте вопрос. Все модели собраны в одном месте.", color = TextMuted, fontSize = 14.sp)
                                Spacer(Modifier.height(22.dp))
                                listOf("Объясни сложную тему простыми словами", "Помоги написать код", "Составь план проекта").forEach { suggestion ->
                                    Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { prompt = suggestion }) {
                                        Text(suggestion, color = TextMain, modifier = Modifier.padding(14.dp), fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            items(messages) { msg ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start) {
                                    Surface(color = if (msg.user) Color(0xFF3A3A3A) else Bg, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 330.dp)) {
                                        Text(msg.text, color = TextMain, modifier = Modifier.padding(14.dp), fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (checking) Text("Проверка обновлений…", color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(start = 16.dp, bottom = 4.dp))
                }
            }
        }

        if (settingsOpen) {
            AlertDialog(
                onDismissRequest = { settingsOpen = false },
                title = { Text("Настройки Braining AI") },
                text = {
                    Column {
                        Text("Версия приложения: ${BuildConfig.VERSION_NAME}", color = TextMain)
                        Spacer(Modifier.height(8.dp))
                        Text(updateMessage, color = TextMuted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Модели отображаются в списке, но реальные ответы появятся после безопасного подключения API-ключей OpenAI, Anthropic и Google.", color = TextMain, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            scope.launch {
                                checking = true
                                update = try { checkLatestUpdate() } catch (_: Exception) { null }
                                checking = false
                                updateMessage = if (update == null) "Обновлений не найдено" else "Доступно обновление ${update!!.version}"
                            }
                        }) { Text("Проверить обновления", color = Accent) }
                    }
                },
                confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("Готово") } },
                containerColor = SurfaceDark,
                titleContentColor = TextMain
            )
        }
    }
}
