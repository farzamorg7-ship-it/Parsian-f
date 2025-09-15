package com.example.otpmanual

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class OtpManualActivity : Activity() {

    private lateinit var etOtp: EditText
    private lateinit var btnPaste: Button
    private lateinit var btnSubmit: Button
    private lateinit var tvStatus: TextView

    // Read configurable values from assets/config.properties at runtime
    private var backendUrl: String = "https://replace-with-bank-endpoint.example.com/api/verify-otp"
    private var apiKey: String? = null
    private val client: OkHttpClient by lazy {
        // Certificate pinning example (replace your pins)
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
        // Example pin (sha256/...) - replace with real pin if you want pinning
        // val certificatePinner = CertificatePinner.Builder()
        //     .add("bank.example.com", "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
        //     .build()
        // builder.certificatePinner(certificatePinner)
        builder.build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_otp)

        etOtp = findViewById(R.id.etOtp)
        btnPaste = findViewById(R.id.btnPaste)
        btnSubmit = findViewById(R.id.btnSubmit)
        tvStatus = findViewById(R.id.tvStatus)

        // Load config from assets/config.properties if exists
        try {
            val am = assets.open("config.properties")
            val props = java.util.Properties()
            props.load(am)
            backendUrl = props.getProperty("backend_url", backendUrl)
            apiKey = props.getProperty("api_key")
        } catch (e: Exception) {
            // ignore - use defaults
        }

        try {
            etOtp.setAutofillHints(null)
        } catch (e: Exception) { }

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(this).toString().trim()
                val code = text.filter { it.isDigit() }
                if (code.length in 4..8) {
                    etOtp.setText(code)
                } else {
                    tvStatus.text = "کدی معتبر در کلیپ‌بورد نیست."
                }
            } else {
                tvStatus.text = "کلیپ‌بورد خالی است."
            }
        }

        btnSubmit.setOnClickListener {
            val code = etOtp.text.toString().trim()
            if (!code.matches(Regex("^\\d{4,8}\$"))) {
                tvStatus.text = "کد معتبر وارد کنید."
                return@setOnClickListener
            }
            submitOtpToServer(code)
        }
    }

    private fun submitOtpToServer(code: String) {
        tvStatus.text = "در حال ارسال..."
        val json = JSONObject().apply {
            put("otp", code)
            put("sessionId", "SESSION_PLACEHOLDER")
        }
        val requestBody = RequestBody.create(MediaType.get("application/json; charset=utf-8"), json.toString())
        val builder = Request.Builder()
            .url(backendUrl)
            .post(requestBody)
        apiKey?.let {
            builder.addHeader("X-Api-Key", it)
        }
        val request = builder.build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread { tvStatus.text = "خطا: ${e.localizedMessage}" }
            }
            override fun onResponse(call: Call, response: Response) {
                runOnUiThread {
                    if (response.isSuccessful) {
                        tvStatus.text = "کد پذیرفته شد."
                    } else {
                        tvStatus.text = "کد نامعتبر یا منقضی."
                    }
                }
            }
        })
    }
}
