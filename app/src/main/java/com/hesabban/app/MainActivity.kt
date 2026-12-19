package com.hesabban.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF1769AA)
private val LightBlue = Color(0xFFEAF4FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Blue,
                    background = Color(0xFFF5F8FC)
                )
            ) {
                HesabBanScreen()
            }
        }
    }
}

@Composable
fun HesabBanScreen() {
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
    var message by remember { mutableStateOf("") }

    val accounts = listOf("نقدی", "بانکی", "دلار", "یورو")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F8FC))
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    ) {
        Text(
            "حساب‌بان",
            fontSize = 28.sp,
            color = Blue,
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            "مدیریت درآمد و هزینه‌های شما",
            color = Color.Gray
        )

        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp)) {

                Text("نوع تراکنش", color = Blue)

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("درآمد", "هزینه", "انتقال").forEach { item ->
                        FilterChip(
                            selected = type == item,
                            onClick = { type = item },
                            label = { Text(item) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان درآمد یا هزینه") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("مبلغ") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("تاریخ") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                Text("حساب مربوطه", color = Blue)

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    accounts.forEach { item ->
                        FilterChip(
                            selected = account == item,
                            onClick = { account = item },
                            label = { Text(item) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("محل خرج") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("علت خرج") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات (اختیاری)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        message = if (
                            title.isNotBlank() &&
                            amount.isNotBlank() &&
                            amount.toDoubleOrNull() != null
                        ) {
                            "اطلاعات آماده ثبت است"
                        } else {
                            "عنوان و مبلغ معتبر را وارد کنید"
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

        Text(
            "نرخ دلار",
            color = Blue,
            fontSize = 20.sp
        )

        var dollarRate by remember { mutableStateOf("") }

        OutlinedTextField(
            value = dollarRate,
            onValueChange = { dollarRate = it },
            label = { Text("نرخ دلار را وارد کنید") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(30.dp))
    }
}
