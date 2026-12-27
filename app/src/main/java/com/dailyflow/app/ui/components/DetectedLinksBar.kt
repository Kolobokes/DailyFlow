package com.dailyflow.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailyflow.app.util.DetectedActionLink
import com.dailyflow.app.util.DetectedLinkType
import com.dailyflow.app.util.NoteFormattingHelper

/**
 * Displays detected web URLs, phone numbers, and emails as sleek 1-tap clickable pills.
 */
@Composable
fun DetectedLinksBar(
    sourceText: String,
    modifier: Modifier = Modifier
) {
    val links = remember(sourceText) { NoteFormattingHelper.extractLinks(sourceText) }
    if (links.isEmpty()) return

    val context = LocalContext.current

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        items(links, key = { it.uri }) { link ->
            DetectedLinkPill(
                link = link,
                onClick = {
                    val action = when (link.type) {
                        DetectedLinkType.URL -> Intent.ACTION_VIEW
                        DetectedLinkType.PHONE -> Intent.ACTION_DIAL
                        DetectedLinkType.EMAIL -> Intent.ACTION_SENDTO
                    }
                    runCatching {
                        context.startActivity(Intent(action, Uri.parse(link.uri)))
                    }.onFailure {
                        Toast.makeText(context, link.label, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
private fun DetectedLinkPill(
    link: DetectedActionLink,
    onClick: () -> Unit
) {
    val icon = when (link.type) {
        DetectedLinkType.URL -> Icons.Default.OpenInNew
        DetectedLinkType.PHONE -> Icons.Default.Call
        DetectedLinkType.EMAIL -> Icons.Default.Email
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = link.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
