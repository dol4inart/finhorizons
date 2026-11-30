package dev.finhorizons.ui

actual fun systemLang(): String =
    if (java.util.Locale.getDefault().language == "ru") "ru" else "en"
