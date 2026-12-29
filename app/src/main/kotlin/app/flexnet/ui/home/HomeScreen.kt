package app.flexnet.ui.home

import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flexnet.LocalGraph
import androidx.compose.ui.res.stringResource
import app.flexnet.R

import app.flexnet.ui.theme.FormFactor
import app.flexnet.ui.theme.formFactor
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.sp
import app.flexnet.api.HomeSection
import app.flexnet.api.MediaItem
import app.flexnet.data.HistoryEntry
import app.flexnet.data.itemKey
import app.flexnet.ext.LoadedProvider
import app.flexnet.ui.components.AppButton
import app.flexnet.ui.components.ChoiceDialog
import app.flexnet.ui.components.MetaChip
import app.flexnet.ui.components.NetImage
import app.flexnet.ui.components.PosterRow
import app.flexnet.ui.components.RatingBadge
import app.flexnet.ui.components.SectionTitle
import app.flexnet.ui.components.WideCard
import app.flexnet.ui.components.tvClickable

/** The extension chosen for Home and Search, or the first one available. */
@Composable
fun selectedProvider(): LoadedProvider? {
    val graph = LocalGraph.current
    val providers by graph.extensions.providers.collectAsState()
    val data by graph.profiles.data.collectAsState()
    return providers.firstOrNull { it.provider.id == data.settings.selectedProviderId } ?: providers.firstOrNull()
}

@Composable
fun ProviderPicker(current: LoadedProvider?, modifier: Modifier = Modifier, onManage: () -> Unit) {
    val graph = LocalGraph.current
    val providers by graph.extensions.providers.collectAsState()
    var open by remember { mutableStateOf(false) }
    Row(
        modifier
            .tvClickable(RoundedCornerShape(50)) { if (providers.isEmpty()) onManage() else open = true }
            .background(Color(0xCC24242B))
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Extension, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(current?.provider?.name ?: stringResource(R.string.no_extension), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)

      
        Icon(Icons.Filled.ArrowDropDown, null, tint = Color.White)
    }
    if (open) {
        ChoiceDialog(
            title = stringResource(R.string.choose_extension),

          
            options = providers,
            selected = current,
            label = { it.provider.name },
            subtitle = { it.extension.name.takeIf { n -> n != it.provider.name } ?: "CloudStream" },
            onDismiss = { open = false },
        ) { p ->
            graph.profiles.updateSettings { it.copy(selectedProviderId = p.provider.id) }
            open = false
        }
    }
}
@Composable
fun remaining(e: HistoryEntry): String {
    val prefix = if (e.season != null && e.episode != null) "S${e.season}E${e.episode} · " else ""
    if (e.upNext) return prefix + (e.episodeTitle ?: stringResource(R.string.next_episode))
    val mins = ((e.durationMs - e.positionMs) / 60000).coerceAtLeast(1).toInt()
    return prefix + stringResource(R.string.min_left, mins)
}


