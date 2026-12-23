
package com.hesabban.app

import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF1769AA)

data class Transaction(
    val type: String,
    val title: String,
    val amount: String,
    val date: String,
    val account: String,
    val place: String,
    val reason: String,
    val description: String,
    val dollarRate: String
)

private fun saveTransactions(context: Context, items: List<Transaction>) {
    val array = JSONArray()
    items.forEach {
        val obj = JSONObject()
        obj.put("type", it.type)
        obj.put("title", it.title)
        obj.put("amount", it.amount)
        obj.put("date", it.date)
        obj.put("account", it.account)
        obj.put("place", it.place)
        obj.put("reason", it.reason)
        obj.put("description", it.description)
        obj.put("dollarRate", it.dollarRate)
        array.put(obj)
    }
    context.getSharedPreferences("hesabban_data", Context.MODE_PRIVATE)
        .edit().putString("transactions", array.toString()).apply()
}

private fun loadTransactions(context: Context): List<Transaction> {
    val result = mutableListOf<Transaction>()
    val saved = context.getSharedPreferences("hesabban_data", Context.MODE_PRIVATE)
        .getString("transactions", "[]") ?: "[]"
    try {
        val array = JSONArray(saved)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                Transaction(
                    obj.optString("type"),
                    obj.optString("title"),
                    obj.optString("amount"),
                    obj.optString("date"),
                    obj.optString("account"),
                    obj.optString("place"),
                    obj.optString("reason"),
                    obj.optString("description"),
                    obj.optString("dollarRate")
                )
            )
        }
    } catch (_: Exception) {}
    return result
}

private fun normalizeNumber(value: String): String {
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    val arabic = "٠١٢٣٤٥٦٧٨٩"
    return value.map { c ->
        when {
            c in persian -> '0' + persian.indexOf(c)
            c in arabic -> '0' + arabic.indexOf(c)
            else -> c
        }
    }.joinToString("").replace(",", "").replace("٬", "")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue)) {
                HesabBanScreen()
            }
        }
    }
}

@Composable
fun HesabBanScreen() {
    val context = LocalContext.current
    val transactions = remember {
        mutableStateListOf<Transaction>().apply {
            addAll(loadTransactions(context))
        }
    }

    var page by remember { mutableStateOf("خانه") }
    var menuOpen by remember { mutableStateOf(false) }

    var type by remember { mutableStateOf("هزینه") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember {
        mutableStateOf(SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date()))
    }
    var account by remember { mutableStateOf("نقدی") }
    var place by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dollarRate by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val totalIncome = transactions.filter { it.type == "درآمد" }
        .sumOf { normalizeNumber(it.amount).toDoubleOrNull() ?: 0.0 }
    val totalExpense = transactions.filter { it.type == "هزینه" }
        .sumOf { normalizeNumber(it.amount).toDoubleOrNull() ?: 0.0 }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF5F8FC))
    ) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("حساب‌بان", color = Blue, fontSize = 24.sp)
            TextButton(onClick = { menuOpen = !menuOpen }) {
                Text("☰", fontSize = 28.sp, color = Blue)
            }
        }

        if (menuOpen) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.padding(8.dp)) {
                    listOf("خانه", "گزارش کلی", "تراکنش‌های ثبت‌شده", "نرخ دلار").forEach {
                        TextButton(
                            onClick = {
                                page = it
                                menuOpen = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(it, color = Blue, fontSize = 17.sp)
                        }
                    }
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            when (page) {
                "خانه" -> {
                    Text("مدیریت درآمد و هزینه‌های شما", color = Color.Gray)
                    Spacer(Modifier.height(16.dp))

                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("نوع تراکنش", color = Blue)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("درآمد", "هزینه", "انتقال").forEach {
                                    FilterChip(
                                        selected = type == it,
                                        onClick = { type = it },
                                        label = { Text(it) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                title, { title = it },
                                label = { Text("عنوان درآمد یا هزینه") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                            )

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                amount,
                                { amount = normalizeNumber(it).filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("مبلغ") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                date, { date = it },
                                label = { Text("تاریخ") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            Spacer(Modifier.height(12.dp))
                            Text("حساب مربوطه", color = Blue)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("نقدی", "بانکی", "دلار", "یورو").forEach {
                                    FilterChip(
                                        selected = account == it,
                                        onClick = { account = it },
                                        label = { Text(it) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                place, { place = it },
                                label = { Text("محل خرج") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                reason, { reason = it },
                                label = { Text("علت خرج") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                description, { description = it },
                                label = { Text("توضیحات (اختیاری)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )

                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                dollarRate,
                                { dollarRate = normalizeNumber(it).filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("نرخ دلار (اختیاری)") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    val number = normalizeNumber(amount).toDoubleOrNull()
                                    if (title.isBlank() || number == null || number <= 0) {
                                        message = "عنوان و مبلغ معتبر را وارد کنید"
                                    } else {
                                        val item = Transaction(
                                            type, title, amount, date, account,
                                            place, reason, description, dollarRate
                                        )
                                        transactions.add(0, item)
                                        saveTransactions(context, transactions)
                                        title = ""
                                        amount = ""
                                        place = ""
                                        reason = ""
                                        description = ""
                                        dollarRate = ""
                                        message = "تراکنش با موفقیت ذخیره شد"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Text("ثبت تراکنش")
                            }
                            if (message.isNotEmpty()) {
                                Text(message, color = Blue)
                            }
                        }
                    }
                }

                "گزارش کلی" -> {
                    Text("گزارش کلی", color = Blue, fontSize = 24.sp)
                    Spacer(Modifier.height(16.dp))
                    Text("مجموع درآمد: $totalIncome", fontSize = 18.sp)
                    Text("مجموع هزینه: $totalExpense", fontSize = 18.sp)
                    Text("تعداد تراکنش‌ها: ${transactions.size}", fontSize = 18.sp)
                }

                "تراکنش‌های ثبت‌شده" -> {
                    Text("تراکنش‌های ثبت‌شده", color = Blue, fontSize = 24.sp)
                    Spacer(Modifier.height(12.dp))
                    if (transactions.isEmpty()) {
                        Text("هنوز تراکنشی ثبت نشده است")
                    }
                    transactions.forEach { item ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text("${item.type}: ${item.title}", color = Blue)
                                Text("مبلغ: ${item.amount}")
                                Text("تاریخ: ${item.date}")
                                Text("حساب: ${item.account}")
                                if (item.place.isNotBlank()) Text("محل: ${item.place}")
                                if (item.reason.isNotBlank()) Text("علت: ${item.reason}")
                                if (item.description.isNotBlank()) Text("توضیحات: ${item.description}")
                                if (item.dollarRate.isNotBlank()) {
                                    Text("نرخ دلار: ${item.dollarRate}", color = Blue)
                                }
                            }
                        }
                    }
                }

                "نرخ دلار" -> {
                    Text("نرخ دلار ثبت‌شده", color = Blue, fontSize = 24.sp)
                    Spacer(Modifier.height(12.dp))
                    transactions.filter { it.dollarRate.isNotBlank() }.forEach {
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(it.date)
                                Text("نرخ دلار: ${it.dollarRate}", color = Blue)
                                Text("تراکنش: ${it.title}")
                            }
                        }
                    }
                }
            }
        }
    }
}
