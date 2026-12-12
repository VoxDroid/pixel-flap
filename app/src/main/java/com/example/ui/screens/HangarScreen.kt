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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveBountyState
import com.example.data.BirdSkin
import com.example.data.BountyCatalog
import com.example.data.SkinCatalog
import com.example.data.TechUpgradeType
import com.example.data.local.PlayerProfileEntity
import com.example.ui.components.BirdSkinPreview
import com.example.ui.components.CartridgeBadge
import com.example.ui.components.CartridgeButton
import com.example.ui.components.CartridgePanel
import com.example.ui.components.CoinCounterPill
import com.example.ui.components.PixelTitleText
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.BrassShadow
import com.example.ui.theme.CartridgeSlate
import com.example.ui.theme.CartridgeSlateBorder
import com.example.ui.theme.CartridgeSlateDeep
import com.example.ui.theme.CartridgeSlateRaised
import com.example.ui.theme.CeruleanShadow
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldJade
import com.example.ui.theme.EmeraldShadow
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.ParchmentMuted

@Composable
fun HangarScreen(
    profile: PlayerProfileEntity,
    onSelectOrBuySkin: (BirdSkin) -> Unit,
    onPurchaseUpgrade: (TechUpgradeType) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }
    val unlockedSkins = remember(profile.unlockedSkinIdsCsv) { profile.unlockedSkinsSet() }
    val activeBounties = remember(profile.bountyStageCsv, profile.bountyProgressCsv) {
        BountyCatalog.activeBounties(profile.bountyStageCsv, profile.bountyProgressCsv)
    }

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
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CartridgeButton(
                    text = stringResource(R.string.action_back),
                    onClick = onBack,
                    testTag = "hangar_back_button",
                    faceColor = CartridgeSlateRaised,
                    plinthColor = CartridgeSlateDeep,
                    contentColor = ParchmentIvory,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    minHeight = 44.dp
                )
                PixelTitleText(
                    text = stringResource(R.string.label_hangar_title),
                    fontSizeSp = 18f
                )
                CoinCounterPill(coins = profile.coins)
            }

            Spacer(Modifier.height(12.dp))

            // 3 Cartridge Tabs: CHASSIS / WORKSHOP / BOUNTIES
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HangarTabButton(
                    label = stringResource(R.string.tab_chassis),
                    selected = selectedTab == 0,
                    testTag = "hangar_tab_chassis",
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                HangarTabButton(
                    label = stringResource(R.string.tab_workshop),
                    selected = selectedTab == 1,
                    testTag = "hangar_tab_workshop",
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
                HangarTabButton(
                    label = stringResource(R.string.tab_bounties),
                    selected = selectedTab == 2,
                    testTag = "hangar_tab_bounties",
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                when (selectedTab) {
                    0 -> items(SkinCatalog.skins, key = { it.id }) { skin ->
                        val isUnlocked = unlockedSkins.contains(skin.id)
                        val isEquipped = SkinCatalog.normalizeId(profile.equippedSkinId) == skin.id
                        SkinChassisCard(
                            skin = skin,
                            isUnlocked = isUnlocked,
                            isEquipped = isEquipped,
                            canAfford = profile.coins >= skin.cost,
                            onAction = { onSelectOrBuySkin(skin) }
                        )
                    }
                    1 -> items(TechUpgradeType.entries, key = { it.id }) { upgrade ->
                        val level = when (upgrade) {
                            TechUpgradeType.DASH_CAPACITOR -> profile.dashUpgradeLevel
                            TechUpgradeType.DIVE_THRUSTER -> profile.diveUpgradeLevel
                            TechUpgradeType.CHRONO_COIL -> profile.powerUpgradeLevel
                            TechUpgradeType.STARTER_AEGIS -> if (profile.starterShieldUnlocked) 1 else 0
                        }
                        WorkshopUpgradeCard(
                            upgrade = upgrade,
                            currentLevel = level,
                            coins = profile.coins,
                            onPurchase = { onPurchaseUpgrade(upgrade) }
                        )
                    }
                    else -> {
                        item {
                            CartridgeBadge(
                                text = "BOUNTIES CLEARED: ${profile.bountiesCompleted}",
                                accentColor = EmeraldJade,
                                textColor = EmeraldHighlight
                            )
                        }
                        items(activeBounties, key = { it.slotIndex }) { bounty ->
                            BountyCard(bounty = bounty)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HangarTabButton(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CartridgeButton(
        text = label,
        onClick = onClick,
        testTag = testTag,
        faceColor = if (selected) BrassGold else CartridgeSlateRaised,
        plinthColor = if (selected) BrassShadow else CartridgeSlateDeep,
        contentColor = if (selected) InkOutline else ParchmentIvory,
        minHeight = 44.dp,
        modifier = modifier
    )
}

@Composable
private fun SkinChassisCard(
    skin: BirdSkin,
    isUnlocked: Boolean,
    isEquipped: Boolean,
    canAfford: Boolean,
    onAction: () -> Unit
) {
    CartridgePanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isEquipped) EmeraldJade else CartridgeSlateBorder,
        accentRim = if (isEquipped) EmeraldHighlight else BrassGold
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(CartridgeSlateDeep, RoundedCornerShape(8.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                BirdSkinPreview(skin = skin)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = skin.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isEquipped) EmeraldHighlight else ParchmentIvory,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = skin.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                isEquipped -> CartridgeBadge(
                    text = stringResource(R.string.label_equipped),
                    accentColor = EmeraldJade,
                    textColor = EmeraldHighlight
                )
                isUnlocked -> CartridgeButton(
                    text = stringResource(R.string.label_equip),
                    onClick = onAction,
                    testTag = "skin_action_${skin.id}",
                    faceColor = CeruleanSky,
                    plinthColor = CeruleanShadow,
                    contentColor = InkOutline,
                    icon = Icons.Filled.Check,
                    minHeight = 44.dp
                )
                else -> CartridgeButton(
                    text = "${skin.cost}G",
                    onClick = onAction,
                    testTag = "skin_action_${skin.id}",
                    faceColor = BrassGold,
                    plinthColor = BrassShadow,
                    contentColor = InkOutline,
                    icon = Icons.Filled.Lock,
                    enabled = canAfford,
                    minHeight = 44.dp
                )
            }
        }
    }
}

@Composable
private fun WorkshopUpgradeCard(
    upgrade: TechUpgradeType,
    currentLevel: Int,
    coins: Int,
    onPurchase: () -> Unit
) {
    val nextCost = upgrade.costForNextLevel(currentLevel)
    val isMax = nextCost == null

    CartridgePanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isMax) EmeraldJade else CartridgeSlateBorder,
        accentRim = if (isMax) EmeraldHighlight else BrassGold
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = upgrade.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentIvory,
                        fontWeight = FontWeight.Bold
                    )
                    CartridgeBadge(
                        text = "LV $currentLevel/${upgrade.maxLevel}",
                        accentColor = if (isMax) EmeraldJade else BrassGold,
                        textColor = if (isMax) EmeraldHighlight else BrassHighlight
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = upgrade.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentMuted
                )
            }
            Spacer(Modifier.width(10.dp))
            if (isMax) {
                CartridgeBadge(
                    text = "MAXED",
                    accentColor = EmeraldJade,
                    textColor = EmeraldHighlight
                )
            } else {
                CartridgeButton(
                    text = "${nextCost}G",
                    onClick = onPurchase,
                    testTag = "upgrade_${upgrade.id}",
                    faceColor = BrassGold,
                    plinthColor = BrassShadow,
                    contentColor = InkOutline,
                    icon = Icons.Filled.Build,
                    enabled = coins >= nextCost,
                    minHeight = 44.dp
                )
            }
        }
    }
}

@Composable
private fun BountyCard(bounty: ActiveBountyState) {
    CartridgePanel(
        modifier = Modifier.fillMaxWidth(),
        containerColor = CartridgeSlate,
        accentRim = BrassGold
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bounty.definition.title,
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentIvory,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            CartridgeBadge(
                text = "+${bounty.definition.rewardCoins}G",
                accentColor = BrassGold,
                textColor = BrassHighlight
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(12.dp)
                    .background(InkOutline, RoundedCornerShape(4.dp))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(bounty.ratio)
                        .height(8.dp)
                        .background(EmeraldJade, RoundedCornerShape(2.dp))
                )
            }
            Text(
                text = "${bounty.progress}/${bounty.definition.target}",
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentIvory,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
