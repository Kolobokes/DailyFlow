package com.dailyflow.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailyflow.app.R
import com.dailyflow.app.util.TagParser

/**
 * Compact, unobtrusive #tag badges for task and note cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagPillsRow(
    tags: List<String>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 3
) {
    if (tags.isEmpty()) return
    val visible = tags.take(maxVisible)
    val overflow = tags.size - visible.size

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        visible.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
        if (overflow > 0) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "+$overflow",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Reusable M3 Expressive tag editor with removable chips, inline add input, and suggestions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorSection(
    selectedTags: List<String>,
    suggestedTags: List<String>,
    onTagsChanged: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var tagInput by remember { mutableStateOf("") }
    var showInputField by remember { mutableStateOf(!compact) }

    val availableSuggestions = remember(selectedTags, suggestedTags) {
        val selectedKeys = selectedTags.map { it.lowercase() }.toSet()
        suggestedTags.filter { it.lowercase() !in selectedKeys }
    }

    val commitInput: () -> Unit = {
        val normalized = TagParser.normalizeTag(tagInput)
        if (normalized != null) {
            onTagsChanged(TagParser.mergeTags(selectedTags, listOf(normalized)))
            tagInput = ""
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!compact) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.tags_section_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Selected tags + optional compact "+ #tag" trigger
        if (selectedTags.isNotEmpty() || compact) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(selectedTags, key = { it.lowercase() }) { tag ->
                    InputChip(
                        selected = true,
                        onClick = {
                            onTagsChanged(selectedTags.filterNot { it.equals(tag, ignoreCase = true) })
                        },
                        shape = RoundedCornerShape(10.dp),
                        label = { Text("#$tag", maxLines = 1) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.delete),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    )
                }
                if (compact && !showInputField) {
                    item(key = "add_tag_trigger") {
                        AssistChip(
                            onClick = { showInputField = true },
                            shape = RoundedCornerShape(10.dp),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Tag,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.tags_add_chip)) }
                        )
                    }
                }
                if (compact && !showInputField) {
                    items(availableSuggestions.take(4), key = { "sug_${it.lowercase()}" }) { sug ->
                        SuggestionChip(
                            onClick = { onTagsChanged(TagParser.mergeTags(selectedTags, listOf(sug))) },
                            shape = RoundedCornerShape(10.dp),
                            label = { Text("#$sug", maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (showInputField) {
            OutlinedTextField(
                value = tagInput,
                onValueChange = { tagInput = it.replace(" ", "") },
                placeholder = { Text(stringResource(R.string.tags_input_hint)) },
                leadingIcon = {
                    Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    val canAdd = TagParser.normalizeTag(tagInput) != null
                    IconButton(
                        onClick = commitInput,
                        enabled = canAdd
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.tags_add_chip)
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitInput() }),
                modifier = Modifier.fillMaxWidth()
            )

            if (availableSuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(availableSuggestions.take(10), key = { "picker_${it.lowercase()}" }) { sug ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            modifier = Modifier.clickable {
                                onTagsChanged(TagParser.mergeTags(selectedTags, listOf(sug)))
                            }
                        ) {
                            Text(
                                text = "+ #$sug",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
