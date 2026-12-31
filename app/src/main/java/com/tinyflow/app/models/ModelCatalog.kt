package com.tinyflow.app.models

data class LanguageEntry(
    val code: String,
    val label: String
)

data class ModelPack(
    val fileName: String,
    val displayName: String,
    val languages: List<LanguageEntry>,
    val sizeMb: Double,
    val bundled: Boolean = false
) {
    val downloadUrl: String
        get() = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/$fileName.gz"

    val localFileName: String
        get() = fileName
}

/**
 * Complete catalog of Telegram TinyASR packs covering all 75 languages & script variants.
 * Source: https://github.com/dkaraush/tinyasr/blob/main/web/index.html
 */
object ModelCatalog {
    const val DEFAULT_PACK = "en-ru-uk.tzf"
    const val DEFAULT_LANG = "en"
    const val VAD_FILE = "silero_vad.onnx"
    const val PARA_FILE = "tinypar.tpar"
    const val LID_FILE = "tinylid.bin"

    val packs: List<ModelPack> = listOf(
        ModelPack(
            fileName = "en-ru-uk.tzf",
            displayName = "English, Russian, Ukrainian",
            languages = listOf(
                LanguageEntry("en", "English"),
                LanguageEntry("ru", "Russian"),
                LanguageEntry("uk", "Ukrainian")
            ),
            sizeMb = 33.4,
            bundled = true
        ),
        ModelPack(
            fileName = "hi-mr-ur.tzf",
            displayName = "Hindi, Marathi, Urdu",
            languages = listOf(
                LanguageEntry("hi", "Hindi"),
                LanguageEntry("hi-Deva", "Hindi (Devanagari)"),
                LanguageEntry("mr", "Marathi"),
                LanguageEntry("mr-Deva", "Marathi (Devanagari)"),
                LanguageEntry("ur", "Urdu")
            ),
            sizeMb = 31.8
        ),
        ModelPack(
            fileName = "ta-te-kn-ml.tzf",
            displayName = "Tamil, Telugu, Kannada, Malayalam",
            languages = listOf(
                LanguageEntry("ta", "Tamil"),
                LanguageEntry("te", "Telugu"),
                LanguageEntry("kn", "Kannada"),
                LanguageEntry("ml", "Malayalam")
            ),
            sizeMb = 37.0
        ),
        ModelPack(
            fileName = "gu-bn-pa-si-or-as.tzf",
            displayName = "Gujarati, Bengali, Punjabi, Sinhala, Odia, Assamese",
            languages = listOf(
                LanguageEntry("gu", "Gujarati"),
                LanguageEntry("bn", "Bengali"),
                LanguageEntry("pa", "Punjabi"),
                LanguageEntry("si", "Sinhala"),
                LanguageEntry("or", "Odia"),
                LanguageEntry("as", "Assamese")
            ),
            sizeMb = 36.5
        ),
        ModelPack(
            fileName = "en-es-it-pt.tzf",
            displayName = "Spanish, Italian, Portuguese",
            languages = listOf(
                LanguageEntry("es", "Spanish"),
                LanguageEntry("it", "Italian"),
                LanguageEntry("pt", "Portuguese")
            ),
            sizeMb = 32.2
        ),
        ModelPack(
            fileName = "fr-de.tzf",
            displayName = "French, German",
            languages = listOf(
                LanguageEntry("fr", "French"),
                LanguageEntry("de", "German")
            ),
            sizeMb = 32.3
        ),
        ModelPack(
            fileName = "zh.tzf",
            displayName = "Chinese (Simplified, Traditional)",
            languages = listOf(
                LanguageEntry("zh-Hans", "Chinese (Simplified)"),
                LanguageEntry("zh-Hant", "Chinese (Traditional)")
            ),
            sizeMb = 37.2
        ),
        ModelPack(
            fileName = "ja.tzf",
            displayName = "Japanese (Standard, Hiragana, Katakana)",
            languages = listOf(
                LanguageEntry("ja", "Japanese"),
                LanguageEntry("ja-Hira", "Japanese (Hiragana)"),
                LanguageEntry("ja-Kana", "Japanese (Katakana)")
            ),
            sizeMb = 37.0
        ),
        ModelPack(
            fileName = "ko.tzf",
            displayName = "Korean",
            languages = listOf(LanguageEntry("ko", "Korean")),
            sizeMb = 36.0
        ),
        ModelPack(
            fileName = "ar.tzf",
            displayName = "Arabic (Standard + 11 dialects)",
            languages = listOf(
                LanguageEntry("ar", "Arabic"),
                LanguageEntry("ar-EG", "Arabic (Egypt)"),
                LanguageEntry("ar-Levantine", "Arabic (Levantine)"),
                LanguageEntry("ar-Gulf", "Arabic (Gulf)"),
                LanguageEntry("ar-IQ", "Arabic (Iraq)"),
                LanguageEntry("ar-MA", "Arabic (Morocco)"),
                LanguageEntry("ar-DZ", "Arabic (Algeria)"),
                LanguageEntry("ar-TN", "Arabic (Tunisia)"),
                LanguageEntry("ar-LY", "Arabic (Libya)"),
                LanguageEntry("ar-SD", "Arabic (Sudan)"),
                LanguageEntry("ar-YE", "Arabic (Yemen)"),
                LanguageEntry("ar-MR", "Arabic (Mauritania)")
            ),
            sizeMb = 31.3
        ),
        ModelPack(
            fileName = "id-ms.tzf",
            displayName = "Indonesian, Malay",
            languages = listOf(
                LanguageEntry("id", "Indonesian"),
                LanguageEntry("ms", "Malay")
            ),
            sizeMb = 31.3
        ),
        ModelPack(
            fileName = "tr-az.tzf",
            displayName = "Turkish, Azerbaijani",
            languages = listOf(
                LanguageEntry("tr", "Turkish"),
                LanguageEntry("az", "Azerbaijani")
            ),
            sizeMb = 31.3
        ),
        ModelPack(
            fileName = "pl-cs-sk.tzf",
            displayName = "Polish, Czech, Slovak",
            languages = listOf(
                LanguageEntry("pl", "Polish"),
                LanguageEntry("cs", "Czech"),
                LanguageEntry("sk", "Slovak")
            ),
            sizeMb = 31.8
        ),
        ModelPack(
            fileName = "nl-sv-no-da-is-af.tzf",
            displayName = "Dutch, Swedish, Norwegian, Danish, Icelandic, Afrikaans",
            languages = listOf(
                LanguageEntry("nl", "Dutch"),
                LanguageEntry("sv", "Swedish"),
                LanguageEntry("no-Bokmål", "Norwegian (Bokmål)"),
                LanguageEntry("no-Nynorsk", "Norwegian (Nynorsk)"),
                LanguageEntry("da", "Danish"),
                LanguageEntry("is", "Icelandic"),
                LanguageEntry("af", "Afrikaans")
            ),
            sizeMb = 36.5
        ),
        ModelPack(
            fileName = "bg-sr-hr-bs-sl-mk.tzf",
            displayName = "Bulgarian, Serbian, Croatian, Bosnian, Slovenian, Macedonian",
            languages = listOf(
                LanguageEntry("bg", "Bulgarian"),
                LanguageEntry("sr", "Serbian (Cyrillic)"),
                LanguageEntry("sr_latn", "Serbian (Latin)"),
                LanguageEntry("hr", "Croatian"),
                LanguageEntry("bs", "Bosnian"),
                LanguageEntry("sl", "Slovenian"),
                LanguageEntry("mk", "Macedonian")
            ),
            sizeMb = 35.8
        ),
        ModelPack(
            fileName = "vi.tzf",
            displayName = "Vietnamese",
            languages = listOf(LanguageEntry("vi", "Vietnamese")),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "th-lo.tzf",
            displayName = "Thai, Lao",
            languages = listOf(
                LanguageEntry("th", "Thai"),
                LanguageEntry("lo", "Lao")
            ),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "fa.tzf",
            displayName = "Persian",
            languages = listOf(LanguageEntry("fa", "Persian")),
            sizeMb = 35.8
        ),
        ModelPack(
            fileName = "bn.tzf",
            displayName = "Bengali (Dedicated)",
            languages = listOf(LanguageEntry("bn", "Bengali")),
            sizeMb = 34.2
        ),
        ModelPack(
            fileName = "uz.tzf",
            displayName = "Uzbek (Latin, Mixed, Cyrillic)",
            languages = listOf(
                LanguageEntry("uz-Latn", "Uzbek (Latin)"),
                LanguageEntry("uz-Latin-Russian", "Uzbek (Mixed)"),
                LanguageEntry("uz-Cyrl", "Uzbek (Cyrillic)")
            ),
            sizeMb = 34.2
        ),
        ModelPack(
            fileName = "he.tzf",
            displayName = "Hebrew",
            languages = listOf(LanguageEntry("he", "Hebrew")),
            sizeMb = 36.1
        ),
        ModelPack(
            fileName = "el.tzf",
            displayName = "Greek",
            languages = listOf(LanguageEntry("el", "Greek")),
            sizeMb = 34.2
        ),
        ModelPack(
            fileName = "hu-fi-et.tzf",
            displayName = "Hungarian, Finnish, Estonian",
            languages = listOf(
                LanguageEntry("hu", "Hungarian"),
                LanguageEntry("fi", "Finnish"),
                LanguageEntry("et", "Estonian")
            ),
            sizeMb = 36.2
        ),
        ModelPack(
            fileName = "ro-sq.tzf",
            displayName = "Romanian, Albanian",
            languages = listOf(
                LanguageEntry("ro", "Romanian"),
                LanguageEntry("sq", "Albanian")
            ),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "kk-ky.tzf",
            displayName = "Kazakh, Kyrgyz",
            languages = listOf(
                LanguageEntry("kk", "Kazakh"),
                LanguageEntry("ky", "Kyrgyz")
            ),
            sizeMb = 36.0
        ),
        ModelPack(
            fileName = "ka-hy.tzf",
            displayName = "Georgian, Armenian",
            languages = listOf(
                LanguageEntry("ka", "Georgian"),
                LanguageEntry("hy", "Armenian")
            ),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "lt-lv.tzf",
            displayName = "Lithuanian, Latvian",
            languages = listOf(
                LanguageEntry("lt", "Lithuanian"),
                LanguageEntry("lv", "Latvian")
            ),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "yue.tzf",
            displayName = "Cantonese",
            languages = listOf(LanguageEntry("yue", "Cantonese")),
            sizeMb = 37.9
        ),
        ModelPack(
            fileName = "en-km.tzf",
            displayName = "Khmer",
            languages = listOf(LanguageEntry("km", "Khmer")),
            sizeMb = 30.1
        ),
        ModelPack(
            fileName = "my.tzf",
            displayName = "Burmese",
            languages = listOf(LanguageEntry("my", "Burmese")),
            sizeMb = 34.2
        ),
        ModelPack(
            fileName = "ku.tzf",
            displayName = "Kurdish (Kurmanji, Sorani)",
            languages = listOf(
                LanguageEntry("ku-Kurmanji", "Kurdish (Kurmanji)"),
                LanguageEntry("ku-Sorani", "Kurdish (Sorani)")
            ),
            sizeMb = 35.1
        ),
        ModelPack(
            fileName = "tt-ba.tzf",
            displayName = "Tatar, Bashkir",
            languages = listOf(
                LanguageEntry("tt", "Tatar"),
                LanguageEntry("ba", "Bashkir")
            ),
            sizeMb = 36.0
        ),
        ModelPack(
            fileName = "mn.tzf",
            displayName = "Mongolian",
            languages = listOf(LanguageEntry("mn", "Mongolian")),
            sizeMb = 35.0
        ),
        ModelPack(
            fileName = "tg.tzf",
            displayName = "Tajik",
            languages = listOf(LanguageEntry("tg", "Tajik")),
            sizeMb = 35.0
        ),
        ModelPack(
            fileName = "tk.tzf",
            displayName = "Turkmen",
            languages = listOf(LanguageEntry("tk", "Turkmen")),
            sizeMb = 35.0
        ),
        ModelPack(
            fileName = "am.tzf",
            displayName = "Amharic",
            languages = listOf(LanguageEntry("am", "Amharic")),
            sizeMb = 35.0
        ),
        ModelPack(
            fileName = "be.tzf",
            displayName = "Belarusian",
            languages = listOf(LanguageEntry("be", "Belarusian")),
            sizeMb = 35.1
        )
    )

    fun findPack(fileName: String): ModelPack? = packs.firstOrNull { it.fileName == fileName }

    fun findLanguageLabel(packFile: String, langCode: String): String {
        val pack = findPack(packFile)
        return pack?.languages?.firstOrNull { it.code.equals(langCode, ignoreCase = true) }?.label
            ?: langCode
    }
}
