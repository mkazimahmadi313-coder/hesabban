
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
    val description: String
)

private fun saveTransactions(
    context: Context,
    transactions: List<Transaction>
) {
    val array = JSONArray()
    transactions.forEach {
        val obj = JSONObject()
        obj.put("type", it.type)
        obj.put("title", it.title)
        obj.put("amount", it.amount)
        obj.put("date", it.date)
        obj.put("account", it.account)
        obj.put("place", it.place)
        obj.put("reason", it.reason)
        obj.put("description", it.description)
        array.put(obj)
    }
    context.getSharedPreferences(
        "hesabban_data", Context.MODE_PRIVATE
    ).edit().putString("transactions", array.toString()).apply()
}

private fun loadTransactions(context: Context): List<Transaction> {
    val result = mutableListOf<Transaction>()
    val saved = context.getSharedPreferences(
        "hesabban_data", Context.MODE_PRIVATE
    ).getString("transactions", "[]") ?: "[]"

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
                    obj.optString("description")
                )
            )
        }
    } catch (_: Exception) {
    }
    return result
}

private fun normalizeNumber(value: String): String {
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    val arabic = "٠١٢٣٤٥٦٧٨٩"
    return value.map { char ->
        when {
            char in persian -> '0' + persian.indexOf(char)
            char in arabic -> '0' + arabic.indexOf(char)
            else -> char
        }
    }.joinToString("").replace(",", "").replace("٬", "")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(primary = Blue)
            ) {
                HesabBanScreen()
            }
        }
    }
}

@Composable
fun HesabBanScreen() {
    val context = LocalContext.current

    var type by remember { mutableStateOf("هزینه") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember {
        mutableStateOf(
            SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date())
        )
    }
    var account by remember { mutableStateOf("نقدی") }
    var place by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dollarRate by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val accounts = listOf("نقدی", "بانکی", "دلار", "یورو")
    val transactions = remember {
        mutableStateListOf<Transaction>().apply {
            addAll(loadTransactions(context))
        }
    }

    val totalIncome = transactions
        .filter { it.type == "درآمد" }
        .sumOf { normalizeNumber(it.amount).toDoubleOrNull() ?: 0.0 }

    val totalExpense = transactions
        .filter { it.type == "هزینه" }
        .sumOf { normalizeNumber(it.amount).toDoubleOrNull() ?: 0.0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Text("حساب‌بان", fontSize = 28.sp, color = Blue)
        Text("مدیریت درآمد و هزینه‌های شما", color = Color.Gray)

        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("نوع تراکنش", color = Blue)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان درآمد یا هزینه") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = normalizeNumber(it).filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("مبلغ") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("تاریخ") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(Modifier.height(12.dp))
                Text("حساب مربوطه", color = Blue)

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    accounts.forEach {
                        FilterChip(
                            selected = account == it,
                            onClick = { account = it },
                            label = { Text(it) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("محل خرج") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("علت خرج") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات (اختیاری)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        val number = normalizeNumber(amount).toDoubleOrNull()

                        if (title.isBlank() || number == null || number <= 0) {
                            message = "عنوان و مبلغ معتبر را وارد کنید"
                        } else {
                            val item = Transaction(
                                type, title, amount, date,
                                account, place, reason, description
                            )
                            transactions.add(0, item)
                            saveTransactions(context, transactions)

                            title = ""
                            amount = ""
                            place = ""
                            reason = ""
                            description = ""
                            message = "تراکنش با موفقیت ذخیره شد"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("ثبت تراکنش", fontSize = 17.sp)
                }

                if (message.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(message, color = Blue)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text("نرخ دلار", color = Blue, fontSize = 20.sp)

        OutlinedTextField(
            value = dollarRate,
            onValueChange = {
                dollarRate = normalizeNumber(it).filter { c -> c.isDigit() || c == '.' }
            },
            label = { Text("نرخ دلار را وارد کنید") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(Modifier.height(20.dp))

        Text("گزارش کلی", color = Blue, fontSize = 20.sp)
        Text("مجموع درآمد: ${totalIncome}")
        Text("مجموع هزینه: ${totalExpense}")

        Spacer(Modifier.height(20.dp))
        Text("تراکنش‌های ثبت‌شده", color = Blue, fontSize = 20.sp)

        if (transactions.isEmpty()) {
            Text("هنوز تراکنشی ثبت نشده است", color = Color.Gray)
        } else {
            transactions.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${item.type}: ${item.title}", color = Blue)
                        Text("مبلغ: ${item.amount}")
                        Text("تاریخ: ${item.date}")
                        Text("حساب: ${item.account}")
                        if (item.place.isNotBlank()) Text("محل: ${item.place}")
                        if (item.reason.isNotBlank()) Text("علت: ${item.reason}")
                        if (item.description.isNotBlank()) {
                            Text("توضیحات: ${item.description}")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}
