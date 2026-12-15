package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.decodeBase64ToImageBitmap
import com.example.core.encodePickedPhotoToBase64
import com.example.data.ProSheet
import com.example.data.ProSheetRow
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import kotlinx.coroutines.launch

@Composable
internal fun ProSheetEditorDialog(
    initial: ProSheet?,
    onDismiss: () -> Unit,
    onSave: (title: String, metricLabel: String) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var metricLabel by remember(initial) { mutableStateOf(initial?.metricLabel ?: "Value") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Excel Sheet" else "Edit Sheet Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text("Sheet Name") },
                    placeholder = { Text("e.g. Workout Log, Meal Scores") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_sheet_title_input")
                )
                OutlinedTextField(
                    value = metricLabel,
                    onValueChange = { metricLabel = it.take(40) },
                    label = { Text("Opposite Table Number Column") },
                    placeholder = { Text("e.g. Score, Weight, Price, Reps") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_sheet_metric_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeTitle = title.trim().ifEmpty { "Sheet" }
                    val safeMetric = metricLabel.trim().ifEmpty { "Value" }
                    onSave(safeTitle, safeMetric)
                },
                modifier = Modifier.testTag("save_pro_sheet_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun ProRowCellEditorDialog(
    initial: ProSheetRow?,
    defaultRowIndex: Long,
    metricLabel: String,
    onDismiss: () -> Unit,
    onSave: (
        rowIndex: Long,
        rowLabel: String,
        noteText: String,
        photoData: String,
        stars: Long,
        numericValue: Double,
        valueNote: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rowLabel by remember(initial) { mutableStateOf(initial?.rowLabel ?: "Row ${defaultRowIndex + 1}") }
    var noteText by remember(initial) { mutableStateOf(initial?.noteText ?: "") }
    var photoData by remember(initial) { mutableStateOf(initial?.photoData ?: "") }
    var stars by remember(initial) { mutableLongStateOf(initial?.stars ?: 0L) }
    var numericInput by remember(initial) {
        mutableStateOf(
            if (initial == null || initial.numericValue == 0.0) ""
            else if (initial.numericValue % 1.0 == 0.0) initial.numericValue.toLong().toString()
            else initial.numericValue.toString()
        )
    }
    var valueNote by remember(initial) { mutableStateOf(initial?.valueNote ?: "") }
    var encodingPhoto by remember { mutableStateOf(false) }

    val decodedPreview = remember(photoData) { decodeBase64ToImageBitmap(photoData) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            encodingPhoto = true
            scope.launch {
                val encoded = encodePickedPhotoToBase64(context, uri)
                if (!encoded.isNullOrBlank()) {
                    photoData = encoded
                }
                encodingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "New Spreadsheet Row" else "Edit Row #${initial.rowIndex + 1}"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Table A • Text & Photo Cell",
                    style = MaterialTheme.typography.labelLarge,
                    color = AquaCyan,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = rowLabel,
                    onValueChange = { rowLabel = it.take(60) },
                    label = { Text("Title / Item") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_row_label_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(2000) },
                    label = { Text("Text Note") },
                    placeholder = { Text("Write text for this cell...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_row_text_input")
                )

                // Photo picker & preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (encodingPhoto) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    } else if (decodedPreview != null) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Image(
                                bitmap = decodedPreview,
                                contentDescription = "Cell photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pro_row_pick_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (decodedPreview == null) "Add Photo" else "Replace")
                    }

                    if (photoData.isNotEmpty()) {
                        IconButton(
                            onClick = { photoData = "" },
                            modifier = Modifier.testTag("pro_row_clear_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove photo",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = "Table B (Opposite) • Stars & Number",
                    style = MaterialTheme.typography.labelLarge,
                    color = AquaMint,
                    fontWeight = FontWeight.Bold
                )

                // Star selector (0..5)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Stars: $stars / 5",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (1L..5L).forEach { level ->
                            val selected = level <= stars
                            IconButton(
                                onClick = {
                                    stars = if (stars == level) level - 1L else level
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("pro_dialog_star_$level")
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "$level stars",
                                    tint = if (selected) AquaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = numericInput,
                        onValueChange = { numericInput = it.take(18) },
                        label = { Text(metricLabel) },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pro_row_number_input")
                    )
                    OutlinedTextField(
                        value = valueNote,
                        onValueChange = { valueNote = it.take(40) },
                        label = { Text("Unit / Tag") },
                        placeholder = { Text("pts, kg") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("pro_row_unit_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !encodingPhoto,
                onClick = {
                    val parsed = numericInput.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                    onSave(
                        initial?.rowIndex ?: defaultRowIndex,
                        rowLabel.trim().ifEmpty { "Row ${(initial?.rowIndex ?: defaultRowIndex) + 1}" },
                        noteText,
                        photoData,
                        stars,
                        parsed,
                        valueNote
                    )
                },
                modifier = Modifier.testTag("save_pro_row_button")
            ) {
                Text("Save Row")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun ProQuickNumberDialog(
    row: ProSheetRow,
    metricLabel: String,
    onDismiss: () -> Unit,
    onSave: (stars: Long, numericValue: Double, valueNote: String) -> Unit
) {
    var stars by remember(row) { mutableLongStateOf(row.stars) }
    var numericInput by remember(row) {
        mutableStateOf(
            if (row.numericValue == 0.0) ""
            else if (row.numericValue % 1.0 == 0.0) row.numericValue.toLong().toString()
            else row.numericValue.toString()
        )
    }
    var valueNote by remember(row) { mutableStateOf(row.valueNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Row #${row.rowIndex + 1} • ${row.rowLabel.ifBlank { "Score Cell" }}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Stars ($stars/5)", style = MaterialTheme.typography.titleSmall)
                    Row {
                        (1L..5L).forEach { level ->
                            val active = level <= stars
                            IconButton(
                                onClick = { stars = if (stars == level) level - 1L else level },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "$level stars",
                                    tint = if (active) AquaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = numericInput,
                    onValueChange = { numericInput = it.take(18) },
                    label = { Text(metricLabel) },
                    placeholder = { Text("Enter number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_quick_number_input")
                )
                OutlinedTextField(
                    value = valueNote,
                    onValueChange = { valueNote = it.take(40) },
                    label = { Text("Unit / Short Note") },
                    placeholder = { Text("optional") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = numericInput.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                    onSave(stars, value, valueNote)
                },
                modifier = Modifier.testTag("save_pro_quick_number_button")
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun ProPhotoPreviewDialog(
    row: ProSheetRow,
    onDismiss: () -> Unit,
    onReplacePhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val bitmap = remember(row.photoData) { decodeBase64ToImageBitmap(row.photoData) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = row.rowLabel.ifBlank { "Row #${row.rowIndex + 1} Photo" },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Attached cell photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                if (row.noteText.isNotBlank()) {
                    Text(
                        text = row.noteText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onReplacePhoto()
                }
            ) {
                Text("Change Photo")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onRemovePhoto()
                onDismiss()
            }) {
                Text("Remove", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
