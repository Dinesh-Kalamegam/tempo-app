package com.example.tempo

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var preferences: SharedPreferences

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        preferences = getSharedPreferences(ChessRepository.PREFS, MODE_PRIVATE)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(36), dp(24), dp(32))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(content)
        }
        setContentView(scroll)
        content.addView(label("TEMPO", 36, 0xffeeeeee.toInt()).apply {
            setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        })
        add(content, label("Your games, in motion.", 16, 0xffaaaaaa.toInt()), 8, 30)
        content.addView(label("Chess.com username", 16, 0xffeeeeee.toInt()))
        val account = EditText(this).apply {
            isSingleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(0xff999999.toInt())
            hint = "Username"
            setText(preferences.getString("username", ""))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                imeOptions = imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            }
        }
        content.addView(account, LinearLayout.LayoutParams(-1, dp(56)))
        add(content, label("Public completed games only. No Chess.com sign-in required.", 13, 0xffaaaaaa.toInt()), 6, 20)
        val save = button("Save username")
        content.addView(save)
        val feedback = label("", 14, 0xffbbbbbb.toInt())
        add(content, feedback, 8, 20)
        save.setOnClickListener {
            val username = account.text.toString().trim()
            if (!username.matches(Regex("[A-Za-z0-9_-]{1,25}"))) {
                account.error = "Enter a valid Chess.com username."
            } else {
                preferences.edit().putString("username", username).apply()
                feedback.text = "Saved. Preview to load your games."
            }
        }
        content.addView(label("Screensaver", 22, 0xffeeeeee.toInt()))
        addSwitch(content, "Show date", "show_date", true)
        addSwitch(content, "Animate pieces", "animation", true)
        addSwitch(content, "Bright screensaver", "bright", false)
        add(content, label("Orientation", 16, 0xffeeeeee.toInt()), 16, 4)
        val orientation = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Follow device", "Portrait", "Landscape"))
            setSelection(preferences.getInt("orientation", 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    preferences.edit().putInt("orientation", position).apply()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }
        content.addView(orientation, LinearLayout.LayoutParams(-1, dp(48)))
        add(content, button("Preview screensaver").apply {
            setOnClickListener { startActivity(Intent(this@MainActivity, PreviewActivity::class.java)) }
        }, 24, 8)
        content.addView(button("Set up Android screensaver").apply {
            setOnClickListener {
                val intent = Intent(Settings.ACTION_DREAM_SETTINGS)
                startActivity(if (intent.resolveActivity(packageManager) != null) intent else Intent(Settings.ACTION_SETTINGS))
            }
        })
    }

    private fun addSwitch(parent: LinearLayout, title: String, key: String, initial: Boolean) {
        parent.addView(Switch(this).apply {
            text = title
            textSize = 16f
            setTextColor(0xffeeeeee.toInt())
            minHeight = dp(56)
            isChecked = preferences.getBoolean(key, initial)
            setOnCheckedChangeListener { _, checked -> preferences.edit().putBoolean(key, checked).apply() }
        }, LinearLayout.LayoutParams(-1, dp(56)))
    }

    private fun label(value: String, size: Int, color: Int) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
    }

    private fun button(value: String) = Button(this).apply {
        text = value
        isAllCaps = false
        minHeight = dp(48)
    }

    private fun add(parent: LinearLayout, child: View, top: Int, bottom: Int) {
        parent.addView(child, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(0, dp(top), 0, dp(bottom))
        })
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()

    companion object {
        fun orientation(prefs: SharedPreferences): Int = when (prefs.getInt("orientation", 0)) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}
