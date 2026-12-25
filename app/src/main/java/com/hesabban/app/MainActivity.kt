package com.hesabban.app

import android.os.Bundle
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

// ========================================
// رنگ‌بندی حساب‌بان
// ========================================

private val Blue = Color(0xFF0756AE)
private val LightBlue = Color(0xFFEAF3FF)
private val IncomeGreen = Color(0xFF159957)
private val ExpenseRed = Color(0xFFD93636)
private val PageBg = Color(0xFFF2F6FC)
private val SurfaceCard = Color.White
private val SurfaceTop = Color(0xFFF5F8FD)
private val TextPrimary = Color(0xFF193653)
private val TextMuted = Color(0xFF718096)
private val BorderColor = Color(0xFFD7E2EF)
private val CardShape = RoundedCornerShape(19.dp)

private const val SUCCESS_MESSAGE = "تراکنش با موفقیت ذخیره شد"

private val rtlTextStyle = TextStyle(
    textAlign = TextAlign.End,
    textDirection = TextDirection.Rtl
)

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

// ========================================
// ابزار اعداد و تاریخ
// ========================================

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

private fun formatWholeNumber(value: Double): String =
    String.format(Locale.US, "%,.0f", value)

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

    return listOf(
        parts[0].toIntOrNull() ?: return null,
        parts[1].toIntOrNull() ?: return null,
        parts[2].toIntOrNull() ?: return null
    )
}

private fun isJalaliLeapYear(year: Int): Boolean {
    val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818,
        1111, 1181, 1210, 1635, 2060, 2097,
        2192, 2262, 2324, 2394, 2456, 3178
    )

    var jp = breaks[0]
    var jump = 0

    for (i in 1 until breaks.size) {
        val jm = breaks[i]
        jump = jm - jp
        if (year < jm) break
        jp = jm
    }

    var n = year - jp
    if (jump - n < 6) {
        n = n - jump + ((jump + 4) / 33) * 33
    }

    var leap = (((n + 1) % 33) - 1) % 4
    if (leap == -1) leap = 4

    return leap == 0
}

private fun isValidJalaliDate(date: String): Boolean {
    val p = dateParts(date) ?: return false
    val (year, month, day) = p

    if (year < 1 || month !in 1..12) return false

    val maxDay = when (month) {
        in 1..6 -> 31
        in 7..11 -> 30
        else -> if (isJalaliLeapYear(year)) 30 else 29
    }

    return day in 1..maxDay
}

private fun convertOldDate(date: String): String {
    val p = dateParts(date) ?: return date
    val (y, m, d) = p

    return if (y >= 1700 && m in 1..12 && d in 1..31) {
        gregorianToJalali(y, m, d)
    } else {
        "%04d/%02d/%02d".format(y, m, d)
    }
}

private fun jalaliYear(date: String): Int? =
    dateParts(date)?.get(0)

private fun jalaliMonth(date: String): Int? =
    dateParts(date)?.get(1)?.takeIf { it in 1..12 }

private fun transactionAmount(item: Transaction): Double =
    normalizeNumber(item.amount).toDoubleOrNull() ?: 0.0

private fun dateKey(date: String): Int? {
    val p = dateParts(date) ?: return null
    if (p[1] !in 1..12 || p[2] !in 1..31) return null
    return p[0] * 10000 + p[1] * 100 + p[2]
}

// ========================================
// ذخیره و بازیابی
// ========================================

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

// ========================================
// فعالیت اصلی
// ========================================

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = Blue,
                        onPrimary = Color.White,
                        background = PageBg,
                        onBackground = TextPrimary,
                        surface = SurfaceCard,
                        onSurface = TextPrimary,
                        surfaceVariant = LightBlue,
                        onSurfaceVariant = TextMuted,
                        secondary = IncomeGreen,
                        error = ExpenseRed
                    )
                ) {
                    HesabBanScreen()
                }
            }
        }
    }
}

