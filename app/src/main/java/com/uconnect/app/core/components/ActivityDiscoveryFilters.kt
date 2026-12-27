package com.uconnect.app.core.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

data class FilterOption(
    val value: String?,
    val label: String
)

object ActivityFilterOptions {
    const val MAX_SEARCH_LENGTH = 120

    val typeOptions = listOf(
        FilterOption(value = null, label = "Semua"),
        FilterOption(value = "campus_event", label = "Event Kampus"),
        FilterOption(value = "open_activity", label = "Aktivitas Terbuka")
    )

    val categoryOptions = listOf(
        FilterOption(value = "academic", label = "Akademik"),
        FilterOption(value = "organization", label = "Organisasi"),
        FilterOption(value = "sports", label = "Olahraga"),
        FilterOption(value = "social", label = "Sosial"),
        FilterOption(value = "other", label = "Lainnya")
    )
}

@Composable
fun ActivitySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSearch: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { next ->
                val clipped = if (next.length > ActivityFilterOptions.MAX_SEARCH_LENGTH) {
                    next.take(ActivityFilterOptions.MAX_SEARCH_LENGTH)
                } else {
                    next
                }
                onQueryChange(clipped)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            placeholder = {
                Text(text = "Cari judul aktivitas...")
            },
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = "Cari",
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        enabled = enabled
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = "Hapus pencarian",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { onSearch?.invoke() }
            )
        )
    }
}

@Composable
fun ActivityTypeFilterRow(
    selectedType: String?,
    onTypeSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm)
    ) {
        items(ActivityFilterOptions.typeOptions, key = { it.label }) { option ->
            val selected = selectedType == option.value
            FilterChip(
                selected = selected,
                onClick = {
                    val next = if (selected && option.value != null) null else option.value
                    onTypeSelected(next)
                },
                enabled = enabled,
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                leadingIcon = if (selected) {
                    {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
                label = {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )
        }
    }
}

@Composable
fun ActivityCategoryFilterRow(
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onResetFilters: (() -> Unit)? = null,
    showResetAction: Boolean = false
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm)
        ) {
            items(ActivityFilterOptions.categoryOptions, key = { it.label }) { option ->
                val selected = selectedCategory == option.value
                FilterChip(
                    selected = selected,
                    onClick = {
                        val next = if (selected) null else option.value
                        onCategorySelected(next)
                    },
                    enabled = enabled,
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        null
                    },
                    label = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }

        if (showResetAction && onResetFilters != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onResetFilters,
                    enabled = enabled
                ) {
                    Text(text = "Reset filter")
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, name = "320dp Narrow")
@Preview(showBackground = true, widthDp = 360, name = "360dp Standard")
@Preview(showBackground = true, widthDp = 412, fontScale = 1.3f, name = "412dp Large Font")
@Composable
private fun ActivityDiscoveryFiltersPreview() {
    UConnectTheme {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            ActivitySearchBar(
                query = "Kotlin",
                onQueryChange = {}
            )
            ActivityTypeFilterRow(
                selectedType = null,
                onTypeSelected = {}
            )
            ActivityCategoryFilterRow(
                selectedCategory = "academic",
                onCategorySelected = {},
                showResetAction = true,
                onResetFilters = {}
            )
        }
    }
}