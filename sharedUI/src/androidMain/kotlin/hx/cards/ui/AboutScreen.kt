package hx.cards.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import hx.cards.sharedUI.R

private const val SOURCE_CODE_URL = "https://github.com/homeofhx/cards"
private const val LICENSE_URL = "$SOURCE_CODE_URL/blob/main/LICENSE"

@Composable
internal fun AboutDialog(onBack: () -> Unit) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }

    Dialog(onDismissRequest = onBack) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.widthIn(min = 264.dp, max = 320.dp)
                    .padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.cards_icon_foreground),
                        contentDescription = "Cards app icon",
                        modifier = Modifier.size(80.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Text("Cards", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Version $versionName", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Copyright (c) Harry Xie",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AboutLink("Source Code", SOURCE_CODE_URL)
                    AboutLink("License", LICENSE_URL)
                    AboutLink("Get the Latest Release", "$SOURCE_CODE_URL/releases/latest")
                }
                TextButton(onClick = onBack) { Text("Back") }
            }
        }
    }
}

@Composable
private fun AboutLink(label: String, url: String) {
    val style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url(url, TextLinkStyles(style = style))) { append(label) }
        },
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(vertical = 5.dp),
    )
}
