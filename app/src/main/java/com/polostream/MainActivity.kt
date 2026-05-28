package com.polostream

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.polostream.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val prefs by lazy { getSharedPreferences("polostream_prefs", MODE_PRIVATE) }

    private var cleanerUiEnabled: Boolean
        get() = prefs.getBoolean("cleaner_ui", false)
        set(v) = prefs.edit().putBoolean("cleaner_ui", v).apply()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!prefs.getBoolean("safety_warning_accepted", false)) {
            showSafetyWarning()
        }

        setupUI()
    }

    private fun showSafetyWarning() {
        AlertDialog.Builder(this, R.style.Theme_PoloStream)
            .setTitle(getString(R.string.warning_title))
            .setMessage(getString(R.string.warning_body))
            .setPositiveButton(getString(R.string.warning_accept)) { _, _ ->
                prefs.edit().putBoolean("safety_warning_accepted", true).apply()
            }
            .setNegativeButton(getString(R.string.warning_decline)) { _, _ ->
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun setupUI() {
        binding.switchCleanerUi.isChecked = cleanerUiEnabled
        binding.switchCleanerUi.setOnCheckedChangeListener { _, checked ->
            cleanerUiEnabled = checked
        }

        binding.btnYoutube.setOnClickListener {
            openStream("https://m.youtube.com", "YouTube")
        }

        binding.btnNetflix.setOnClickListener {
            openStream("https://www.netflix.com", "Netflix")
        }
    }

    private fun openStream(url: String, title: String) {
        startActivity(
            Intent(this, WebViewActivity::class.java)
                .putExtra(WebViewActivity.EXTRA_URL, url)
                .putExtra(WebViewActivity.EXTRA_TITLE, title)
                .putExtra(WebViewActivity.EXTRA_CLEANER_UI, cleanerUiEnabled)
        )
    }
}
