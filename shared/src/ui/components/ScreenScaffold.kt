package nl.carsharing.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

val ScreenContentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

/** While [busy] (saving or sending) the back arrow, system back and the bottom bar do nothing, so the result is not lost. */
@Composable
fun ScreenScaffold(
    title: String,
    selectedTab: NavigationTab,
    onTabClick: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    busy: Boolean = false,
    content: @Composable (Modifier) -> Unit
) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TitleBar(title, onBack = onBack?.let { back -> { if (!busy) back() } })
        content(Modifier.weight(1f))
        BottomNavigationBar(selectedTab = selectedTab, onTabClick = { if (!busy) onTabClick(it) })
    }
    // Composed only while busy, so it is registered after NavDisplay's handler and wins
    if (busy) SwallowSystemBack()
}

@Composable
private fun SwallowSystemBack() {
    // Absent in previews
    if (LocalNavigationEventDispatcherOwner.current == null) return
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = { })
}
