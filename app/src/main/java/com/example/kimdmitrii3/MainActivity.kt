package com.example.kimdmitrii3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.example.kimdmitrii3.ui.theme.KimDmitrii3Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private const val NEWS_API_URL =
    "https://hn.algolia.com/api/v1/search_by_date?tags=story&hitsPerPage=35"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KimDmitrii3Theme {
                NewsApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewsApp() {
    var uiState by remember { mutableStateOf<NewsUiState>(NewsUiState.Loading) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(refreshKey) {
        uiState = NewsUiState.Loading
        uiState = runCatching { loadNews() }
            .fold(
                onSuccess = { articles ->
                    NewsUiState.Content(
                        articles = articles,
                        updatedAt = currentTimeText()
                    )
                },
                onFailure = { error ->
                    NewsUiState.Error(
                        message = error.message ?: "Проверьте подключение к интернету"
                    )
                }
            )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Новости",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Hacker News API",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { refreshKey++ },
                        enabled = uiState !is NewsUiState.Loading
                    ) {
                        Text("Обновить")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            when (val state = uiState) {
                NewsUiState.Loading -> LoadingState()
                is NewsUiState.Error -> ErrorState(
                    message = state.message,
                    onRetry = { refreshKey++ }
                )
                is NewsUiState.Content -> NewsFeed(state)
            }
        }
    }
}

@Composable
private fun NewsFeed(state: NewsUiState.Content) {
    if (state.articles.isEmpty()) {
        EmptyState()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FeedHeader(
                count = state.articles.size,
                updatedAt = state.updatedAt
            )
        }
        items(
            items = state.articles,
            key = { it.id }
        ) { article ->
            NewsCard(article)
        }
    }
}

@Composable
private fun FeedHeader(count: Int, updatedAt: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        Text(
            text = "Свежая лента",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "$count публикаций, обновлено $updatedAt",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NewsCard(article: NewsArticle) {
    val uriHandler = LocalUriHandler.current

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { uriHandler.openUri(article.url) },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = article.source.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (article.summary.isNotBlank()) {
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = article.publishedAt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = pointsLabel(article.points),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = commentsLabel(article.comments),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Загружаем новости",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Не удалось загрузить ленту",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onRetry) {
                Text("Повторить")
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Новостей пока нет",
            style = MaterialTheme.typography.titleMedium
        )
    }
}

private suspend fun loadNews(): List<NewsArticle> = withContext(Dispatchers.IO) {
    val connection = (URL(NEWS_API_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 20_000
        readTimeout = 20_000
        setRequestProperty("Accept", "application/json")
    }

    try {
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Сервер вернул ошибку $responseCode")
        }

        val response = connection.inputStream.bufferedReader().use { it.readText() }
        parseNews(response)
    } finally {
        connection.disconnect()
    }
}

private fun parseNews(response: String): List<NewsArticle> {
    val hits = JSONObject(response).getJSONArray("hits")
    val articles = mutableListOf<NewsArticle>()

    for (index in 0 until hits.length()) {
        val item = hits.getJSONObject(index)
        val id = item.nullableString("objectID") ?: index.toString()
        val title = item.nullableString("title") ?: continue
        val originalUrl = item.nullableString("url")
        val commentsUrl = "https://news.ycombinator.com/item?id=$id"
        val articleUrl = originalUrl ?: commentsUrl
        val source = originalUrl?.domainName() ?: "news.ycombinator.com"
        val summary = cleanHtml(item.nullableString("story_text")).limit(180)

        articles += NewsArticle(
            id = id,
            title = title,
            source = source,
            author = item.nullableString("author")?.let { "Автор: $it" } ?: "Автор не указан",
            publishedAt = item.nullableString("created_at")?.formatApiDate() ?: "Дата не указана",
            summary = summary,
            url = articleUrl,
            points = item.optInt("points", 0),
            comments = item.optInt("num_comments", 0)
        )
    }

    return articles
}

private fun JSONObject.nullableString(name: String): String? =
    optString(name)
        .trim()
        .takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }

private fun cleanHtml(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return HtmlCompat.fromHtml(value, HtmlCompat.FROM_HTML_MODE_LEGACY)
        .toString()
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun String.limit(maxLength: Int): String =
    if (length <= maxLength) this else take(maxLength).trimEnd() + "..."

private fun String.domainName(): String = runCatching {
    URI(this).host
        ?.removePrefix("www.")
        ?.takeIf { it.isNotBlank() }
}.getOrNull() ?: "источник"

private fun String.formatApiDate(): String {
    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    )
    val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("ru-RU"))

    inputFormats.forEach { format ->
        format.timeZone = TimeZone.getTimeZone("UTC")
        runCatching { format.parse(this) }.getOrNull()?.let { date ->
            return outputFormat.format(date)
        }
    }

    return this
}

private fun currentTimeText(): String =
    SimpleDateFormat("HH:mm", Locale.forLanguageTag("ru-RU")).format(System.currentTimeMillis())

private fun pointsLabel(count: Int): String =
    "$count ${pluralRu(count, "балл", "балла", "баллов")}"

private fun commentsLabel(count: Int): String =
    "$count ${pluralRu(count, "комментарий", "комментария", "комментариев")}"

private fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}

private data class NewsArticle(
    val id: String,
    val title: String,
    val source: String,
    val author: String,
    val publishedAt: String,
    val summary: String,
    val url: String,
    val points: Int,
    val comments: Int
)

private sealed interface NewsUiState {
    data object Loading : NewsUiState

    data class Content(
        val articles: List<NewsArticle>,
        val updatedAt: String
    ) : NewsUiState

    data class Error(val message: String) : NewsUiState
}

@Preview(showBackground = true)
@Composable
private fun NewsCardPreview() {
    KimDmitrii3Theme {
        NewsCard(
            article = NewsArticle(
                id = "1",
                title = "Новый релиз Kotlin улучшил работу Android-разработчиков",
                source = "example.com",
                author = "Автор: demo",
                publishedAt = "05 май 2026, 19:30",
                summary = "Короткое описание новости помогает быстро понять контекст и решить, открывать ли материал полностью.",
                url = "https://example.com",
                points = 128,
                comments = 34
            )
        )
    }
}
