package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExpenseCategory
import com.example.data.ExpenseItem
import com.example.data.TravelCurrencyUtils
import com.example.data.TravelDateUtils
import com.example.data.Trip
import com.example.ui.theme.OutfitDisplayFamily
import com.example.viewmodel.UiState
import kotlin.math.roundToLong

@Composable
fun BudgetScreen(
    trip: Trip,
    expensesState: UiState<List<ExpenseItem>>,
    onOpenSettings: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseItem) -> Unit,
    onDeleteExpense: (ExpenseItem) -> Unit,
    modifier: Modifier = Modifier
) {
    when (expensesState) {
        is UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = expensesState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
        is UiState.Success -> {
            val expenses = expensesState.data
            val totalSpentJpy = remember(expenses) { expenses.sumOf { it.amountJpy } }
            val perPersonJpy = remember(expenses) {
                expenses.sumOf { (it.amountJpy.toDouble() / it.splitCountInt).roundToLong() }
            }
            val categoryTotals = remember(expenses) {
                ExpenseCategory.entries
                    .map { cat -> cat to expenses.filter { it.resolvedCategory == cat }.sumOf { it.amountJpy } }
                    .filter { it.second > 0L }
                    .sortedByDescending { it.second }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Budget summary card
                item(key = "budget_summary") {
                    BudgetSummaryCard(
                        trip = trip,
                        totalSpentJpy = totalSpentJpy,
                        perPersonJpy = perPersonJpy,
                        categoryTotals = categoryTotals,
                        onOpenSettings = onOpenSettings
                    )
                }

                // Quick live currency converter card (shown especially when foreign currency, or toggleable for JPY)
                item(key = "currency_converter") {
                    QuickCurrencyConverterCard(
                        trip = trip,
                        onOpenSettings = onOpenSettings
                    )
                }

                item(key = "expenses_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "支出メモ（${expenses.size}件）",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = onAddExpense,
                            modifier = Modifier.testTag("budget_inline_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("支出を追加")
                        }
                    }
                }

                if (expenses.isEmpty()) {
                    item(key = "expenses_empty") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "まだ支出が記録されていません",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "航空券・ホテル代や現地での食事・お土産を現地通貨または日本円で記録できます。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(items = expenses, key = { it.id }) { expense ->
                        ExpenseRowCard(
                            expense = expense,
                            onClick = { onEditExpense(expense) },
                            onDelete = { onDeleteExpense(expense) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetSummaryCard(
    trip: Trip,
    totalSpentJpy: Long,
    perPersonJpy: Long,
    categoryTotals: List<Pair<ExpenseCategory, Long>>,
    onOpenSettings: () -> Unit
) {
    val currency = trip.resolvedCurrency
    val rate = trip.resolvedRateToJpy
    val budget = trip.budgetJpy
    val progress = if (budget > 0L) (totalSpentJpy.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
    val isOverBudget = budget > 0L && totalSpentJpy > budget

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("旅行の予算と支出", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("budget_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "通貨・予算設定",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = TravelCurrencyUtils.formatJpy(totalSpentJpy),
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = OutfitDisplayFamily,
                fontWeight = FontWeight.Bold,
                color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )

            if (currency.code != "JPY") {
                val localEq = TravelCurrencyUtils.convertFromJpy(totalSpentJpy, rate)
                Text(
                    text = "現地通貨換算 約 ${TravelCurrencyUtils.formatCurrency(localEq, currency.code)}（${TravelCurrencyUtils.formatRateDescription(currency.code, rate)}）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (perPersonJpy > 0L && perPersonJpy != totalSpentJpy) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "割り勘後の1人あたり目安：${TravelCurrencyUtils.formatJpy(perPersonJpy)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (budget > 0L) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    strokeCap = StrokeCap.Round,
                    color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                val diff = budget - totalSpentJpy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "予算 ${TravelCurrencyUtils.formatJpy(budget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (diff >= 0) "残り ${TravelCurrencyUtils.formatJpy(diff)}"
                        else "予算オーバー ${TravelCurrencyUtils.formatJpy(-diff)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (diff >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("予算上限・通貨レートを設定", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (categoryTotals.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categoryTotals.forEach { (cat, amount) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cat.color.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cat.color)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${cat.labelJa} ${TravelCurrencyUtils.formatJpy(amount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCurrencyConverterCard(
    trip: Trip,
    onOpenSettings: () -> Unit
) {
    val currency = trip.resolvedCurrency
    val rate = trip.resolvedRateToJpy
    var inputText by remember(currency.code) { mutableStateOf(if (currency.code == "JPY") "10000" else "100") }
    var localToJpy by remember { mutableStateOf(true) }

    val parsedAmount = inputText.toDoubleOrNull() ?: 0.0
    val convertedText = if (currency.code == "JPY") {
        "国内旅行（日本円）設定中です。海外通貨の換算を使うには通貨を変更してください。"
    } else if (localToJpy) {
        val jpy = TravelCurrencyUtils.convertToJpy(parsedAmount, currency.code, currency.code, rate)
        "= ${TravelCurrencyUtils.formatJpy(jpy)}"
    } else {
        val local = TravelCurrencyUtils.convertFromJpy(parsedAmount.roundToLong(), rate)
        "= ${TravelCurrencyUtils.formatCurrency(local, currency.code)}"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "現地通貨 かんたん換算（${currency.code}）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = onOpenSettings) {
                    Text("通貨変更", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (currency.code == "JPY") {
                Text(
                    text = convertedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { if (it.length <= 12) inputText = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        suffix = { Text(if (localToJpy) currency.code else "JPY") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("currency_converter_input")
                    )
                    IconButton(
                        onClick = { localToJpy = !localToJpy },
                        modifier = Modifier.testTag("currency_swap_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "換算方向を切り替え",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = convertedText,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = OutfitDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseRowCard(
    expense: ExpenseItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val category = expense.resolvedCategory
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("expense_card_${expense.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(category.color)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val metaParts = buildList {
                    add(category.labelJa)
                    add(TravelDateUtils.formatShortMonthDay(expense.date))
                    if (expense.paidBy.isNotBlank()) add("支払:${expense.paidBy}")
                    if (expense.splitCountInt > 1) add("${expense.splitCountInt}人割り勘")
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = TravelCurrencyUtils.formatJpy(expense.amountJpy),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = OutfitDisplayFamily,
                    fontWeight = FontWeight.Bold
                )
                if (expense.currencyCode != "JPY") {
                    Text(
                        text = TravelCurrencyUtils.formatCurrency(expense.amount, expense.currencyCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetSettingsSheet(
    trip: Trip,
    onSave: (currencyCode: String, rateToJpy: Double, budgetJpy: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCode by remember(trip) { mutableStateOf(trip.resolvedCurrency.code) }
    var rateText by remember(trip) { mutableStateOf(trip.resolvedRateToJpy.toString()) }
    var budgetText by remember(trip) { mutableStateOf(if (trip.budgetJpy > 0L) trip.budgetJpy.toString() else "") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("通貨・予算設定", style = MaterialTheme.typography.titleLarge)

            Text(
                text = "現地通貨を選択",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TravelCurrencyUtils.supportedCurrencies.forEach { opt ->
                    FilterChip(
                        selected = selectedCode == opt.code,
                        onClick = {
                            selectedCode = opt.code
                            rateText = opt.defaultRateToJpy.toString()
                        },
                        label = { Text("${opt.code} (${opt.symbol})") }
                    )
                }
            }

            if (selectedCode != "JPY") {
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { if (it.length <= 10) rateText = it },
                    label = { Text("換算レート（1 $selectedCode あたりの日本円）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = { Text("円") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = budgetText,
                onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) budgetText = it },
                label = { Text("旅行の総予算（日本円・任意）") },
                placeholder = { Text("例：150000") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                prefix = { Text("¥") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val rate = rateText.toDoubleOrNull()?.takeIf { it > 0.0 }
                            ?: TravelCurrencyUtils.optionFor(selectedCode).defaultRateToJpy
                        val budget = budgetText.toLongOrNull() ?: 0L
                        onSave(selectedCode, rate, budget)
                    },
                    modifier = Modifier.testTag("budget_settings_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditorSheet(
    trip: Trip,
    initialExpense: ExpenseItem?,
    memberSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: ExpenseCategory,
        amount: Double,
        currencyCode: String,
        amountJpy: Long,
        paidBy: String,
        splitCount: Int,
        date: String,
        memo: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialExpense) { mutableStateOf(initialExpense?.title ?: "") }
    var category by remember(initialExpense) { mutableStateOf(initialExpense?.resolvedCategory ?: ExpenseCategory.FOOD) }
    var currencyCode by remember(initialExpense, trip.currencyCode) {
        mutableStateOf(initialExpense?.currencyCode ?: trip.resolvedCurrency.code)
    }
    var amountText by remember(initialExpense) {
        mutableStateOf(
            initialExpense?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
        )
    }
    var paidBy by remember(initialExpense) { mutableStateOf(initialExpense?.paidBy ?: "") }
    var splitCount by remember(initialExpense) { mutableIntStateOf(initialExpense?.splitCountInt ?: 1) }
    var date by remember(initialExpense, trip.startDate) { mutableStateOf(initialExpense?.date ?: trip.startDate) }
    var memo by remember(initialExpense) { mutableStateOf(initialExpense?.memo ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val computedJpy = TravelCurrencyUtils.convertToJpy(
        parsedAmount,
        currencyCode,
        trip.resolvedCurrency.code,
        trip.resolvedRateToJpy
    )
    val dateOptions = remember(trip.startDate, trip.endDate) {
        TravelDateUtils.generateDateRange(trip.startDate, trip.endDate)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialExpense == null) "支出を記録" else "支出を編集",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it; validationError = null },
                label = { Text("項目名 *") },
                placeholder = { Text("例：夕食、空港リムジン、お土産") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.labelJa) }
                    )
                }
            }

            if (trip.resolvedCurrency.code != "JPY") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = currencyCode == trip.resolvedCurrency.code,
                        onClick = { currencyCode = trip.resolvedCurrency.code },
                        label = { Text("現地通貨 (${trip.resolvedCurrency.code})") }
                    )
                    FilterChip(
                        selected = currencyCode == "JPY",
                        onClick = { currencyCode = "JPY" },
                        label = { Text("日本円 (JPY)") }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.length <= 12) amountText = it; validationError = null },
                label = { Text("金額 ($currencyCode) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                supportingText = {
                    if (validationError != null) {
                        Text(validationError!!, color = MaterialTheme.colorScheme.error)
                    } else if (parsedAmount > 0.0) {
                        val perPerson = (computedJpy.toDouble() / splitCount).roundToLong()
                        Text(
                            if (splitCount > 1) "日本円換算：${TravelCurrencyUtils.formatJpy(computedJpy)}（1人 ${TravelCurrencyUtils.formatJpy(perPerson)}）"
                            else "日本円換算：${TravelCurrencyUtils.formatJpy(computedJpy)}"
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            if (dateOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dateOptions.forEach { d ->
                        FilterChip(
                            selected = date == d,
                            onClick = { date = d },
                            label = { Text(TravelDateUtils.formatShortMonthDay(d)) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = paidBy,
                    onValueChange = { if (it.length <= 40) paidBy = it },
                    label = { Text("支払った人（任意）") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("割り勘", style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { if (splitCount > 1) splitCount-- }) { Text("−") }
                    Text("${splitCount}人", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { if (splitCount < 20) splitCount++ }) { Text("＋") }
                }
            }

            if (memberSuggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    memberSuggestions.forEach { name ->
                        FilterChip(
                            selected = paidBy == name,
                            onClick = { paidBy = name },
                            label = { Text(name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = memo,
                onValueChange = { if (it.length <= 200) memo = it },
                label = { Text("メモ（任意）") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        when {
                            title.trim().isEmpty() -> validationError = "項目名を入力してください"
                            amt == null || amt <= 0.0 -> validationError = "正しい金額を入力してください"
                            else -> onSave(
                                title.trim(),
                                category,
                                amt,
                                currencyCode,
                                computedJpy,
                                paidBy.trim(),
                                splitCount,
                                date,
                                memo.trim()
                            )
                        }
                    },
                    modifier = Modifier.testTag("expense_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
