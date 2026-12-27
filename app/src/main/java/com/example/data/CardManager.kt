package com.example.data

import android.content.Context

object CardManager {
    fun getCardName(context: Context, profileId: Int, digits: String): String? {
        val cleanDigits = digits.trim()
        if (cleanDigits.isBlank()) return null
        val prefs = context.getSharedPreferences("user_card_names_p$profileId", Context.MODE_PRIVATE)
        val name = prefs.getString("card_$cleanDigits", null)
        return name?.trim()
    }

    fun getCardName(context: Context, digits: String): String? {
        return getCardName(context, 0, digits)
    }

    fun setCardName(context: Context, profileId: Int, digits: String, name: String) {
        val cleanDigits = digits.trim()
        val cleanName = name.trim()
        if (cleanDigits.isBlank()) return
        val prefs = context.getSharedPreferences("user_card_names_p$profileId", Context.MODE_PRIVATE)
        if (cleanName.isBlank()) {
            prefs.edit().remove("card_$cleanDigits").apply()
        } else {
            prefs.edit().putString("card_$cleanDigits", cleanName).apply()
        }
    }

    fun setCardName(context: Context, digits: String, name: String) {
        setCardName(context, 0, digits, name)
    }

    fun deleteCardName(context: Context, profileId: Int, digits: String) {
        val cleanDigits = digits.trim()
        val prefs = context.getSharedPreferences("user_card_names_p$profileId", Context.MODE_PRIVATE)
        prefs.edit().remove("card_$cleanDigits").apply()
    }

    fun getAllCards(context: Context, profileId: Int): Map<String, String> {
        val prefs = context.getSharedPreferences("user_card_names_p$profileId", Context.MODE_PRIVATE)
        val result = mutableMapOf<String, String>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("card_") && value is String && value.isNotBlank()) {
                result[key.removePrefix("card_")] = value.trim()
            }
        }
        return result
    }

    fun getAllCards(context: Context): Map<String, String> {
        return getAllCards(context, 0)
    }
}


