//
//  CommentSheet.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.naveengaur.designreviewkit.model.Severity
import com.naveengaur.designreviewkit.presentation.CommentDraft

/**
 * Severity picker and commentary editor for one annotation.
 *
 * Dismissing without saving cancels the annotation entirely — the caller
 * removes the rect, enforcing "every annotation has a comment".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentSheet(
    draft: CommentDraft,
    onSeverityChange: (Severity) -> Unit,
    onSave: (text: String, severity: Severity) -> Unit,
    onCancel: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by rememberSaveable(draft.id) { mutableStateOf(draft.text) }
    var severity by rememberSaveable(draft.id) { mutableStateOf(draft.severity) }

    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Text(draft.title, style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { onSave(text, severity) },
                    enabled = text.isNotBlank(),
                ) {
                    Text("Save")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in listOf(Severity.LOW, Severity.MEDIUM, Severity.HIGH)) {
                    FilterChip(
                        selected = severity == option,
                        onClick = {
                            severity = option
                            onSeverityChange(option)
                        },
                        label = { Text(option.displayName) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(option.color, CircleShape),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = option.color.copy(alpha = 0.18f),
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("What's wrong here?") },
                minLines = 3,
                maxLines = 6,
            )
        }
    }
}
