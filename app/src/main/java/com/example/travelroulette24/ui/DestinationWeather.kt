package com.example.travelroulette24.ui

import androidx.annotation.StringRes

data class DestinationWeather(
    val tempC: Int,
    val icon: String,
    val condition: String,
    val isLive: Boolean = false,
    @param:StringRes val conditionRes: Int? = null
)
