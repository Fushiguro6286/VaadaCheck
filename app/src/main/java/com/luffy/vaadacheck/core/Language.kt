package com.luffy.vaadacheck.core

/**
 * The five languages of the app (spec section 19). [speechTag]: what the microphone listens for.
 * English screens listen for Hindi first, because salespeople mix both; English is always allowed too.
 */
enum class Lang(val tag: String, val ownName: String, val englishName: String, val speechTag: String = tag) {
    EN("en-IN", "English", "English", speechTag = "hi-IN"),
    HI("hi-IN", "हिन्दी", "Hindi"),
    BN("bn-IN", "বাংলা", "Bengali"),
    KN("kn-IN", "ಕನ್ನಡ", "Kannada"),
    MR("mr-IN", "मराठी", "Marathi"),
}

/** The language now in use. Only SessionViewModel sets it; the screens are built again when it changes. */
object Language {
    @Volatile var current: Lang = Lang.EN
}

private val placeholder = Regex("\\{(\\d)\\}")

/** The English [text] in the current language, with {0}, {1}... filled in. Every text is in Translations.kt (a test checks it). */
fun tr(text: String, vararg values: Any): String {
    val words = if (Language.current == Lang.EN) text else TRANSLATIONS[text]?.get(Language.current) ?: text
    return placeholder.replace(words) { values[it.groupValues[1].toInt()].toString() }
}
