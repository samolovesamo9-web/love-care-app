package com.example.lovecare

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.lovecare.data.LoveDatabase
import com.example.lovecare.data.LoveMessagesRepository
import com.example.lovecare.data.PrivateNoteEntity
import com.example.lovecare.data.ReminderEntity
import com.example.lovecare.notifications.AlarmScheduler
import com.example.lovecare.ui.theme.*
import kotlinx.coroutines.launch

private enum class AppScreen {
    HOME, MESSAGES, REMINDERS, PRIVATE_NOTES, CONTACT, SETTINGS
}

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val db = LoveDatabase.getInstance(applicationContext)
        val reminderDao = db.reminderDao()
        val noteDao = db.privateNoteDao()

        setContent {
            EftekerniTheme {
                val context = LocalContext.current
                val prefs = remember { context.getSharedPreferences("eftekerni_prefs", Context.MODE_PRIVATE) }
                val reminders by reminderDao.observeAll().collectAsState(initial = emptyList())
                val notes by noteDao.observeAll().collectAsState(initial = emptyList())

                var screen by remember { mutableStateOf(AppScreen.HOME) }
                var partnerPhone by remember { mutableStateOf(prefs.getString("partner_phone", "") ?: "") }
                var partnerName by remember { mutableStateOf(prefs.getString("partner_name", "خطيبتي") ?: "خطيبتي") }

                val nextReminder = reminders.firstOrNull { !it.isCompleted }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(BurgundyBg, BurgundyCard, BurgundyBg)))
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = BurgundyCard,
                                    titleContentColor = GoldLight
                                ),
                                title = {
                                    Text(
                                        text = when (screen) {
                                            AppScreen.HOME -> "افتكرني ❤️"
                                            AppScreen.MESSAGES -> "رسائل الحب والعشق"
                                            AppScreen.REMINDERS -> "التذكيرات والاهتمام"
                                            AppScreen.PRIVATE_NOTES -> "رسائلي الخاصة"
                                            AppScreen.CONTACT -> "اتصال ورسائل سريعة"
                                            AppScreen.SETTINGS -> "الإعدادات"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                navigationIcon = {
                                    if (screen != AppScreen.HOME) {
                                        TextButton(onClick = { screen = AppScreen.HOME }) {
                                            Text("رجوع", color = GoldAccent)
                                        }
                                    }
                                }
                            )
                        }
                    ) { padding ->
                        when (screen) {
                            AppScreen.HOME -> HomeScreen(
                                modifier = Modifier.padding(padding),
                                partnerName = partnerName,
                                nextReminderTitle = nextReminder?.title,
                                onOpen = { screen = it },
                                onQuickCareReminder = {
                                    val triggerAt = System.currentTimeMillis() + 60_000L
                                    lifecycleScope.launch {
                                        val title = "هل اطمأننت على $partnerName اليوم؟"
                                        val msg = "تذكير بالاتصال أو إرسال رسالة حب الآن."
                                        val id = reminderDao.insert(
                                            ReminderEntity(
                                                title = title,
                                                message = msg,
                                                type = "CARE",
                                                triggerAtMillis = triggerAt,
                                                repeatDaily = true
                                            )
                                        )
                                        AlarmScheduler.schedule(
                                            context = applicationContext,
                                            id = id,
                                            title = title,
                                            message = msg,
                                            triggerAtMillis = triggerAt,
                                            repeatDaily = true
                                        )
                                        Toast.makeText(context, "تمت جدولة تذكير الاهتمام", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )

                            AppScreen.MESSAGES -> MessagesScreen(modifier = Modifier.padding(padding))

                            AppScreen.REMINDERS -> RemindersScreen(
                                modifier = Modifier.padding(padding),
                                partnerName = partnerName,
                                reminders = reminders,
                                onAdd = { title, msg, type, mins, repeatDaily ->
                                    val triggerAt = System.currentTimeMillis() + (mins * 60_000L)
                                    lifecycleScope.launch {
                                        val id = reminderDao.insert(
                                            ReminderEntity(
                                                title = title,
                                                message = msg,
                                                type = type,
                                                triggerAtMillis = triggerAt,
                                                repeatDaily = repeatDaily
                                            )
                                        )
                                        AlarmScheduler.schedule(
                                            context = applicationContext,
                                            id = id,
                                            title = title,
                                            message = msg.ifBlank { "افتكرني.. موعد اهتمامك." },
                                            triggerAtMillis = triggerAt,
                                            repeatDaily = repeatDaily
                                        )
                                    }
                                },
                                onToggleDone = { item ->
                                    lifecycleScope.launch {
                                        val updated = item.copy(isCompleted = !item.isCompleted)
                                        reminderDao.update(updated)
                                        if (updated.isCompleted) {
                                            AlarmScheduler.cancel(applicationContext, item.id)
                                        }
                                    }
                                },
                                onDelete = { item ->
                                    lifecycleScope.launch {
                                        AlarmScheduler.cancel(applicationContext, item.id)
                                        reminderDao.delete(item)
                                    }
                                }
                            )

                            AppScreen.PRIVATE_NOTES -> PrivateNotesScreen(
                                modifier = Modifier.padding(padding),
                                notes = notes,
                                onAdd = { text ->
                                    lifecycleScope.launch {
                                        noteDao.insert(PrivateNoteEntity(content = text))
                                    }
                                },
                                onDelete = { note ->
                                    lifecycleScope.launch { noteDao.delete(note) }
                                }
                            )

                            AppScreen.CONTACT -> ContactScreen(
                                modifier = Modifier.padding(padding),
                                partnerName = partnerName,
                                partnerPhone = partnerPhone
                            )

                            AppScreen.SETTINGS -> SettingsScreen(
                                modifier = Modifier.padding(padding),
                                partnerName = partnerName,
                                partnerPhone = partnerPhone,
                                onSave = { name, phone ->
                                    partnerName = name.trim().ifBlank { "خطيبتي" }
                                    partnerPhone = phone.trim()
                                    prefs.edit()
                                        .putString("partner_name", partnerName)
                                        .putString("partner_phone", partnerPhone)
                                        .apply()
                                    Toast.makeText(context, "تم حفظ البيانات", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    partnerName: String,
    nextReminderTitle: String?,
    onOpen: (AppScreen) -> Unit,
    onQuickCareReminder: () -> Unit
) {
    val tiles = listOf(
        Triple("رسائل الحب والعشق", "حب • غرام • رومانسية", AppScreen.MESSAGES),
        Triple("التذكيرات والاهتمام", "اتصال • رسالة • مواعيد", AppScreen.REMINDERS),
        Triple("رسائلي الخاصة", "احفظ رسائلك الشخصية", AppScreen.PRIVATE_NOTES),
        Triple("اتصال ورسائل سريعة", "تواصل سريع مع $partnerName", AppScreen.CONTACT),
        Triple("الإعدادات", "الاسم والرقم والتنبيهات", AppScreen.SETTINGS)
    )

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = BurgundySoft),
            border = BorderStroke(1.dp, GoldAccent),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("تذكّر كل لحظة.. واهتم بمن تحب", color = GoldLight, fontWeight = FontWeight.Bold)
                Text(
                    text = nextReminderTitle?.let { "التذكير القادم: $it" } ?: "لا يوجد تذكير نشط حالياً",
                    color = CreamText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Button(
            onClick = onQuickCareReminder,
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = BurgundyBg),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("تذكير يومي: هل اطمأننت على $partnerName؟", fontWeight = FontWeight.Bold)
        }

        tiles.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { (title, sub, target) ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BurgundyCard),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(116.dp)
                            .clickable { onOpen(target) }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(title, color = GoldLight, fontWeight = FontWeight.Bold)
                            Text(sub, color = CreamText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessagesScreen(modifier: Modifier) {
    val context = LocalContext.current
    val categories = listOf("الكل", "حب", "غرام", "رومانسية", "عشق")
    var selectedCategory by remember { mutableStateOf("الكل") }

    val filtered = remember(selectedCategory) {
        if (selectedCategory == "الكل") LoveMessagesRepository.messages
        else LoveMessagesRepository.messages.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        Button(
            onClick = {
                val randomMsg = filtered.randomOrNull() ?: return@Button
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, randomMsg.text)
                }
                context.startActivity(Intent.createChooser(share, "مشاركة رسالة"))
            },
            colors = ButtonDefaults.buttonColors(containerColor = RoseHighlight, contentColor = CreamText),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("مشاركة رسالة عشوائية")
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = BurgundySoft),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.category, color = GoldLight, style = MaterialTheme.typography.labelLarge)
                        Text(item.text, color = CreamText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("message", item.text))
                                Toast.makeText(context, "تم النسخ", Toast.LENGTH_SHORT).show()
                            }) { Text("نسخ", color = GoldLight) }

                            OutlinedButton(onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, item.text)
                                }
                                context.startActivity(Intent.createChooser(share, "إرسال"))
                            }) { Text("إرسال", color = GoldLight) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateNotesScreen(
    modifier: Modifier,
    notes: List<PrivateNoteEntity>,
    onAdd: (String) -> Unit,
    onDelete: (PrivateNoteEntity) -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("اكتب رسالتك الخاصة هنا...") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val clean = draft.trim()
                if (clean.isNotEmpty()) {
                    onAdd(clean)
                    draft = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = BurgundyBg),
            modifier = Modifier.fillMaxWidth()
        ) { Text("حفظ الرسالة", fontWeight = FontWeight.Bold) }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notes, key = { it.id }) { note ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = BurgundySoft),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(note.content, color = CreamText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, note.content)
                                }
                                context.startActivity(Intent.createChooser(share, "مشاركة"))
                            }) { Text("إرسال", color = GoldAccent) }
                            TextButton(onClick = { onDelete(note) }) {
                                Text("حذف", color = RoseHighlight)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersScreen(
    modifier: Modifier,
    partnerName: String,
    reminders: List<ReminderEntity>,
    onAdd: (String, String, String, Long, Boolean) -> Unit,
    onToggleDone: (ReminderEntity) -> Unit,
    onDelete: (ReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf("الاتصال بـ $partnerName") }
    var message by remember { mutableStateOf("هل اطمأننت عليه/عليها اليوم؟") }
    var delayMinutes by remember { mutableStateOf("10") }
    var repeatDaily by remember { mutableStateOf(true) }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("عنوان التذكير") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = message,
            onValueChange = { message = it },
            label = { Text("رسالة التنبيه") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = delayMinutes,
                onValueChange = { delayMinutes = it.filter { ch -> ch.isDigit() } },
                label = { Text("بعد (دقائق)") },
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = repeatDaily, onCheckedChange = { repeatDaily = it })
                Text("يومي", color = CreamText)
            }
        }
        Button(
            onClick = {
                val cleanTitle = title.trim()
                if (cleanTitle.isNotEmpty()) {
                    val mins = (delayMinutes.toLongOrNull() ?: 1L).coerceAtLeast(1L)
                    onAdd(cleanTitle, message.trim(), "CARE", mins, repeatDaily)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = BurgundyBg),
            modifier = Modifier.fillMaxWidth()
        ) { Text("حفظ وجدولة التذكير", fontWeight = FontWeight.Bold) }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(reminders, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = BurgundySoft),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = GoldLight, fontWeight = FontWeight.Bold)
                            Text(
                                if (item.isCompleted) "مكتمل" else if (item.repeatDaily) "مجدول يومياً" else "مجدول",
                                color = CreamText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = { onToggleDone(item) }) {
                            Text(if (item.isCompleted) "إعادة" else "تم", color = GoldAccent)
                        }
                        TextButton(onClick = { onDelete(item) }) {
                            Text("حذف", color = RoseHighlight)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactScreen(
    modifier: Modifier,
    partnerName: String,
    partnerPhone: String
) {
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("التواصل السريع مع $partnerName", color = GoldLight, fontWeight = FontWeight.Bold)
        Text(
            text = if (partnerPhone.isBlank()) "لم يتم حفظ رقم بعد — أضفه من الإعدادات." else "الرقم: $partnerPhone",
            color = CreamText
        )
        Button(
            enabled = partnerPhone.isNotBlank(),
            onClick = {
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$partnerPhone")))
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("اتصال الآن") }

        Button(
            enabled = partnerPhone.isNotBlank(),
            onClick = {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$partnerPhone")).apply {
                    putExtra("sms_body", "افتكرتك وحبيت أطمن عليك ❤️")
                }
                context.startActivity(Intent.createChooser(intent, "إرسال رسالة"))
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("إرسال رسالة نصية") }
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    partnerName: String,
    partnerPhone: String,
    onSave: (String, String) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(partnerName) }
    var phone by remember { mutableStateOf(partnerPhone) }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("اسم الشريك / الخطيبة") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("رقم الهاتف") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onSave(name, phone) },
            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = BurgundyBg),
            modifier = Modifier.fillMaxWidth()
        ) { Text("حفظ الإعدادات", fontWeight = FontWeight.Bold) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("تفعيل المنبهات الدقيقة في النظام", color = GoldLight) }
            }
        }

        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("إعدادات البطارية لمنع إيقاف الإشعارات", color = GoldLight) }
    }
}