// ========================================
// رنگ فیلدها و دکمه‌ها
// ========================================

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = Blue,
    unfocusedBorderColor = BorderColor,
    focusedLabelColor = Blue,
    unfocusedLabelColor = TextMuted,
    cursorColor = Blue,
    focusedContainerColor = Color(0xFFF3F8FF),
    unfocusedContainerColor = Color(0xFFF3F8FF)
)

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Blue.copy(alpha = 0.12f),
    selectedLabelColor = Blue,
    containerColor = SurfaceTop,
    labelColor = TextMuted
)

// ========================================
// فیلد اختصاصی صفحه ثبت تراکنش
// ========================================

@Composable
private fun FormCard(
    title: String,
    icon: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingText: String = "",
    multiline: Boolean = false
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = icon,
                        fontSize = 23.sp
                    )

                    Spacer(Modifier.width(9.dp))

                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        color = Color(0xFF124477),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start,
                        style = TextStyle(
                            textDirection = TextDirection.Rtl
                        )
                    )
                }

                Spacer(Modifier.height(9.dp))

                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                min = if (multiline) 85.dp else 57.dp
                            ),
                        textStyle = TextStyle(
                            textAlign = TextAlign.Start,
                            textDirection = TextDirection.Rtl,
                            fontSize = 15.sp,
                            color = TextPrimary
                        ),
                        placeholder = {
                            Text(
                                text = placeholder,
                                modifier = Modifier.fillMaxWidth(),
                                color = TextMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Start,
                                style = TextStyle(
                                    textDirection = TextDirection.Rtl
                                )
                            )
                        },
                        trailingIcon = if (leadingText.isNotBlank()) {
                            {
                                Text(
                                    text = leadingText,
                                    color = Color(0xFF124477),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 9.dp)
                                )
                            }
                        } else null,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = keyboardType
                        ),
                        singleLine = !multiline,
                        minLines = if (multiline) 2 else 1,
                        maxLines = if (multiline) 4 else 1,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = Color(0xFF8BB9E9),
                            unfocusedBorderColor = Color(0xFFB8C8DB),
                            focusedContainerColor = Color(0xFFF1F6FF),
                            unfocusedContainerColor = Color(0xFFF3F7FD),
                            cursorColor = Blue
                        )
                    )
                }
            }
        }
    }
}

// ========================================
// انتخاب نوع تراکنش
// ========================================

