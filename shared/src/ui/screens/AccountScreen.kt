package nl.carsharing.app.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.carsharing.app.resources.*
import nl.carsharing.app.ui.components.*
import nl.carsharing.app.ui.theme.*
import org.jetbrains.compose.resources.stringResource

/** Temporary Account root with only the links to other screens. */
// TODO S08 AccountScreen comes from a classmate and replaces this placeholder
@Composable
fun AccountScreen(
    modifier: Modifier = Modifier,
    onMyCarsClick: () -> Unit = { },
    onRideHistoryClick: () -> Unit = { },
    onLogout: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    ScreenScaffold(stringResource(Res.string.tab_account), NavigationTab.Account, onTabClick, modifier) { bodyModifier ->
        Column(
            bodyModifier.fillMaxWidth().padding(ScreenContentPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryButton(
                text = stringResource(Res.string.my_cars_title),
                onClick = onMyCarsClick,
                modifier = Modifier.fillMaxWidth()
            )
            SecondaryButton(
                text = stringResource(Res.string.ride_history_title),
                onClick = onRideHistoryClick,
                modifier = Modifier.fillMaxWidth()
            )
            SecondaryButton(
                text = stringResource(Res.string.account_logout),
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun AccountScreenPreview() {
    CarSharingTheme {
        AccountScreen(
            modifier = Modifier
                .padding(12.dp)
                .width(360.dp)
                .border(BorderRegular, MaterialTheme.colorScheme.outline)
        )
    }
}
