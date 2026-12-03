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

// TODO S12: content (car, price, pickup, return, [Opslaan]) per the wireframe; for now only title, back and tab bar
@Composable
fun RentalTermsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { },
    onTabClick: (NavigationTab) -> Unit = { }
) {
    ScreenScaffold(stringResource(Res.string.rental_terms_title), NavigationTab.Account, onTabClick, modifier, onBack) { bodyModifier ->
        Column(bodyModifier.fillMaxWidth().padding(ScreenContentPadding)) { }
    }
}

@Preview(widthDp = 384, heightDp = 824)
@Composable
private fun RentalTermsScreenPreview() {
    CarSharingTheme {
        RentalTermsScreen(
            modifier = Modifier
                .padding(12.dp)
                .width(360.dp)
                .border(BorderRegular, MaterialTheme.colorScheme.outline)
        )
    }
}
