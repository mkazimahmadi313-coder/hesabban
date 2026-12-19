package com.hesabban.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var amount by remember { mutableStateOf("") }
                var title by remember { mutableStateOf("") }

                Scaffold { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(20.dp)
                    ) {
                        Text("حساب‌بان", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(20.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("عنوان درآمد یا هزینه") }
                        )
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text("مبلغ") }
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            title = ""
                            amount = ""
                        }) {
                            Text("ثبت تراکنش")
                        }
                    }
                }
            }
        }
    }
}
