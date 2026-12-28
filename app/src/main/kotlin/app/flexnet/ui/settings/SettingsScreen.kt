package app.flexnet.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.flexnet.LocalGraph
import android.content.res.Resources
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import app.flexnet.R

import app.flexnet.Routes
import app.flexnet.data.PosterSize
import app.flexnet.data.ResizeMode
import app.flexnet.data.SkipMode
import app.flexnet.ui.components.Avatar
import app.flexnet.ui.components.ConfirmDialog
import app.flexnet.ui.components.InputDialog
import app.flexnet.ui.components.SettingChoice
import app.flexnet.ui.components.SettingHeader
import app.flexnet.ui.components.SettingLink
import app.flexnet.ui.components.SettingToggle
import app.flexnet.ui.components.tvClickable
import app.flexnet.ui.theme.Accents

@Composable
fun SettingsPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 820.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .statusBarsPadding().padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
            content()
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
fun SettingsScreen(navigate: (String) -> Unit) {
    val graph = LocalGraph.current
    val profile by graph.profiles.current.collectAsState()
    val installed by graph.extensions.installed.collectAsState()
    val tidbKey by graph.theIntroDbKey.collectAsState()
    val data by graph.profiles.data.collectAsState()
    var editKey by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    SettingsPage(stringResource(R.string.nav_settings)) {
        SettingHeader(stringResource(R.string.header_profile))
        profile?.let { p ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(p, 56)
                Spacer(Modifier.width(16.dp))
                Text(p.name, color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
            SettingLink(stringResource(R.string.edit_profile), stringResource(R.string.edit_profile_desc), Icons.Filled.Edit) { navigate(Routes.profileEdit(p.id)) }
        }
        SettingLink(stringResource(R.string.switch_profiles), null, Icons.Filled.SwitchAccount) { navigate(Routes.PROFILES) }

        SettingHeader(stringResource(R.string.header_extensions))
        SettingLink(
            stringResource(R.string.cs_extensions),
            stringResource(R.string.cs_extensions_desc, installed.size),
            Icons.Filled.Extension,
        ) { navigate(Routes.EXTENSIONS) }

        SettingHeader(stringResource(R.string.header_general))

        val currentTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val selectedLang = when {
            currentTag.startsWith("vi") -> "vi"
            currentTag.startsWith("en") -> "en"
            else -> ""
        }
        SettingChoice(
            title = stringResource(R.string.app_language),
            options = listOf("", "vi", "en"),
            selected = selectedLang,
            label = { code ->
                when (code) {
                    "vi" -> "Tiếng Việt"
                    "en" -> "English"
                    else -> if (android.content.res.Resources.getSystem().configuration.locales[0].language == "vi") "Mặc định theo hệ thống" else "System default"
                }
            }
        ) { code ->
            val locales = if (code.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(code)
            AppCompatDelegate.setApplicationLocales(locales)
        }

        SettingLink(stringResource(R.string.appearance), stringResource(R.string.appearance_desc), Icons.Filled.Palette) { navigate(Routes.APPEARANCE) }
        SettingLink(stringResource(R.string.player_playback), stringResource(R.string.player_playback_desc), Icons.Filled.PlayCircle) { navigate(Routes.PLAYBACK) }

        SettingHeader(stringResource(R.string.header_metadata))
        SettingToggle(
            stringResource(R.string.imdb_metadata),
            stringResource(R.string.imdb_metadata_desc),
            data.settings.imdbMetadata,
        ) { v -> graph.profiles.updateSettings { it.copy(imdbMetadata = v) } }

        SettingHeader(stringResource(R.string.header_skip_data))
        SettingLink(
            stringResource(R.string.tidb_key),
            if (tidbKey.isBlank()) stringResource(R.string.tidb_key_empty) else stringResource(R.string.tidb_key_saved),
            Icons.Filled.Key,
        ) { editKey = true }
        Text(
            stringResource(R.string.tidb_desc),
            color = Color(0xFF8E8E96), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp),
        )

        SettingHeader(stringResource(R.string.header_data))
        SettingLink(stringResource(R.string.clear_history), stringResource(R.string.clear_history_desc), Icons.Filled.DeleteSweep) { confirmClear = true }

        SettingHeader(stringResource(R.string.header_about))
        Text("FlexNet 1.0.1", color = Color(0xFFA8A8B0), modifier = Modifier.padding(horizontal = 16.dp))
        Text(
            "Logo font: Graphique, from oNline Web Fonts (onlinewebfonts.com), licensed under CC BY 3.0.",
            color = Color(0xFF8E8E96), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    if (editKey) {
        InputDialog(
            stringResource(R.string.tidb_key),
            "Paste your key",
            tidbKey,
            stringResource(R.string.save),
            message = stringResource(R.string.tidb_key_empty),
            onDismiss = { editKey = false },
        ) { graph.setTheIntroDbKey(it); editKey = false }
    }
    if (confirmClear) {
        ConfirmDialog(
            stringResource(R.string.clear_history_title),
            stringResource(R.string.clear_history_msg),
            stringResource(R.string.clear),
            onDismiss = { confirmClear = false },
        ) { graph.profiles.clearHistory(); confirmClear = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen() {
    val graph = LocalGraph.current
    val data by graph.profiles.data.collectAsState()
    val s = data.settings
    fun set(t: (app.flexnet.data.ProfileSettings) -> app.flexnet.data.ProfileSettings) = graph.profiles.updateSettings(t)

    SettingsPage(stringResource(R.string.appearance)) {
        SettingHeader(stringResource(R.string.accent_colour))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Accents.forEachIndexed { i, (name, c) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(46.dp).tvClickable(CircleShape) { set { it.copy(accentIndex = i) } }.background(c)
                            .then(if (i == s.accentIndex) Modifier.border(4.dp, Color.White, CircleShape) else Modifier),
                    )
                    Text(name, color = Color(0xFFA8A8B0), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        SettingHeader(stringResource(R.string.header_startup))
        val intro by graph.introEnabled.collectAsState()
        SettingToggle(stringResource(R.string.startup_anim), stringResource(R.string.startup_anim_desc), intro) { graph.setIntroEnabled(it) }

        SettingHeader(stringResource(R.string.header_theme))
        SettingToggle(stringResource(R.string.amoled_black), stringResource(R.string.amoled_black_desc), s.amoledBlack) { v -> set { it.copy(amoledBlack = v) } }
        SettingToggle(stringResource(R.string.focus_zoom), stringResource(R.string.focus_zoom_desc), s.focusZoom) { v -> set { it.copy(focusZoom = v) } }

        SettingHeader(stringResource(R.string.header_home_page))
        SettingToggle(stringResource(R.string.hero_banner), stringResource(R.string.hero_banner_desc), s.showHero) { v -> set { it.copy(showHero = v) } }
        val sizeSmall = stringResource(R.string.size_small)
        val sizeMedium = stringResource(R.string.size_medium)
        val sizeLarge = stringResource(R.string.size_large)
        SettingChoice(
            stringResource(R.string.poster_size),
            PosterSize.entries,
            s.posterSize,
            {
                when (it) {
                    PosterSize.SMALL -> sizeSmall
                    PosterSize.MEDIUM -> sizeMedium
                    PosterSize.LARGE -> sizeLarge
                }
            }
        ) { v -> set { it.copy(posterSize = v) } }
        SettingToggle(stringResource(R.string.show_ratings), null, s.showRatings) { v -> set { it.copy(showRatings = v) } }
        SettingToggle(stringResource(R.string.show_titles), null, s.showTitles) { v -> set { it.copy(showTitles = v) } }
    }
}

@Composable
fun PlaybackSettingsScreen() {
    val graph = LocalGraph.current
    val data by graph.profiles.data.collectAsState()
    val s = data.settings
    fun set(t: (app.flexnet.data.ProfileSettings) -> app.flexnet.data.ProfileSettings) = graph.profiles.updateSettings(t)

    val modeOff = stringResource(R.string.mode_off)
    val modeButton = stringResource(R.string.mode_button)
    val modeAuto = stringResource(R.string.mode_auto)
    val skipLabel: (SkipMode) -> String = {
        when (it) {
            SkipMode.OFF -> modeOff
            SkipMode.BUTTON -> modeButton
            SkipMode.AUTO -> modeAuto
        }
    }

    val resizeFit = stringResource(R.string.resize_fit)
    val resizeZoom = stringResource(R.string.resize_zoom)
    val resizeFill = stringResource(R.string.resize_fill)
    val resizeLabel: (ResizeMode) -> String = {
        when (it) {
            ResizeMode.FIT -> resizeFit
            ResizeMode.ZOOM -> resizeZoom
            ResizeMode.FILL -> resizeFill
        }
    }
        val autoText = stringResource(R.string.auto)
    val defaultText = stringResource(R.string.default_label)
    val offText = stringResource(R.string.off)

    SettingsPage(stringResource(R.string.player_playback)) {
        SettingHeader(stringResource(R.string.header_episodes))
        SettingToggle(stringResource(R.string.autoplay_next), stringResource(R.string.autoplay_next_desc), s.autoplayNext) { v -> set { it.copy(autoplayNext = v) } }
        SettingChoice(stringResource(R.string.autoplay_countdown), listOf(5, 10, 15, 20), s.autoplayCountdown, { "$it s" }) { v -> set { it.copy(autoplayCountdown = v) } }
        SettingToggle(stringResource(R.string.next_on_credits), stringResource(R.string.next_on_credits_desc), s.nextOnCredits) { v -> set { it.copy(nextOnCredits = v) } }

        SettingHeader(stringResource(R.string.header_skip))
        SettingChoice(stringResource(R.string.skip_intro), SkipMode.entries, s.skipIntro, skipLabel) { v -> set { it.copy(skipIntro = v) } }
        SettingChoice(stringResource(R.string.skip_recap), SkipMode.entries, s.skipRecap, skipLabel) { v -> set { it.copy(skipRecap = v) } }

        SettingHeader(stringResource(R.string.header_controls))
        SettingChoice(stringResource(R.string.seek_step), listOf(5, 10, 15, 30), s.seekStepSeconds, { "$it s" }) { v -> set { it.copy(seekStepSeconds = v) } }
        SettingToggle(stringResource(R.string.double_tap_seek), stringResource(R.string.double_tap_seek_desc), s.doubleTapSeek) { v -> set { it.copy(doubleTapSeek = v) } }
        SettingToggle(stringResource(R.string.swipe_gestures), stringResource(R.string.swipe_gestures_desc), s.swipeGestures) { v -> set { it.copy(swipeGestures = v) } }
        SettingToggle(stringResource(R.string.side_sliders), stringResource(R.string.side_sliders_desc), s.showSideSliders) { v -> set { it.copy(showSideSliders = v) } }
        SettingToggle(stringResource(R.string.remember_brightness), stringResource(R.string.remember_brightness_desc), s.rememberBrightness) { v -> set { it.copy(rememberBrightness = v) } }
        SettingChoice(stringResource(R.string.video_size), ResizeMode.entries, s.resizeMode, resizeLabel) { v -> set { it.copy(resizeMode = v) } }

        SettingHeader(stringResource(R.string.header_quality_lang))
        SettingChoice(stringResource(R.string.max_quality), listOf(0, 2160, 1080, 720, 480, 360), s.maxQuality, { if (it == 0) autoText else "${it}p" }) { v -> set { it.copy(maxQuality = v) } }
        SettingChoice(stringResource(R.string.playback_speed), listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f), s.playbackSpeed, { "${it}x" }) { v -> set { it.copy(playbackSpeed = v) } }
        SettingChoice(stringResource(R.string.pref_audio_lang), Languages, s.audioLanguage, { languageName(it, defaultText) }) { v -> set { it.copy(audioLanguage = v) } }
        SettingChoice(stringResource(R.string.pref_sub_lang), Languages, s.subtitleLanguage, { languageName(it, offText) }) { v -> set { it.copy(subtitleLanguage = v) } }
        SettingChoice(stringResource(R.string.subtitle_size), listOf(0.75f, 1f, 1.25f, 1.5f, 2f), s.subtitleScale, { "${(it * 100).toInt()}%" }) { v -> set { it.copy(subtitleScale = v) } }
    }
}

val Languages = listOf("", "vi", "en", "hi", "ur", "ja", "ko", "es", "fr", "de", "it", "pt", "ar", "tr", "ta", "te", "zh", "ru")

fun languageName(code: String, empty: String): String = when {
    code.isEmpty() -> empty
    code == "vi" -> "Tiếng Việt (Vietnamese)"
    else -> java.util.Locale(code).getDisplayLanguage(java.util.Locale.ENGLISH).ifEmpty { code }
}


