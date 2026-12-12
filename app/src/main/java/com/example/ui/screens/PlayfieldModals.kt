package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyMedal
import com.example.game.GameHudSnapshot
import com.example.ui.components.CartridgeBadge
import com.example.ui.components.CartridgeButton
import com.example.ui.components.CartridgePanel
import com.example.ui.components.PixelTitleText
import com.example.ui.components.medalColor
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.BrassShadow
import com.example.ui.theme.CartridgeSlateDeep
import com.example.ui.theme.CartridgeSlateRaised
import com.example.ui.theme.CeruleanHighlight
import com.example.ui.theme.CeruleanShadow
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldJade
import com.example.ui.theme.EmeraldShadow
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.TerracottaRed

@Composable
internal fun PausedOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkOutline.copy(alpha = 0.62f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CartridgePanel(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
            accentRim = BrassGold
        ) {
            PixelTitleText(
                text = stringResource(R.string.label_paused),
                fontSizeSp = 22f,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(18.dp))
            CartridgeButton(
                text = stringResource(R.string.action_resume),
                onClick = onResume,
                testTag = "resume_button",
                faceColor = EmeraldJade,
                plinthColor = EmeraldShadow,
                contentColor = InkOutline,
                icon = Icons.Filled.PlayArrow,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            CartridgeButton(
                text = stringResource(R.string.action_retry),
                onClick = onRestart,
                testTag = "pause_retry_button",
                faceColor = BrassGold,
                plinthColor = BrassShadow,
                contentColor = InkOutline,
                icon = Icons.Filled.Refresh,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            CartridgeButton(
                text = stringResource(R.string.action_menu),
                onClick = onMenu,
                testTag = "pause_menu_button",
                faceColor = CartridgeSlateRaised,
                plinthColor = CartridgeSlateDeep,
                contentColor = ParchmentIvory,
                icon = Icons.Filled.Home,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun GameOverOverlay(
    hud: GameHudSnapshot,
    bestScore: Int,
    onPlayAgain: () -> Unit,
    onOpenHangar: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(InkOutline.copy(alpha = 0.66f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        CartridgePanel(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 390.dp),
            accentRim = if (hud.isDailyRun) BrassHighlight else TerracottaRed
        ) {
            PixelTitleText(
                text = if (hud.isDailyRun) "DAILY TALLY" else stringResource(R.string.label_game_over),
                fontSizeSp = 20f,
                faceColor = ParchmentIvory,
                rimColor = if (hud.isDailyRun) BrassGold else TerracottaRed,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            if (hud.isNewBest) {
                Spacer(Modifier.height(10.dp))
                CartridgeBadge(
                    text = stringResource(R.string.label_new_best),
                    accentColor = BrassHighlight,
                    textColor = BrassHighlight,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            if (hud.isDailyRun && hud.dailyMedalEarned != DailyMedal.NONE) {
                Spacer(Modifier.height(8.dp))
                val mColor = medalColor(hud.dailyMedalEarned)
                val rewardSuffix = if (hud.dailyMedalCoins > 0) " +${hud.dailyMedalCoins}G" else ""
                CartridgeBadge(
                    text = "${hud.dailyMedalEarned.label} MEDAL$rewardSuffix",
                    accentColor = mColor,
                    textColor = mColor,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            if (hud.bountyBonusCoins > 0) {
                Spacer(Modifier.height(8.dp))
                CartridgeBadge(
                    text = "BOUNTY CLEAR +${hud.bountyBonusCoins} COINS!",
                    accentColor = EmeraldJade,
                    textColor = EmeraldHighlight,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Score & Best primary stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TallyStatTile(
                    label = stringResource(R.string.label_score),
                    value = hud.score.toString(),
                    valueColor = ParchmentIvory,
                    modifier = Modifier.weight(1f)
                )
                TallyStatTile(
                    label = stringResource(R.string.label_best),
                    value = maxOf(bestScore, hud.score).toString(),
                    valueColor = BrassHighlight,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))

            // Detailed run stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TallyStatTile(
                    label = "COINS",
                    value = "+${hud.coinsThisRun + hud.bountyBonusCoins + hud.dailyMedalCoins}",
                    valueColor = BrassHighlight,
                    modifier = Modifier.weight(1f)
                )
                TallyStatTile(
                    label = "COMBO",
                    value = "x${hud.maxCombo}",
                    valueColor = EmeraldHighlight,
                    modifier = Modifier.weight(1f)
                )
                TallyStatTile(
                    label = "BOUNCES",
                    value = hud.diveBouncesThisRun.toString(),
                    valueColor = CeruleanHighlight,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "BIOME: ${hud.currentBiome.title}",
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(16.dp))

            CartridgeButton(
                text = if (hud.isDailyRun) "RETRY DAILY" else stringResource(R.string.action_retry),
                onClick = onPlayAgain,
                testTag = "play_again_button",
                faceColor = EmeraldJade,
                plinthColor = EmeraldShadow,
                contentColor = InkOutline,
                icon = Icons.Filled.Refresh,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CartridgeButton(
                    text = stringResource(R.string.action_hangar),
                    onClick = onOpenHangar,
                    testTag = "gameover_hangar_button",
                    faceColor = CeruleanSky,
                    plinthColor = CeruleanShadow,
                    contentColor = InkOutline,
                    icon = Icons.Filled.Storefront,
                    modifier = Modifier.weight(1f)
                )
                CartridgeButton(
                    text = "MENU",
                    onClick = onMenu,
                    testTag = "gameover_menu_button",
                    faceColor = CartridgeSlateRaised,
                    plinthColor = CartridgeSlateDeep,
                    contentColor = ParchmentIvory,
                    icon = Icons.Filled.Home,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TallyStatTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(CartridgeSlateDeep, MaterialTheme.shapes.small)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentMuted,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
