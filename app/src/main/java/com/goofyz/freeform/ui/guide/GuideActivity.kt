package com.goofyz.freeform.ui.guide

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import androidx.navigation.findNavController
import androidx.navigation.ui.navigateUp
import com.goofyz.freeform.R
import com.goofyz.freeform.databinding.ActivityFreeformGuideBinding

class GuideActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFreeformGuideBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFreeformGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)

    }
}