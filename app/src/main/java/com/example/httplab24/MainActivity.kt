package com.example.httplab24

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    // HTTP-клиент создаётся один раз
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        val etName = findViewById<EditText>(R.id.etName)
        val btnLoad = findViewById<Button>(R.id.btnLoad)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val tvResult = findViewById<TextView>(R.id.tvResult)
        val progressBar = findViewById<ProgressBar>(
            R.id.progressBar
        )

        // Обработка нажатия кнопки
        btnLoad.setOnClickListener {

            val name = etName.text.toString().trim()

            // Проверка поля ввода
            if (name.isEmpty()) {
                etName.error = "Введите имя"
                return@setOnClickListener
            }

            // Запуск корутины
            lifecycleScope.launch {

                progressBar.visibility = View.VISIBLE
                btnLoad.isEnabled = false
                tvStatus.text = "Загрузка..."
                tvResult.text = ""

                try {
                    // Выполнение HTTP-запроса
                    val (code, body) = loadGender(name)

                    // Проверка кода HTTP-ответа
                    if (code in 200..299) {

                        tvStatus.text = if (code == 200) {
                            "200 OK"
                        } else {
                            "HTTP $code"
                        }

                        if (body.isBlank()) {
                            tvResult.text = "Сервер вернул пустой ответ"
                        } else {

                            // Разбор JSON-ответа
                            val json = JSONObject(body)

                            val resultName = json.optString(
                                "name", name
                            )

                            // API может вернуть null
                            val gender = if (
                                json.isNull("gender")
                            ) {
                                null
                            } else {
                                json.optString("gender")
                            }

                            val probability = json.optDouble(
                                "probability", Double.NaN
                            )

                            // Перевод значения на русский язык
                            val genderText = when (gender) {
                                "male" -> "Мужской"
                                "female" -> "Женский"
                                else -> "Не определён"
                            }

                            // Преобразование вероятности в проценты
                            val probabilityText =
                                if (
                                    gender in listOf("male", "female") &&
                                    probability in 0.0..1.0
                                ) {
                                    "%.1f%%".format(
                                        probability * 100
                                    )
                                } else {
                                    "Нет данных"
                                }

                            tvResult.text = """
                                Имя: $resultName
                                Пол: $genderText
                                Вероятность: $probabilityText
                            """.trimIndent()
                        }

                    } else {

                        // Обработка ошибок HTTP
                        tvStatus.text = "Ошибка HTTP: $code"

                        tvResult.text = when (code) {
                            401 -> "Требуется авторизация"
                            404 -> "Ресурс не найден"
                            422 -> "Некорректные данные"
                            429 -> "Превышен лимит запросов"
                            500 -> "Ошибка сервера"
                            else -> "Не удалось получить данные"
                        }
                    }

                } catch (e: IOException) {

                    // Нет интернета или сервер недоступен
                    tvStatus.text = "Ошибка сети"
                    tvResult.text = e.message
                        ?: "Проверьте подключение к интернету"

                } catch (e: JSONException) {

                    // Ошибка формата JSON
                    tvResult.text = "Некорректный ответ сервера"

                } finally {

                    // Скрываем индикатор загрузки
                    progressBar.visibility = View.GONE
                    btnLoad.isEnabled = true
                }
            }
        }
    }

    // Сетевая операция выполняется в фоновом потоке
    private suspend fun loadGender(
        name: String
    ): Pair<Int, String> = withContext(Dispatchers.IO) {

        // Формирование URL с кодированием параметра name
        val url = "https://api.genderize.io/"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("name", name)
            .build()

        // Создание GET-запроса
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()

        // Отправка запроса и получение ответа
        client.newCall(request).execute().use { response ->

            val code = response.code
            val body = response.body?.string() ?: ""

            code to body
        }
    }
}