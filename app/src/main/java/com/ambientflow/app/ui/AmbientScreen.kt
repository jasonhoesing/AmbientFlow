package com.ambientflow.app.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.CricketSpeedScale
import com.ambientflow.app.audio.CustomNoiseSpectrum
import com.ambientflow.app.audio.RainType
import com.ambientflow.app.service.AudioOutputInfo
import com.ambientflow.app.service.BrookConfig
import com.ambientflow.app.service.CustomScene
import com.ambientflow.app.service.CustomSceneManager
import com.ambientflow.app.service.PlaybackStateStore
import com.ambientflow.app.service.PlaybackUiState
import com.ambientflow.app.service.RainmakerConfig
import com.ambientflow.app.service.SaveSceneResult
import com.ambientflow.app.ui.theme.ArcticCyan
import com.ambientflow.app.ui.theme.BluetoothDeepBlue
import com.ambientflow.app.ui.theme.BluetoothGlowBlue
import com.ambientflow.app.ui.theme.CardSurface
import com.ambientflow.app.ui.theme.CardSurfaceDim
import com.ambientflow.app.ui.theme.CardSurfaceElevated
import com.ambientflow.app.ui.theme.DeepNightBg
import com.ambientflow.app.ui.theme.NightMint
import com.ambientflow.app.ui.theme.PhoneAudioRed
import com.ambientflow.app.ui.theme.SubtleBorder
import com.ambientflow.app.ui.theme.TextDimmed
import com.ambientflow.app.ui.theme.TextPrimary
import com.ambientflow.app.ui.theme.TextSecondary
import com.ambientflow.app.ui.theme.steadyRgbGlow
import com.ambientflow.app.voice.VoiceUiState
import kotlin.math.roundToInt

private val InsetTraySurface = Color(0xFF0A0D15)
private val IdleTileSurface = Color(0xFF0C0F18)

