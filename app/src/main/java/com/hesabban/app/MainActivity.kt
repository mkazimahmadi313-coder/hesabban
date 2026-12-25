
package com.hesabban.app

import android.os.Bundle
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

private val Blue = Color(0xFF1769AA)
private val LightBlue = Color(0xFFE8F2FC)
private val IncomeGreen = Color(0xFF159957)
private val ExpenseRed = Color(0xFFE53935)
private val PageBg = Color(0xFFF2F6FB)
private val CardShape = RoundedCornerShape(18.dp)

private const val SUCCESS_MESSAGE = "تراکنش با موفقیت ذخیره شد"

data class Transaction(
    val type: String,
    val amount: String,
    val date: String,
    val account: String,
    val place: String,
    val reason: String,
    val description: String,
    val dollarRate: String,
    val incomeSource: String = ""
)

private data class MonthlySummary(
    val month: Int,
    val income: Double,
    val expense: Double
)

private val jalaliMonths = listOf(
    "فروردین", "اردیبهشت", "خرداد", "تیر",
    "مرداد", "شهریور", "مهر", "آبان",
    "آذر", "دی", "بهمن", "اسفند"
)

private fun normalizeNumber(value: String): String {
    val persian = "۰۱۲۳۴۵۶۷۸۹"
    val arabic = "٠١٢٣٤٥٦٧٨٩"

    return value.map { c ->
        when {
            c in persian -> '0' + persian.indexOf(c)
            c in arabic -> '0' + arabic.indexOf(c)
            else -> c
        }
    }.joinToString("")
        .replace(",", "")
        .replace("٬", "")
}

private fun formatWholeNumber(value: Double): String {
    return String.format(Locale.US, "%,.0f", value)
}

private fun gregorianToJalali(
    gy0: Int,
    gm: Int,
    gd: Int
): String {
    val gdm = intArrayOf(
        0, 31, 59, 90, 120, 151,
        181, 212, 243, 273, 304, 334
    )

    val gy2 = if (gm > 2) gy0 + 1 else gy0

    var days = 355666 + 365 * gy0 +
        (gy2 + 3) / 4 - (gy2 + 99) / 100 +
        (gy2 + 399) / 400 + gd + gdm[gm - 1]

    var jy = -1595 + 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461

    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }

    val jm: Int
    val jd: Int

    if (days < 186) {
        jm = 1 + days / 31
        jd = 1 + days % 31
    } else {
        jm = 7 + (days - 186) / 30
        jd = 1 + (days - 186) % 30
    }

    return "%04d/%02d/%02d".format(jy, jm, jd)
}

private fun todayJalali(): String {
    val c = Calendar.getInstance()
    return gregorianToJalali(
        c.get(Calendar.YEAR),
        c.get(Calendar.MONTH) + 1,
        c.get(Calendar.DAY_OF_MONTH)
    )
}

private fun dateParts(date: String): List<Int>? {
    val cleaned = normalizeNumber(date.trim())
        .replace("-", "/")
        .replace(".", "/")

    val parts = cleaned.split("/")
    if (parts.size != 3) return null

    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null

    return listOf(year, month, day)
}

private fun isValidJalaliDate(date: String): Boolean {
    val parts = dateParts(date) ?: return false
    val month = parts[1]
    val day = parts[2]

    return month in 1..12 && day in 1..31
}

private fun convertOldDate(date: String): String {
    val parts = dateParts(date) ?: return date

    val y = parts[0]
    val m = parts[1]
    val d = parts[2]

    return if (y >= 1700 && m in 1..12 && d in 1..31) {
        gregorianToJalali(y, m, d)
    } else {
        "%04d/%02d/%02d".format(y, m, d)
    }
}

private fun jalaliYear(date: String): Int? {
    return dateParts(date)?.get(0)
}

private fun jalaliMonth(date: String): Int? {
    return dateParts(date)?.get(1)?.takeIf { it in 1..12 }
}

private fun transactionAmount(item: Transaction): Double {
    return normalizeNumber(item.amount).toDoubleOrNull() ?: 0.0
}

