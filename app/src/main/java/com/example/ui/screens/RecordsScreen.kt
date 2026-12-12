package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BiomeType
import com.example.data.DailyMedal
import com.example.data.DailySeedClock
import com.example.data.SkinCatalog
import com.example.data.local.DailyRecordEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RunRecordEntity
import com.example.ui.components.CartridgeBadge
import com.example.ui.components.CartridgeButton
import com.example.ui.components.CartridgePanel
import com.example.ui.components.CoinCounterPill
import com.example.ui.components.PixelTitleText
import com.example.ui.components.medalColor
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.CartridgeSlateDeep
import com.example.ui.theme.CartridgeSlateRaised
import com.example.ui.theme.CeruleanHighlight
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.TerracottaRed

@Composable
fun RecordsScreen(
    profile: PlayerProfileEntity,
    topRuns: List<RunRecordEntity>,
    todayDaily: DailyRecordEntity,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val todayMedal = DailyMedal.fromName(todayDaily.medalName)
    val dateLabel = remember(todayDaily.dateKey) { DailySeedClock.formatDateKey(todayDaily.dateKey) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkOutline.copy(alpha = 0.68f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CartridgeButton(
                    text = stringResource(R.string.action_back),
                    onClick = onBack,
                    testTag = "records_back_button",
                    faceColor = CartridgeSlateRaised,
                    plinthColor = CartridgeSlateDeep,
                    contentColor = ParchmentIvory,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    minHeight = 44.dp
                )
                PixelTitleText(
                    text = stringResource(R.string.label_records_title),
                    fontSizeSp = 18f
                )
                CoinCounterPill(coins = profile.coins)
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Daily Seeded Run medal showcase card
                item {
                    CartridgePanel(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = BrassGold,
                        accentRim = BrassHighlight
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "DAILY SEEDED RUN",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BrassHighlight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$dateLabel • ${todayDaily.attempts} ATTEMPTS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentMuted
                                )
                            }
                            CartridgeBadge(
                                text = todayMedal.label,
                                accentColor = medalColor(todayMedal),
                                textColor = medalColor(todayMedal)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "TODAY BEST: ${todayDaily.bestScore}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentIvory
                            )
                            Text(
                                text = "BRZ 10 • SLV 22 • GLD 36 • PLT 52",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentMuted
                            )
                        }
                    }
                }

                // Career overview grid
                item {
                    CartridgePanel(
                        modifier = Modifier.fillMaxWidth(),
                        accentRim = CeruleanHighlight
                    ) {
                        Text(
                            text = "CAREER LOG",
                            style = MaterialTheme.typography.titleMedium,
                            color = ParchmentIvory,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CareerCell("BEST", profile.bestScore.toString(), BrassHighlight, Modifier.weight(1f))
                            CareerCell("RUNS", profile.totalRuns.toString(), ParchmentIvory, Modifier.weight(1f))
                            CareerCell("COMBO", "x${profile.highestCombo}", EmeraldHighlight, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CareerCell("SMASH", profile.totalSmashes.toString(), TerracottaRed, Modifier.weight(1f))
                            CareerCell("BOUNCE", profile.totalDiveBounces.toString(), CeruleanHighlight, Modifier.weight(1f))
                            CareerCell("BOSSES", profile.totalBossesDefeated.toString(), BrassGold, Modifier.weight(1f))
                        }
                    }
                }

                if (topRuns.isEmpty()) {
                    item {
                        CartridgePanel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.records_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = ParchmentMuted
                            )
                        }
                    }
                } else {
                    itemsIndexed(topRuns, key = { _, run -> run.id }) { index, run ->
                        val skin = SkinCatalog.byId(run.skinId)
                        val biome = BiomeType.fromName(run.biomeReached)
                        CartridgePanel(
                            modifier = Modifier.fillMaxWidth(),
                            showRivets = false,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (index == 0) BrassHighlight else ParchmentMuted
                                    )
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${run.score} PTS",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = ParchmentIvory,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (run.isDailyRun) {
                                                CartridgeBadge("DAILY", BrassGold, textColor = BrassHighlight)
                                            }
                                        }
                                        Text(
                                            text = "${skin.name} • ${biome.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ParchmentMuted
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "+${run.coinsEarned}G",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrassHighlight
                                    )
                                    Text(
                                        text = "x${run.maxCombo} • ${run.difficultyMode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldHighlight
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

@Composable
private fun CareerCell(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(CartridgeSlateDeep, MaterialTheme.shapes.small)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}
