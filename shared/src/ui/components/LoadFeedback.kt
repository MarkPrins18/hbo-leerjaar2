package nl.carsharing.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.carsharing.app.resources.Res
import nl.carsharing.app.resources.load_retry
import nl.carsharing.app.ui.theme.LocalAppColors
import nl.carsharing.app.ui.viewmodels.LoadState
import nl.carsharing.app.ui.viewmodels.SubmitStatus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun LoadingIndicator(modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxSize()) {
        CircularProgressIndicator()
    }
}

@Composable
fun LoadError(message: StringResource, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize().padding(ScreenContentPadding)
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalAppColors.current.errorText,
            textAlign = TextAlign.Center
        )
        SecondaryButton(stringResource(Res.string.load_retry), onRetry)
    }
}

/**
 * One block of a screen whose blocks load separately: same spinner and error text as [SubmitFeedback], or [content].
 * [empty] is only needed for a block that can be [LoadState.Empty] (a list).
 */
@Composable
fun <T> LoadStateContent(
    state: LoadState<T>,
    modifier: Modifier = Modifier,
    empty: StringResource? = null,
    content: @Composable (T) -> Unit
) {
    when (state) {
        LoadState.Loading -> SubmitFeedback(SubmitStatus.Loading, modifier)
        is LoadState.Error -> SubmitFeedback(SubmitStatus.Error(state.message), modifier)
        LoadState.Empty -> empty?.let { EmptyText(stringResource(it), modifier) }
        is LoadState.Success -> content(state.value)
    }
}
