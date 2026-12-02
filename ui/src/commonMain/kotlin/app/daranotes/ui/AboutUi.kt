package app.daranotes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathData
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.daranotes.core.AppVersion

/** The app's source code and issues. */
const val REPOSITORY_URL = "https://github.com/forbesrodney/dara-notes"

/** The app icon, drawn from art/dara_icon.svg (see AppIconArt): the knot on a rounded square. */
val AppIcon: ImageVector by lazy {
    val s = AppIconArt.SIZE
    val r = AppIconArt.CORNER
    ImageVector.Builder("Dara Notes", s.dp, s.dp, s, s)
        .addPath(
            pathData = PathData {
                moveTo(r, 0f)
                lineTo(s - r, 0f)
                arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = s, y1 = r)
                lineTo(s, s - r)
                arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = s - r, y1 = s)
                lineTo(r, s)
                arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 0f, y1 = s - r)
                lineTo(0f, r)
                arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = r, y1 = 0f)
                close()
            },
            fill = SolidColor(Color(AppIconArt.BACKGROUND)),
        )
        .addPath(
            pathData = addPathNodes(AppIconArt.path),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color(AppIconArt.FOREGROUND)),
        )
        .build()
}

/**
 * The About box: the app icon, name, version and build, so a bug report can say which build
 * it's about, then who makes it and where the source is. Opened from the note list's title,
 * Settings, and on a Mac the app menu's About item. The version and build can be selected, to
 * copy them.
 */
@Composable
fun AboutDialog(version: AppVersion, onDismiss: () -> Unit) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        // With an icon, the dialog centers the icon and title.
        icon = { Image(AppIcon, contentDescription = null, modifier = Modifier.size(72.dp)) },
        title = { Text("Dara Notes", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SelectionContainer {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (version.name.isNotEmpty()) Text("Version ${version.name}", textAlign = TextAlign.Center)
                        // On lines of their own, so a narrow screen or a large font never breaks one.
                        Text(version.buildLine, textAlign = TextAlign.Center)
                        version.buildDate?.let { Text(it, textAlign = TextAlign.Center) }
                    }
                }
                Text("Rodney C Forbes", textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                Text(
                    REPOSITORY_URL.removePrefix("https://"),
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clickable { runCatching { uri.openUri(REPOSITORY_URL) } }
                        .padding(vertical = 4.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
