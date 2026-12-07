package nl.carsharing.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.carsharing.app.ui.theme.LocalAppColors
import nl.carsharing.app.ui.viewmodels.LoadState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.stringResource

@Composable
fun SubmitFeedback(status: SubmitStatus, modifier: Modifier = Modifier) {
    when (status) {
        SubmitStatus.Loading -> CircularProgressIndicator(
            modifier = modifier.padding(top = 4.dp).size(24.dp),
            strokeWidth = 2.dp
        )
        is SubmitStatus.Error -> Text(
            text = stringResource(status.message),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.errorText,
            modifier = modifier
        )
        SubmitStatus.Idle, SubmitStatus.Success -> { }
    }
}

/** One block of a screen whose blocks load separately: same spinner and error text as [SubmitFeedback], or [content]. */
@Composable
fun <T> LoadStateContent(state: LoadState<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    when (state) {
        LoadState.Loading -> SubmitFeedback(SubmitStatus.Loading, modifier)
        is LoadState.Error -> SubmitFeedback(SubmitStatus.Error(state.message), modifier)
        is LoadState.Success -> content(state.value)
    }
}