@Composable
private fun TypeChoiceChip(
    title: String,
    icon: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) color.copy(alpha = 0.13f)
                else Color.White
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) color else BorderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )

        Spacer(Modifier.width(10.dp))

        Box(
            Modifier
                .size(35.dp)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                icon,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ========================================
// عنوان بخش‌ها
// ========================================

@Composable
private fun SectionTitle(
    title: String,
    subtitle: String = ""
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = title,
            color = Blue,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Start,
            style = TextStyle(textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth()
        )

        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Start,
                style = TextStyle(textDirection = TextDirection.Rtl),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CardHeading(
    title: String,
    subtitle: String = ""
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = title,
            color = Blue,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Start,
            style = TextStyle(textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth()
        )

        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Start,
                style = TextStyle(textDirection = TextDirection.Rtl),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    amount: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceCard
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            Text(
                amount,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ========================================
// صفحه اصلی حساب‌بان
// ========================================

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
            page != "خانه" -> page = "خانه"
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPress < 2000L) {
                    (context as? ComponentActivity)?.finish()
                } else {
                    lastBackPress = now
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

    val registerTransaction: () -> Unit = {
        val number = normalizeNumber(amount).toDoubleOrNull()
        val cleanDate = normalizeNumber(date)

        if (
            number == null ||
            number <= 0 ||
            !isValidJalaliDate(cleanDate)
        ) {
            message = "مبلغ معتبر و تاریخ شمسی صحیح وارد کنید"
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
                incomeSource = if (type == "درآمد") incomeSource else ""
            )

            transactions.add(0, item)
            saveTransactions(context, transactions)

            amount = ""
            place = ""
            reason = ""
            description = ""
            dollarRate = ""
            incomeSource = ""
            date = todayJalali()

            message = SUCCESS_MESSAGE
        }
    }

    val currentDate = todayJalali()
    val currentYear = jalaliYear(currentDate) ?: 0
    val currentMonth = jalaliMonth(currentDate) ?: 1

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
        val list = yearTransactions.filter {
            jalaliMonth(it.date) == month
        }

        MonthlySummary(
            month,
            list.filter { it.type == "درآمد" }
                .sumOf { transactionAmount(it) },
            list.filter { it.type == "هزینه" }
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

        val transactionDate = dateKey(item.date)
        val start = if (startDate.isBlank()) null else dateKey(startDate)
        val end = if (endDate.isBlank()) null else dateKey(endDate)

        val dateOk =
            (start == null ||
                (transactionDate != null && transactionDate >= start)) &&
            (end == null ||
                (transactionDate != null && transactionDate <= end))

        typeOk && amountOk && dateOk
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(PageBg)
    ) {

        // ستون اصلی شامل سربرگ و محتوای قابل اسکرول

        Column(Modifier.fillMaxSize()) {

            // سربرگ

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(95.dp)
                    .background(
                        Blue,
                        RoundedCornerShape(
                            bottomStart = 18.dp,
                            bottomEnd = 18.dp
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = 25.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 17.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Text(
                        "⌂",
                        color = Color.White,
                        fontSize = 34.sp,
                        modifier = Modifier.clickable {
                            page = "خانه"
                            menuOpen = false
                        }
                    )

                    Text(
                        if (page == "خانه") "مدیریت درآمد و هزینه"
                        else page,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        "☰",
                        color = Color.White,
                        fontSize = 29.sp,
                        modifier = Modifier.clickable {
                            menuOpen = true
                        }
                    )
                }
            }

            // محتوای قابل اسکرول

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 13.dp, vertical = 8.dp)
                    .padding(
                        bottom = if (page == "خانه") 85.dp else 8.dp
                    )
            ) {

                when (page) {

                    // ====================================
                    // خانه و ثبت تراکنش
                    // ====================================

                    "خانه" -> {

                        Text(
                            "تراکنش‌های روزانه خود را ثبت و مدیریت کنید",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            color = TextMuted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TypeChoiceChip(
                                title = "هزینه",
                                icon = "↑",
                                selected = type == "هزینه",
                                color = ExpenseRed,
                                modifier = Modifier.weight(1f)
                            ) {
                                type = "هزینه"
                            }

                            TypeChoiceChip(
                                title = "درآمد",
                                icon = "↓",
                                selected = type == "درآمد",
                                color = IncomeGreen,
                                modifier = Modifier.weight(1f)
                            ) {
                                type = "درآمد"
                            }
                        }

                        FormCard(
                            title = "مبلغ",
                            icon = "💰",
                            value = amount,
                            onValueChange = {
                                amount = normalizeNumber(it)
                                    .filter { c ->
                                        c.isDigit() || c == '.'
                                    }
                            },
                            placeholder = "مثال: 1,000,000",
                            keyboardType = KeyboardType.Number,
                            leadingText = "تومان"
                        )

                        FormCard(
                            title = "تاریخ شمسی",
                            icon = "▦",
                            value = date,
                            onValueChange = {
                                date = normalizeNumber(it)
                                    .filter { c ->
                                        c.isDigit() || c == '/'
                                    }
                            },
                            placeholder = "۱۴۰۵/۱۰/۰۲",
                            keyboardType = KeyboardType.Text
                        )

                        // حساب مربوطه

                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Rtl
                        ) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color.White
                                ),
                                elevation = CardDefaults.cardElevation(3.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Start,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "حساب مربوطه",
                                            modifier = Modifier.weight(1f),
                                            color = Color(0xFF124477),
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Start,
                                            style = TextStyle(
                                                textDirection = TextDirection.Rtl
                                            )
                                        )

                                        Spacer(Modifier.width(9.dp))

                                        Text("▤", fontSize = 23.sp)
                                    }

                                    Spacer(Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        listOf(
                                            Triple("دلار", "$", "دلار"),
                                            Triple("بانکی", "▣", "بانکی"),
                                            Triple("نقدی", "▣", "نقدی")
                                        ).forEach { option ->

                                            val selected = account == option.third

                                            Box(
                                                Modifier
                                                    .weight(1f)
                                                    .height(54.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        if (selected) Color(0xFFD9EBFF)
                                                        else Color(0xFFF5F7FC)
                                                    )
                                                    .border(
                                                        if (selected) 2.dp else 1.dp,
                                                        if (selected) Blue else BorderColor,
                                                        RoundedCornerShape(16.dp)
                                                    )
                                                    .clickable {
                                                        account = option.third
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Text(
                                                        option.first,
                                                        fontSize = 15.sp,
                                                        color = TextPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Start,
                                                        style = TextStyle(
                                                            textDirection = TextDirection.Rtl
                                                        )
                                                    )

                                                    Text(
                                                        option.second,
                                                        fontSize = 20.sp,
                                                        color = Blue
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (type == "درآمد") {
                            FormCard(
                                title = "منبع درآمد",
                                icon = "💵",
                                value = incomeSource,
                                onValueChange = { incomeSource = it },
                                placeholder = "مثال: حقوق، فروش، سود و ..."
                            )
                        }

                        if (type == "هزینه") {

                            FormCard(
                                title = "محل هزینه",
                                icon = "📍",
                                value = place,
                                onValueChange = { place = it },
                                placeholder = "مثال: فروشگاه، رستوران و ..."
                            )

                            FormCard(
                                title = "علت هزینه",
                                icon = "▤",
                                value = reason,
                                onValueChange = { reason = it },
                                placeholder = "مثال: خرید مواد غذایی، قبض برق ..."
                            )
                        }

                        FormCard(
                            title = "توضیحات (اختیاری)",
                            icon = "💬",
                            value = description,
                            onValueChange = { description = it },
                            placeholder = "توضیحات بیشتر ...",
                            multiline = true
                        )

                        FormCard(
                            title = "نرخ دلار (اختیاری)",
                            icon = "$",
                            value = dollarRate,
                            onValueChange = {
                                dollarRate = normalizeNumber(it)
                                    .filter { c ->
                                        c.isDigit() || c == '.'
                                    }
                            },
                            placeholder = "نرخ دلار را وارد کنید",
                            keyboardType = KeyboardType.Number
                        )

                        if (message.isNotBlank()) {
                            Text(
                                message,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                                color = if (message == SUCCESS_MESSAGE)
                                    IncomeGreen else ExpenseRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // ====================================
                    // گزارش کلی
                    // ====================================

                    "گزارش کلی" -> {

                        SectionTitle(
                            "گزارش مالی",
                            "گزارش ماهانه و سالانه درآمد و هزینه"
                        )

                        Spacer(Modifier.height(9.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = SurfaceCard
                            )
                        ) {
                            Column(Modifier.padding(11.dp)) {

                                Text(
                                    "انتخاب ماه",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End,
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(Modifier.height(6.dp))

                                Row(
                                    Modifier.horizontalScroll(
                                        rememberScrollState()
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    jalaliMonths.forEachIndexed { index, name ->
                                        val m = index + 1

                                        FilterChip(
                                            selected = selectedReportMonth == m,
                                            onClick = {
                                                selectedReportMonth = m
                                            },
                                            label = {
                                                Text(name, fontSize = 12.sp)
                                            },
                                            colors = chipColors()
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = SurfaceCard
                            ),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {

                                CardHeading(
                                    "گزارش ماهانه",
                                    "${jalaliMonths[selectedReportMonth - 1]} $currentYear"
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryCard(
                                        "درآمد",
                                        formatWholeNumber(monthlyIncome),
                                        IncomeGreen,
                                        Modifier.weight(1f)
                                    )

                                    SummaryCard(
                                        "هزینه",
                                        formatWholeNumber(monthlyExpense),
                                        ExpenseRed,
                                        Modifier.weight(1f)
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                IncomeExpenseChart(
                                    income = monthlyIncome,
                                    expense = monthlyExpense
                                )

                                if (selectedMonthTransactions.isEmpty()) {
                                    Text(
                                        "برای این ماه تراکنشی ثبت نشده است.",
                                        color = TextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(11.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = SurfaceCard
                            ),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {

                                CardHeading(
                                    "گزارش سالانه",
                                    "مقایسه عملکرد ۱۲ ماه سال $currentYear"
                                )

                                Spacer(Modifier.height(8.dp))

                                AnnualIncomeExpenseChart(
                                    summaries = annualSummaries
                                )

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryCard(
                                        "درآمد سال",
                                        formatWholeNumber(annualIncome),
                                        IncomeGreen,
                                        Modifier.weight(1f)
                                    )

                                    SummaryCard(
                                        "هزینه سال",
                                        formatWholeNumber(annualExpense),
                                        ExpenseRed,
                                        Modifier.weight(1f)
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    "تعداد کل تراکنش‌های سال: ${yearTransactions.size}",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // ====================================
                    // تراکنش‌های ثبت‌شده
                    // ====================================

                    "تراکنش‌های ثبت‌شده" -> {

                        SectionTitle(
                            "تراکنش‌های ثبت‌شده",
                            "برای ویرایش هر ردیف، انگشت خود را روی آن نگه دارید."
                        )

                        Spacer(Modifier.height(8.dp))

                        if (transactions.isEmpty()) {
                            Text(
                                "هنوز تراکنشی ثبت نشده است",
                                color = TextMuted
                            )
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

                    // ====================================
                    // جستجو
                    // ====================================

                    "جستجو" -> {

                        SectionTitle("جستجوی تراکنش‌ها")

                        Spacer(Modifier.height(8.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = CardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = SurfaceCard
                            )
                        ) {
                            Column(
                                Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {

                                Text(
                                    "نوع تراکنش",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End,
                                    color = Blue,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf("همه", "درآمد", "هزینه").forEach {
                                        FilterChip(
                                            selected = searchType == it,
                                            onClick = { searchType = it },
                                            label = { Text(it) },
                                            colors = chipColors()
                                        )
                                    }
                                }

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
                                    singleLine = true,
                                    textStyle = rtlTextStyle,
                                    colors = fieldColors()
                                )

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
                                    singleLine = true,
                                    textStyle = rtlTextStyle,
                                    colors = fieldColors()
                                )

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
                                    singleLine = true,
                                    textStyle = rtlTextStyle,
                                    colors = fieldColors()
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

                        Spacer(Modifier.height(9.dp))

                        Text(
                            "نتایج: ${filteredTransactions.size} تراکنش",
                            color = Blue,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(5.dp))

                        if (filteredTransactions.isEmpty()) {
                            Text(
                                "تراکنشی با این مشخصات پیدا نشد",
                                color = TextMuted
                            )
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

                    // ====================================
                    // نرخ دلار
                    // ====================================

                    "نرخ دلار" -> {

                        SectionTitle("نرخ دلار ثبت‌شده")

                        Spacer(Modifier.height(8.dp))

                        val rates = transactions.filter {
                            it.dollarRate.isNotBlank()
                        }

                        if (rates.isEmpty()) {
                            Text(
                                "هنوز نرخی ثبت نشده است",
                                color = TextMuted
                            )
                        }

                        rates.forEach {
                            Card(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = CardShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = SurfaceCard
                                )
                            ) {
                                Column(Modifier.padding(11.dp)) {
                                    Text(
                                        "تاریخ: ${it.date}",
                                        color = TextPrimary
                                    )
                                    Text(
                                        "نرخ دلار: ${it.dollarRate}",
                                        color = Blue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "نوع تراکنش: ${it.type}",
                                        color = TextMuted
                                    )
                                    Text(
                                        "مبلغ تراکنش: ${it.amount}",
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    // ====================================
                    // حذف گروهی
                    // ====================================

                    "حذف تراکنش‌ها" -> {

                        SectionTitle(
                            "حذف تراکنش‌ها",
                            "تراکنش‌هایی را که می‌خواهی حذف شوند انتخاب کن."
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "انتخاب‌شده: ${selectedIndices.size}",
                                color = Blue,
                                fontWeight = FontWeight.Bold
                            )

                            TextButton(
                                onClick = {
                                    if (selectedIndices.size == transactions.size) {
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
                                    if (selectedIndices.size == transactions.size)
                                        "لغو انتخاب همه"
                                    else "انتخاب همه"
                                )
                            }
                        }

                        if (transactions.isEmpty()) {
                            Text(
                                "هیچ تراکنشی برای حذف وجود ندارد",
                                color = TextMuted
                            )
                        } else {

                            transactions.forEachIndexed { index, item ->

                                Card(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = SurfaceCard
                                    )
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (selectedIndices.contains(index)) {
                                                    selectedIndices.remove(index)
                                                } else {
                                                    selectedIndices.add(index)
                                                }
                                            }
                                            .padding(9.dp),
                                        verticalAlignment = Alignment.CenterVertically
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
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = Blue,
                                                uncheckedColor = TextMuted
                                            )
                                        )

                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${item.type} - ${item.amount}",
                                                color = if (item.type == "درآمد")
                                                    IncomeGreen else ExpenseRed,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "تاریخ: ${item.date} | حساب: ${item.account}",
                                                fontSize = 12.sp,
                                                color = TextMuted
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            Button(
                                onClick = {
                                    showBulkDeleteDialog = true
                                },
                                enabled = selectedIndices.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ExpenseRed,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "حذف موارد انتخاب‌شده (${selectedIndices.size})"
                                )
                            }
                        }
                    }
                }
            }
        } // پایان Column اصلی

        // ====================================
        // دکمه شناور ثبت تراکنش
        // ====================================

        if (page == "خانه") {
            Button(
                onClick = registerTransaction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        horizontal = 16.dp,
                        vertical = 12.dp
                    )
                    .height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blue,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 10.dp,
                    pressedElevation = 3.dp
                )
            ) {
                Text(
                    text = "ثبت تراکنش   ✓",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // ====================================
        // منوی کناری - راست چین
        // ====================================

        if (menuOpen) {

            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { menuOpen = false }
            )

            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                Column(
                    Modifier
                        .align(Alignment.TopEnd)
                        .width(260.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                        .border(1.dp, BorderColor)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.End
                ) {

                    Spacer(Modifier.height(28.dp))

                    Text(
                        "حساب‌بان",
                        modifier = Modifier.fillMaxWidth(),
                        color = Blue,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )

                    Text(
                        "مدیریت مالی شخصی",
                        modifier = Modifier.fillMaxWidth(),
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Start,
                        style = TextStyle(textDirection = TextDirection.Rtl)
                    )

                    Spacer(Modifier.height(20.dp))

                    listOf(
                        "خانه",
                        "گزارش کلی",
                        "تراکنش‌های ثبت‌شده",
                        "جستجو",
                        "نرخ دلار",
                        "حذف تراکنش‌ها"
                    ).forEach { menuItem ->

                        val selected = page == menuItem

                        TextButton(
                            onClick = {
                                page = menuItem
                                menuOpen = false
                                if (menuItem == "حذف تراکنش‌ها") {
                                    selectedIndices.clear()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) Blue.copy(alpha = 0.09f)
                                    else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                ),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = if (selected) Blue else TextPrimary
                            )
                        ) {
                            Text(
                                text = menuItem,
                                modifier = Modifier.fillMaxWidth(),
                                color = if (selected) Blue else TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start,
                                style = TextStyle(
                                    textDirection = TextDirection.Rtl
                                )
                            )
                        }

                        HorizontalDivider(color = BorderColor)
                    }

                    Spacer(Modifier.weight(1f))

                    TextButton(
                        onClick = { menuOpen = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "بستن منو",
                            modifier = Modifier.fillMaxWidth(),
                            color = TextMuted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start,
                            style = TextStyle(
                                textDirection = TextDirection.Rtl
                            )
                        )
                    }
                }
            }
        }


        // ====================================
        // تأیید حذف گروهی
        // ====================================

        if (showBulkDeleteDialog) {

            AlertDialog(
                onDismissRequest = {
                    showBulkDeleteDialog = false
                },
                containerColor = SurfaceCard,
                titleContentColor = TextPrimary,
                textContentColor = TextMuted,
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
                        Text("انصراف", color = TextMuted)
                    }
                }
            )
        }
    }
}

// ========================================
// جدول تراکنش‌ها
// ========================================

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
        "ردیف", "نوع", "مبلغ", "تاریخ", "حساب",
        "منبع درآمد", "محل هزینه", "علت هزینه",
        "توضیحات", "نرخ دلار"
    )

    Column(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {

        Row(
            Modifier.background(LightBlue),
            verticalAlignment = Alignment.CenterVertically
        ) {
            headers.forEachIndexed { index, header ->
                TableCell(
                    value = header,
                    width = columnWidths[index],
                    color = Blue,
                    bold = true
                )
            }
        }

        items.forEachIndexed { index, item ->

            val rowColor = if (index % 2 == 0) {
                SurfaceCard
            } else {
                SurfaceTop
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
                        1 -> if (item.type == "درآمد")
                            IncomeGreen else ExpenseRed
                        else -> TextPrimary
                    }

                    TableCell(
                        value = value.ifBlank { "—" },
                        width = columnWidths[cellIndex],
                        color = textColor,
                        bold = cellIndex == 1
                    )
                }
            }

            HorizontalDivider(
                color = BorderColor,
                thickness = 1.dp
            )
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
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextMuted,
            title = {
                Text("حذف تراکنش")
            },
            text = {
                Text("آیا از حذف این تراکنش مطمئن هستی؟")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        itemToDelete?.let { onDelete(it) }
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
                    Text("انصراف", color = TextMuted)
                }
            }
        )
    }
}

// ========================================
// پنجره ویرایش تراکنش
// ========================================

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

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextPrimary,
            title = {
                Text(
                    if (fixedType == "هزینه") "ویرایش هزینه" else "ویرایش درآمد",
                    color = if (fixedType == "درآمد")
                        IncomeGreen else ExpenseRed,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 470.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {

                    Text(
                        "نوع تراکنش: $fixedType",
                        color = if (fixedType == "درآمد")
                            IncomeGreen else ExpenseRed,
                        fontWeight = FontWeight.Bold
                    )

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
                        textStyle = rtlTextStyle,
                        singleLine = true,
                        colors = fieldColors()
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
                        textStyle = rtlTextStyle,
                        singleLine = true,
                        colors = fieldColors()
                    )

                    Text(
                        "حساب مربوطه",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        color = Blue
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("نقدی", "بانکی", "دلار").forEach {
                            FilterChip(
                                selected = account == it,
                                onClick = { account = it },
                                label = { Text(it) },
                                colors = chipColors()
                            )
                        }
                    }

                    if (fixedType == "درآمد") {
                        OutlinedTextField(
                            value = incomeSource,
                            onValueChange = { incomeSource = it },
                            label = { Text("منبع درآمد") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = rtlTextStyle,
                            singleLine = true,
                            colors = fieldColors()
                        )
                    }

                    if (fixedType == "هزینه") {
                        OutlinedTextField(
                            value = place,
                            onValueChange = { place = it },
                            label = { Text("محل هزینه") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = rtlTextStyle,
                            singleLine = true,
                            colors = fieldColors()
                        )

                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("علت هزینه") },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = rtlTextStyle,
                            singleLine = true,
                            colors = fieldColors()
                        )
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("توضیحات") },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = rtlTextStyle,
                        minLines = 2,
                        maxLines = 2,
                        colors = fieldColors()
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
                        textStyle = rtlTextStyle,
                        singleLine = true,
                        colors = fieldColors()
                    )

                    if (error.isNotBlank()) {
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
                                    incomeSource = if (fixedType == "درآمد")
                                        incomeSource else ""
                                )
                            )
                        }
                    }
                ) {
                    Text("ذخیره تغییرات", color = Blue)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = onDelete) {
                        Text("حذف", color = ExpenseRed)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("انصراف", color = TextMuted)
                    }
                }
            }
        )
    }
}

// ========================================
// سلول جدول
// ========================================

@Composable
private fun TableCell(
    value: String,
    width: Dp,
    color: Color = TextPrimary,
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
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ========================================
// نمودار ماهانه
// ========================================

@Composable
private fun IncomeExpenseChart(
    income: Double,
    expense: Double
) {

    val maxValue = maxOf(income, expense, 1.0)

    Column(
        Modifier
            .fillMaxWidth()
            .background(LightBlue, RoundedCornerShape(15.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(15.dp))
            .padding(12.dp)
    ) {

        Text(
            "نمودار درآمد و هزینه ماهانه",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
            color = Blue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
        Text(
            formatWholeNumber(value),
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        Spacer(Modifier.height(5.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
        ) {
            val barWidth = size.width * 0.34f
            val usableHeight = size.height * 0.88f

            val barHeight = if (value > 0) {
                (value / maxValue).toFloat() * usableHeight
            } else 0f

            drawLine(
                color = BorderColor,
                start = Offset(0f, size.height - 1f),
                end = Offset(size.width, size.height - 1f),
                strokeWidth = 2f
            )

            if (value > 0) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        (size.width - barWidth) / 2,
                        size.height - barHeight
                    ),
                    size = Size(barWidth, barHeight),
                    cornerRadius =
                        androidx.compose.ui.geometry.CornerRadius(9f)
                )
            }
        }

        Spacer(Modifier.height(5.dp))

        Text(
            title,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ========================================
// نمودار سالانه
// ========================================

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
            .background(LightBlue, RoundedCornerShape(15.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(15.dp))
            .padding(10.dp)
    ) {

        Text(
            "مقایسه درآمد و هزینه در ۱۲ ماه",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
            color = Blue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem("درآمد", IncomeGreen)
            Spacer(Modifier.width(20.dp))
            LegendItem("هزینه", ExpenseRed)
        }

        Spacer(Modifier.height(12.dp))

        summaries.chunked(4).forEach { rowMonths ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rowMonths.forEach { summary ->
                    MonthBarItem(
                        summary = summary,
                        maxValue = maxValue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LegendItem(
    title: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier
                .size(9.dp)
                .background(color, CircleShape)
        )

        Text(
            title,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MonthBarItem(
    summary: MonthlySummary,
    maxValue: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.72f))
            .padding(horizontal = 3.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            jalaliMonths[summary.month - 1],
            color = TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        Spacer(Modifier.height(5.dp))

        Text(
            formatCompactAmount(summary.income),
            color = IncomeGreen,
            fontSize = 9.sp,
            maxLines = 1
        )

        Text(
            formatCompactAmount(summary.expense),
            color = ExpenseRed,
            fontSize = 9.sp,
            maxLines = 1
        )

        Spacer(Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
        ) {

            val gap = 3.dp.toPx()
            val barWidth = (size.width - gap * 3) / 2
            val usableHeight = size.height * 0.92f

            val incomeHeight =
                (summary.income / maxValue).toFloat() * usableHeight

            val expenseHeight =
                (summary.expense / maxValue).toFloat() * usableHeight

            drawLine(
                color = BorderColor,
                start = Offset(0f, size.height - 1f),
                end = Offset(size.width, size.height - 1f),
                strokeWidth = 1.5f
            )

            if (summary.income > 0) {
                drawRoundRect(
                    color = IncomeGreen,
                    topLeft = Offset(
                        gap,
                        size.height - incomeHeight
                    ),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius =
                        androidx.compose.ui.geometry.CornerRadius(4f)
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
                        androidx.compose.ui.geometry.CornerRadius(4f)
                )
            }
        }
    }
}

// ========================================
// نمایش خلاصه اعداد
// ========================================

private fun formatCompactAmount(value: Double): String {
    return when {
        value >= 1_000_000_000 ->
            String.format(Locale.US, "%.1fB", value / 1_000_000_000)

        value >= 1_000_000 ->
            String.format(Locale.US, "%.1fM", value / 1_000_000)

        value >= 1_000 ->
            String.format(Locale.US, "%.0fK", value / 1_000)

        else -> formatWholeNumber(value)
    }
}
