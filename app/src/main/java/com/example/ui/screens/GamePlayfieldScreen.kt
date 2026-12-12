package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyMedal
import com.example.data.DailySeedClock
import com.example.data.DifficultyMode
import com.example.data.local.DailyRecordEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RunRecordEntity
import com.example.game.GameEngine
import com.example.game.GameHudSnapshot
import com.example.game.GamePhase
import com.example.game.PixelArtRenderer
import com.example.ui.ArcadeDestination
import com.example.ui.ArcadeViewModel
import com.example.ui.components.CartridgeBadge
import com.example.ui.components.CartridgeButton
import com.example.ui.components.CartridgeMiniSwitch
import com.example.ui.components.CoinCounterPill
import com.example.ui.components.PixelTitleText
import com.example.ui.components.medalColor
import com.example.ui.theme.AmberFlame
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.BrassShadow
import com.example.ui.theme.CartridgeSlate
import com.example.ui.theme.CartridgeSlateBorder
import com.example.ui.theme.CartridgeSlateDeep
import com.example.ui.theme.CartridgeSlateRaised
import com.example.ui.theme.CeruleanHighlight
import com.example.ui.theme.CeruleanShadow
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldJade
import com.example.ui.theme.EmeraldShadow
import com.example.ui.theme.FrostMint
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.TerracottaRed
import com.example.ui.theme.TerracottaShadow
import kotlin.math.abs

