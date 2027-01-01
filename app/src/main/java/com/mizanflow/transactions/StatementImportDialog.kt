package com.mizanflow.transactions

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.mizanflow.R
import com.mizanflow.data.local.AccountEntity
import com.mizanflow.domain.statementimport.CsvStatementTable
import com.mizanflow.domain.statementimport.StatementColumnMapping
import com.mizanflow.domain.statementimport.StatementCsvParser
import com.mizanflow.domain.statementimport.StatementDecimalConvention
import com.mizanflow.domain.statementimport.StatementImportOptions
import com.mizanflow.domain.statementimport.StatementImportPreview
import com.mizanflow.domain.statementimport.StatementDateFormatDetector
import com.mizanflow.domain.statementimport.StatementDateDetection
import com.mizanflow.domain.statementimport.StatementPreviewRow
import com.mizanflow.domain.statementimport.StatementRowStatus
import java.nio.charset.StandardCharsets
import java.text.DateFormat
import java.util.Date
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StatementImportDialog(
    viewModel: TransactionsViewModel,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var table by remember { mutableStateOf<CsvStatementTable?>(null) }
    var fileLabel by remember { mutableStateOf("") }
    var mappingMode by remember { mutableStateOf("SIGNED") }
    var dateColumn by remember { mutableStateOf(0) }
    var amountColumn by remember { mutableStateOf(1) }
    var debitColumn by remember { mutableStateOf(1) }
    var creditColumn by remember { mutableStateOf(2) }
    var descriptionColumn by remember { mutableStateOf<Int?>(null) }
    var referenceColumn by remember { mutableStateOf<Int?>(null) }
    var datePattern by remember { mutableStateOf("AUTO") }
    var dateFormatExpanded by remember { mutableStateOf(false) }
    var decimalConvention by remember { mutableStateOf(StatementDecimalConvention.COMMA_DECIMAL) }
    var preview by remember { mutableStateOf<StatementImportPreview?>(null) }
    var selectedRows by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var allowedDuplicates by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var completedMessage by remember { mutableStateOf<String?>(null) }
    var previewPage by remember { mutableStateOf(0) }

    fun resetPreview() {
        preview = null
        previewPage = 0
        selectedRows = emptySet()
        allowedDuplicates = emptySet()
        error = null
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                error = null
                table = null
                resetPreview()
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)) {
                            "Could not open the selected file."
                        }.use { input ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(8_192)
                            var total = 0
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= 10_000_000) { "The statement file is larger than 10 MB." }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                        val parsed = StatementCsvParser.parse(String(bytes, StandardCharsets.UTF_8))
                        val label = runCatching {
                            context.contentResolver.query(
                                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                            )?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0)?.take(100) else null
                            }
                        }.getOrNull() ?: "CSV statement"
                        parsed to label
                    }
                }
                loaded.onSuccess { (parsed, label) ->
                    table = parsed
                    fileLabel = label
                    dateColumn = 0
                    amountColumn = if (parsed.headers.size > 1) 1 else 0
                    debitColumn = if (parsed.headers.size > 1) 1 else 0
                    creditColumn = if (parsed.headers.size > 2) 2 else 0
                    descriptionColumn = null
                    referenceColumn = null
                }.onFailure {
                    error = it.message ?: "Could not read the selected CSV file."
                }
                busy = false
            }
        }
    }

    val headers = table?.headers.orEmpty()
    val mapping = if (mappingMode == "SIGNED") {
        StatementColumnMapping(
            dateColumn = dateColumn,
            amountColumn = amountColumn,
            descriptionColumn = descriptionColumn,
            referenceColumn = referenceColumn
        )
    } else {
        StatementColumnMapping(
            dateColumn = dateColumn,
            debitColumn = debitColumn,
            creditColumn = creditColumn,
            descriptionColumn = descriptionColumn,
            referenceColumn = referenceColumn
        )
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.statement_import_title), style = MaterialTheme.typography.titleLarge)
                if (completedMessage != null) {
                    Text(completedMessage!!, color = MaterialTheme.colorScheme.primary)
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.done))
                    }
                } else {
                    Text(stringResource(R.string.statement_import_safety), style = MaterialTheme.typography.bodySmall)
                    AccountPicker(
                        accounts = accounts,
                        selectedId = selectedAccountId,
                        onSelected = { selectedAccountId = it; resetPreview() }
                    )
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/*", "text/csv", "application/csv", "application/vnd.ms-excel")) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) {
                        Text(if (fileLabel.isBlank()) stringResource(R.string.statement_choose_file) else fileLabel)
                    }
                    if (table != null) {
                        Text(stringResource(R.string.statement_rows_loaded, table!!.rows.size), style = MaterialTheme.typography.bodySmall)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.statement_column_mapping), style = MaterialTheme.typography.titleMedium)
                            Column {
                                Text(stringResource(R.string.statement_date_column))
                                ColumnPicker(headers, dateColumn, false) { dateColumn = it ?: 0; resetPreview() }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = mappingMode == "SIGNED", onClick = { mappingMode = "SIGNED"; if (descriptionColumn == amountColumn || descriptionColumn == dateColumn) descriptionColumn = null; resetPreview() })
                                Text(stringResource(R.string.statement_signed_amount))
                                RadioButton(selected = mappingMode == "DEBIT_CREDIT", onClick = { mappingMode = "DEBIT_CREDIT"; if (descriptionColumn == debitColumn || descriptionColumn == creditColumn) descriptionColumn = null; resetPreview() })
                                Text(stringResource(R.string.statement_debit_credit))
                            }
                            if (mappingMode == "SIGNED") {
                                Text(stringResource(R.string.statement_amount_column))
                                ColumnPicker(headers, amountColumn, false) { amountColumn = it ?: 0; resetPreview() }
                            } else {
                                Text(stringResource(R.string.statement_debit_column))
                                ColumnPicker(headers, debitColumn, false) { debitColumn = it ?: 0; resetPreview() }
                                Text(stringResource(R.string.statement_credit_column))
                                ColumnPicker(headers, creditColumn, false) { creditColumn = it ?: 0; resetPreview() }
                            }
                            Text(stringResource(R.string.statement_description_column))
                            ColumnPicker(headers, descriptionColumn, true) { descriptionColumn = it; resetPreview() }
                            Text(stringResource(R.string.statement_reference_column))
                            ColumnPicker(headers, referenceColumn, true) { referenceColumn = it; resetPreview() }
                            Text(stringResource(R.string.statement_date_format), style = MaterialTheme.typography.labelLarge)
                            Box {
                                OutlinedButton(
                                    onClick = { dateFormatExpanded = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        if (datePattern == "AUTO") stringResource(R.string.statement_date_auto)
                                        else datePattern.replace("uuuu", "yyyy")
                                    )
                                }
                                DropdownMenu(
                                    expanded = dateFormatExpanded,
                                    onDismissRequest = { dateFormatExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.statement_date_auto)) },
                                        onClick = { datePattern = "AUTO"; dateFormatExpanded = false; resetPreview() }
                                    )
                                    StatementDateFormatDetector.supportedPatterns.forEach { pattern ->
                                        DropdownMenuItem(
                                            text = { Text(pattern.replace("uuuu", "yyyy")) },
                                            onClick = { datePattern = pattern; dateFormatExpanded = false; resetPreview() }
                                        )
                                    }
                                }
                            }
                            Text(
                                stringResource(R.string.statement_date_format_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(stringResource(R.string.statement_decimal_format))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = decimalConvention == StatementDecimalConvention.COMMA_DECIMAL,
                                    onClick = { decimalConvention = StatementDecimalConvention.COMMA_DECIMAL; resetPreview() }
                                )
                                Text(stringResource(R.string.statement_comma_decimal))
                                RadioButton(
                                    selected = decimalConvention == StatementDecimalConvention.DOT_DECIMAL,
                                    onClick = { decimalConvention = StatementDecimalConvention.DOT_DECIMAL; resetPreview() }
                                )
                                Text(stringResource(R.string.statement_dot_decimal))
                            }
                            Button(
                                enabled = !busy && selectedAccountId.isNotBlank(),
                                onClick = {
                                    val source = table ?: return@Button
                                    val resolvedDatePattern = if (datePattern == "AUTO") {
                                        when (val detection = StatementDateFormatDetector.detect(
                                            source.rows.mapNotNull { it.getOrNull(dateColumn) }
                                        )) {
                                            is StatementDateDetection.Detected -> detection.pattern
                                            is StatementDateDetection.Ambiguous -> {
                                                error = context.getString(
                                                    R.string.statement_date_ambiguous,
                                                    detection.patterns.joinToString(", ") { it.replace("uuuu", "yyyy") }
                                                )
                                                return@Button
                                            }
                                            StatementDateDetection.Unsupported -> {
                                                error = context.getString(R.string.statement_date_unsupported)
                                                return@Button
                                            }
                                        }
                                    } else datePattern
                                    busy = true
                                    error = null
                                    viewModel.previewStatementImport(
                                        accountId = selectedAccountId,
                                        table = source,
                                        mapping = mapping,
                                        options = StatementImportOptions(resolvedDatePattern, decimalConvention),
                                        onError = { error = it; busy = false },
                                        onSuccess = { result ->
                                            preview = result
                                            previewPage = 0
                                            selectedRows = result.rows.filter { it.status == StatementRowStatus.READY }.map { it.rowNumber }.toSet()
                                            allowedDuplicates = emptySet()
                                            busy = false
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(stringResource(R.string.statement_preview_button)) }
                        }
                    }
                    if (busy) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.loading))
                        }
                    }
                    if (preview != null) {
                        val result = preview!!
                        Text(
                            stringResource(R.string.statement_preview_summary, result.readyCount, result.duplicateCount, result.invalidCount),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(stringResource(R.string.statement_duplicate_warning), style = MaterialTheme.typography.bodySmall)
                        val pageSize = 30
                        val pageCount = (result.rows.size + pageSize - 1) / pageSize
                        val pageRows = result.rows.drop(previewPage * pageSize).take(pageSize)
                        Text(
                            stringResource(
                                R.string.statement_preview_page,
                                previewPage * pageSize + 1,
                                (previewPage * pageSize + pageRows.size),
                                result.rows.size
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            pageRows.forEach { row ->
                                StatementPreviewRowItem(
                                    row = row,
                                    currencyCode = result.currencyCode,
                                    selected = row.rowNumber in selectedRows,
                                    duplicateAllowed = row.rowNumber in allowedDuplicates,
                                    onSelected = { checked ->
                                        selectedRows = if (checked) selectedRows + row.rowNumber else selectedRows - row.rowNumber
                                        if (!checked) allowedDuplicates = allowedDuplicates - row.rowNumber
                                    },
                                    onAllowDuplicate = { checked ->
                                        allowedDuplicates = if (checked) allowedDuplicates + row.rowNumber else allowedDuplicates - row.rowNumber
                                        if (checked) selectedRows = selectedRows + row.rowNumber
                                    }
                                )
                            }
                        }
                        if (pageCount > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { previewPage = (previewPage - 1).coerceAtLeast(0) }, enabled = previewPage > 0) {
                                    Text(stringResource(R.string.previous))
                                }
                                Text("${previewPage + 1} / $pageCount")
                                TextButton(onClick = { previewPage = (previewPage + 1).coerceAtMost(pageCount - 1) }, enabled = previewPage < pageCount - 1) {
                                    Text(stringResource(R.string.next))
                                }
                            }
                        }
                        Button(
                            enabled = !busy && selectedRows.isNotEmpty(),
                            onClick = {
                                busy = true
                                error = null
                                viewModel.commitStatementImport(
                                    accountId = selectedAccountId,
                                    preview = result,
                                    selectedRowNumbers = selectedRows,
                                    allowDuplicateRowNumbers = allowedDuplicates,
                                    sourceLabel = fileLabel.ifBlank { "CSV statement" },
                                    onError = { error = it; busy = false },
                                    onSuccess = { saved ->
                                        completedMessage = context.getString(
                                            R.string.statement_import_complete,
                                            saved.importedCount,
                                            saved.duplicateCount,
                                            saved.invalidCount,
                                            saved.skippedCount
                                        )
                                        busy = false
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.statement_confirm_import)) }
                    }
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPicker(
    accounts: List<AccountEntity>,
    selectedId: String,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.id == selectedId }
    Column {
        Text(stringResource(R.string.statement_target_account))
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = accounts.isNotEmpty()) {
            Text(selected?.let { "${it.name} · ${it.currencyCode}" } ?: stringResource(R.string.statement_select_account))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text("${account.name} · ${account.currencyCode}") },
                    onClick = { onSelected(account.id); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun ColumnPicker(
    headers: List<String>,
    selected: Int?,
    allowNone: Boolean,
    onSelected: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = selected?.let { headers.getOrNull(it)?.let { header -> "${it + 1}. $header" } }
        ?: stringResource(R.string.statement_not_mapped)
    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = headers.isNotEmpty()) {
        Text(label)
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        if (allowNone) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.statement_not_mapped)) },
                onClick = { onSelected(null); expanded = false }
            )
        }
        headers.forEachIndexed { index, header ->
            DropdownMenuItem(
                text = { Text("${index + 1}. ${header.ifBlank { "(empty header)" }}") },
                onClick = { onSelected(index); expanded = false }
            )
        }
    }
}

@Composable
private fun StatementPreviewRowItem(
    row: StatementPreviewRow,
    currencyCode: String,
    selected: Boolean,
    duplicateAllowed: Boolean,
    onSelected: (Boolean) -> Unit,
    onAllowDuplicate: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = selected,
                onCheckedChange = onSelected,
                enabled = row.status != StatementRowStatus.INVALID
            )
            Column(modifier = Modifier.weight(1f)) {
                val status = when (row.status) {
                    StatementRowStatus.READY -> stringResource(R.string.statement_status_ready)
                    StatementRowStatus.DUPLICATE -> stringResource(R.string.statement_status_duplicate)
                    StatementRowStatus.INVALID -> stringResource(R.string.statement_status_invalid)
                }
                Text("${row.rowNumber} · $status", style = MaterialTheme.typography.labelMedium)
                val typeLabel = when (row.transactionType) {
                    com.mizanflow.domain.statementimport.StatementTransactionType.INCOME ->
                        stringResource(R.string.statement_type_income)
                    com.mizanflow.domain.statementimport.StatementTransactionType.EXPENSE ->
                        stringResource(R.string.statement_type_expense)
                    null -> null
                }
                Text(
                    text = listOfNotNull(
                        row.occurredAtEpochMillis?.let { DateFormat.getDateInstance().format(Date(it)) },
                        row.description,
                        row.amount?.let { "${it.toPlainString()} $currencyCode" },
                        typeLabel
                    ).joinToString(" · ").ifBlank { row.error.orEmpty() },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (row.status == StatementRowStatus.DUPLICATE && selected) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = duplicateAllowed, onCheckedChange = onAllowDuplicate)
                Text(stringResource(R.string.statement_allow_duplicate), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (row.status == StatementRowStatus.INVALID && row.error != null) {
            Text(row.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
