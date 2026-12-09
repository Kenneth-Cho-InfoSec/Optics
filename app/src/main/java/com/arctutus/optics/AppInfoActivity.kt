package com.arctutus.optics

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.arctutus.optics.databinding.ActivityAppInfoBinding
import androidx.core.net.toUri

class AppInfoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppInfoBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.githubLink.text = getString(R.string.github_profile_url)
        binding.githubLink.setOnClickListener { openGithubProfile() }
        binding.closeButton.setOnClickListener { finish() }
    }

    private fun openGithubProfile() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, getString(R.string.github_profile_url).toUri()))
        } catch (e: ActivityNotFoundException) {
            // No browser installed; nothing to open the link with.
        }
    }
}
