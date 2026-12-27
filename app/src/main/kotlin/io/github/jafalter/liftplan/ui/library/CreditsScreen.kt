package io.github.jafalter.liftplan.ui.library

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Media
import io.github.jafalter.liftplan.ui.ScreenTitleBar

private const val LICENSE_URL = "https://creativecommons.org/licenses/by-sa/4.0/"

/** Names the source, author, licence and changes for all media, as the licence asks for. */
@Composable
fun CreditsScreen(exercises: List<Exercise>, onBack: () -> Unit) {
    val links = LocalUriHandler.current
    // Without a browser there is nothing to open, which must not crash the app.
    val openLink = { url: String -> runCatching { links.openUri(url) }.let {} }

    Scaffold(topBar = { ScreenTitleBar(stringResource(R.string.credits_title), onBack) }) { innerPadding ->
        LazyColumn(contentPadding = innerPadding) {
            item {
                Text(
                    text = stringResource(R.string.credits_version, appVersion(LocalContext.current)),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                Text(stringResource(R.string.credits_intro), Modifier.padding(horizontal = 16.dp))
                TextButton(onClick = { openLink(LICENSE_URL) }, Modifier.padding(horizontal = 4.dp)) {
                    Text(stringResource(R.string.credits_license))
                }
            }
            val credited = exercises.mapNotNull { exercise -> exercise.media?.let { Credit(exercise, it) } }
            credits(R.string.credits_videos, credited.filter { it.media.type == Media.Type.VIDEO }, openLink)
            credits(R.string.credits_drawings, credited.filter { it.media.type == Media.Type.DRAWING }, openLink)
        }
    }
}

private data class Credit(val exercise: Exercise, val media: Media)

private fun LazyListScope.credits(@StringRes title: Int, credits: List<Credit>, openLink: (String) -> Unit) {
    item {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            for (changes in credits.map { it.media.changes }.distinct()) {
                Text(stringResource(R.string.credits_changes, changes), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    items(credits, key = { it.exercise.id }) { (exercise, media) ->
        ListItem(
            supportingContent = { Text(media.author) },
            modifier = Modifier.clickable { openLink(media.source) }
        ) {
            Text(exercise.name)
        }
    }
}

private fun appVersion(context: Context) =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
