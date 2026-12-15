package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.decodeBase64ToImageBitmapAsync
import com.example.core.encodePickedPhotoToBase64
import com.example.core.getCachedBase64Bitmap
import com.example.data.ProSheet
import com.example.data.ProSheetRow
import com.example.data.UiState
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaIndigo
import com.example.ui.theme.AquaMint
import com.example.ui.theme.AquaViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.underwater.LocalIsDarkTheme
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ExcelRibbonTab(val label: String) {
    HOME("Home"),
    INSERT("Insert"),
    FORMULAS("Formulas"),
    DATA("Data")
}

private enum class ProSortMode(val label: String) {
    ROW_ORDER("Row #"),
    STARS_DESC("Stars ★"),
    VALUE_DESC("Number ↓")
}

private fun formatExcelNumber(value: Double): String {
    if (value == 0.0) return "0"
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

@Composable
fun NotebookProScreen(
    sheetsState: UiState<List<ProSheet>>,
    selectedSheetId: String?,
    rowsState: UiState<List<ProSheetRow>>,
    onSelectSheet: (String) -> Unit,
    onCreateSheet: (String, String, Long) -> Unit,
    onUpdateSheet: (String, String, String) -> Unit,
    onDeleteSheet: (String) -> Unit,
    onSaveRow: (String, String?, Long, String, String, String, Long, Double, String) -> Unit,
    onUpdateRowScore: (String, String, Long?, Double?, String?) -> Unit,
    onDeleteRow: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current

    val sheets = (sheetsState as? UiState.Success)?.data.orEmpty()
    val rawRows = (rowsState as? UiState.Success)?.data.orEmpty()

    // Auto-select first sheet or seed an initial Excel sheet once for first-time users
    var seededDefault by remember { mutableStateOf(false) }
    LaunchedEffect(sheetsState, sheets, selectedSheetId) {
        if (sheetsState is UiState.Success) {
            if (sheets.isEmpty() && !seededDefault) {
                seededDefault = true
                onCreateSheet("Sheet 1", "Score", 0L)
            } else if (sheets.isNotEmpty() && (selectedSheetId == null || sheets.none { it.id == selectedSheetId })) {
                onSelectSheet(sheets.first().id)
            }
        }
    }

    val activeSheet = sheets.firstOrNull { it.id == selectedSheetId } ?: sheets.firstOrNull()
    val activeSheetId = activeSheet?.id

    var activeRibbonTab by remember { mutableStateOf(ExcelRibbonTab.HOME) }
    var sortMode by remember { mutableStateOf(ProSortMode.ROW_ORDER) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeRowId by remember(activeSheetId) { mutableStateOf<String?>(null) }

    var showSheetDialog by remember { mutableStateOf(false) }
    var editingSheet by remember { mutableStateOf<ProSheet?>(null) }

    var showRowEditor by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<ProSheetRow?>(null) }

    var quickNumberRow by remember { mutableStateOf<ProSheetRow?>(null) }
    var previewPhotoRow by remember { mutableStateOf<ProSheetRow?>(null) }
    var pendingPhotoTargetRow by remember { mutableStateOf<ProSheetRow?>(null) }

    val directPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetRow = pendingPhotoTargetRow
        val sheetId = activeSheetId
        pendingPhotoTargetRow = null
        if (uri != null && targetRow != null && !sheetId.isNullOrBlank()) {
            scope.launch {
                val encoded = encodePickedPhotoToBase64(context, uri)
                if (!encoded.isNullOrBlank()) {
                    onSaveRow(
                        sheetId,
                        targetRow.id,
                        targetRow.rowIndex,
                        targetRow.rowLabel,
                        targetRow.noteText,
                        encoded,
                        targetRow.stars,
                        targetRow.numericValue,
                        targetRow.valueNote
                    )
                }
            }
        }
    }

    val displayedRows = remember(rawRows, searchQuery, sortMode) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            rawRows
        } else {
            rawRows.filter { r ->
                r.rowLabel.lowercase().contains(q) ||
                    r.noteText.lowercase().contains(q) ||
                    r.valueNote.lowercase().contains(q)
            }
        }
        when (sortMode) {
            ProSortMode.ROW_ORDER -> filtered.sortedBy { it.rowIndex }
            ProSortMode.STARS_DESC -> filtered.sortedWith(
                compareByDescending<ProSheetRow> { it.stars }.thenBy { it.rowIndex }
            )
            ProSortMode.VALUE_DESC -> filtered.sortedWith(
                compareByDescending<ProSheetRow> { it.numericValue }.thenBy { it.rowIndex }
            )
        }
    }

    val selectedRow = displayedRows.firstOrNull { it.id == activeRowId } ?: displayedRows.firstOrNull()
    val totalStars = remember(rawRows) { rawRows.sumOf { it.stars } }
    val avgStars = remember(rawRows) {
        if (rawRows.isEmpty()) 0.0 else totalStars.toDouble() / rawRows.size.toDouble()
    }
    val sumNumbers = remember(rawRows) { rawRows.sumOf { it.numericValue } }
    val avgNumbers = remember(rawRows) {
        if (rawRows.isEmpty()) 0.0 else sumNumbers / rawRows.size.toDouble()
    }
    val photoCount = remember(rawRows) { rawRows.count { it.photoData.isNotBlank() } }

    val gridLineColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Title + Quick New Row
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.TableChart,
                            contentDescription = null,
                            tint = AquaMint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Notebook Pro",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Excel-style sheets • Text & photo paired with stars & numbers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                UnderwaterActionPill(
                    label = "+ Row",
                    icon = Icons.Rounded.Add,
                    selected = true,
                    accentColor = AquaMint,
                    testTag = "pro_add_row_top_button",
                    onClick = {
                        if (activeSheetId != null) {
                            editingRow = null
                            showRowEditor = true
                        } else {
                            editingSheet = null
                            showSheetDialog = true
                        }
                    }
                )
            }
        }

        // MULTI-ROW MICROSOFT EXCEL-STYLE RIBBON MENU
        item {
            UnderwaterCard(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                waveAmplitude = 0.16f
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // RIBBON ROW 1: Workbook Sheet Tabs
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(sheets, key = { it.id }) { sheet ->
                            val isSelected = sheet.id == activeSheetId
                            UnderwaterActionPill(
                                label = sheet.title,
                                icon = Icons.Rounded.GridOn,
                                selected = isSelected,
                                accentColor = AquaMint,
                                testTag = "pro_sheet_tab_${sheet.id}",
                                onClick = { onSelectSheet(sheet.id) }
                            )
                        }
                        item {
                            UnderwaterActionPill(
                                label = "+ Sheet",
                                icon = Icons.Rounded.Add,
                                selected = false,
                                accentColor = AquaCyan,
                                testTag = "pro_new_sheet_button",
                                onClick = {
                                    editingSheet = null
                                    showSheetDialog = true
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = gridLineColor)

                    // RIBBON ROW 2: Excel Menu Tabs (Home | Insert | Formulas | Data)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(ExcelRibbonTab.entries) { tab ->
                            val selected = activeRibbonTab == tab
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeRibbonTab = tab }
                                    .testTag("pro_ribbon_tab_${tab.name.lowercase()}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    AquaCyan.copy(alpha = if (isDark) 0.28f else 0.20f)
                                } else {
                                    Color.Transparent
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, AquaCyan.copy(alpha = 0.7f))
                                } else {
                                    null
                                }
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) AquaCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // RIBBON ROW 3: Contextual Multi-Command Ribbon Bar
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (activeRibbonTab) {
                            ExcelRibbonTab.HOME -> {
                                item {
                                    UnderwaterActionPill(
                                        label = "Add Row",
                                        icon = Icons.Rounded.Add,
                                        selected = false,
                                        accentColor = AquaMint,
                                        testTag = "ribbon_add_row",
                                        onClick = {
                                            if (activeSheetId != null) {
                                                editingRow = null
                                                showRowEditor = true
                                            }
                                        }
                                    )
                                }
                                item {
                                    UnderwaterActionPill(
                                        label = "Edit Cell",
                                        icon = Icons.Rounded.Edit,
                                        selected = selectedRow != null,
                                        accentColor = AquaCyan,
                                        testTag = "ribbon_edit_cell",
                                        onClick = {
                                            if (selectedRow != null) {
                                                editingRow = selectedRow
                                                showRowEditor = true
                                            }
                                        }
                                    )
                                }
                                item {
                                    UnderwaterActionPill(
                                        label = "Sheet Setup",
                                        icon = Icons.Rounded.Tune,
                                        selected = false,
                                        accentColor = AquaIndigo,
                                        testTag = "ribbon_sheet_setup",
                                        onClick = {
                                            if (activeSheet != null) {
                                                editingSheet = activeSheet
                                                showSheetDialog = true
                                            }
                                        }
                                    )
                                }
                                item {
                                    UnderwaterActionPill(
                                        label = "Filter",
                                        icon = Icons.Rounded.Search,
                                        selected = showSearchBar,
                                        accentColor = AquaViolet,
                                        testTag = "ribbon_filter_toggle",
                                        onClick = { showSearchBar = !showSearchBar }
                                    )
                                }
                            }

                            ExcelRibbonTab.INSERT -> {
                                item {
                                    UnderwaterActionPill(
                                        label = "Attach Photo",
                                        icon = Icons.Rounded.AddPhotoAlternate,
                                        selected = true,
                                        accentColor = AquaCyan,
                                        testTag = "ribbon_attach_photo",
                                        onClick = {
                                            val target = selectedRow
                                            if (target != null) {
                                                pendingPhotoTargetRow = target
                                                directPhotoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            } else if (activeSheetId != null) {
                                                editingRow = null
                                                showRowEditor = true
                                            }
                                        }
                                    )
                                }
                                item {
                                    UnderwaterActionPill(
                                        label = "Quick Blank Row",
                                        icon = Icons.Rounded.Add,
                                        selected = false,
                                        accentColor = AquaMint,
                                        testTag = "ribbon_quick_blank_row",
                                        onClick = {
                                            if (activeSheetId != null) {
                                                val nextIdx = (rawRows.maxOfOrNull { it.rowIndex } ?: -1L) + 1L
                                                onSaveRow(
                                                    activeSheetId,
                                                    null,
                                                    nextIdx,
                                                    "Row ${nextIdx + 1}",
                                                    "",
                                                    "",
                                                    0L,
                                                    0.0,
                                                    ""
                                                )
                                            }
                                        }
                                    )
                                }
                                item {
                                    UnderwaterActionPill(
                                        label = "View Photo",
                                        icon = Icons.Rounded.PhotoLibrary,
                                        selected = selectedRow?.photoData?.isNotEmpty() == true,
                                        accentColor = AquaIndigo,
                                        onClick = {
                                            if (selectedRow != null && selectedRow.photoData.isNotBlank()) {
                                                previewPhotoRow = selectedRow
                                            }
                                        }
                                    )
                                }
                            }

                            ExcelRibbonTab.FORMULAS -> {
                                item {
                                    ExcelStatBadge(
                                        title = "SUM(${activeSheet?.metricLabel ?: "Value"})",
                                        value = formatExcelNumber(sumNumbers),
                                        accent = AquaMint
                                    )
                                }
                                item {
                                    ExcelStatBadge(
                                        title = "AVG(${activeSheet?.metricLabel ?: "Value"})",
                                        value = formatExcelNumber(avgNumbers),
                                        accent = AquaCyan
                                    )
                                }
                                item {
                                    ExcelStatBadge(
                                        title = "SUM(★)",
                                        value = "$totalStars ★",
                                        accent = AquaAmber
                                    )
                                }
                                item {
                                    ExcelStatBadge(
                                        title = "AVG(★)",
                                        value = String.format(Locale.US, "%.1f ★", avgStars),
                                        accent = AquaIndigo
                                    )
                                }
                            }

                            ExcelRibbonTab.DATA -> {
                                items(ProSortMode.entries) { mode ->
                                    UnderwaterActionPill(
                                        label = mode.label,
                                        icon = Icons.Rounded.Sort,
                                        selected = sortMode == mode,
                                        accentColor = AquaCyan,
                                        testTag = "ribbon_sort_${mode.name.lowercase()}",
                                        onClick = { sortMode = mode }
                                    )
                                }
                                if (activeSheet != null && sheets.size > 1) {
                                    item {
                                        UnderwaterActionPill(
                                            label = "Delete Sheet",
                                            icon = Icons.Rounded.DeleteOutline,
                                            selected = false,
                                            accentColor = MaterialTheme.colorScheme.error,
                                            testTag = "ribbon_delete_sheet",
                                            onClick = { onDeleteSheet(activeSheet.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // RIBBON ROW 4: Formula / Active Cell Address Bar (fx)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (isDark) 0.42f else 0.55f
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = null,
                                tint = AquaMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (selectedRow != null) "R${selectedRow.rowIndex + 1}" else "fx",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AquaCyan
                            )
                        }
                        VerticalDivider(
                            modifier = Modifier.height(16.dp),
                            color = gridLineColor
                        )
                        Text(
                            text = if (selectedRow != null) {
                                "${selectedRow.rowLabel.ifBlank { "Row ${selectedRow.rowIndex + 1}" }}  |  ★ ${selectedRow.stars}/5  |  ${formatExcelNumber(selectedRow.numericValue)} ${selectedRow.valueNote}".trim()
                            } else {
                                "Tap any row or + Row to start writing text, photos, stars & numbers"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${rawRows.size}r • ${photoCount}img",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = AquaMint
                        )
                    }

                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search rows in ${activeSheet?.title ?: "sheet"}...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pro_search_input")
                        )
                    }
                }
            }
        }

        // DUAL FACING EXCEL TABLES:
        // Left Table = Text + Photo  <--->  Opposite Right Table = Star Rating + Numeric Value
        item {
            when {
                sheetsState is UiState.Loading || rowsState is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                sheetsState is UiState.Error -> {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()) {
                        Text(sheetsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                rowsState is UiState.Error -> {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()) {
                        Text(rowsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                else -> {
                    UnderwaterCard(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(10.dp),
                        waveAmplitude = 0.12f
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val hScrollState = rememberScrollState()
                            val tableMinWidth = maxOf(maxWidth, 640.dp)
                            val metricHeader = activeSheet?.metricLabel?.ifBlank { "Number" } ?: "Number"

                            Column(
                                modifier = Modifier
                                    .horizontalScroll(hScrollState)
                                    .width(tableMinWidth)
                            ) {
                                // Table Group Titles (Clearly distinguishing Table 1 vs Opposite Table 2)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left Table Group Header (332.dp+)
                                    Surface(
                                        modifier = Modifier.weight(1.32f),
                                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                                        color = AquaCyan.copy(alpha = if (isDark) 0.22f else 0.16f),
                                        border = BorderStroke(1.dp, AquaCyan.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "TABLE 1 • TEXT & PHOTO",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = AquaCyan,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    // Opposite Right Table Group Header
                                    Surface(
                                        modifier = Modifier.weight(1.0f),
                                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                                        color = AquaMint.copy(alpha = if (isDark) 0.22f else 0.16f),
                                        border = BorderStroke(1.dp, AquaMint.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "TABLE 2 (OPPOSITE) • ★ & $metricHeader",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = AquaMint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                // Excel Column Letter & Field Headers (A, B | C, D)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Left Table Columns
                                    Row(
                                        modifier = Modifier
                                            .weight(1.32f)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                    alpha = if (isDark) 0.48f else 0.72f
                                                )
                                            )
                                            .border(1.dp, gridLineColor)
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExcelHeaderCell("#", width = 36.dp)
                                        VerticalDivider(modifier = Modifier.height(20.dp), color = gridLineColor)
                                        ExcelHeaderCell("A • Text Note", modifier = Modifier.weight(1f))
                                        VerticalDivider(modifier = Modifier.height(20.dp), color = gridLineColor)
                                        ExcelHeaderCell("B • Photo", width = 84.dp)
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    // Opposite Right Table Columns
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                    alpha = if (isDark) 0.48f else 0.72f
                                                )
                                            )
                                            .border(1.dp, gridLineColor)
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExcelHeaderCell("#", width = 32.dp)
                                        VerticalDivider(modifier = Modifier.height(20.dp), color = gridLineColor)
                                        ExcelHeaderCell("C • Stars ★", width = 148.dp)
                                        VerticalDivider(modifier = Modifier.height(20.dp), color = gridLineColor)
                                        ExcelHeaderCell("D • $metricHeader", modifier = Modifier.weight(1f))
                                        VerticalDivider(modifier = Modifier.height(20.dp), color = gridLineColor)
                                        ExcelHeaderCell("", width = 40.dp)
                                    }
                                }

                                if (displayedRows.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, gridLineColor)
                                            .clickable {
                                                if (activeSheetId != null) {
                                                    editingRow = null
                                                    showRowEditor = true
                                                }
                                            }
                                            .padding(vertical = 28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No rows yet. Tap \"+ Row\" above to add a row with text, photo, stars & number.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    displayedRows.forEachIndexed { visualIdx, row ->
                                        val isRowSelected = selectedRow?.id == row.id
                                        val rowHighlight = if (isRowSelected) {
                                            AquaCyan.copy(alpha = if (isDark) 0.14f else 0.10f)
                                        } else if (visualIdx % 2 == 1) {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                                        } else {
                                            Color.Transparent
                                        }
                                        val decodedThumb by produceState<ImageBitmap?>(
                                            initialValue = getCachedBase64Bitmap(row.photoData),
                                            key1 = row.photoData
                                        ) {
                                            value = decodeBase64ToImageBitmapAsync(row.photoData)
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // --- TABLE 1 ROW: # + TEXT + PHOTO ---
                                            Row(
                                                modifier = Modifier
                                                    .weight(1.32f)
                                                    .height(72.dp)
                                                    .background(rowHighlight)
                                                    .border(
                                                        width = if (isRowSelected) 1.5.dp else 1.dp,
                                                        color = if (isRowSelected) AquaCyan else gridLineColor
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Row Index Cell
                                                Box(
                                                    modifier = Modifier
                                                        .width(36.dp)
                                                        .height(72.dp)
                                                        .clickable { activeRowId = row.id },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${row.rowIndex + 1}",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (isRowSelected) AquaCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                VerticalDivider(modifier = Modifier.height(72.dp), color = gridLineColor)

                                                // Column A: Text Cell
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(72.dp)
                                                        .clickable {
                                                            activeRowId = row.id
                                                            editingRow = row
                                                            showRowEditor = true
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                                        .testTag("pro_cell_text_${row.id}"),
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = row.rowLabel.ifBlank { "Row ${row.rowIndex + 1}" },
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = row.noteText.ifBlank { "Tap to write text..." },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (row.noteText.isBlank()) {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                VerticalDivider(modifier = Modifier.height(72.dp), color = gridLineColor)

                                                // Column B: Photo Cell
                                                Box(
                                                    modifier = Modifier
                                                        .width(84.dp)
                                                        .height(72.dp)
                                                        .clickable {
                                                            activeRowId = row.id
                                                            if (decodedThumb != null) {
                                                                previewPhotoRow = row
                                                            } else {
                                                                pendingPhotoTargetRow = row
                                                                directPhotoPicker.launch(
                                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                                )
                                                            }
                                                        }
                                                        .padding(6.dp)
                                                        .testTag("pro_cell_photo_${row.id}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val thumb = decodedThumb
                                                    if (thumb != null) {
                                                        Image(
                                                            bitmap = thumb,
                                                            contentDescription = "Photo in row ${row.rowIndex + 1}",
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .clip(RoundedCornerShape(8.dp))
                                                        )
                                                    } else {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                                contentDescription = "Add photo",
                                                                tint = AquaCyan,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                            Text(
                                                                text = "Photo",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AquaCyan
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Sync Divider Gutter between the two facing tables
                                            Box(
                                                modifier = Modifier.width(10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(2.dp)
                                                        .background(if (isRowSelected) AquaMint else gridLineColor)
                                                )
                                            }

                                            // --- TABLE 2 ROW (OPPOSITE): # + STARS + NUMBER ---
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(72.dp)
                                                    .background(rowHighlight)
                                                    .border(
                                                        width = if (isRowSelected) 1.5.dp else 1.dp,
                                                        color = if (isRowSelected) AquaMint else gridLineColor
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Synced Row #
                                                Box(
                                                    modifier = Modifier
                                                        .width(32.dp)
                                                        .height(72.dp)
                                                        .clickable { activeRowId = row.id },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${row.rowIndex + 1}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = if (isRowSelected) AquaMint else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                VerticalDivider(modifier = Modifier.height(72.dp), color = gridLineColor)

                                                // Column C: Interactive 5-Star Rating Cell
                                                Column(
                                                    modifier = Modifier
                                                        .width(148.dp)
                                                        .height(72.dp)
                                                        .padding(horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        (1L..5L).forEach { level ->
                                                            val filled = level <= row.stars
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(27.dp)
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .clickable {
                                                                        activeRowId = row.id
                                                                        if (activeSheetId != null) {
                                                                            val nextStars = if (row.stars == level) level - 1L else level
                                                                            onUpdateRowScore(activeSheetId, row.id, nextStars, null, null)
                                                                        }
                                                                    }
                                                                    .testTag("pro_cell_star_${row.id}_$level"),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                                    contentDescription = "$level stars for row ${row.rowIndex + 1}",
                                                                    tint = if (filled) AquaAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                                    modifier = Modifier.size(19.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Text(
                                                        text = "${row.stars} / 5 ★",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                        color = if (row.stars > 0) AquaAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                VerticalDivider(modifier = Modifier.height(72.dp), color = gridLineColor)

                                                // Column D: Numeric Score Cell
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(72.dp)
                                                        .clickable {
                                                            activeRowId = row.id
                                                            quickNumberRow = row
                                                        }
                                                        .padding(horizontal = 8.dp)
                                                        .testTag("pro_cell_number_${row.id}"),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = formatExcelNumber(row.numericValue),
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = AquaMint,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (row.valueNote.isNotBlank()) {
                                                        Text(
                                                            text = row.valueNote,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                VerticalDivider(modifier = Modifier.height(72.dp), color = gridLineColor)

                                                // Row Delete Action
                                                IconButton(
                                                    onClick = {
                                                        if (activeSheetId != null) {
                                                            onDeleteRow(activeSheetId, row.id)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .width(40.dp)
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("pro_delete_row_${row.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Delete row ${row.rowIndex + 1}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // EXCEL SUMMARY FOOTER ROW (SUM / COUNT)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1.32f)
                                            .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                                            .background(AquaCyan.copy(alpha = if (isDark) 0.14f else 0.10f))
                                            .border(
                                                1.dp,
                                                gridLineColor,
                                                RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "ROWS: ${displayedRows.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AquaCyan
                                        )
                                        Text(
                                            text = "PHOTOS: $photoCount",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AquaCyan
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                                            .background(AquaMint.copy(alpha = if (isDark) 0.14f else 0.10f))
                                            .border(
                                                1.dp,
                                                gridLineColor,
                                                RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "TOTAL ★: $totalStars",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AquaAmber
                                        )
                                        Text(
                                            text = "SUM: ${formatExcelNumber(sumNumbers)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = AquaMint
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheetDialog) {
        ProSheetEditorDialog(
            initial = editingSheet,
            onDismiss = { showSheetDialog = false },
            onSave = { title, metricLabel ->
                val target = editingSheet
                if (target == null) {
                    onCreateSheet(title, metricLabel, sheets.size.toLong())
                } else {
                    onUpdateSheet(target.id, title, metricLabel)
                }
                showSheetDialog = false
            }
        )
    }

    if (showRowEditor && activeSheetId != null) {
        val nextIndex = (rawRows.maxOfOrNull { it.rowIndex } ?: -1L) + 1L
        ProRowCellEditorDialog(
            initial = editingRow,
            defaultRowIndex = nextIndex,
            metricLabel = activeSheet?.metricLabel ?: "Value",
            onDismiss = { showRowEditor = false },
            onSave = { rowIndex, rowLabel, noteText, photoData, stars, numericValue, valueNote ->
                onSaveRow(
                    activeSheetId,
                    editingRow?.id,
                    rowIndex,
                    rowLabel,
                    noteText,
                    photoData,
                    stars,
                    numericValue,
                    valueNote
                )
                showRowEditor = false
            }
        )
    }

    val targetQuick = quickNumberRow
    if (targetQuick != null && activeSheetId != null) {
        ProQuickNumberDialog(
            row = targetQuick,
            metricLabel = activeSheet?.metricLabel ?: "Value",
            onDismiss = { quickNumberRow = null },
            onSave = { stars, number, unit ->
                onUpdateRowScore(activeSheetId, targetQuick.id, stars, number, unit)
                quickNumberRow = null
            }
        )
    }

    val targetPreview = previewPhotoRow
    if (targetPreview != null && activeSheetId != null) {
        ProPhotoPreviewDialog(
            row = targetPreview,
            onDismiss = { previewPhotoRow = null },
            onReplacePhoto = {
                pendingPhotoTargetRow = targetPreview
                directPhotoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemovePhoto = {
                onSaveRow(
                    activeSheetId,
                    targetPreview.id,
                    targetPreview.rowIndex,
                    targetPreview.rowLabel,
                    targetPreview.noteText,
                    "",
                    targetPreview.stars,
                    targetPreview.numericValue,
                    targetPreview.valueNote
                )
            }
        )
    }
}

@Composable
private fun ExcelHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    width: Dp? = null
) {
    val sizedModifier = if (width != null) modifier.width(width) else modifier
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = sizedModifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ExcelStatBadge(
    title: String,
    value: String,
    accent: Color
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDark) 0.20f else 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1
            )
        }
    }
}
