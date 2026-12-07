// TODO(review): temporary — keeps the token across process death for testing saved state. Delete this file (and its hook in App.kt) before pushing.
package nl.carsharing.app.dev

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import nl.carsharing.app.api.Session

/** Call before App reads the token, so the restored token is there in the first composition. */
@Composable
fun KeepTokenAcrossProcessDeath(session: Session) {
    var savedToken by rememberSaveable { mutableStateOf<String?>(null) }
    remember { savedToken?.let { if (session.token.value == null) session.save(it) } }
    LaunchedEffect(session) { session.token.collect { savedToken = it } }
}
