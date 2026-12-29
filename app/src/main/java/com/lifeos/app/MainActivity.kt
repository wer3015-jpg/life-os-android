package com.lifeos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lifeos.app.data.Commitment
import com.lifeos.app.data.CommitmentType
import com.lifeos.app.data.LifeOsDatabase
import com.lifeos.app.data.OutboxOperation
import com.lifeos.app.data.SyncWorker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONObject
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.lifeos.app.data.ReminderWorker
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
                if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CommitmentsScreen()
                }
            }
        }
    }
}

fun formatDate(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))

fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

fun commitmentToJson(item: Commitment): String = JSONObject().apply {
    put("id", item.id)
    put("title", item.title)
    put("type", item.type)
    put("amount", item.amount ?: JSONObject.NULL)
    put("dueAt", item.dueAt ?: JSONObject.NULL)
    put("person", item.person ?: JSONObject.NULL)
    put("isDone", item.isDone)
    put("isDeleted", item.isDeleted)
    put("createdAt", item.createdAt)
    put("updatedAt", item.updatedAt)
}.toString()
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitmentsScreen() {
    val context = LocalContext.current
    val db = remember { LifeOsDatabase.get(context) }
    val dao = remember { db.commitmentDao() }
    val outboxDao = remember { db.outboxDao() }
    val scope = rememberCoroutineScope()
    val commitments by dao.observeAll().collectAsState(initial = emptyList())
    val pendingCount by outboxDao.observeCount().collectAsState(initial = 0)
        var filterType by remember { mutableStateOf<String?>(null) }
    var showDone by remember { mutableStateOf(false) }
        val visibleItems = commitments.filter { item ->
        (showDone || !item.isDone) &&
            (filterType == null || item.type == filterType)
    }
    val totalPay = commitments
        .filter { !it.isDone && it.direction == "PAY" }
        .sumOf { it.amount ?: 0.0 }
    val totalReceive = commitments
        .filter { !it.isDone && it.direction == "RECEIVE" }
        .sumOf { it.amount ?: 0.0 }
    var direction by remember { mutableStateOf("PAY") }
    var repeat by remember { mutableStateOf("NONE") }
        LaunchedEffect(Unit) {
        SyncWorker.enqueue(context)
        ReminderWorker.schedule(context)
        ReminderWorker.checkNow(context)
    }
    suspend fun enqueue(item: Commitment, operation: String) {
        outboxDao.insert(
            OutboxOperation(
                entityId = item.id,
                operation = operation,
                payload = commitmentToJson(item)
            )
        )
        SyncWorker.enqueue(context)
    }

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var person by remember { mutableStateOf("") }
        var dueAt by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(CommitmentType.MONEY) }
    var editing by remember { mutableStateOf<Commitment?>(null) }

    fun clearForm() {
        title = ""
        amountText = ""
        person = ""
        dueAt = null
        editing = null
        direction = "PAY"
        repeat = "NONE"
        }
    val totalDue = commitments
        .filter { !it.isDone }
        .sumOf { it.amount ?: 0.0 }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = dueAt ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dueAt = dateState.selectedDateMillis
                    showDatePicker = false
                }) { Text("اختيار") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("LifeOS", style = MaterialTheme.typography.headlineMedium)
        Text(
            "مجموع المستحق: $totalDue",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            "عمليات معلقة: $pendingCount",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(16.dp))

        if (editing != null) {
            Text(
                "بتعدّل: ${editing!!.title}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("شو الالتزام؟") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("المبلغ (اختياري)") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = person,
                onValueChange = { person = it },
                label = { Text("الشخص (اختياري)") },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
                Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { showDatePicker = true }) {
                Text(
                    if (dueAt == null) "تاريخ الاستحقاق (اختياري)"
                    else "الاستحقاق: ${formatDate(dueAt!!)}"
                )
            }
            if (dueAt != null) {
                TextButton(onClick = { dueAt = null }) { Text("مسح التاريخ") }
            }
        }
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CommitmentType.entries.forEach { t ->
                FilterChip(
                    selected = type == t,
                    onClick = { type = t },
                    label = { Text(typeLabel(t)) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
                    Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = direction == "PAY",
                    onClick = { direction = "PAY" },
                    label = { Text("عليّ") }
                )
                FilterChip(
                    selected = direction == "RECEIVE",
                    onClick = { direction = "RECEIVE" },
                    label = { Text("لي") }
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = repeat == "NONE",
                    onClick = { repeat = "NONE" },
                    label = { Text("لا يتكرر") }
                )
                FilterChip(
                    selected = repeat == "MONTHLY",
                    onClick = { repeat = "MONTHLY" },
                    label = { Text("شهري") }
                )
                FilterChip(
                    selected = repeat == "YEARLY",
                    onClick = { repeat = "YEARLY" },
                    label = { Text("سنوي") }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                if (title.isNotBlank()) {
                    val current = editing
                    if (current == null) {
                        val item = Commitment(
                            title = title.trim(),
                            type = type.name,
                            amount = amountText.toDoubleOrNull(),
                            person = person.trim().ifBlank { null },
                                                        dueAt = dueAt,
                            direction = direction,
                            repeat = repeat
                        )
                        scope.launch {
                            dao.insert(item)
                            enqueue(item, "UPSERT")
                        }
                    } else {
                        val updated = current.copy(
                            title = title.trim(),
                            type = type.name,
                            amount = amountText.toDoubleOrNull(),
                            person = person.trim().ifBlank { null },
                            dueAt = dueAt,
                                                        direction = direction,
                            repeat = repeat,
                            updatedAt = System.currentTimeMillis()
                        )
                        scope.launch {
                            dao.update(updated)
                            enqueue(updated, "UPSERT")
                        }
                    }
                    clearForm()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (editing == null) "إضافة التزام" else "حفظ التعديل")
        }
        if (editing != null) {
            TextButton(
                onClick = { clearForm() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إلغاء التعديل")
            }
        }
        Spacer(Modifier.height(16.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("عليك: ${formatAmount(totalPay)}")
                Text("إلك: ${formatAmount(totalReceive)}")
                Text("الصافي: ${formatAmount(totalReceive - totalPay)}")
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filterType == null,
                    onClick = { filterType = null },
                    label = { Text("الكل") }
                )
            }
            items(CommitmentType.entries) { t ->
                FilterChip(
                    selected = filterType == t.name,
                    onClick = { filterType = t.name },
                    label = { Text(typeLabel(t)) }
                )
            }
            item {
                FilterChip(
                    selected = showDone,
                    onClick = { showDone = !showDone },
                    label = { Text("المنجز") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                    visibleItems.sortedWith(
                    compareBy<Commitment> { it.isDone }
                        .thenBy { it.dueAt ?: Long.MAX_VALUE }
                ),
                key = { it.id }
            ) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        editing = item
                        title = item.title
                        amountText = item.amount?.toString() ?: ""
                        person = item.person ?: ""
                        dueAt = item.dueAt
                                                direction = item.direction
                        repeat = item.repeat
                        type = runCatching {
                            CommitmentType.valueOf(item.type)
                        }.getOrDefault(CommitmentType.MONEY)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isDone,
                            onCheckedChange = { done ->
                                val updated = item.copy(
                                    isDone = done,
                                    updatedAt = System.currentTimeMillis()
                                )
                                scope.launch {
                                    dao.update(updated)
                                    enqueue(updated, "UPSERT")
                                                                if (done && item.repeat != "NONE" && item.dueAt != null) {
                                val cal = java.util.Calendar.getInstance()
                                cal.timeInMillis = item.dueAt
                                if (item.repeat == "MONTHLY") {
                                    cal.add(java.util.Calendar.MONTH, 1)
                                } else {
                                    cal.add(java.util.Calendar.YEAR, 1)
                                }
                                val next = item.copy(
                                                                        id = java.util.UUID.randomUUID().toString(),
                                    isDone = false,
                                    dueAt = cal.timeInMillis,
                                    updatedAt = System.currentTimeMillis()
                                )
                                dao.insert(next)
                                enqueue(next, "UPSERT")
                            }
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            val details = listOfNotNull(
                                typeLabel(runCatching {
                                    CommitmentType.valueOf(item.type)
                                }.getOrDefault(CommitmentType.MONEY)),
                                item.amount?.toString(),
                                item.person,
                                item.dueAt?.let { "يستحق ${formatDate(it)}" }, when (item.direction) {
                        "RECEIVE" -> "لي"
                        else -> "عليّ"
                    },
                    when (item.repeat) {
                        "MONTHLY" -> "شهري"
                        "YEARLY" -> "سنوي"
                        else -> null
                    }
                            ).joinToString(" • ")
                            val isOverdue = !item.isDone &&
                                item.dueAt != null &&
                                item.dueAt < startOfToday()
                            if (isOverdue) {
                                Text(
                                    "متأخر • $details",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text(details, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        TextButton(onClick = {
                            if (editing?.id == item.id) clearForm()
                            val deleted = item.copy(
                                isDeleted = true,
                                updatedAt = System.currentTimeMillis()
                            )
                            scope.launch {
                                dao.update(deleted)
                                enqueue(deleted, "DELETE")
                            }
                        }) {
                            Text("حذف")
                        }
                    }
                }
            }
        }
    }
}

fun typeLabel(type: CommitmentType): String = when (type) {
    CommitmentType.MONEY -> "مال"
    CommitmentType.APPOINTMENT -> "موعد"
    CommitmentType.PROMISE -> "وعد"
    CommitmentType.HOME -> "بيت"
}
fun formatAmount(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString()
    else value.toString()
}
