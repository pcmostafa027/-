package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.MealEntry
import com.example.data.MealSlot
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCoral
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun MealPlannerScreen(
    mealsState: UiState<List<MealEntry>>,
    settings: UserSettings,
    onSaveMeal: (String?, String, String, MealSlot, Long, Long, Double, Double, Double, Boolean) -> Unit,
    onToggleMealCompleted: (MealEntry) -> Unit,
    onDeleteMeal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    var selectedEpochDay by remember { mutableLongStateOf(today.toEpochDay()) }
    var selectedSlotFilter by remember { mutableStateOf<MealSlot?>(null) }
    var showMealDialog by remember { mutableStateOf(false) }
    var editingMeal by remember { mutableStateOf<MealEntry?>(null) }

    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }
    val weekStart = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDays = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }

    val allMeals = (mealsState as? UiState.Success)?.data.orEmpty()
    val dayMeals = remember(allMeals, selectedEpochDay) {
        allMeals.filter { it.dateEpochDay == selectedEpochDay }
    }
    val filteredMeals = remember(dayMeals, selectedSlotFilter) {
        if (selectedSlotFilter == null) dayMeals else dayMeals.filter { it.slotEnum() == selectedSlotFilter }
    }

    val totalCal = dayMeals.sumOf { it.calories }.toInt()
    val totalProtein = dayMeals.sumOf { it.proteinGrams }.toInt()
    val totalCarbs = dayMeals.sumOf { it.carbsGrams }.toInt()
    val totalFat = dayMeals.sumOf { it.fatGrams }.toInt()
    val weeklyCal = allMeals.filter { it.dateEpochDay in weekStart.toEpochDay()..weekStart.plusDays(6).toEpochDay() }
        .sumOf { it.calories }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Meal Planner",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Daily & weekly nutrition • ${weeklyCal} kcal this week",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                UnderwaterActionPill(
                    label = "Add Meal",
                    icon = Icons.Rounded.Add,
                    selected = true,
                    accentColor = AquaMint,
                    testTag = "add_meal_button",
                    onClick = {
                        editingMeal = null
                        showMealDialog = true
                    }
                )
            }
        }

        // Weekly Schedule Strip
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { selectedEpochDay -= 7L }) { Text("< Prev Week") }
                    TextButton(onClick = { selectedEpochDay = today.toEpochDay() }) {
                        Text(selectedDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                    }
                    TextButton(onClick = { selectedEpochDay += 7L }) { Text("Next Week >") }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(weekDays) { day ->
                        val epoch = day.toEpochDay()
                        val isSelected = epoch == selectedEpochDay
                        val dayLabel = day.format(DateTimeFormatter.ofPattern("EEE d"))
                        UnderwaterActionPill(
                            label = dayLabel,
                            selected = isSelected,
                            accentColor = AquaMint,
                            testTag = "meal_day_${epoch}",
                            onClick = { selectedEpochDay = epoch }
                        )
                    }
                }
            }
        }

        // Calorie & Macro Summary Card
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                val calRatio = (totalCal.toFloat() / settings.dailyCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                UnderwaterCard(modifier = Modifier.fillMaxWidth(), testTag = "meal_macros_card") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Calories", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$totalCal / ${settings.dailyCalorieGoal} kcal",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AquaMint
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { calRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = AquaMint,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MacroColumn("Protein", "${totalProtein}g", AquaCyan)
                        MacroColumn("Carbs", "${totalCarbs}g", AquaAmber)
                        MacroColumn("Fat", "${totalFat}g", AquaCoral)
                    }
                }
            }
        }

        // Meal Slot Filter Chips
        item {
            LazyRow(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    UnderwaterActionPill(
                        label = "All",
                        selected = selectedSlotFilter == null,
                        accentColor = AquaMint,
                        onClick = { selectedSlotFilter = null }
                    )
                }
                items(MealSlot.entries) { slot ->
                    UnderwaterActionPill(
                        label = slot.label,
                        selected = selectedSlotFilter == slot,
                        accentColor = AquaMint,
                        onClick = { selectedSlotFilter = slot }
                    )
                }
            }
        }

        when (mealsState) {
            is UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        Text(mealsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            is UiState.Success -> {
                if (filteredMeals.isEmpty()) {
                    item {
                        UnderwaterCard(
                            onClick = {
                                editingMeal = null
                                showMealDialog = true
                            },
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = AquaMint, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No meals planned for this slot", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap Add Meal to log breakfast, lunch, dinner, or snacks with macros.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredMeals, key = { it.id }) { meal ->
                        UnderwaterCard(
                            onClick = {
                                editingMeal = meal
                                showMealDialog = true
                            },
                            testTag = "meal_card_${meal.id}",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(onClick = { onToggleMealCompleted(meal) }) {
                                        Icon(
                                            imageVector = if (meal.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle meal logged",
                                            tint = if (meal.completed) AquaMint else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${meal.slotEnum().label.uppercase()} • ${meal.calories} kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AquaMint
                                        )
                                        Text(
                                            text = meal.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (meal.description.isNotBlank()) {
                                            Text(
                                                text = meal.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "P ${meal.proteinGrams.toInt()}g  •  C ${meal.carbsGrams.toInt()}g  •  F ${meal.fatGrams.toInt()}g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteMeal(meal.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete meal")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMealDialog) {
        MealEditorDialog(
            initial = editingMeal,
            defaultSlot = selectedSlotFilter ?: MealSlot.BREAKFAST,
            onDismiss = { showMealDialog = false },
            onSave = { name, desc, slot, kcal, p, c, f ->
                onSaveMeal(
                    editingMeal?.id,
                    name,
                    desc,
                    slot,
                    editingMeal?.dateEpochDay ?: selectedEpochDay,
                    kcal,
                    p,
                    c,
                    f,
                    editingMeal?.completed ?: false
                )
                showMealDialog = false
            }
        )
    }
}

@Composable
private fun MacroColumn(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MealEditorDialog(
    initial: MealEntry?,
    defaultSlot: MealSlot,
    onDismiss: () -> Unit,
    onSave: (String, String, MealSlot, Long, Double, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var slot by remember { mutableStateOf(initial?.slotEnum() ?: defaultSlot) }
    var calStr by remember { mutableStateOf((initial?.calories ?: 500L).toString()) }
    var pStr by remember { mutableStateOf((initial?.proteinGrams?.toInt() ?: 35).toString()) }
    var cStr by remember { mutableStateOf((initial?.carbsGrams?.toInt() ?: 50).toString()) }
    var fStr by remember { mutableStateOf((initial?.fatGrams?.toInt() ?: 16).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Custom Meal" else "Edit Meal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    MealSlot.entries.forEach { s ->
                        UnderwaterActionPill(
                            label = s.label.take(5),
                            selected = slot == s,
                            accentColor = AquaMint,
                            onClick = { slot = s },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Meal Name") },
                    placeholder = { Text("e.g., Wild Salmon Bowl") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("meal_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Food Description") },
                    placeholder = { Text("Ingredients & notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = calStr,
                    onValueChange = { calStr = it.filter(Char::isDigit) },
                    label = { Text("Calories (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = pStr,
                        onValueChange = { pStr = it.filter(Char::isDigit) },
                        label = { Text("Prot (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cStr,
                        onValueChange = { cStr = it.filter(Char::isDigit) },
                        label = { Text("Carb (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fStr,
                        onValueChange = { fStr = it.filter(Char::isDigit) },
                        label = { Text("Fat (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.ifBlank { "${slot.label} Meal" },
                        description,
                        slot,
                        calStr.toLongOrNull() ?: 0L,
                        pStr.toDoubleOrNull() ?: 0.0,
                        cStr.toDoubleOrNull() ?: 0.0,
                        fStr.toDoubleOrNull() ?: 0.0
                    )
                },
                modifier = Modifier.testTag("save_meal_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