@Composable
fun HomeScreen(
    openDetails: (String) -> Unit,
    play: (String, String?) -> Unit,
    openExtensions: () -> Unit,
) {
    val graph = LocalGraph.current
    val data by graph.profiles.data.collectAsState()
    val loadingExt by graph.extensions.loading.collectAsState()
    val current = selectedProvider()
    var sections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var sectionPages by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var loadingMoreKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

      LaunchedEffect(current?.provider?.id, reloadTick, loadingExt) {
        val p = current?.provider
        if (p == null) { sections = emptyList(); loading = loadingExt; return@LaunchedEffect }
        loading = true; error = null
        sectionPages = emptyMap()
        loadingMoreKeys = emptySet()
        runCatching { p.home() }
            .onSuccess { list ->
                sections = list.map { s -> s.copy(items = s.items.map { it.copy(providerId = p.id) }) }.filter { it.items.isNotEmpty() }
                sections.forEach { s -> s.items.forEach(graph.cache::put) }
            }
            .onFailure { error = it.message ?: "Could not load ${p.name}" }
        loading = false
    }

    val form = formFactor()
    val topBar = form != FormFactor.WIDE
    val shown = sections
    val continueWatching = data.history.filter { !it.upNext && !it.finished }
    val upNext = data.history.filter { it.upNext }
    val banner = remember(shown) { bannerItems(shown) }
    val open = { item: MediaItem -> openDetails(graph.cache.put(item)) }

    Column(Modifier.fillMaxSize()) {
    if (topBar) HomeTopBar(current, onManage = openExtensions)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item(key = "top") {
            if (banner.isNotEmpty() && data.settings.showHero) {
                HeroCarousel(banner, current, onPlay = { item ->
                    val key = graph.cache.put(item)
                    play(key, graph.profiles.history(item)?.episodeId)
                }, onInfo = { open(it) }, onManage = openExtensions, compact = form == FormFactor.PHONE, showPicker = !topBar)
            } else if (topBar) {
                Spacer(Modifier.height(8.dp))
            } else {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.nav_home), color = Color.White, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))

                    ProviderPicker(current, onManage = openExtensions)
                }
            }
        }
        if (continueWatching.isNotEmpty()) {
            item(key = "continue") {
                WideRow(stringResource(R.string.continue_watching), continueWatching, graph, play, onRemove = { graph.profiles.removeFromHistory(it.item) })

            }
        }
        if (upNext.isNotEmpty()) {
           item(key = "upnext") { WideRow(stringResource(R.string.up_next), upNext, graph, play, onRemove = { graph.profiles.removeFromHistory(it.item) }) }

        }
        if (data.myList.isNotEmpty()) {
           item(key = "mylist") { PosterRow(stringResource(R.string.my_list), data.myList) { open(it) } }

        }
        when {
            loading -> item(key = "loading") {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            current == null -> item(key = "empty") {
Message(stringResource(R.string.no_ext_enabled), stringResource(R.string.no_ext_home_msg), stringResource(R.string.open_extensions), openExtensions)

            }
            error != null -> item(key = "error") {
               Message(stringResource(R.string.could_not_load, current.provider.name), error!!, stringResource(R.string.retry)) { reloadTick++ }

            }
                           else -> items(shown, key = { "s_" + it.title + "_" + (it.pageData ?: "") }) { s ->
                    val rowKey = s.title + "_" + (s.pageData ?: "")
                    if (isTop10(s.title)) {
                        Top10Row(s.title, s.items) { open(it) }
                    } else {
                        PosterRow(
                            title = s.title,
                            items = s.items,
                            horizontal = s.horizontal,
                            hasMore = s.hasMore,
                            onLoadMore = {
                                val p = current.provider
                                if (s.hasMore && rowKey !in loadingMoreKeys) {
                                    val nextPage = (sectionPages[rowKey] ?: 1) + 1
                                    loadingMoreKeys = loadingMoreKeys + rowKey
                                    scope.launch {
                                        val more = runCatching { p.homeMore(s, nextPage) }.getOrDefault(emptyList())
                                            .map { it.copy(providerId = p.id) }
                                        more.forEach(graph.cache::put)
                                        sectionPages = sectionPages + (rowKey to nextPage)
                                        sections = sections.map { sec ->
                                            if (sec.title == s.title && sec.pageData == s.pageData) {
                                                val merged = (sec.items + more).distinctBy { it.id }
                                                sec.copy(items = merged, hasMore = more.isNotEmpty())
                                            } else sec
                                        }
                                        loadingMoreKeys = loadingMoreKeys - rowKey
                                    }
                                }
                            },
                        ) { open(it) }
                    }
                }
            }
         }
     }
     }


/** Phone / portrait tablet top bar: logo and extension picker. */
@Composable
private fun HomeTopBar(current: LoadedProvider?, onManage: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("F", color = Color(0xFFE50914), fontFamily = app.flexnet.ui.theme.LogoFont, fontSize = 30.sp)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.for_you), color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))

            ProviderPicker(current, onManage = onManage)
        }
    }
}

@Composable
private fun WideRow(
    title: String,
    entries: List<HistoryEntry>,
    graph: app.flexnet.AppGraph,
    play: (String, String?) -> Unit,
    onRemove: (HistoryEntry) -> Unit,
) {
    Column(Modifier.padding(vertical = 10.dp)) {
        SectionTitle(title)
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = app.flexnet.ui.theme.pageMargin(), vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(entries, key = { it.key }) { e ->
                WideCard(
                    title = e.item.title,
                    subtitle = remaining(e),
                    image = e.thumbnail ?: e.item.backdrop ?: e.item.poster,
                    progress = if (e.upNext) null else e.progress,
                    onLongClick = { onRemove(e) },
                ) { play(graph.cache.put(e.item), e.episodeId) }
            }
        }
    }
}
}

@Composable
fun Message(title: String, text: String, action: String?, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(text, color = Color(0xFFA8A8B0), style = MaterialTheme.typography.bodyLarge)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            AppButton(action, Icons.Filled.Refresh, onClick = onAction)
        }
    }
}
