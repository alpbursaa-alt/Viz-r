package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhotoSpotEntity
import com.example.ui.screens.lab.CompositionSimulatorTab
import com.example.ui.screens.lab.ExposureSimulatorTab
import com.example.ui.screens.lab.HorizonSimulatorTab
import com.example.ui.screens.lab.LightAndTipsTab
import com.example.ui.screens.lab.PortraitStudioTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabScreen(
    selectedTab: Int,
    spots: List<PhotoSpotEntity>,
    onSelectTab: (Int) -> Unit,
    onAddSpot: (name: String, lightPhase: String, notes: String, lat: Double?, lon: Double?) -> Unit,
    onDeleteSpot: (Long) -> Unit,
    onAwardLevelBadge: () -> Unit,
    onAwardExposureBadge: () -> Unit,
    onAwardCompositionBadge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        stringResource(R.string.tab_horizon_sim),
        stringResource(R.string.tab_exposure_sim),
        stringResource(R.string.tab_composition_sim),
        stringResource(R.string.tab_light_sim),
        stringResource(R.string.tab_studio_sim)
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
                Text(
                    text = stringResource(R.string.lab_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.lab_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { onSelectTab(idx) },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("lab_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> HorizonSimulatorTab(onAchievePerfectLevel = onAwardLevelBadge)
                1 -> ExposureSimulatorTab(onChallengeWon = onAwardExposureBadge)
                2 -> CompositionSimulatorTab(onHighScoreAchieved = onAwardCompositionBadge)
                3 -> LightAndTipsTab(
                    spots = spots,
                    onAddSpot = onAddSpot,
                    onDeleteSpot = onDeleteSpot
                )
                else -> PortraitStudioTab()
            }
        }
    }
}
