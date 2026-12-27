package io.github.tobipeterg.brushcompanion.ui.tips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.Description
import io.github.tobipeterg.brushcompanion.data.DeviceFamilies
import io.github.tobipeterg.brushcompanion.data.ModeDescriptions
import io.github.tobipeterg.brushcompanion.data.Tip
import io.github.tobipeterg.brushcompanion.ui.AppViewModel
import io.github.tobipeterg.brushcompanion.ui.home.intensityLabel
import io.github.tobipeterg.brushcompanion.ui.home.modeLabel
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import io.github.tobipeterg.brushcompanion.ui.widgets.SourceLink
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipsScreen(vm: AppViewModel) {
    val state by vm.brushState.collectAsStateWithLifecycle()
    val family = DeviceFamilies.forModel(state.model)
    val titles = listOf(
        stringResource(R.string.tips_tab_general),
        stringResource(R.string.tips_tab_device),
    )
    // HorizontalPager gives swipe navigation for free; the tab row stays in
    // sync both ways (tap a tab scrolls the pager, a swipe selects the tab).
    val pagerState = rememberPagerState(pageCount = { titles.size })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
            titles.forEachIndexed { i, title ->
                Tab(
                    selected = pagerState.currentPage == i,
                    onClick = { scope.launch { pagerState.animateScrollToPage(i) } },
                    text = { Text(title) },
                )
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (page) {
                    0 -> items(DeviceFamilies.GENERAL_TIPS, key = { it.id }) { tip ->
                        TipCard(tip)
                    }
                    else -> {
                        item {
                            Text(stringResource(family.nameRes), style = MaterialTheme.typography.titleMedium)
                        }
                        items(family.deviceTips, key = { it.id }) { tip ->
                            TipCard(tip)
                        }
                        item(key = "mode_header") {
                            Text(
                                stringResource(R.string.mode_label),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        items(family.modes, key = { "mode_$it" }) { key ->
                            val name = modeLabel(key)
                            val desc = ModeDescriptions.modes[key]
                            if (name != null && desc != null) DescriptionCard(name, desc)
                        }
                        item(key = "intensity_header") {
                            Text(
                                stringResource(R.string.intensity_label),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        items(family.intensities, key = { "intensity_$it" }) { key ->
                            val name = intensityLabel(key)
                            val desc = ModeDescriptions.intensities[key]
                            if (name != null && desc != null) DescriptionCard(name, desc)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TipCard(tip: Tip) =
    TipCard(stringResource(tip.title), stringResource(tip.body), tip.sourceUrl, tip.sourceHost)

@Composable
private fun DescriptionCard(title: String, desc: Description) =
    TipCard(title, stringResource(desc.textRes), desc.sourceUrl, desc.sourceHost)

@Composable
private fun TipCard(title: String, body: String, sourceUrl: String, sourceHost: String) {
    AppCard {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
        SourceLink(sourceUrl, sourceHost)
    }
}