private data class ResponsiveUiMetrics(
    val isCompact: Boolean,
    val isWide: Boolean,
    val isTwoColumn: Boolean,
    val contentMaxWidth: Dp,
    val horizontalPadding: Dp,
    val cardPadding: Dp,
    val sectionGap: Dp,
    val categoryColumns: Int,
    val padHeight: Dp,
    val actionButtonHeight: Dp,
    val iconBadgeSize: Dp
) {
    companion object {
        fun fromWidth(maxWidth: Dp): ResponsiveUiMetrics {
            val compact = maxWidth < 365.dp
            val wide = maxWidth >= 600.dp
            val twoColumn = maxWidth >= 640.dp
            val extraWide = maxWidth >= 980.dp
            return ResponsiveUiMetrics(
                isCompact = compact,
                isWide = wide,
                isTwoColumn = twoColumn,
                contentMaxWidth = if (twoColumn) 1260.dp else 640.dp,
                horizontalPadding = when {
                    compact -> 14.dp
                    twoColumn -> 22.dp
                    wide -> 24.dp
                    else -> 18.dp
                },
                cardPadding = if (compact) 13.dp else 16.dp,
                sectionGap = if (compact) 12.dp else 14.dp,
                categoryColumns = when {
                    twoColumn && extraWide -> 3
                    twoColumn -> 2
                    wide -> 3
                    else -> 2
                },
                padHeight = when {
                    compact -> 164.dp
                    twoColumn -> 196.dp
                    wide -> 210.dp
                    else -> 186.dp
                },
                actionButtonHeight = if (compact) 44.dp else 48.dp,
                iconBadgeSize = if (compact) 38.dp else 42.dp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientScreen(
    playbackState: PlaybackUiState,
    voiceState: VoiceUiState,
    isIgnoringBatteryOptimizations: Boolean,
    onTogglePlayback: () -> Unit,
    onToggleSound: (AmbientSound) -> Unit,
    onPlaySolo: (AmbientSound) -> Unit,
    onSoundVolumeChange: (AmbientSound, Float) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onCricketSpeedChange: (Float) -> Unit,
    onCricketMixChange: (CricketMixPreset) -> Unit,
    onCustomNoiseVectorChange: (Float, Float) -> Unit,
    onAirplaneChimesChange: (Boolean) -> Unit,
    onBrookConfigChange: (BrookConfig) -> Unit,
    onRainmakerConfigChange: (RainmakerConfig) -> Unit,
    onMixWithOtherAppsChange: (Boolean) -> Unit,
    onPauseOnBluetoothDisconnectChange: (Boolean) -> Unit,
    onPauseDuringCallsChange: (Boolean) -> Unit,
    onVoiceButtonClick: () -> Unit,
    onQuickVoiceCommand: (String) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestBatteryOptimizationExemption: () -> Unit,
    onSaveCustomScene: (String) -> SaveSceneResult,
    onLoadCustomScene: (CustomScene) -> Unit,
    onDeleteCustomScene: (CustomScene) -> Unit
) {
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showSaveSceneDialog by remember { mutableStateOf(false) }
    var showLoadSceneSheet by remember { mutableStateOf(false) }
    var blackoutMode by remember { mutableStateOf(false) }
    var batteryBannerDismissed by remember { mutableStateOf(false) }
    var previousNonZeroVolume by remember { mutableStateOf(0.72f) }

    val primaryActiveSound = playbackState.activeMix.keys.firstOrNull()
    val heroAccent = resolveSoundAccent(
        sound = primaryActiveSound,
        customX = playbackState.customNoiseX,
        customY = playbackState.customNoiseY,
        rainmakerConfig = playbackState.rainmakerConfig
    )

    val handleMasterVolumeChange: (Float) -> Unit = { vol ->
        if (vol > 0.01f) previousNonZeroVolume = vol
        onMasterVolumeChange(vol)
    }
    val handleToggleMute: () -> Unit = {
        if (playbackState.masterVolume > 0.01f) {
            previousNonZeroVolume = playbackState.masterVolume
            onMasterVolumeChange(0f)
        } else {
            onMasterVolumeChange(previousNonZeroVolume.coerceAtLeast(0.25f))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNightBg)
    ) {
        val metrics = remember(maxWidth) { ResponsiveUiMetrics.fromWidth(maxWidth) }
        val singleColumnListState = rememberLazyListState()
        val leftColumnListState = rememberLazyListState()
        val rightColumnListState = rememberLazyListState()

        Scaffold(
            containerColor = DeepNightBg,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeepNightBg),
                    contentAlignment = Alignment.Center
                ) {
                    TopHeaderBar(
                        audioOutput = playbackState.audioOutput,
                        sleepTimerRemainingSec = playbackState.sleepTimerRemainingSec,
                        heroAccent = heroAccent,
                        metrics = metrics,
                        onBluetoothClick = onOpenBluetoothSettings,
                        onBlackoutClick = { blackoutMode = true },
                        onSettingsClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .widthIn(max = metrics.contentMaxWidth)
                            .fillMaxWidth()
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepNightBg)
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                if (metrics.isTwoColumn) {
                    // Wide foldable / tablet two-column split with independent scrolling per column
                    Row(
                        modifier = Modifier
                            .widthIn(max = metrics.contentMaxWidth)
                            .fillMaxSize()
                            .padding(horizontal = metrics.horizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(metrics.sectionGap + 4.dp)
                    ) {
                        // Left column: Custom Scene bar, Playback deck, volume, voice & collapsible Color Noise pad
                        LazyColumn(
                            state = leftColumnListState,
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
                        ) {
                            if (!isIgnoringBatteryOptimizations && !batteryBannerDismissed) {
                                item(key = "battery_banner") {
                                    BatteryReliabilityBanner(
                                        metrics = metrics,
                                        onEnable = onRequestBatteryOptimizationExemption,
                                        onDismiss = { batteryBannerDismissed = true }
                                    )
                                }
                            }

                            item(key = "custom_scene_bar") {
                                CustomSceneActionBar(
                                    savedCount = playbackState.customScenes.size,
                                    activeSceneName = playbackState.activeSceneName,
                                    canSave = playbackState.activeMix.isNotEmpty(),
                                    accent = heroAccent,
                                    metrics = metrics,
                                    onSaveClick = { showSaveSceneDialog = true },
                                    onLoadClick = { showLoadSceneSheet = true }
                                )
                            }

                            item(key = "playback_deck") {
                                PlaybackControlDeck(
                                    playbackState = playbackState,
                                    voiceState = voiceState,
                                    accent = heroAccent,
                                    metrics = metrics,
                                    onTogglePlayback = onTogglePlayback,
                                    onVoiceButtonClick = onVoiceButtonClick,
                                    onQuickVoiceCommand = onQuickVoiceCommand,
                                    onVolumeChange = handleMasterVolumeChange,
                                    onToggleMute = handleToggleMute,
                                    onMixWithOtherAppsChange = onMixWithOtherAppsChange
                                )
                            }

                            item(key = "color_noise_panel") {
                                val sound = AmbientSound.CUSTOM_NOISE
                                val activeVol = playbackState.activeMix[sound]
                                ColorNoisePanel(
                                    isSelected = activeVol != null,
                                    isPlaying = playbackState.isPlaying && activeVol != null,
                                    mixVolume = activeVol ?: sound.defaultMixVolume,
                                    customNoiseX = playbackState.customNoiseX,
                                    customNoiseY = playbackState.customNoiseY,
                                    metrics = metrics,
                                    onToggle = { onToggleSound(sound) },
                                    onSolo = { onPlaySolo(sound) },
                                    onVolumeChange = { onSoundVolumeChange(sound, it) },
                                    onCustomNoiseVectorChange = onCustomNoiseVectorChange
                                )
                            }

                            item(key = "left_bottom_spacer") {
                                Spacer(
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .height(20.dp)
                                )
                            }
                        }

                        // Right column: Nature Ambiance & Travel Ambience panels with independent scroll
                        LazyColumn(
                            state = rightColumnListState,
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
                        ) {
                            item(key = "nature_ambiance_panel") {
                                SoundCategoryPanel(
                                    title = "Nature Ambiance",
                                    idleSubtitle = "Brook, Blizzard, Campfire, Crickets, Ocean & Rainmaker",
                                    categoryIcon = Icons.Rounded.Forest,
                                    defaultAccent = Color(0xFF34D399),
                                    sounds = AmbientSound.natureSounds,
                                    playbackState = playbackState,
                                    metrics = metrics,
                                    onToggleSound = onToggleSound,
                                    onPlaySolo = onPlaySolo,
                                    onSoundVolumeChange = onSoundVolumeChange,
                                    onCricketSpeedChange = onCricketSpeedChange,
                                    onCricketMixChange = onCricketMixChange,
                                    onAirplaneChimesChange = onAirplaneChimesChange,
                                    onBrookConfigChange = onBrookConfigChange,
                                    onRainmakerConfigChange = onRainmakerConfigChange
                                )
                            }

                            item(key = "travel_ambience_panel") {
                                SoundCategoryPanel(
                                    title = "Travel Ambience",
                                    idleSubtitle = "Airplane Cabin, Boat Ride, Car Ride & Train Ride",
                                    categoryIcon = Icons.Rounded.Commute,
                                    defaultAccent = Color(0xFF60A5FA),
                                    sounds = AmbientSound.travelSounds,
                                    playbackState = playbackState,
                                    metrics = metrics,
                                    onToggleSound = onToggleSound,
                                    onPlaySolo = onPlaySolo,
                                    onSoundVolumeChange = onSoundVolumeChange,
                                    onCricketSpeedChange = onCricketSpeedChange,
                                    onCricketMixChange = onCricketMixChange,
                                    onAirplaneChimesChange = onAirplaneChimesChange,
                                    onBrookConfigChange = onBrookConfigChange,
                                    onRainmakerConfigChange = onRainmakerConfigChange
                                )
                            }

                            item(key = "right_bottom_spacer") {
                                Spacer(
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .height(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Phone / narrow portrait single-column layout
                    LazyColumn(
                        state = singleColumnListState,
                        modifier = Modifier
                            .widthIn(max = metrics.contentMaxWidth)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = metrics.horizontalPadding,
                            vertical = 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
                    ) {
                        if (!isIgnoringBatteryOptimizations && !batteryBannerDismissed) {
                            item(key = "battery_banner") {
                                BatteryReliabilityBanner(
                                    metrics = metrics,
                                    onEnable = onRequestBatteryOptimizationExemption,
                                    onDismiss = { batteryBannerDismissed = true }
                                )
                            }
                        }

                        // Custom Scene save/load bar right above the main controls
                        item(key = "custom_scene_bar") {
                            CustomSceneActionBar(
                                savedCount = playbackState.customScenes.size,
                                activeSceneName = playbackState.activeSceneName,
                                canSave = playbackState.activeMix.isNotEmpty(),
                                accent = heroAccent,
                                metrics = metrics,
                                onSaveClick = { showSaveSceneDialog = true },
                                onLoadClick = { showLoadSceneSheet = true }
                            )
                        }

                        // Unified Playback, Voice & Background Volume Control Deck
                        item(key = "playback_deck") {
                            PlaybackControlDeck(
                                playbackState = playbackState,
                                voiceState = voiceState,
                                accent = heroAccent,
                                metrics = metrics,
                                onTogglePlayback = onTogglePlayback,
                                onVoiceButtonClick = onVoiceButtonClick,
                                onQuickVoiceCommand = onQuickVoiceCommand,
                                onVolumeChange = handleMasterVolumeChange,
                                onToggleMute = handleToggleMute,
                                onMixWithOtherAppsChange = onMixWithOtherAppsChange
                            )
                        }

                        // 1. Color Noise (collapses cleanly when unselected for effortless scrolling)
                        item(key = "color_noise_panel") {
                            val sound = AmbientSound.CUSTOM_NOISE
                            val activeVol = playbackState.activeMix[sound]
                            ColorNoisePanel(
                                isSelected = activeVol != null,
                                isPlaying = playbackState.isPlaying && activeVol != null,
                                mixVolume = activeVol ?: sound.defaultMixVolume,
                                customNoiseX = playbackState.customNoiseX,
                                customNoiseY = playbackState.customNoiseY,
                                metrics = metrics,
                                onToggle = { onToggleSound(sound) },
                                onSolo = { onPlaySolo(sound) },
                                onVolumeChange = { onSoundVolumeChange(sound, it) },
                                onCustomNoiseVectorChange = onCustomNoiseVectorChange
                            )
                        }

                        // 2. Unified Nature Ambiance panel
                        item(key = "nature_ambiance_panel") {
                            SoundCategoryPanel(
                                title = "Nature Ambiance",
                                idleSubtitle = "Brook, Blizzard, Campfire, Crickets, Ocean & Rainmaker",
                                categoryIcon = Icons.Rounded.Forest,
                                defaultAccent = Color(0xFF34D399),
                                sounds = AmbientSound.natureSounds,
                                playbackState = playbackState,
                                metrics = metrics,
                                onToggleSound = onToggleSound,
                                onPlaySolo = onPlaySolo,
                                onSoundVolumeChange = onSoundVolumeChange,
                                onCricketSpeedChange = onCricketSpeedChange,
                                onCricketMixChange = onCricketMixChange,
                                onAirplaneChimesChange = onAirplaneChimesChange,
                                onBrookConfigChange = onBrookConfigChange,
                                onRainmakerConfigChange = onRainmakerConfigChange
                            )
                        }

                        // 3. Unified Travel Ambience panel
                        item(key = "travel_ambience_panel") {
                            SoundCategoryPanel(
                                title = "Travel Ambience",
                                idleSubtitle = "Airplane Cabin, Boat Ride, Car Ride & Train Ride",
                                categoryIcon = Icons.Rounded.Commute,
                                defaultAccent = Color(0xFF60A5FA),
                                sounds = AmbientSound.travelSounds,
                                playbackState = playbackState,
                                metrics = metrics,
                                onToggleSound = onToggleSound,
                                onPlaySolo = onPlaySolo,
                                onSoundVolumeChange = onSoundVolumeChange,
                                onCricketSpeedChange = onCricketSpeedChange,
                                onCricketMixChange = onCricketMixChange,
                                onAirplaneChimesChange = onAirplaneChimesChange,
                                onBrookConfigChange = onBrookConfigChange,
                                onRainmakerConfigChange = onRainmakerConfigChange
                            )
                        }

                        item(key = "bottom_spacer") {
                            Spacer(
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .height(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showSaveSceneDialog) {
            SaveCustomSceneDialog(
                playbackState = playbackState,
                accent = heroAccent,
                onSave = { name ->
                    val res = onSaveCustomScene(name)
                    if (res is SaveSceneResult.Saved) {
                        showSaveSceneDialog = false
                    }
                    res
                },
                onDismiss = { showSaveSceneDialog = false }
            )
        }

        if (showLoadSceneSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showLoadSceneSheet = false },
                sheetState = sheetState,
                containerColor = CardSurface
            ) {
                LoadCustomSceneSheet(
                    scenes = playbackState.customScenes,
                    activeSceneId = playbackState.activeSceneId,
                    accent = heroAccent,
                    onSelectScene = { scene ->
                        onLoadCustomScene(scene)
                        showLoadSceneSheet = false
                    },
                    onDeleteScene = { scene ->
                        onDeleteCustomScene(scene)
                        if (playbackState.customScenes.size <= 1) {
                            showLoadSceneSheet = false
                        }
                    },
                    onClose = { showLoadSceneSheet = false }
                )
            }
        }

        if (showSettingsSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = sheetState,
                containerColor = CardSurface
            ) {
                SettingsAndReliabilitySheet(
                    playbackState = playbackState,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    onMixWithOtherAppsChange = onMixWithOtherAppsChange,
                    onPauseOnBluetoothDisconnectChange = onPauseOnBluetoothDisconnectChange,
                    onPauseDuringCallsChange = onPauseDuringCallsChange,
                    onSetSleepTimer = onSetSleepTimer,
                    onOpenBluetoothSettings = onOpenBluetoothSettings,
                    onRequestBatteryOptimizationExemption = onRequestBatteryOptimizationExemption,
                    onOpenTroubleshootingLog = { showLogDialog = true },
                    onClose = { showSettingsSheet = false }
                )
            }
        }

        if (showLogDialog) {
            TroubleshootingLogDialog(
                playbackLog = playbackState.playbackLog,
                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                onClear = { PlaybackStateStore.clearLog() },
                onDismiss = { showLogDialog = false }
            )
        }

        // Pure OLED #000000 Blackout Overlay
        AnimatedVisibility(
            visible = blackoutMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { blackoutMode = false },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = playbackState.activeSummary,
                        color = Color(0xFF283142),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "OLED Dark Screen • Tap anywhere to wake",
                        color = Color(0xFF181E2B),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun TopHeaderBar(
    audioOutput: AudioOutputInfo,
    sleepTimerRemainingSec: Long?,
    heroAccent: Color,
    metrics: ResponsiveUiMetrics,
    onBluetoothClick: () -> Unit,
    onBlackoutClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val btGlowColor = if (audioOutput.isBluetooth) BluetoothGlowBlue else PhoneAudioRed
    val btIconTint = if (audioOutput.isBluetooth) Color(0xFF60A5FA) else Color(0xFFFCA5A5)
    val btBgColor = if (audioOutput.isBluetooth) Color(0xFF0A1B47) else Color(0xFF2A090C)
    val buttonSize = if (metrics.isCompact) 36.dp else 40.dp
    val btSize = if (metrics.isCompact) 38.dp else 42.dp

    Row(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = metrics.horizontalPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (metrics.isCompact) 34.dp else 38.dp)
                    .steadyRgbGlow(
                        color = heroAccent,
                        enabled = true,
                        cornerRadius = 19.dp,
                        blurRadius = 12.dp,
                        alpha = 0.34f
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                heroAccent.copy(alpha = 0.22f),
                                Color(0xFF0D111A)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = heroAccent,
                    modifier = Modifier.size(if (metrics.isCompact) 18.dp else 20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "AmbientFlow",
                    style = if (metrics.isCompact) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sleepTimerRemainingSec != null) {
                    val mins = sleepTimerRemainingSec / 60
                    val secs = sleepTimerRemainingSec % 60
                    Text(
                        text = "Sleep timer • ${mins}m ${secs.toString().padStart(2, '0')}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = NightMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = if (audioOutput.isBluetooth) audioOutput.deviceName else "Phone Audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (audioOutput.isBluetooth) Color(0xFF60A5FA) else TextDimmed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Upper-right controls: Glowing Bluetooth indicator (Red = Phone, Deep Blue = Bluetooth), Dark Screen, Settings
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (metrics.isCompact) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBluetoothClick,
                shape = CircleShape,
                color = btBgColor,
                border = BorderStroke(
                    1.25.dp,
                    if (audioOutput.isBluetooth) BluetoothDeepBlue else PhoneAudioRed.copy(alpha = 0.88f)
                ),
                modifier = Modifier
                    .size(btSize)
                    .steadyRgbGlow(
                        color = btGlowColor,
                        enabled = true,
                        cornerRadius = 21.dp,
                        blurRadius = 15.dp,
                        spread = 0.75.dp,
                        alpha = 0.68f
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (audioOutput.isBluetooth) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                        contentDescription = if (audioOutput.isBluetooth) {
                            "Bluetooth Audio Connected: ${audioOutput.deviceName}"
                        } else {
                            "Phone Audio — Tap for Bluetooth Settings"
                        },
                        tint = btIconTint,
                        modifier = Modifier.size(if (metrics.isCompact) 18.dp else 20.dp)
                    )
                }
            }

            FilledTonalIconButton(
                onClick = onBlackoutClick,
                modifier = Modifier.size(buttonSize),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = CardSurface,
                    contentColor = TextSecondary
                )
            ) {
                Icon(
                    Icons.Rounded.DarkMode,
                    contentDescription = "OLED Dark Screen",
                    modifier = Modifier.size(18.dp)
                )
            }

            FilledTonalIconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(buttonSize),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = CardSurface,
                    contentColor = TextSecondary
                )
            ) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings & Reliability",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BatteryReliabilityBanner(
    metrics: ResponsiveUiMetrics,
    onEnable: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF130F07),
        border = BorderStroke(0.8.dp, Color(0xFF523F1B))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.cardPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.BatteryAlert,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Unrestricted background playback",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Open App Info → Battery → Unrestricted so audio plays reliably all night.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onEnable,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Settings", fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomSceneActionBar(
    savedCount: Int,
    activeSceneName: String?,
    canSave: Boolean,
    accent: Color,
    metrics: ResponsiveUiMetrics,
    onSaveClick: () -> Unit,
    onLoadClick: () -> Unit
) {
    val hasSavedScenes = savedCount > 0
    val buttonHeight = if (metrics.isCompact) 38.dp else 40.dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (activeSceneName != null) accent.copy(alpha = 0.42f) else SubtleBorder.copy(alpha = 0.72f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.cardPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "CUSTOM SCENE",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.1.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (!activeSceneName.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(0.7.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = activeSceneName,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$savedCount / ${CustomSceneManager.MAX_SCENES}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasSavedScenes) TextSecondary else TextDimmed,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onSaveClick,
                    enabled = canSave,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accent.copy(alpha = 0.16f),
                        contentColor = TextPrimary,
                        disabledContainerColor = Color(0xFF0A0C12),
                        disabledContentColor = TextDimmed.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        0.8.dp,
                        if (canSave) accent.copy(alpha = 0.48f) else SubtleBorder.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(buttonHeight)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        tint = if (canSave) accent else TextDimmed.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save Scene",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                FilledTonalButton(
                    onClick = onLoadClick,
                    enabled = hasSavedScenes,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CardSurfaceElevated,
                        contentColor = TextPrimary,
                        disabledContainerColor = Color(0xFF0A0C12),
                        disabledContentColor = TextDimmed.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        0.8.dp,
                        if (hasSavedScenes) SubtleBorder else SubtleBorder.copy(alpha = 0.32f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(buttonHeight)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmarks,
                        contentDescription = null,
                        tint = if (hasSavedScenes) TextPrimary else TextDimmed.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Load Scene",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackControlDeck(
    playbackState: PlaybackUiState,
    voiceState: VoiceUiState,
    accent: Color,
    metrics: ResponsiveUiMetrics,
    onTogglePlayback: () -> Unit,
    onVoiceButtonClick: () -> Unit,
    onQuickVoiceCommand: (String) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onMixWithOtherAppsChange: (Boolean) -> Unit
) {
    val animatedRms by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) (playbackState.rmsLevel * 3.2f).coerceIn(0.18f, 1f) else 0.08f,
        label = "rmsLevel"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CardSurface,
        border = BorderStroke(
            width = if (playbackState.isPlaying) 1.25.dp else 0.8.dp,
            color = if (playbackState.isPlaying) accent.copy(alpha = 0.68f) else SubtleBorder.copy(alpha = 0.75f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .steadyRgbGlow(
                color = accent,
                enabled = playbackState.isPlaying,
                cornerRadius = 22.dp,
                blurRadius = 20.dp,
                spread = 1.dp,
                alpha = 0.30f
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (playbackState.isPlaying) {
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(metrics.cardPadding)
            ) {
                // Top status row: live dot + status + active summary + Mix mode chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (playbackState.isPlaying) accent else TextDimmed)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (playbackState.isPlaying) "NOW PLAYING" else "READY",
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 1.2.sp,
                                color = if (playbackState.isPlaying) accent else TextDimmed
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = playbackState.activeSummary,
                            style = if (metrics.isCompact) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.headlineSmall
                            },
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Compact Mix with Other Apps toggle pill right in the deck header
                        Surface(
                            onClick = { onMixWithOtherAppsChange(!playbackState.mixWithOtherApps) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (playbackState.mixWithOtherApps) {
                                NightMint.copy(alpha = 0.14f)
                            } else {
                                IdleTileSurface
                            },
                            border = BorderStroke(
                                0.8.dp,
                                if (playbackState.mixWithOtherApps) {
                                    NightMint.copy(alpha = 0.50f)
                                } else {
                                    SubtleBorder.copy(alpha = 0.7f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = "Mix with other apps",
                                    tint = if (playbackState.mixWithOtherApps) NightMint else TextDimmed,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (playbackState.mixWithOtherApps) "Mix On" else "Exclusive",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (playbackState.mixWithOtherApps) NightMint else TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (playbackState.isPlaying) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.height(18.dp)
                            ) {
                                val weights = listOf(0.55f, 0.95f, 0.72f, 1.0f, 0.6f)
                                weights.forEach { w ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height((5 + (13 * animatedRms * w)).dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(accent.copy(alpha = 0.88f))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Start/Stop & Voice controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTogglePlayback,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(metrics.actionButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (playbackState.isPlaying) Color(0xFF171C28) else accent,
                            contentColor = if (playbackState.isPlaying) TextPrimary else Color(0xFF04080F)
                        )
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (playbackState.isPlaying) "Stop" else "Start",
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = onVoiceButtonClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(metrics.actionButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (voiceState.isListening) PhoneAudioRed else IdleTileSurface,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (voiceState.isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Direct Voice Control",
                            tint = if (voiceState.isListening) Color.White else accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (voiceState.isListening) "Listening" else "Voice",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Contextual voice status & quick commands (only shown when listening or after voice feedback)
                val statusMessage = when {
                    voiceState.isListening && voiceState.partialTranscript.isNotBlank() ->
                        "Heard: \"${voiceState.partialTranscript}\""
                    voiceState.isListening ->
                        "Try \"Play campfire\", \"Play rainmaker\", \"Play train\", or \"Stop\""
                    !voiceState.errorMessage.isNullOrBlank() -> voiceState.errorMessage
                    !playbackState.lastVoiceFeedback.isNullOrBlank() -> playbackState.lastVoiceFeedback
                    else -> null
                }

                AnimatedVisibility(
                    visible = statusMessage != null || voiceState.isListening,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        if (statusMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = InsetTraySurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (voiceState.errorMessage != null) Color(0xFFFCA5A5) else accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (voiceState.isListening) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val quickCommands = remember {
                                listOf(
                                    "Play campfire",
                                    "Play rainmaker",
                                    "Play crickets",
                                    "Play train",
                                    "Play boat",
                                    "Play car",
                                    "Play airplane",
                                    "Play blizzard",
                                    "Play babbling brook",
                                    "Play white noise"
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(quickCommands) { phrase ->
                                    Surface(
                                        onClick = { onQuickVoiceCommand(phrase) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = IdleTileSurface,
                                        border = BorderStroke(0.75.dp, SubtleBorder.copy(alpha = 0.7f))
                                    ) {
                                        Text(
                                            text = "\"$phrase\"",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = SubtleBorder.copy(alpha = 0.45f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                )

                // Clean inline Background Volume control (independent of Spotify, YouTube, podcasts)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Background Volume",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${(playbackState.masterVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (playbackState.masterVolume <= 0.01f) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = "Mute background volume",
                            tint = if (playbackState.masterVolume <= 0.01f) TextDimmed else accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Slider(
                        value = playbackState.masterVolume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = SubtleBorder
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorNoisePanel(
    isSelected: Boolean,
    isPlaying: Boolean,
    mixVolume: Float,
    customNoiseX: Float,
    customNoiseY: Float,
    metrics: ResponsiveUiMetrics,
    onToggle: () -> Unit,
    onSolo: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onCustomNoiseVectorChange: (Float, Float) -> Unit
) {
    val sound = AmbientSound.CUSTOM_NOISE
    val accent = Color(CustomNoiseSpectrum.colorArgb(customNoiseX, customNoiseY))
    val spectrumLabel = CustomNoiseSpectrum.describe(customNoiseX, customNoiseY)
    val contentDimAlpha = if (isSelected) 1f else 0.62f
    var padExpanded by remember(isSelected) { mutableStateOf(isSelected) }

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(22.dp),
        color = if (isSelected) CardSurfaceElevated else CardSurfaceDim,
        border = BorderStroke(
            width = if (isSelected) 1.25.dp else 0.8.dp,
            color = if (isSelected) accent.copy(alpha = 0.88f) else SubtleBorder.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .steadyRgbGlow(
                color = accent,
                enabled = isSelected,
                cornerRadius = 22.dp,
                blurRadius = 20.dp,
                spread = 1.dp,
                alpha = 0.50f
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) {
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(metrics.cardPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(contentDimAlpha),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(metrics.iconBadgeSize)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = if (isSelected) 0.22f else 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = soundIcon(sound),
                            contentDescription = null,
                            tint = if (isSelected) accent else accent.copy(alpha = 0.72f),
                            modifier = Modifier.size(if (metrics.isCompact) 20.dp else 22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = sound.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                color = if (isSelected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPlaying) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = accent.copy(alpha = 0.20f),
                                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.60f))
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = if (isSelected) 0.95f else 0.65f))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSelected) spectrumLabel else "$spectrumLabel • Tap to select",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) TextSecondary else TextDimmed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (isSelected) {
                        OutlinedButton(
                            onClick = onSolo,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "Solo",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { padExpanded = !padExpanded },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (padExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = if (padExpanded) "Collapse Color Noise pad" else "Expand Color Noise pad",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Select to expand Color Noise pad",
                            tint = TextDimmed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Spectrum pad collapses completely when unselected (or tucked via chevron) so vertical swiping is effortless
                AnimatedVisibility(
                    visible = isSelected && padExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                    ) {
                        CustomNoiseVectorPad(
                            x = customNoiseX,
                            y = customNoiseY,
                            isHighlighted = isSelected,
                            padHeight = metrics.padHeight,
                            onVectorChange = { nx, ny ->
                                onCustomNoiseVectorChange(nx, ny)
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Layer Mix Level",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "${(mixVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Slider(
                            value = mixVolume,
                            onValueChange = onVolumeChange,
                            valueRange = 0.05f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = SubtleBorder
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundCategoryPanel(
    title: String,
    idleSubtitle: String,
    categoryIcon: ImageVector,
    defaultAccent: Color,
    sounds: List<AmbientSound>,
    playbackState: PlaybackUiState,
    metrics: ResponsiveUiMetrics,
    onToggleSound: (AmbientSound) -> Unit,
    onPlaySolo: (AmbientSound) -> Unit,
    onSoundVolumeChange: (AmbientSound, Float) -> Unit,
    onCricketSpeedChange: (Float) -> Unit,
    onCricketMixChange: (CricketMixPreset) -> Unit,
    onAirplaneChimesChange: (Boolean) -> Unit,
    onBrookConfigChange: (BrookConfig) -> Unit,
    onRainmakerConfigChange: (RainmakerConfig) -> Unit
) {
    val activeSounds = sounds.filter { playbackState.activeMix.containsKey(it) }
    val hasActive = activeSounds.isNotEmpty()
    val isPlayingCategory = playbackState.isPlaying && hasActive
    val primarySound = activeSounds.firstOrNull()
    val panelAccent = if (primarySound != null) {
        resolveSoundAccent(
            sound = primarySound,
            customX = playbackState.customNoiseX,
            customY = playbackState.customNoiseY,
            rainmakerConfig = playbackState.rainmakerConfig
        )
    } else {
        defaultAccent
    }
    val headerSubtitle = if (hasActive) {
        activeSounds.joinToString(" • ") { it.displayName }
    } else {
        idleSubtitle
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (hasActive) CardSurfaceElevated else CardSurfaceDim,
        border = BorderStroke(
            width = if (hasActive) 1.25.dp else 0.8.dp,
            color = if (hasActive) panelAccent.copy(alpha = 0.85f) else SubtleBorder.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .steadyRgbGlow(
                color = panelAccent,
                enabled = hasActive,
                cornerRadius = 22.dp,
                blurRadius = 20.dp,
                spread = 1.dp,
                alpha = 0.46f
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (hasActive) {
                        Brush.verticalGradient(
                            listOf(
                                panelAccent.copy(alpha = 0.09f),
                                Color.Transparent
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(metrics.cardPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (hasActive) 1f else 0.72f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(metrics.iconBadgeSize)
                            .clip(RoundedCornerShape(12.dp))
                            .background(panelAccent.copy(alpha = if (hasActive) 0.22f else 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = null,
                            tint = if (hasActive) panelAccent else panelAccent.copy(alpha = 0.75f),
                            modifier = Modifier.size(if (metrics.isCompact) 20.dp else 22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (hasActive) FontWeight.Medium else FontWeight.Normal,
                                color = if (hasActive) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPlayingCategory) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = panelAccent.copy(alpha = 0.20f),
                                    border = BorderStroke(0.75.dp, panelAccent.copy(alpha = 0.60f))
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = panelAccent,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasActive) TextSecondary else TextDimmed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Responsive 2-column (phones) or 3-column (foldables/tablets) grid of sound tiles
                val tileVerticalPadding = if (metrics.isCompact) 9.dp else 11.dp
                val tileHorizontalPadding = if (metrics.isCompact) 9.dp else 11.dp
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sounds.chunked(metrics.categoryColumns).forEach { rowSounds ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSounds.forEach { sound ->
                                val isSelected = playbackState.activeMix.containsKey(sound)
                                val tileAccent = resolveSoundAccent(
                                    sound = sound,
                                    customX = playbackState.customNoiseX,
                                    customY = playbackState.customNoiseY,
                                    rainmakerConfig = playbackState.rainmakerConfig
                                )
                                Surface(
                                    onClick = { onToggleSound(sound) },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (isSelected) {
                                        tileAccent.copy(alpha = 0.14f)
                                    } else {
                                        IdleTileSurface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.25.dp else 0.75.dp,
                                        color = if (isSelected) {
                                            tileAccent.copy(alpha = 0.88f)
                                        } else {
                                            SubtleBorder.copy(alpha = 0.50f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .steadyRgbGlow(
                                            color = tileAccent,
                                            enabled = isSelected,
                                            cornerRadius = 13.dp,
                                            blurRadius = 10.dp,
                                            spread = 0.4.dp,
                                            alpha = 0.36f
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                horizontal = tileHorizontalPadding,
                                                vertical = tileVerticalPadding
                                            )
                                            .alpha(if (isSelected) 1f else 0.62f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = soundIcon(sound),
                                            contentDescription = null,
                                            tint = if (isSelected) tileAccent else tileAccent.copy(alpha = 0.72f),
                                            modifier = Modifier.size(if (metrics.isCompact) 17.dp else 18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(if (metrics.isCompact) 6.dp else 8.dp))
                                        Text(
                                            text = sound.displayName,
                                            style = if (metrics.isCompact) {
                                                MaterialTheme.typography.labelMedium
                                            } else {
                                                MaterialTheme.typography.labelLarge
                                            },
                                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                            color = if (isSelected) TextPrimary else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(metrics.categoryColumns - rowSounds.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Refined inset control tray for each active sound in this panel
                AnimatedVisibility(
                    visible = activeSounds.isNotEmpty(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activeSounds.forEach { sound ->
                            val soundAccent = resolveSoundAccent(
                                sound = sound,
                                customX = playbackState.customNoiseX,
                                customY = playbackState.customNoiseY,
                                rainmakerConfig = playbackState.rainmakerConfig
                            )
                            val mixVol = playbackState.activeMix[sound] ?: sound.defaultMixVolume
                            val subtitle = dynamicSoundSubtitle(
                                sound = sound,
                                customNoiseX = playbackState.customNoiseX,
                                customNoiseY = playbackState.customNoiseY,
                                cricketSpeed = playbackState.cricketSpeed,
                                cricketMix = playbackState.cricketMix,
                                airplaneChimesEnabled = playbackState.airplaneChimesEnabled,
                                brookConfig = playbackState.brookConfig,
                                rainmakerConfig = playbackState.rainmakerConfig
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = InsetTraySurface,
                                border = BorderStroke(0.75.dp, soundAccent.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = soundIcon(sound),
                                            contentDescription = null,
                                            tint = soundAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sound.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { onPlaySolo(sound) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(0.8.dp, soundAccent.copy(alpha = 0.50f))
                                        ) {
                                            Text(
                                                text = "Solo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    SoundInlineControls(
                                        sound = sound,
                                        accent = soundAccent,
                                        mixVolume = mixVol,
                                        cricketSpeed = playbackState.cricketSpeed,
                                        cricketMix = playbackState.cricketMix,
                                        airplaneChimesEnabled = playbackState.airplaneChimesEnabled,
                                        brookConfig = playbackState.brookConfig,
                                        rainmakerConfig = playbackState.rainmakerConfig,
                                        onVolumeChange = { onSoundVolumeChange(sound, it) },
                                        onCricketSpeedChange = onCricketSpeedChange,
                                        onCricketMixChange = onCricketMixChange,
                                        onAirplaneChimesChange = onAirplaneChimesChange,
                                        onBrookConfigChange = onBrookConfigChange,
                                        onRainmakerConfigChange = onRainmakerConfigChange
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dynamicSoundSubtitle(
    sound: AmbientSound,
    customNoiseX: Float,
    customNoiseY: Float,
    cricketSpeed: Float,
    cricketMix: CricketMixPreset,
    airplaneChimesEnabled: Boolean,
    brookConfig: BrookConfig,
    rainmakerConfig: RainmakerConfig
): String = when (sound) {
    AmbientSound.AIRPLANE ->
        if (airplaneChimesEnabled) {
            "Real in-flight cabin audio • Occasional Chimes On"
        } else {
            "Real in-flight cabin audio • Occasional Chimes Off"
        }
    AmbientSound.BABBLING_BROOK -> {
        val active = buildList {
            if (brookConfig.brookEnabled) add("Brook")
            if (brookConfig.birdsEnabled) add("Occasional Soft Birds")
        }
        if (active.isEmpty()) "All layers toggled off" else active.joinToString(" + ")
    }
    AmbientSound.CRICKETS -> {
        val voiceWord = if (cricketMix.voiceCount == 1) "voice" else "voices"
        "${cricketMix.displayName} (${cricketMix.voiceCount} $voiceWord) • ${CricketSpeedScale.label(cricketSpeed)}"
    }
    AmbientSound.CUSTOM_NOISE ->
        CustomNoiseSpectrum.describe(customNoiseX, customNoiseY)
    AmbientSound.RAINMAKER -> {
        val layers = buildList {
            if (rainmakerConfig.rainEnabled) add(rainmakerConfig.rainType.displayName)
            if (rainmakerConfig.windEnabled) add("Wind")
            if (rainmakerConfig.thunderEnabled) add("Occasional Thunder")
        }
        if (layers.isEmpty()) "All layers toggled off" else layers.joinToString(" • ")
    }
    else -> sound.subtitle
}

@Composable
private fun SoundInlineControls(
    sound: AmbientSound,
    accent: Color,
    mixVolume: Float,
    cricketSpeed: Float,
    cricketMix: CricketMixPreset,
    airplaneChimesEnabled: Boolean,
    brookConfig: BrookConfig,
    rainmakerConfig: RainmakerConfig,
    onVolumeChange: (Float) -> Unit,
    onCricketSpeedChange: (Float) -> Unit,
    onCricketMixChange: (CricketMixPreset) -> Unit,
    onAirplaneChimesChange: (Boolean) -> Unit,
    onBrookConfigChange: (BrookConfig) -> Unit,
    onRainmakerConfigChange: (RainmakerConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        HorizontalDivider(
            color = SubtleBorder.copy(alpha = 0.45f),
            thickness = 0.6.dp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        // Soundscape-specific inline controls rendered directly inside the inset tray
        when (sound) {
            AmbientSound.AIRPLANE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (airplaneChimesEnabled) accent else TextDimmed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Occasional Cabin Chimes",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Normal,
                                color = TextPrimary
                            )
                            Text(
                                text = "Occasional overhead seatbelt & crew chimes",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = airplaneChimesEnabled,
                        onCheckedChange = onAirplaneChimesChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF04080F),
                            checkedTrackColor = accent
                        )
                    )
                }
                HorizontalDivider(
                    color = SubtleBorder.copy(alpha = 0.40f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            AmbientSound.BABBLING_BROOK -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LayerSliderControl(
                        icon = Icons.Rounded.Water,
                        title = "Brook Stream",
                        subtitle = "Continuous woodland water flow",
                        checked = brookConfig.brookEnabled,
                        intensity = brookConfig.brookIntensity,
                        accent = accent,
                        onCheckedChange = {
                            onBrookConfigChange(brookConfig.copy(brookEnabled = it))
                        },
                        onIntensityChange = {
                            onBrookConfigChange(brookConfig.copy(brookIntensity = it))
                        }
                    )
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.40f), thickness = 0.6.dp)
                    LayerSliderControl(
                        icon = Icons.Rounded.MusicNote,
                        title = "Soft Bird Chirps",
                        subtitle = "Occasional soft woodland bird chirps",
                        checked = brookConfig.birdsEnabled,
                        intensity = brookConfig.birdsIntensity,
                        accent = Color(0xFF86EFAC),
                        onCheckedChange = {
                            onBrookConfigChange(brookConfig.copy(birdsEnabled = it))
                        },
                        onIntensityChange = {
                            onBrookConfigChange(brookConfig.copy(birdsIntensity = it))
                        }
                    )
                }
                HorizontalDivider(
                    color = SubtleBorder.copy(alpha = 0.40f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            AmbientSound.CRICKETS -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cricket Voices",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                color = TextSecondary
                            )
                            Text(
                                text = cricketMix.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                color = accent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CricketMixPreset.entries.forEach { preset ->
                                val presetSelected = cricketMix == preset
                                val shortName = when (preset) {
                                    CricketMixPreset.SOLO -> "Solo"
                                    CricketMixPreset.FEW -> "Few"
                                    CricketMixPreset.CHORUS -> "Chorus"
                                    CricketMixPreset.FIELD -> "Field"
                                }
                                Surface(
                                    onClick = { onCricketMixChange(preset) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (presetSelected) {
                                        accent.copy(alpha = 0.18f)
                                    } else {
                                        IdleTileSurface
                                    },
                                    border = BorderStroke(
                                        width = if (presetSelected) 1.2.dp else 0.75.dp,
                                        color = if (presetSelected) accent else SubtleBorder.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = preset.voiceCount.toString(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (presetSelected) FontWeight.Medium else FontWeight.Normal,
                                            color = if (presetSelected) accent else TextPrimary
                                        )
                                        Text(
                                            text = shortName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (presetSelected) accent.copy(alpha = 0.9f) else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = cricketMix.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.40f), thickness = 0.6.dp)

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Chirp Speed",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Normal,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Steady natural rhythm tempo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = CricketSpeedScale.label(cricketSpeed),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Normal,
                                color = accent
                            )
                        }
                        Slider(
                            value = cricketSpeed,
                            onValueChange = onCricketSpeedChange,
                            valueRange = 0f..1f,
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = SubtleBorder
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Slow",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Natural",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextDimmed
                            )
                            Text(
                                text = "Fast",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = SubtleBorder.copy(alpha = 0.40f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            AmbientSound.RAINMAKER -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Rain Variety",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RainType.entries.forEach { type ->
                                val typeAccent = Color(type.accentHex)
                                val typeSelected = rainmakerConfig.rainType == type && rainmakerConfig.rainEnabled
                                Surface(
                                    onClick = {
                                        onRainmakerConfigChange(
                                            rainmakerConfig.copy(
                                                rainType = type,
                                                rainEnabled = true
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (typeSelected) {
                                        typeAccent.copy(alpha = 0.18f)
                                    } else {
                                        IdleTileSurface
                                    },
                                    border = BorderStroke(
                                        width = if (typeSelected) 1.2.dp else 0.75.dp,
                                        color = if (typeSelected) typeAccent else SubtleBorder.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = type.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (typeSelected) FontWeight.Medium else FontWeight.Normal,
                                            color = if (typeSelected) typeAccent else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.40f), thickness = 0.6.dp)

                    LayerSliderControl(
                        icon = Icons.Rounded.WaterDrop,
                        title = "Rain",
                        subtitle = when (rainmakerConfig.rainType) {
                            RainType.SOFT_PATTER -> "Gentle rainfall patter"
                            RainType.TIN_ROOF -> "Crisp raindrops on corrugated sheet metal"
                            RainType.FOREST -> "Soft rain falling on woodland canopy"
                        },
                        checked = rainmakerConfig.rainEnabled,
                        intensity = rainmakerConfig.rainIntensity,
                        accent = Color(rainmakerConfig.rainType.accentHex),
                        onCheckedChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(rainEnabled = it))
                        },
                        onIntensityChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(rainIntensity = it))
                        }
                    )

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.40f), thickness = 0.6.dp)

                    LayerSliderControl(
                        icon = Icons.Rounded.Air,
                        title = "Wind",
                        subtitle = "Soft rolling storm breeze",
                        checked = rainmakerConfig.windEnabled,
                        intensity = rainmakerConfig.windIntensity,
                        accent = Color(0xFF7DD3FC),
                        onCheckedChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(windEnabled = it))
                        },
                        onIntensityChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(windIntensity = it))
                        }
                    )

                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.40f), thickness = 0.6.dp)

                    LayerSliderControl(
                        icon = Icons.Rounded.Thunderstorm,
                        title = "Thunder",
                        subtitle = "Occasional distant rolling thunder",
                        checked = rainmakerConfig.thunderEnabled,
                        intensity = rainmakerConfig.thunderIntensity,
                        accent = Color(0xFFA78BFA),
                        onCheckedChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(thunderEnabled = it))
                        },
                        onIntensityChange = {
                            onRainmakerConfigChange(rainmakerConfig.copy(thunderIntensity = it))
                        }
                    )
                }
                HorizontalDivider(
                    color = SubtleBorder.copy(alpha = 0.40f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            else -> Unit
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (sound == AmbientSound.RAINMAKER ||
                    sound == AmbientSound.BABBLING_BROOK ||
                    sound == AmbientSound.CRICKETS
                ) {
                    "Overall Soundscape Mix"
                } else {
                    "Layer Mix Level"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "${(mixVolume * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = mixVolume,
            onValueChange = onVolumeChange,
            valueRange = 0.05f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SubtleBorder
            )
        )
    }
}

@Composable
private fun LayerSliderControl(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    intensity: Float,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    onIntensityChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accent else TextDimmed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Normal,
                        color = if (checked) TextPrimary else TextDimmed
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (checked) TextSecondary else TextDimmed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (checked) "${(intensity * 100).roundToInt()}%" else "Off",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Normal,
                    color = if (checked) accent else TextDimmed,
                    maxLines = 1,
                    softWrap = false
                )
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF04080F),
                        checkedTrackColor = accent
                    )
                )
            }
        }

        Slider(
            value = intensity,
            onValueChange = onIntensityChange,
            enabled = checked,
            valueRange = 0.05f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (checked) 1f else 0.35f),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SubtleBorder,
                disabledThumbColor = TextDimmed,
                disabledActiveTrackColor = SubtleBorder,
                disabledInactiveTrackColor = SubtleBorder.copy(alpha = 0.4f)
            )
        )
    }
}

@Composable
private fun SettingsAndReliabilitySheet(
    playbackState: PlaybackUiState,
    isIgnoringBatteryOptimizations: Boolean,
    onMixWithOtherAppsChange: (Boolean) -> Unit,
    onPauseOnBluetoothDisconnectChange: (Boolean) -> Unit,
    onPauseDuringCallsChange: (Boolean) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestBatteryOptimizationExemption: () -> Unit,
    onOpenTroubleshootingLog: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Playback, Bluetooth & Reliability",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
            }
        }

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = ArcticCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            val timerOptions = remember { listOf<Int?>(null, 15, 30, 60, 90) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(timerOptions) { mins ->
                    val selected = (mins == null && playbackState.sleepTimerRemainingSec == null)
                    FilterChip(
                        selected = selected,
                        onClick = { onSetSleepTimer(mins) },
                        label = { Text(if (mins == null) "Off" else "${mins}m", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

        ToggleRow(
            title = "Mix with other apps",
            subtitle = "Keep playing alongside Spotify, podcasts, YouTube & games",
            checked = playbackState.mixWithOtherApps,
            onCheckedChange = onMixWithOtherAppsChange
        )
        ToggleRow(
            title = "Pause when Bluetooth disconnects",
            subtitle = "Prevents audio switching loudly to phone speaker",
            checked = playbackState.pauseOnBluetoothDisconnect,
            onCheckedChange = onPauseOnBluetoothDisconnectChange
        )
        ToggleRow(
            title = "Auto-pause during phone calls",
            subtitle = "Pauses politely for calls and resumes afterward",
            checked = playbackState.pauseDuringCalls,
            onCheckedChange = onPauseDuringCallsChange
        )

        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenBluetoothSettings,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bluetooth", maxLines = 1, softWrap = false)
            }

            Button(
                onClick = onRequestBatteryOptimizationExemption,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (isIgnoringBatteryOptimizations) "Battery: Unrestricted" else "Fix Screen-Off Battery",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        OutlinedButton(
            onClick = onOpenTroubleshootingLog,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(0.8.dp, SubtleBorder),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (playbackState.playbackLog.isEmpty()) {
                    "Troubleshooting Log"
                } else {
                    "Troubleshooting Log (${playbackState.playbackLog.size})"
                },
                color = TextPrimary,
                maxLines = 1,
                softWrap = false
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = InsetTraySurface,
            border = BorderStroke(0.75.dp, SubtleBorder.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Overnight Lock-Screen & Voice Tips",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcticCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "• Lock-Screen Reliability: Ensure Battery is set to Unrestricted in Android App Info (and disable OEM auto-sleep / background limits if present) so audio never stops overnight.\n" +
                        "• Bluetooth Overnight: If Bluetooth earbuds power off while you sleep, disable \"Pause when Bluetooth disconnects\" above to keep playing.\n" +
                        "• Voice: \"Play campfire\", \"Play rainmaker\", \"Play train\", \"Play boat\", \"Play car\", \"Play crickets\", \"Play white noise\", \"Stop\"\n" +
                        "• Notification: Tap Stop/Start from the shade, or swipe away cleanly after stopping to dismiss.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Text(
            text = "AmbientFlow v2.3.2 • Phone-only controls • Android 14+",
            style = MaterialTheme.typography.labelSmall,
            color = TextDimmed,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun SaveCustomSceneDialog(
    playbackState: PlaybackUiState,
    accent: Color,
    onSave: (String) -> SaveSceneResult,
    onDismiss: () -> Unit
) {
    var sceneName by remember { mutableStateOf(playbackState.activeSceneName.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cleanName = CustomSceneManager.normalizeName(sceneName)
    val matchingExisting = playbackState.customScenes.firstOrNull {
        it.name.equals(cleanName, ignoreCase = true)
    }
    val atLimitForNew = matchingExisting == null &&
        playbackState.customScenes.size >= CustomSceneManager.MAX_SCENES
    val canSubmit = cleanName.isNotBlank() && playbackState.activeMix.isNotEmpty() && !atLimitForNew

    val currentLevelsSummary = remember(playbackState.activeMix, playbackState.masterVolume) {
        if (playbackState.activeMix.isEmpty()) {
            "Select at least one sound before saving."
        } else {
            val layers = playbackState.activeMix.entries.joinToString(" + ") { (sound, vol) ->
                "${sound.displayName} ${(vol * 100f).roundToInt()}%"
            }
            "$layers • Background ${(playbackState.masterVolume * 100f).roundToInt()}%"
        }
    }

    val submit: () -> Unit = {
        when (val res = onSave(sceneName)) {
            is SaveSceneResult.Saved -> Unit
            SaveSceneResult.EmptyName -> errorMessage = "Enter a name for this Custom Scene."
            SaveSceneResult.EmptyMix -> errorMessage = "Select at least one sound before saving."
            is SaveSceneResult.LimitReached -> errorMessage =
                "Maximum of ${res.maxCount} Custom Scenes reached. Overwrite an existing name or delete a scene first."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Save Custom Scene",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                Text(
                    text = "${playbackState.customScenes.size} / ${CustomSceneManager.MAX_SCENES}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sceneName,
                    onValueChange = {
                        if (it.length <= CustomSceneManager.MAX_NAME_LENGTH) {
                            sceneName = it
                            errorMessage = null
                        }
                    },
                    label = { Text("Scene name") },
                    placeholder = { Text("e.g. Cozy Cabin Rain", color = TextDimmed) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = SubtleBorder,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = InsetTraySurface,
                    border = BorderStroke(0.7.dp, SubtleBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "SAVED AUDIO LEVELS",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 0.8.sp,
                            color = TextDimmed
                        )
                        Text(
                            text = currentLevelsSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                when {
                    errorMessage != null -> Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = PhoneAudioRed
                    )
                    atLimitForNew -> Text(
                        text = "Maximum of ${CustomSceneManager.MAX_SCENES} Custom Scenes reached. Enter an existing scene name to overwrite it, or delete one in Load Scene.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PhoneAudioRed
                    )
                    matchingExisting != null -> Text(
                        text = "Matches \"${matchingExisting.name}\" — saving will update its audio levels.",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                enabled = canSubmit,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF04080F),
                    disabledContainerColor = CardSurfaceElevated,
                    disabledContentColor = TextDimmed
                )
            ) {
                Text(
                    text = if (matchingExisting != null) "Update Scene" else "Save Scene",
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

@Composable
private fun LoadCustomSceneSheet(
    scenes: List<CustomScene>,
    activeSceneId: String?,
    accent: Color,
    onSelectScene: (CustomScene) -> Unit,
    onDeleteScene: (CustomScene) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Load Custom Scene",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                Text(
                    text = "${scenes.size} of ${CustomSceneManager.MAX_SCENES} saved • Tap any scene to restore all audio levels",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = TextSecondary
                )
            }
        }

        if (scenes.isEmpty()) {
            Text(
                text = "No Custom Scenes saved yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(items = scenes, key = { it.id }) { scene ->
                    val isCurrent = scene.id == activeSceneId
                    val sceneAccent = resolveSoundAccent(
                        sound = scene.activeMix.keys.firstOrNull(),
                        customX = scene.customNoiseX,
                        customY = scene.customNoiseY,
                        rainmakerConfig = scene.rainmakerConfig
                    )
                    Surface(
                        onClick = { onSelectScene(scene) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) sceneAccent.copy(alpha = 0.14f) else InsetTraySurface,
                        border = BorderStroke(
                            width = if (isCurrent) 1.1.dp else 0.75.dp,
                            color = if (isCurrent) sceneAccent.copy(alpha = 0.65f) else SubtleBorder.copy(alpha = 0.75f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, top = 11.dp, bottom = 11.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(sceneAccent)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = scene.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrent) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = sceneAccent,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Text(
                                    text = scene.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteScene(scene) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${scene.name}",
                                    tint = TextDimmed,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TroubleshootingLogDialog(
    playbackLog: List<String>,
    isIgnoringBatteryOptimizations: Boolean,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedJustNow by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Troubleshooting Log",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                if (playbackLog.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = {
                                val header = "AmbientFlow v2.4.0 • ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • BatteryUnrestricted=$isIgnoringBatteryOptimizations"
                                val body = playbackLog.reversed().joinToString("\n")
                                clipboard.setText(AnnotatedString("$header\n$body"))
                                copiedJustNow = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (copiedJustNow) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcticCyan
                            )
                        }
                        TextButton(
                            onClick = {
                                onClear()
                                copiedJustNow = false
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        },
        text = {
            if (playbackLog.isEmpty()) {
                Text(
                    text = "No playback events recorded yet. Events are logged automatically when playback starts, pauses, or recovers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                val entries = playbackLog.reversed()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entries.forEachIndexed { idx, entry ->
                        Text(
                            text = entry,
                            style = MaterialTheme.typography.labelSmall,
                            color = if ("Paused" in entry || "Stopped" in entry || "restarted" in entry) {
                                TextPrimary
                            } else {
                                TextSecondary
                            }
                        )
                        if (idx < entries.lastIndex) {
                            HorizontalDivider(color = SubtleBorder.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ArcticCyan)
            }
        }
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Normal,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun resolveSoundAccent(
    sound: AmbientSound?,
    customX: Float,
    customY: Float,
    rainmakerConfig: RainmakerConfig = RainmakerConfig()
): Color = when (sound) {
    null -> ArcticCyan
    AmbientSound.CUSTOM_NOISE -> Color(CustomNoiseSpectrum.colorArgb(customX, customY))
    AmbientSound.RAINMAKER -> if (rainmakerConfig.rainEnabled) {
        Color(rainmakerConfig.rainType.accentHex)
    } else {
        Color(sound.accentHex)
    }
    else -> Color(sound.accentHex)
}

private fun soundIcon(sound: AmbientSound): ImageVector = when (sound) {
    AmbientSound.CUSTOM_NOISE -> Icons.Rounded.Grain
    AmbientSound.BABBLING_BROOK -> Icons.Rounded.Water
    AmbientSound.BLIZZARD -> Icons.Rounded.AcUnit
    AmbientSound.CAMPFIRE -> Icons.Rounded.LocalFireDepartment
    AmbientSound.CRICKETS -> Icons.Rounded.NightsStay
    AmbientSound.OCEAN -> Icons.Rounded.Waves
    AmbientSound.RAINMAKER -> Icons.Rounded.Thunderstorm
    AmbientSound.AIRPLANE -> Icons.Rounded.Flight
    AmbientSound.BOAT -> Icons.Rounded.DirectionsBoat
    AmbientSound.CAR -> Icons.Rounded.DirectionsCar
    AmbientSound.TRAIN -> Icons.Rounded.Train
}