@Composable
fun PixelFlapWorldStage(
    viewModel: ArcadeViewModel,
    profile: PlayerProfileEntity,
    topRuns: List<RunRecordEntity>,
    todayDaily: DailyRecordEntity,
    hud: GameHudSnapshot,
    destination: ArcadeDestination
) {
    val engine = viewModel.engine
    var frameTick by remember { mutableLongStateOf(0L) }
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current

    // Single smooth 60fps simulation loop
    LaunchedEffect(engine, destination) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    if (destination == ArcadeDestination.PLAYFIELD) {
                        viewModel.stepFrame(dt)
                    } else {
                        engine.stepAmbientBackdrop(dt)
                    }
                }
                lastNanos = now
                frameTick = now
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CartridgeSlateDeep)
    ) {
        // Live 16-bit biome sky & world canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_canvas")
                .pointerInput(destination, hud.phase) {
                    if (destination != ArcadeDestination.PLAYFIELD || hud.phase != GamePhase.PLAYING) {
                        return@pointerInput
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        var triggeredSwipe = false
                        // Instant tap response on press-down unless user immediately drags into dash/dive
                        viewModel.flap()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (!triggeredSwipe) {
                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                if (dx > 52f && abs(dx) > abs(dy) * 1.25f) {
                                    triggeredSwipe = true
                                    if (viewModel.dash()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                } else if (dy > 52f && abs(dy) > abs(dx) * 1.25f) {
                                    triggeredSwipe = true
                                    if (viewModel.diveSlam()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            engine.updateViewport(size.width, size.height)
            PixelArtRenderer.render(
                scope = this,
                engine = engine,
                textMeasurer = textMeasurer
            )
        }

        when (destination) {
            ArcadeDestination.PLAYFIELD -> {
                when (hud.phase) {
                    GamePhase.MENU -> TitleOverlay(
                        profile = profile,
                        todayDaily = todayDaily,
                        onPlay = { viewModel.startNewRun(daily = false) },
                        onPlayDaily = { viewModel.startNewRun(daily = true) },
                        onOpenHangar = { viewModel.openHangar() },
                        onOpenRecords = { viewModel.openRecords() },
                        onToggleBgm = { viewModel.toggleBgm() },
                        onToggleSfx = { viewModel.toggleSfx() },
                        onToggleEco = { viewModel.toggleEcoMode() },
                        onCycleDifficulty = { viewModel.cycleDifficulty() }
                    )
                    GamePhase.PLAYING -> ActiveHudOverlay(
                        hud = hud,
                        engine = engine,
                        frameTick = frameTick,
                        onPause = { viewModel.pauseIfPlaying() },
                        onDash = {
                            if (viewModel.dash()) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDive = {
                            if (viewModel.diveSlam()) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    )
                    GamePhase.PAUSED -> PausedOverlay(
                        onResume = { viewModel.resumeGame() },
                        onRestart = { viewModel.startNewRun(daily = hud.isDailyRun) },
                        onMenu = { viewModel.returnToMenu() }
                    )
                    GamePhase.GAME_OVER -> GameOverOverlay(
                        hud = hud,
                        bestScore = profile.bestScore,
                        onPlayAgain = { viewModel.startNewRun(daily = hud.isDailyRun) },
                        onOpenHangar = { viewModel.openHangar() },
                        onMenu = { viewModel.returnToMenu() }
                    )
                }
            }
            ArcadeDestination.HANGAR -> HangarScreen(
                profile = profile,
                onSelectOrBuySkin = { viewModel.unlockOrEquipSkin(it) },
                onPurchaseUpgrade = { viewModel.purchaseUpgrade(it) },
                onBack = { viewModel.navigateBackToPlayfield() }
            )
            ArcadeDestination.RECORDS -> RecordsScreen(
                profile = profile,
                topRuns = topRuns,
                todayDaily = todayDaily,
                onBack = { viewModel.navigateBackToPlayfield() }
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    profile: PlayerProfileEntity,
    todayDaily: DailyRecordEntity,
    onPlay: () -> Unit,
    onPlayDaily: () -> Unit,
    onOpenHangar: () -> Unit,
    onOpenRecords: () -> Unit,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleEco: () -> Unit,
    onCycleDifficulty: () -> Unit
) {
    val difficulty = DifficultyMode.fromName(profile.difficultyMode)
    val dailyMedal = DailyMedal.fromName(todayDaily.medalName)
    val todayLabel = remember(todayDaily.dateKey) { DailySeedClock.formatDateKey(todayDaily.dateKey) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top tactile cartridge toggles & coin bank
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CartridgeMiniSwitch(
                    label = stringResource(R.string.label_bgm),
                    active = profile.bgmEnabled,
                    activeColor = BrassHighlight,
                    onClick = onToggleBgm,
                    testTag = "bgm_toggle_button"
                )
                CartridgeMiniSwitch(
                    label = stringResource(R.string.label_sfx),
                    active = profile.sfxEnabled,
                    activeColor = EmeraldJade,
                    onClick = onToggleSfx,
                    testTag = "sfx_toggle_button"
                )
                CartridgeMiniSwitch(
                    label = stringResource(R.string.label_eco),
                    active = profile.ecoModeEnabled,
                    activeColor = CeruleanSky,
                    onClick = onToggleEco,
                    testTag = "eco_toggle_button"
                )
            }
            CoinCounterPill(coins = profile.coins)
        }

        Spacer(Modifier.height(22.dp))

        // Crisp 16-bit layered title emblem
        PixelTitleText(
            text = stringResource(R.string.title_main),
            fontSizeSp = 26f,
            faceColor = ParchmentIvory,
            rimColor = BrassGold
        )
        Spacer(Modifier.height(6.dp))
        CartridgeBadge(
            text = stringResource(R.string.subtitle_overdrive),
            accentColor = BrassGold,
            textColor = BrassHighlight
        )
        if (profile.bestScore > 0) {
            Spacer(Modifier.height(8.dp))
            CartridgeBadge(
                text = "BEST ${profile.bestScore}",
                accentColor = EmeraldJade,
                textColor = EmeraldHighlight
            )
        }

        // Open middle sky window showcasing the live sunlit citadel & animated bird
        Spacer(Modifier.weight(1f))

        // Bottom tactile cartridge control deck (bounded width for foldables/tablets)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Mode selector chip
            val modeColor = when (difficulty) {
                DifficultyMode.CHILL -> EmeraldHighlight
                DifficultyMode.ARCADE -> BrassHighlight
                DifficultyMode.TURBO -> TerracottaRed
            }
            Row(
                modifier = Modifier
                    .testTag("difficulty_button")
                    .minimumInteractiveComponentSize()
                    .drawBehind {
                        val cr = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        drawRoundRect(InkOutline, Offset(0f, 3.dp.toPx()), size, cr)
                        drawRoundRect(CartridgeSlate, Offset.Zero, size, cr)
                        drawRoundRect(
                            color = modeColor,
                            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                            size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                            cornerRadius = cr,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 2.dp.toPx()))
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCycleDifficulty)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "MODE: ${difficulty.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = modeColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "• ${difficulty.summary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentIvory
                )
            }

            Spacer(Modifier.height(10.dp))

            // Primary PLAY button
            CartridgeButton(
                text = stringResource(R.string.action_play),
                onClick = onPlay,
                testTag = "play_button",
                faceColor = EmeraldJade,
                plinthColor = EmeraldShadow,
                contentColor = InkOutline,
                icon = Icons.Filled.PlayArrow,
                minHeight = 54.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Gold-rimmed Daily Seeded Run ticket
            val dailySub = if (dailyMedal != DailyMedal.NONE) {
                "$todayLabel • ${dailyMedal.label} (${todayDaily.bestScore})"
            } else {
                "$todayLabel • SEEDED MEDAL RUN"
            }
            CartridgeButton(
                text = stringResource(R.string.action_daily_run),
                subtitle = dailySub,
                onClick = onPlayDaily,
                testTag = "daily_run_button",
                faceColor = BrassGold,
                plinthColor = BrassShadow,
                contentColor = InkOutline,
                icon = Icons.Filled.CalendarToday,
                minHeight = 52.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Hangar & Records side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CartridgeButton(
                    text = stringResource(R.string.action_hangar),
                    onClick = onOpenHangar,
                    testTag = "hangar_button",
                    faceColor = CeruleanSky,
                    plinthColor = CeruleanShadow,
                    contentColor = InkOutline,
                    icon = Icons.Filled.Storefront,
                    modifier = Modifier.weight(1f)
                )
                CartridgeButton(
                    text = stringResource(R.string.action_records),
                    onClick = onOpenRecords,
                    testTag = "records_button",
                    faceColor = CartridgeSlateRaised,
                    plinthColor = CartridgeSlateDeep,
                    contentColor = ParchmentIvory,
                    icon = Icons.Filled.EmojiEvents,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.hint_controls),
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentIvory,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(InkOutline.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ActiveHudOverlay(
    hud: GameHudSnapshot,
    engine: GameEngine,
    frameTick: Long,
    onPause: () -> Unit,
    onDash: () -> Unit,
    onDive: () -> Unit
) {
    @Suppress("UNUSED_EXPRESSION")
    frameTick
    val dashCharge = engine.bird.dashCharge
    val diveCharge = engine.bird.diveCharge
    val feverMeter = engine.bird.feverMeter

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Top HUD bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Score + Combo cluster
                Column(horizontalAlignment = Alignment.Start) {
                    PixelTitleText(
                        text = hud.score.toString(),
                        fontSizeSp = 24f,
                        faceColor = ParchmentIvory,
                        rimColor = BrassGold
                    )
                    if (hud.combo > 1) {
                        CartridgeBadge(
                            text = "x${hud.combo} COMBO",
                            accentColor = EmeraldJade,
                            textColor = EmeraldHighlight
                        )
                    }
                }

                // Biome & Daily center indicator
                CartridgeBadge(
                    text = if (hud.isDailyRun) "DAILY • ${hud.currentBiome.title}" else hud.currentBiome.title,
                    accentColor = if (hud.isDailyRun) BrassHighlight else CeruleanSky,
                    textColor = ParchmentIvory
                )

                // Coins + Pause button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CoinCounterPill(coins = hud.coinsThisRun)
                    Box(
                        modifier = Modifier
                            .testTag("pause_button")
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .drawBehind {
                                val cr = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                drawRoundRect(InkOutline, Offset(0f, 3.dp.toPx()), size, cr)
                                drawRoundRect(CartridgeSlate, Offset.Zero, size, cr)
                                drawRoundRect(
                                    color = CartridgeSlateBorder,
                                    topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                                    size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                                drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 2.dp.toPx()))
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Pause game",
                            tint = ParchmentIvory,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Compact Fever bar & active power-up chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(10.dp)
                        .background(InkOutline, RoundedCornerShape(4.dp))
                        .padding(1.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CartridgeSlateDeep, RoundedCornerShape(3.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(feverMeter.coerceIn(0f, 1f))
                            .height(7.dp)
                            .background(
                                if (hud.isFever) EmeraldHighlight else BrassGold,
                                RoundedCornerShape(3.dp)
                            )
                    )
                }
                if (hud.shieldActive) {
                    CartridgeBadge("SHIELD", EmeraldJade, textColor = EmeraldHighlight)
                }
                if (hud.magnetRemainingSecInt > 0) {
                    CartridgeBadge("MAG ${hud.magnetRemainingSecInt}s", BrassGold, textColor = BrassHighlight)
                }
                if (hud.slowMoRemainingSecInt > 0) {
                    CartridgeBadge("SLOW ${hud.slowMoRemainingSecInt}s", FrostMint, textColor = FrostMint)
                }
                if (hud.doubleCoinsRemainingSecInt > 0) {
                    CartridgeBadge("2X ${hud.doubleCoinsRemainingSecInt}s", AmberFlame, textColor = BrassHighlight)
                }
            }

            // Biome transition announcement banner
            if (hud.biomeBannerTimer > 0f) {
                Spacer(Modifier.height(10.dp))
                CartridgeBadge(
                    text = "ENTERING ${hud.currentBiome.title} • ${hud.currentBiome.subtitle}",
                    accentColor = BrassHighlight,
                    textColor = BrassHighlight,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            // Boss Sector HUD
            if (hud.bossWarningActive) {
                Spacer(Modifier.height(10.dp))
                CartridgeBadge(
                    text = "WARNING: ${hud.bossName}",
                    accentColor = TerracottaRed,
                    textColor = TerracottaRed,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else if (hud.bossActive) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = hud.bossName,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassHighlight,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(180.dp)
                            .height(12.dp)
                            .background(InkOutline, RoundedCornerShape(4.dp))
                            .padding(2.dp)
                    ) {
                        val hpRatio = (hud.bossHp.toFloat() / hud.bossMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hpRatio)
                                .height(8.dp)
                                .background(TerracottaRed, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }

        // Bottom-right ergonomic twin trigger cluster: DIVE + DASH
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileActionTrigger(
                label = stringResource(R.string.action_dive),
                charge = diveCharge,
                ready = hud.diveReady,
                activeColor = CeruleanSky,
                plinthColor = CeruleanShadow,
                icon = Icons.Filled.ArrowDownward,
                testTag = "dive_button",
                onClick = onDive
            )
            TactileActionTrigger(
                label = stringResource(R.string.action_dash),
                charge = dashCharge,
                ready = hud.dashReady,
                activeColor = BrassGold,
                plinthColor = BrassShadow,
                icon = Icons.Filled.Bolt,
                testTag = "dash_button",
                onClick = onDash
            )
        }
    }
}

@Composable
private fun TactileActionTrigger(
    label: String,
    charge: Float,
    ready: Boolean,
    activeColor: Color,
    plinthColor: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val fillColor = if (ready) activeColor else CartridgeSlateRaised
    val borderColor = if (ready) ParchmentIvory else CartridgeSlateBorder
    val contentTint = if (ready) InkOutline else ParchmentMuted

    Box(
        modifier = Modifier
            .testTag(testTag)
            .minimumInteractiveComponentSize()
            .size(width = 86.dp, height = 56.dp)
            .drawBehind {
                val cr = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                val plinth = 4.dp.toPx()
                drawRoundRect(InkOutline, Offset(0f, plinth + 1.dp.toPx()), size, cr)
                drawRoundRect(
                    color = if (ready) plinthColor else CartridgeSlateDeep,
                    topLeft = Offset(1.dp.toPx(), plinth),
                    size = Size(size.width - 2.dp.toPx(), size.height),
                    cornerRadius = cr
                )
                drawRoundRect(CartridgeSlate, Offset.Zero, size, cr)
                // Charge fill bar
                val fillW = (size.width * charge.coerceIn(0f, 1f))
                if (fillW > 2f) {
                    drawRoundRect(fillColor, Offset.Zero, Size(fillW, size.height), cr)
                }
                // Top gleam
                if (ready) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.34f),
                        topLeft = Offset(6.dp.toPx(), 2.5.dp.toPx()),
                        size = Size(size.width - 12.dp.toPx(), 3.dp.toPx())
                    )
                }
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                    size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawRoundRect(InkOutline, Offset.Zero, size, cr, style = Stroke(width = 2.dp.toPx()))
            }
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = ready, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentTint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
