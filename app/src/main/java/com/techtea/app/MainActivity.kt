package com.techtea.app

import android.app.Application
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class FeedViewModel(app: Application) : AndroidViewModel(app) {
    private val file = File(app.filesDir, "cache.json")
    val all = MutableStateFlow(Repo.load(file))
    val loading = MutableStateFlow(false)
    init { refresh() }
    fun refresh() {
        if (loading.value) return
        loading.value = true
        viewModelScope.launch {
            val n = Repo.fetchAll()
            if (n.isNotEmpty()) { all.value = n; withContext(Dispatchers.IO) { Repo.save(file, n) } }
            loading.value = false
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF4DD0C4))
                                         else lightColorScheme(primary = Color(0xFF1A9E94))) { TechTeaApp() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechTeaApp(vm: FeedViewModel = viewModel()) {
    val all by vm.all.collectAsState()
    val loading by vm.loading.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    val ai = tab == 0
    val names = SOURCES.filter { it.ai == ai }.map { it.name }
    val shown = all.filter { it.ai == ai && (sel == null || it.source == sel) }

    Scaffold(topBar = {
        Column {
            TopAppBar(title = { Text("TechTea") })
            TabRow(selectedTabIndex = tab) {
                listOf("AI", "Tech").forEachIndexed { i, n ->
                    Tab(selected = tab == i, onClick = { tab = i; sel = null }, text = { Text(n) })
                }
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(names) { n -> FilterChip(selected = sel == n, onClick = { sel = if (sel == n) null else n }, label = { Text(n) }) }
            }
            PullToRefreshBox(isRefreshing = loading, onRefresh = vm::refresh) {
                LazyColumn {
                    items(shown) { it ->
                        Column(Modifier.fillMaxWidth()
                            .clickable { CustomTabsIntent.Builder().build().launchUrl(ctx, it.link.toUri()) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)) {
                            val age = if (it.time > 0) " · " + DateUtils.getRelativeTimeSpanString(it.time) else ""
                            Text(it.source + age, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(it.title, style = MaterialTheme.typography.titleMedium)
                            if (it.snippet.isNotBlank())
                                Text(it.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