private fun saveTransactions(
    context: Context,
    items: List<Transaction>
) {
    val array = JSONArray()

    items.forEach {
        val obj = JSONObject()
        obj.put("type", it.type)
        obj.put("amount", it.amount)
        obj.put("date", it.date)
        obj.put("account", it.account)
        obj.put("place", it.place)
        obj.put("reason", it.reason)
        obj.put("description", it.description)
        obj.put("dollarRate", it.dollarRate)
        obj.put("incomeSource", it.incomeSource)
        array.put(obj)
    }

    context.getSharedPreferences(
        "hesabban_data",
        Context.MODE_PRIVATE
    ).edit()
        .putString("transactions", array.toString())
        .apply()
}

private fun loadTransactions(context: Context): List<Transaction> {
    val result = mutableListOf<Transaction>()

    val saved = context.getSharedPreferences(
        "hesabban_data",
        Context.MODE_PRIVATE
    ).getString("transactions", "[]") ?: "[]"

    try {
        val array = JSONArray(saved)

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val oldType = obj.optString("type")

            if (oldType != "درآمد" && oldType != "هزینه") continue

            result.add(
                Transaction(
                    type = oldType,
                    amount = obj.optString("amount"),
                    date = convertOldDate(obj.optString("date")),
                    account = obj.optString("account"),
                    place = obj.optString("place"),
                    reason = obj.optString("reason"),
                    description = obj.optString("description"),
                    dollarRate = obj.optString("dollarRate"),
                    incomeSource = obj.optString("incomeSource")
                )
            )
        }
    } catch (_: Exception) {
    }

    return result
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
private fun TypeChoiceChip(
    title: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) color.copy(alpha = 0.12f)
                else Color(0xFFF7F9FC)
            )
            .border(
                1.5.dp,
                if (selected) color else Color(0xFFD8E1EA),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            Modifier
                .size(17.dp)
                .background(color, CircleShape)
        )

        Text(
            title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun SectionTitle(
    title: String,
    subtitle: String = ""
) {
    Column {
        Text(
            title,
            color = Blue,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold
        )

        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

// اصلاح شده: Modifier به تابع داده می‌شود تا weight
// فقط در Row و از محل فراخوانی اعمال شود.
@Composable
private fun SummaryCard(
    title: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(5.dp))

            Text(
                amount,
                color = color,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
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
    var lastBackPress by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            menuOpen -> menuOpen = false
            page != "خانه" -> {
                page = "خانه"
                lastBackPress = 0L
            }
            else -> {
                val currentTime = System.currentTimeMillis()

                if (currentTime - lastBackPress < 2000L) {
                    (context as? ComponentActivity)?.finish()
                } else {
                    lastBackPress = currentTime
                    Toast.makeText(
                        context,
                        "برای خروج، دوباره دکمه برگشت را بزنید",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    var type by remember { mutableStateOf("هزینه") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayJalali()) }
    var account by remember { mutableStateOf("نقدی") }
    var place by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dollarRate by remember { mutableStateOf("") }
    var incomeSource by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    var searchType by remember { mutableStateOf("همه") }
    var searchAmount by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }

    val selectedIndices = remember {
        mutableStateListOf<Int>()
    }

    var showBulkDeleteDialog by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(message) {
        if (message.isNotBlank()) {
            delay(3000)
            message = ""
        }
    }

    val currentJalaliDate = todayJalali()
    val currentYear = jalaliYear(currentJalaliDate) ?: 0
    val currentMonth = jalaliMonth(currentJalaliDate) ?: 1

    var selectedReportMonth by remember {
        mutableIntStateOf(currentMonth)
    }

    val yearTransactions = transactions.filter {
        jalaliYear(it.date) == currentYear
    }

    val selectedMonthTransactions = yearTransactions.filter {
        jalaliMonth(it.date) == selectedReportMonth
    }

    val monthlyIncome = selectedMonthTransactions
        .filter { it.type == "درآمد" }
        .sumOf { transactionAmount(it) }

    val monthlyExpense = selectedMonthTransactions
        .filter { it.type == "هزینه" }
        .sumOf { transactionAmount(it) }

    val annualSummaries = (1..12).map { month ->
        val monthTransactions = yearTransactions.filter {
            jalaliMonth(it.date) == month
        }

        MonthlySummary(
            month = month,
            income = monthTransactions
                .filter { it.type == "درآمد" }
                .sumOf { transactionAmount(it) },
            expense = monthTransactions
                .filter { it.type == "هزینه" }
                .sumOf { transactionAmount(it) }
        )
    }

    val annualIncome = annualSummaries.sumOf { it.income }
    val annualExpense = annualSummaries.sumOf { it.expense }

    val filteredTransactions = transactions.filter { item ->
        val typeOk = searchType == "همه" || item.type == searchType

        val amountOk = searchAmount.isBlank() ||
            normalizeNumber(item.amount).contains(
                normalizeNumber(searchAmount)
            )

        val transactionDate = normalizeNumber(item.date)
        val start = normalizeNumber(startDate)
        val end = normalizeNumber(endDate)

        val dateOk =
            (start.isBlank() || transactionDate >= start) &&
                (end.isBlank() || transactionDate <= end)

        typeOk && amountOk && dateOk
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(PageBg)
    ) {
        Column(Modifier.fillMaxSize()) {

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .background(Color.White)
            ) {
                Text(
                    "HesabBan",
                    modifier = Modifier.align(Alignment.Center),
                    color = Blue,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                TextButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 5.dp)
                ) {
                    Text("☰", fontSize = 28.sp, color = Blue)
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                when (page) {

                    "خانه" -> {
                        SectionTitle(
                            "مدیریت درآمد و هزینه",
                            "تراکنش‌های روزانه خود را ثبت و مدیریت کن"
                        )

                        Spacer(Modifier.height(12.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(Modifier.padding(13.dp)) {

                                Text(
                                    "نوع تراکنش",
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(10.dp)
                                ) {
                                    TypeChoiceChip(
                                        "درآمد",
                                        type == "درآمد",
                                        IncomeGreen
                                    ) { type = "درآمد" }

                                    TypeChoiceChip(
                                        "هزینه",
                                        type == "هزینه",
                                        ExpenseRed
                                    ) { type = "هزینه" }
                                }

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = amount,
                                    onValueChange = {
                                        amount = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '.'
                                            }
                                    },
                                    label = { Text("مبلغ") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    singleLine = true
                                )

                                Spacer(Modifier.height(5.dp))

                                OutlinedTextField(
                                    value = date,
                                    onValueChange = {
                                        date = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '/'
                                            }
                                    },
                                    label = {
                                        Text("تاریخ شمسی (مثلاً ۱۴۰۵/۱۰/۰۲)")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text
                                    ),
                                    singleLine = true
                                )

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    "حساب مربوطه",
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf("نقدی", "بانکی", "دلار").forEach {
                                        FilterChip(
                                            selected = account == it,
                                            onClick = { account = it },
                                            label = { Text(it) }
                                        )
                                    }
                                }

                                if (type == "درآمد") {
                                    Spacer(Modifier.height(5.dp))

                                    OutlinedTextField(
                                        value = incomeSource,
                                        onValueChange = {
                                            incomeSource = it
                                        },
                                        label = { Text("منبع درآمد") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(13.dp),
                                        singleLine = true
                                    )
                                }

                                if (type == "هزینه") {
                                    Spacer(Modifier.height(5.dp))

                                    OutlinedTextField(
                                        value = place,
                                        onValueChange = { place = it },
                                        label = { Text("محل هزینه") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(13.dp),
                                        singleLine = true
                                    )

                                    Spacer(Modifier.height(5.dp))

                                    OutlinedTextField(
                                        value = reason,
                                        onValueChange = { reason = it },
                                        label = { Text("علت هزینه") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(13.dp),
                                        singleLine = true
                                    )
                                }

                                Spacer(Modifier.height(5.dp))

                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = {
                                        Text("توضیحات (اختیاری)")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    minLines = 2,
                                    maxLines = 2
                                )

                                Spacer(Modifier.height(5.dp))

                                OutlinedTextField(
                                    value = dollarRate,
                                    onValueChange = {
                                        dollarRate = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '.'
                                            }
                                    },
                                    label = {
                                        Text("نرخ دلار (اختیاری)")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    singleLine = true
                                )

                                Spacer(Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        val number =
                                            normalizeNumber(amount)
                                                .toDoubleOrNull()

                                        val cleanDate = normalizeNumber(date)

                                        if (
                                            number == null ||
                                            number <= 0 ||
                                            !isValidJalaliDate(cleanDate)
                                        ) {
                                            message =
                                                "مبلغ معتبر و تاریخ شمسی صحیح وارد کنید"
                                        } else {
                                            val item = Transaction(
                                                type = type,
                                                amount = amount,
                                                date = convertOldDate(cleanDate),
                                                account = account,
                                                place = if (type == "هزینه") place else "",
                                                reason = if (type == "هزینه") reason else "",
                                                description = description,
                                                dollarRate = dollarRate,
                                                incomeSource = if (
                                                    type == "درآمد"
                                                ) incomeSource else ""
                                            )

                                            transactions.add(0, item)
                                            saveTransactions(
                                                context,
                                                transactions
                                            )

                                            amount = ""
                                            place = ""
                                            reason = ""
                                            description = ""
                                            dollarRate = ""
                                            incomeSource = ""
                                            date = todayJalali()

                                            message = SUCCESS_MESSAGE
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(49.dp),
                                    shape = RoundedCornerShape(13.dp)
                                ) {
                                    Text(
                                        "ثبت تراکنش",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (message.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        message,
                                        color = if (
                                            message == SUCCESS_MESSAGE
                                        ) IncomeGreen else ExpenseRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    "گزارش کلی" -> {
                        SectionTitle(
                            "گزارش مالی",
                            "گزارش ماهانه و سالانه درآمد و هزینه"
                        )

                        Spacer(Modifier.height(12.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "انتخاب ماه",
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    Modifier.horizontalScroll(
                                        rememberScrollState()
                                    ),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(6.dp)
                                ) {
                                    jalaliMonths.forEachIndexed { index, monthName ->
                                        val monthNumber = index + 1

                                        FilterChip(
                                            selected =
                                                selectedReportMonth == monthNumber,
                                            onClick = {
                                                selectedReportMonth = monthNumber
                                            },
                                            label = {
                                                Text(
                                                    monthName,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(Modifier.padding(13.dp)) {
                                Text(
                                    "گزارش ماهانه",
                                    color = Blue,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )

                                Text(
                                    "${jalaliMonths[selectedReportMonth - 1]} $currentYear",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryCard(
                                        "درآمد",
                                        formatWholeNumber(monthlyIncome),
                                        IncomeGreen,
                                        modifier = Modifier.weight(1f)
                                    )

                                    SummaryCard(
                                        "هزینه",
                                        formatWholeNumber(monthlyExpense),
                                        ExpenseRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                IncomeExpenseChart(
                                    income = monthlyIncome,
                                    expense = monthlyExpense
                                )

                                if (selectedMonthTransactions.isEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "برای این ماه تراکنشی ثبت نشده است.",
                                        color = Color.Gray,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(Modifier.padding(13.dp)) {
                                Text(
                                    "گزارش سالانه",
                                    color = Blue,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )

                                Text(
                                    "مقایسه عملکرد ۱۲ ماه سال $currentYear",
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )

                                Spacer(Modifier.height(10.dp))

                                AnnualIncomeExpenseChart(
                                    summaries = annualSummaries
                                )

                                Spacer(Modifier.height(12.dp))

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryCard(
                                        "درآمد سال",
                                        formatWholeNumber(annualIncome),
                                        IncomeGreen,
                                        modifier = Modifier.weight(1f)
                                    )

                                    SummaryCard(
                                        "هزینه سال",
                                        formatWholeNumber(annualExpense),
                                        ExpenseRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                Text(
                                    "تعداد کل تراکنش‌های سال: ${yearTransactions.size}",
                                    color = Color.DarkGray,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    "تراکنش‌های ثبت‌شده" -> {
                        SectionTitle(
                            "تراکنش‌های ثبت‌شده",
                            "برای ویرایش هر ردیف، انگشت خود را روی آن نگه دارید."
                        )

                        Spacer(Modifier.height(10.dp))

                        if (transactions.isEmpty()) {
                            Text("هنوز تراکنشی ثبت نشده است")
                        } else {
                            TransactionsTable(
                                items = transactions,
                                onUpdate = { oldItem, newItem ->
                                    val index = transactions.indexOf(oldItem)
                                    if (index >= 0) {
                                        transactions[index] = newItem
                                        saveTransactions(context, transactions)
                                    }
                                },
                                onDelete = { item ->
                                    transactions.remove(item)
                                    saveTransactions(context, transactions)
                                }
                            )
                        }
                    }

                    "جستجو" -> {
                        SectionTitle("جستجوی تراکنش‌ها")

                        Spacer(Modifier.height(10.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "نوع تراکنش",
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf("همه", "درآمد", "هزینه").forEach {
                                        FilterChip(
                                            selected = searchType == it,
                                            onClick = { searchType = it },
                                            label = { Text(it) }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                OutlinedTextField(
                                    value = searchAmount,
                                    onValueChange = {
                                        searchAmount = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '.'
                                            }
                                    },
                                    label = { Text("جستجو بر اساس مبلغ") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    ),
                                    singleLine = true
                                )

                                Spacer(Modifier.height(6.dp))

                                OutlinedTextField(
                                    value = startDate,
                                    onValueChange = {
                                        startDate = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '/'
                                            }
                                    },
                                    label = { Text("از تاریخ شمسی") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text
                                    ),
                                    singleLine = true
                                )

                                Spacer(Modifier.height(6.dp))

                                OutlinedTextField(
                                    value = endDate,
                                    onValueChange = {
                                        endDate = normalizeNumber(it)
                                            .filter { c ->
                                                c.isDigit() || c == '/'
                                            }
                                    },
                                    label = { Text("تا تاریخ شمسی") },
                                    modifier = Modifier.fillMaxWidth(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text
                                    ),
                                    singleLine = true
                                )

                                TextButton(
                                    onClick = {
                                        searchType = "همه"
                                        searchAmount = ""
                                        startDate = ""
                                        endDate = ""
                                    }
                                ) {
                                    Text("پاک کردن فیلترها")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            "نتایج: ${filteredTransactions.size} تراکنش",
                            color = Blue,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(6.dp))

                        if (filteredTransactions.isEmpty()) {
                            Text("تراکنشی با این مشخصات پیدا نشد")
                        } else {
                            TransactionsTable(
                                items = filteredTransactions,
                                onUpdate = { oldItem, newItem ->
                                    val index = transactions.indexOf(oldItem)
                                    if (index >= 0) {
                                        transactions[index] = newItem
                                        saveTransactions(context, transactions)
                                    }
                                },
                                onDelete = { item ->
                                    transactions.remove(item)
                                    saveTransactions(context, transactions)
                                }
                            )
                        }
                    }

                    "نرخ دلار" -> {
                        SectionTitle("نرخ دلار ثبت‌شده")

                        Spacer(Modifier.height(10.dp))

                        val rates = transactions.filter {
                            it.dollarRate.isNotBlank()
                        }

                        if (rates.isEmpty()) {
                            Text("هنوز نرخی ثبت نشده است")
                        }

                        rates.forEach {
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                shape = CardShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                )
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("تاریخ: ${it.date}")
                                    Text(
                                        "نرخ دلار: ${it.dollarRate}",
                                        color = Blue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("نوع تراکنش: ${it.type}")
                                    Text("مبلغ تراکنش: ${it.amount}")
                                }
                            }
                        }
                    }

                    "حذف تراکنش‌ها" -> {
                        SectionTitle(
                            "حذف تراکنش‌ها",
                            "تراکنش‌هایی را که می‌خواهی حذف شوند انتخاب کن."
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "انتخاب‌شده: ${selectedIndices.size}",
                                color = Blue,
                                fontWeight = FontWeight.Bold
                            )

                            TextButton(
                                onClick = {
                                    if (selectedIndices.size ==
                                        transactions.size
                                    ) {
                                        selectedIndices.clear()
                                    } else {
                                        selectedIndices.clear()
                                        selectedIndices.addAll(
                                            transactions.indices.toList()
                                        )
                                    }
                                }
                            ) {
                                Text(
                                    if (selectedIndices.size ==
                                        transactions.size
                                    ) "لغو انتخاب همه" else "انتخاب همه"
                                )
                            }
                        }

                        if (transactions.isEmpty()) {
                            Text("هیچ تراکنشی برای حذف وجود ندارد")
                        } else {
                            transactions.forEachIndexed { index, item ->
                                Card(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    shape = RoundedCornerShape(13.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color.White
                                    )
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (
                                                    selectedIndices.contains(index)
                                                ) {
                                                    selectedIndices.remove(index)
                                                } else {
                                                    selectedIndices.add(index)
                                                }
                                            }
                                            .padding(10.dp),
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = selectedIndices.contains(index),
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    if (!selectedIndices.contains(index)) {
                                                        selectedIndices.add(index)
                                                    }
                                                } else {
                                                    selectedIndices.remove(index)
                                                }
                                            }
                                        )

                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${item.type} - ${item.amount}",
                                                color = if (
                                                    item.type == "درآمد"
                                                ) IncomeGreen else ExpenseRed,
                                                fontWeight = FontWeight.Bold
                                            )

                                            Text(
                                                "تاریخ: ${item.date} | حساب: ${item.account}",
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Button(
                                onClick = {
                                    showBulkDeleteDialog = true
                                },
                                enabled = selectedIndices.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ExpenseRed
                                ),
                                shape = RoundedCornerShape(13.dp)
                            ) {
                                Text(
                                    "حذف موارد انتخاب‌شده (${selectedIndices.size})"
                                )
                            }
                        }
                    }
                }
            }
        }

        if (menuOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { menuOpen = false }
            )

            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .width(260.dp)
                    .fillMaxHeight()
                    .background(Blue)
                    .padding(16.dp)
            ) {
                Spacer(Modifier.height(18.dp))

                Text(
                    "HesabBan",
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Spacer(Modifier.height(24.dp))

                listOf(
                    "خانه",
                    "گزارش کلی",
                    "تراکنش‌های ثبت‌شده",
                    "جستجو",
                    "نرخ دلار",
                    "حذف تراکنش‌ها"
                ).forEach { menuItem ->

                    TextButton(
                        onClick = {
                            page = menuItem
                            menuOpen = false

                            if (menuItem == "حذف تراکنش‌ها") {
                                selectedIndices.clear()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            menuItem,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Divider(
                        color = Color.White.copy(alpha = 0.25f)
                    )
                }

                Spacer(Modifier.weight(1f))

                TextButton(
                    onClick = { menuOpen = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "بستن منو",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showBulkDeleteDialog) {
            AlertDialog(
                onDismissRequest = {
                    showBulkDeleteDialog = false
                },
                title = {
                    Text("تأیید حذف تراکنش‌ها")
                },
                text = {
                    Text(
                        "آیا از حذف ${selectedIndices.size} تراکنش انتخاب‌شده مطمئن هستی؟"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            selectedIndices
                                .sortedDescending()
                                .forEach { index ->
                                    if (index in transactions.indices) {
                                        transactions.removeAt(index)
                                    }
                                }

                            saveTransactions(context, transactions)
                            selectedIndices.clear()
                            showBulkDeleteDialog = false
                        }
                    ) {
                        Text("حذف", color = ExpenseRed)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showBulkDeleteDialog = false
                        }
                    ) {
                        Text("انصراف")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransactionsTable(
    items: List<Transaction>,
    onUpdate: (Transaction, Transaction) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    var itemToEdit by remember {
        mutableStateOf<Transaction?>(null)
    }

    var itemToDelete by remember {
        mutableStateOf<Transaction?>(null)
    }

    val columnWidths = listOf(
        55.dp, 80.dp, 115.dp, 110.dp, 85.dp,
        125.dp, 110.dp, 110.dp, 150.dp, 110.dp
    )

    val headers = listOf(
        "ردیف",
        "نوع",
        "مبلغ",
        "تاریخ",
        "حساب",
        "منبع درآمد",
        "محل هزینه",
        "علت هزینه",
        "توضیحات",
        "نرخ دلار"
    )

    Column(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Row(
            Modifier.background(Blue),
            verticalAlignment = Alignment.CenterVertically
        ) {
            headers.forEachIndexed { index, header ->
                TableCell(
                    value = header,
                    width = columnWidths[index],
                    color = Color.White,
                    bold = true
                )
            }
        }

        items.forEachIndexed { index, item ->
            val rowColor = if (index % 2 == 0) {
                Color.White
            } else {
                Color(0xFFEAF2F9)
            }

            Row(
                Modifier
                    .background(rowColor)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            itemToEdit = item
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val values = listOf(
                    (index + 1).toString(),
                    item.type,
                    item.amount,
                    item.date,
                    item.account,
                    item.incomeSource,
                    item.place,
                    item.reason,
                    item.description,
                    item.dollarRate
                )

                values.forEachIndexed { cellIndex, value ->
                    val textColor = when (cellIndex) {
                        1 -> if (item.type == "درآمد") {
                            IncomeGreen
                        } else {
                            ExpenseRed
                        }
                        else -> Color.DarkGray
                    }

                    TableCell(
                        value = value.ifBlank { "—" },
                        width = columnWidths[cellIndex],
                        color = textColor,
                        bold = cellIndex == 1
                    )
                }
            }

            Divider(color = Color(0xFFD5DFE8), thickness = 1.dp)
        }
    }

    itemToEdit?.let { item ->
        EditTransactionDialog(
            item = item,
            onDismiss = {
                itemToEdit = null
            },
            onSave = { updated ->
                onUpdate(item, updated)
                itemToEdit = null
            },
            onDelete = {
                itemToEdit = null
                itemToDelete = item
            }
        )
    }

    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = {
                itemToDelete = null
            },
            title = {
                Text("حذف تراکنش")
            },
            text = {
                Text("آیا از حذف این تراکنش مطمئن هستی؟")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        itemToDelete?.let {
                            onDelete(it)
                        }
                        itemToDelete = null
                    }
                ) {
                    Text("حذف", color = ExpenseRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        itemToDelete = null
                    }
                ) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun EditTransactionDialog(
    item: Transaction,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit,
    onDelete: () -> Unit
) {
    val fixedType = item.type

    var amount by remember(item) { mutableStateOf(item.amount) }
    var date by remember(item) { mutableStateOf(item.date) }
    var account by remember(item) { mutableStateOf(item.account) }
    var place by remember(item) { mutableStateOf(item.place) }
    var reason by remember(item) { mutableStateOf(item.reason) }
    var description by remember(item) { mutableStateOf(item.description) }
    var dollarRate by remember(item) { mutableStateOf(item.dollarRate) }
    var incomeSource by remember(item) { mutableStateOf(item.incomeSource) }
    var error by remember(item) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (fixedType == "هزینه") "ویرایش هزینه" else "ویرایش درآمد",
                color = if (fixedType == "درآمد") IncomeGreen else ExpenseRed,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "نوع تراکنش: $fixedType",
                    color = if (fixedType == "درآمد") {
                        IncomeGreen
                    } else {
                        ExpenseRed
                    },
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = normalizeNumber(it)
                            .filter { c -> c.isDigit() || c == '.' }
                    },
                    label = { Text("مبلغ") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )

                OutlinedTextField(
                    value = date,
                    onValueChange = {
                        date = normalizeNumber(it)
                            .filter { c -> c.isDigit() || c == '/' }
                    },
                    label = { Text("تاریخ شمسی") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text
                    ),
                    singleLine = true
                )

                Spacer(Modifier.height(5.dp))

                Text("حساب مربوطه", color = Blue)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("نقدی", "بانکی", "دلار").forEach {
                        FilterChip(
                            selected = account == it,
                            onClick = { account = it },
                            label = { Text(it) }
                        )
                    }
                }

                if (fixedType == "درآمد") {
                    OutlinedTextField(
                        value = incomeSource,
                        onValueChange = { incomeSource = it },
                        label = { Text("منبع درآمد") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (fixedType == "هزینه") {
                    OutlinedTextField(
                        value = place,
                        onValueChange = { place = it },
                        label = { Text("محل هزینه") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("علت هزینه") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 2
                )

                OutlinedTextField(
                    value = dollarRate,
                    onValueChange = {
                        dollarRate = normalizeNumber(it)
                            .filter { c -> c.isDigit() || c == '.' }
                    },
                    label = { Text("نرخ دلار") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )

                if (error.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        error,
                        color = ExpenseRed,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val number = normalizeNumber(amount).toDoubleOrNull()
                    val cleanDate = normalizeNumber(date)

                    if (
                        number == null ||
                        number <= 0 ||
                        !isValidJalaliDate(cleanDate)
                    ) {
                        error = "مبلغ معتبر و تاریخ شمسی صحیح وارد کنید"
                    } else {
                        onSave(
                            Transaction(
                                type = fixedType,
                                amount = amount,
                                date = convertOldDate(cleanDate),
                                account = account,
                                place = if (fixedType == "هزینه") place else "",
                                reason = if (fixedType == "هزینه") reason else "",
                                description = description,
                                dollarRate = dollarRate,
                                incomeSource = if (fixedType == "درآمد") {
                                    incomeSource
                                } else {
                                    ""
                                }
                            )
                        )
                    }
                }
            ) {
                Text("ذخیره تغییرات")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("حذف", color = ExpenseRed)
                }

                TextButton(onClick = onDismiss) {
                    Text("انصراف")
                }
            }
        }
    )
}

@Composable
private fun TableCell(
    value: String,
    width: Dp,
    color: Color = Color.DarkGray,
    bold: Boolean = false
) {
    Box(
        Modifier
            .width(width)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value,
            color = color,
            fontSize = 12.sp,
            fontWeight = if (bold) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            },
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IncomeExpenseChart(
    income: Double,
    expense: Double
) {
    val maxValue = maxOf(income, expense, 1.0)

    Column(
        Modifier
            .fillMaxWidth()
            .background(LightBlue, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Text(
            "نمودار درآمد و هزینه ماهانه",
            color = Blue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChartBar(
                title = "درآمد",
                value = income,
                maxValue = maxValue,
                color = IncomeGreen,
                modifier = Modifier.weight(1f)
            )

            ChartBar(
                title = "هزینه",
                value = expense,
                maxValue = maxValue,
                color = ExpenseRed,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChartBar(
    title: String,
    value: Double,
    maxValue: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
        ) {
            val barWidth = size.width * 0.34f
            val barHeight =
                (value / maxValue).toFloat() * size.height * 0.88f

            if (value > 0) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        (size.width - barWidth) / 2,
                        size.height - barHeight
                    ),
                    size = Size(barWidth, barHeight),
                    cornerRadius =
                        androidx.compose.ui.geometry.CornerRadius(10f)
                )
            }
        }

        Text(
            title,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            formatWholeNumber(value),
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AnnualIncomeExpenseChart(
    summaries: List<MonthlySummary>
) {
    val maxValue = maxOf(
        summaries.maxOfOrNull {
            maxOf(it.income, it.expense)
        } ?: 0.0,
        1.0
    )

    Column(
        Modifier
            .fillMaxWidth()
            .background(LightBlue, RoundedCornerShape(14.dp))
            .padding(9.dp)
    ) {
        Text(
            "مقایسه درآمد و هزینه در ۱۲ ماه",
            color = Blue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(9.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            summaries.forEach { summary ->
                Column(
                    modifier = Modifier.width(48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(48.dp)
                            .height(90.dp)
                    ) {
                        val gap = 4.dp.toPx()
                        val barWidth = (size.width - gap * 3) / 2

                        val incomeHeight =
                            (summary.income / maxValue).toFloat() *
                                size.height * 0.9f

                        val expenseHeight =
                            (summary.expense / maxValue).toFloat() *
                                size.height * 0.9f

                        if (summary.income > 0) {
                            drawRoundRect(
                                color = IncomeGreen,
                                topLeft = Offset(
                                    gap,
                                    size.height - incomeHeight
                                ),
                                size = Size(barWidth, incomeHeight),
                                cornerRadius =
                                    androidx.compose.ui.geometry.CornerRadius(5f)
                            )
                        }

                        if (summary.expense > 0) {
                            drawRoundRect(
                                color = ExpenseRed,
                                topLeft = Offset(
                                    gap * 2 + barWidth,
                                    size.height - expenseHeight
                                ),
                                size = Size(barWidth, expenseHeight),
                                cornerRadius =
                                    androidx.compose.ui.geometry.CornerRadius(5f)
                            )
                        }
                    }

                    Text(
                        jalaliMonths[summary.month - 1],
                        fontSize = 9.sp,
                        color = Color.DarkGray,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(9.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(IncomeGreen, CircleShape)
                )
                Spacer(Modifier.width(4.dp))
                Text("درآمد", fontSize = 11.sp)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(ExpenseRed, CircleShape)
                )
                Spacer(Modifier.width(4.dp))
                Text("هزینه", fontSize = 11.sp)
            }
        }
    }
}
