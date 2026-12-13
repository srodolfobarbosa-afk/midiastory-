package com.rdf112.sweep.domain.assistant

import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Domain-owned category identifiers; the app layer maps these to its persistence model. */
enum class MemoryCommandCategory {
    PIX_RECEIPT,
    BILL_BOLETO,
    PASSWORD_WIFI,
    DOC_HEALTH,
}

/** Safe command descriptions. None of these commands directly deletes or uninstalls anything. */
sealed interface LocalCommand {
    data class FindMemory(val query: String, val category: MemoryCommandCategory? = null) : LocalCommand
    data class ProtectMemoryResults(val query: String, val category: MemoryCommandCategory? = null) : LocalCommand
    /** Starts the safe storage review/cleanup mission; it never deletes without explicit confirmation. */
    data object StartSmartCleanup : LocalCommand
    /** Stages screenshots for user review; it must not delete them. */
    data object ReviewScreenshots : LocalCommand
    /** Opens the compression flow while preserving the original video. */
    data object CompressHeavyVideos : LocalCommand
    data object OpenPhoneDoctor : LocalCommand
    data object OpenPrivacySettings : LocalCommand
    data object OpenBatterySettings : LocalCommand
    /** Opens Android app settings; it never uninstalls the app. */
    data object OpenAppSettings : LocalCommand
    data class Unknown(val input: String) : LocalCommand
}

/** Deterministic, offline phrase matcher for Portuguese, English, Spanish, French, German, Italian,
 * Indonesian, Hindi, Arabic, Chinese, Japanese, Korean, Bengali and Russian.
 */
object LocalCommandParser {
    private val combiningMarks = Regex("\\p{Mn}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private val normalizedTermCache = ConcurrentHashMap<String, String>()

    fun parse(input: String): LocalCommand {
        val normalized = normalize(input)
        if (normalized.isBlank()) return LocalCommand.Unknown(input)

        val category = detectCategory(normalized)
        if (containsAny(normalized, PROTECT_INTENTS)) {
            return LocalCommand.ProtectMemoryResults(
                query = if (category == null) extractGenericQuery(normalized) else "",
                category = category,
            )
        }
        if (containsAny(normalized, COMPRESS_INTENTS) ||
            (containsAny(normalized, VIDEO_TERMS) && containsAny(normalized, SHRINK_TERMS))
        ) return LocalCommand.CompressHeavyVideos

        if (containsAny(normalized, SCREENSHOT_TERMS) &&
            (containsAny(normalized, CLEAN_INTENTS) || containsAny(normalized, REVIEW_INTENTS) ||
                containsAny(normalized, FIND_INTENTS))
        ) return LocalCommand.ReviewScreenshots

        if (containsAny(normalized, SMART_CLEANUP_PHRASES) ||
            (containsAny(normalized, CLEAN_INTENTS) && containsAny(normalized, PHONE_STORAGE_TERMS))
        ) return LocalCommand.StartSmartCleanup

        if (containsAny(normalized, PRIVACY_SETTINGS_INTENTS)) return LocalCommand.OpenPrivacySettings
        if (containsAny(normalized, UNINSTALL_INTENTS) || containsAny(normalized, APP_SETTINGS_INTENTS)) {
            return LocalCommand.OpenAppSettings
        }
        if (containsAny(normalized, BATTERY_SETTINGS_INTENTS)) return LocalCommand.OpenBatterySettings
        if (containsAny(normalized, PHONE_DOCTOR_INTENTS)) return LocalCommand.OpenPhoneDoctor

        if (category != null || containsAny(normalized, FIND_INTENTS)) {
            return LocalCommand.FindMemory(
                query = if (category == null) extractGenericQuery(normalized) else "",
                category = category,
            )
        }
        return LocalCommand.Unknown(input)
    }

    /** Accent-insensitive and punctuation-tolerant normalization. */
    fun normalize(input: String): String = Normalizer.normalize(input, Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .lowercase(Locale.ROOT)
        .replace(separators, " ")
        .trim()

    private fun detectCategory(text: String): MemoryCommandCategory? = when {
        containsAny(text, BILL_TERMS) -> MemoryCommandCategory.BILL_BOLETO
        containsAny(text, PIX_TERMS) -> MemoryCommandCategory.PIX_RECEIPT
        containsAny(text, WIFI_PASSWORD_TERMS) -> MemoryCommandCategory.PASSWORD_WIFI
        containsAny(text, HEALTH_DOCUMENT_TERMS) -> MemoryCommandCategory.DOC_HEALTH
        else -> null
    }

    private fun extractGenericQuery(normalized: String): String = normalized.split(' ')
        .asSequence()
        .filter(String::isNotBlank)
        .filterNot { it in COMMAND_WORDS }
        .joinToString(" ")
        .take(MAX_QUERY_CHARS)

    private fun containsAny(text: String, terms: List<String>): Boolean = terms.any { term ->
        val normalizedTerm = normalizedTermCache.computeIfAbsent(term) { normalize(it) }
        if (normalizedTerm.isBlank()) return@any false
        if (normalizedTerm.any(::isJoinedScript)) text.contains(normalizedTerm)
        else containsWholeTerm(text, normalizedTerm)
    }

    private fun containsWholeTerm(text: String, term: String): Boolean {
        var start = text.indexOf(term)
        while (start >= 0) {
            val end = start + term.length
            if ((start == 0 || !text[start - 1].isLetterOrDigit()) &&
                (end == text.length || !text[end].isLetterOrDigit())
            ) return true
            start = text.indexOf(term, start + 1)
        }
        return false
    }

    private fun isJoinedScript(char: Char): Boolean = when (char.code) {
        in 0x0600..0x06FF, in 0x0900..0x097F, in 0x0980..0x09FF,
        in 0x3040..0x30FF, in 0x3400..0x9FFF, in 0xAC00..0xD7AF -> true
        else -> false
    }

    private const val MAX_QUERY_CHARS = 120

    private val PIX_TERMS = listOf(
        "pix", "comprovante", "comprovante de transferencia", "recibo pix", "comprobante", "comprobante de transferencia",
        "recibo", "justificante de pago", "recibo de transferencia", "payment receipt", "transfer receipt", "proof of payment",
        "receipt", "bank transfer receipt", "virement", "justificatif de paiement", "zahlungsbeleg", "uberweisungsbeleg",
        "bonifico", "ricevuta di pagamento", "bukti transfer", "bukti pembayaran", "bukti transaksi",
        "भुगतान रसीद", "लेनदेन रसीद", "भुगतान प्रमाण", "إيصال دفع", "إثبات التحويل", "إيصال تحويل",
        "付款凭证", "转账凭证", "转账回执", "振込明細", "送金明細", "입금 내역", "송금 영수증",
        "লেনদেনের রসিদ", "পেমেন্ট রসিদ", "টাকা পাঠানোর রসিদ", "квитанция", "перевод", "платеж",
    )

    private val BILL_TERMS = listOf(
        "boleto", "fatura", "conta a pagar", "conta de luz", "factura", "factura de pago", "cuenta", "invoice", "bill",
        "utility bill", "facture", "facture a payer", "rechnung", "rechnungsbeleg", "fattura", "bolletta", "tagihan",
        "tagihan listrik", "tagihan pembayaran", "बिल", "बिजली बिल", "चालान", "فاتورة", "فاتورة دفع", "فاتورة الكهرباء",
        "账单", "缴费单", "請求書", "領収書", "청구서", "고지서", "빌", "বিদ্যুৎ বিল", "বিল", "চালান",
        "счет", "квитанция за оплату", "счет за электричество",
    )

    private val WIFI_PASSWORD_TERMS = listOf(
        "wifi", "wi fi", "wireless password", "senha wifi", "senha do wifi", "senha da rede", "password", "passcode",
        "mot de passe", "mot de passe wifi", "passwort", "wlan passwort", "contraseña", "clave wifi", "parola",
        "password wifi", "kata sandi", "sandi wifi", "пароль", "пароль wifi", "密码", "无线密码", "wifi密码",
        "ワイファイ パスワード", "wifiパスワード", "와이파이 비밀번호", "비밀번호", "ওয়াইফাই পাসওয়ার্ড",
        "ওয়াইফাই পাসওয়ার্ড", "كلمة المرور", "كلمة مرور wifi", "पासवर्ड", "वाईफाई पासवर्ड",
    )

    private val HEALTH_DOCUMENT_TERMS = listOf(
        "cpf", "rg", "receita medica", "prescription", "prescription receipt", "medical", "health document", "medical record",
        "exame", "consulta", "receta medica", "receta", "orden medica", "ordonnance", "dossier medical", "arztliches dokument",
        "rezept", "ricetta", "cartella clinica", "ktp", "paspor", "dokumen kesehatan", "medische akte", "рецепт",
        "медицинский документ", "больничный документ", "病历", "处方", "診療明細", "処方箋", "진료 기록", "처방전",
        "স্বাস্থ্য নথি", "প্রেসক্রিপশন", "চিকিৎসার কাগজ", "وصفة طبية", "سجل طبي", "चिकित्सा पर्चा", "नुस्खा", "स्वास्थ्य दस्तावेज",
    )

    private val FIND_INTENTS = listOf(
        "achar", "encontrar", "buscar", "busca", "pesquisar", "localizar", "procurar", "encontre", "pesquise", "mostre",
        "find", "search", "look for", "locate", "show me", "get me", "hallar", "encuentra", "busca", "chercher", "trouver",
        "rechercher", "finde", "suchen", "anzeigen", "finden", "suche", "cerca", "trova", "cercare", "mostra", "cari",
        "temukan", "mencari", "lihat", "ढूंढो", "खोजो", "खोजें", "तलाश", "ابحث", "اعثر", "بحث", "查找", "搜索", "找到",
        "検索", "探す", "見つけて", "찾아", "검색", "찾기", "খুঁজুন", "খোঁজ", "найти", "найди", "поиск", "ищи",
    )

    private val PROTECT_INTENTS = listOf(
        "blindar", "proteger", "proteja", "proteger documento", "bloquear documento", "guardar com seguranca", "protect",
        "shield", "secure", "lock document", "protect document", "sichern", "schutzen", "sperren", "proteggi", "proteggere",
        "bloccare", "lindungi", "amankan", "kunci", "suni", "surakshit", "सुरक्षित करो", "बचाओ", "تحصين", "حماية",
        "保護", "守る", "보호", "잠금", "সুরক্ষিত", "রক্ষা করুন", "защитить", "защити", "сохранить",
    )

    private val SCREENSHOT_TERMS = listOf(
        "screenshot", "screenshots", "screen shot", "print", "prints", "captura de tela", "capturas de tela", "captura pantalla",
        "capturas de pantalla", "capture d ecran", "capture ecran", "bildschirmfoto", "bildschirmfotos", "schermata",
        "tangkapan layar", "tangkapan skrin", "स्क्रीनशॉट", "स्क्रीन शॉट", "لقطة شاشة", "لقطات شاشة", "截图", "截屏",
        "スクリーンショット", "화면 캡처", "스크린샷", "স্ক্রিনশট", "снимок экрана", "скриншот",
    )

    private val SMART_CLEANUP_PHRASES = listOf(
        "limpeza", "faz uma limpeza", "faz um limpeza", "fazer limpeza", "pode limpar", "limpar agora", "limpa o telefone", "limpa meu telefone", "limpa o celular", "limpa meu celular", "cade a limpeza",
        "liberar espaco", "libere espaco", "limpar celular", "limpar telefone", "limpar armazenamento",
        "clean my phone", "clean phone", "clean up my phone", "free up space", "free space", "start cleanup",
        "limpiar celular", "limpiar telefono", "liberar espacio", "hacer limpieza",
        "nettoyer mon telephone", "liberer de l espace", "speicher freigeben", "handy reinigen",
        "pulisci telefono", "libera spazio", "bersihkan hp", "bersihkan ponsel", "kosongkan ruang",
        "फोन साफ करो", "जगह खाली करो", "تنظيف الهاتف", "تحرير المساحة", "清理手机", "释放空间",
        "スマホを掃除", "空き容量を増やす", "휴대폰 정리", "저장공간 확보", "ফোন পরিষ্কার", "очистить телефон",
    )

    private val PHONE_STORAGE_TERMS = listOf(
        "celular", "telefone", "aparelho", "espaco", "memoria", "armazenamento", "lixo", "cache",
        "phone", "device", "storage", "space", "junk", "memory", "telefono", "movil", "espacio",
        "almacenamiento", "telephone", "espace", "stockage", "handy", "speicher", "spazio",
        "hp", "ponsel", "ruang", "penyimpanan", "फोन", "स्टोरेज", "هاتف", "مساحة", "手机", "空间",
        "スマホ", "容量", "휴대폰", "저장공간", "ফোন", "телефон", "память",
    )

    private val CLEAN_INTENTS = listOf(
        "limpar", "limpa", "limpe", "faxina", "esvaziar", "apagar", "remover", "clean", "clear", "delete", "remove", "clean up", "limpiar", "borrar",
        "eliminar", "nettoyer", "supprimer", "bereinigen", "loschen", "entfernen", "pulisci", "elimina", "rimuovi",
        "bersihkan", "hapus", "निकालो", "साफ करो", "احذف", "نظف", "清理", "削除", "消す", "정리", "삭제", "পরিষ্কার",
        "মুছুন", "очистить", "удалить",
    )

    private val REVIEW_INTENTS = listOf(
        "revisar", "revisao", "review", "check", "examiner", "prufen", "pruefen", "rivedere", "tinjau", "periksa",
        "समीक्षा", "مراجعة", "检查", "確認", "검토", "পর্যালোচনা", "проверить",
    )

    private val COMPRESS_INTENTS = listOf(
        "encolher sem apagar", "comprimir video", "comprimir videos", "reduzir video", "reduzir tamanho do video",
        "compress video", "compress videos", "shrink video", "make video smaller", "compress movie", "reducir video",
        "compresser video", "reduire video", "video komprimieren", "video verkleinern", "comprimi video", "riduci video",
        "kompres video", "kecilkan video", "वीडियो छोटा करो", "वीडियो संपीड़ित", "ضغط الفيديو", "缩小视频", "压缩视频",
        "動画を圧縮", "動画を小さく", "동영상 압축", "동영상 줄이기", "ভিডিও ছোট করুন", "ভিডিও কম্প্রেস",
        "сжать видео", "уменьшить видео",
    )

    private val PHONE_DOCTOR_INTENTS = listOf(
        "slow", "sluggish", "lagging", "phone is slow", "slow phone", "device is slow", "diagnose phone", "celular lento",
        "telefone lento", "celular devagar", "meu telefone trava", "desempenho do celular", "movil lento", "telefono lento",
        "mi movil va lento", "lentitud del telefono", "diagnosticar el movil", "telephone lent", "telephone ralenti",
        "mon telephone rame", "diagnostiquer le telephone", "handy langsam", "telefon langsam", "mein handy ist langsam",
        "telefon pruefen", "telefono lento", "cellulare lento", "il telefono e lento", "diagnostica telefono", "ponsel lambat",
        "hp lemot", "periksa ponsel", "ponsel lemot", "फोन धीमा", "मोबाइल धीमा", "फोन धीमा है", "मोबाइल अटक रहा है",
        "फोन की जांच", "الهاتف بطيء", "الجوال بطيء", "تشخيص الهاتف", "بطء الهاتف", "手机很慢", "手机卡顿", "诊断手机",
        "スマホが遅い", "携帯が遅い", "スマホ診断", "휴대폰 느림", "휴대폰이 느려요", "폰이 느려", "휴대폰 진단",
        "ফোন ধীর", "মোবাইল ধীর", "ফোন ধীরগতি", "ফোন পরীক্ষা", "телефон медленный", "телефон тормозит", "проверить телефон",
    )

    private val BATTERY_SETTINGS_INTENTS = listOf(
        "battery", "battery settings", "battery health", "battery usage", "battery status", "bateria", "saude da bateria",
        "estado da bateria", "bateria fraca", "bateria baja", "salud de la bateria", "ajustes de bateria", "batterie",
        "sante de la batterie", "batterie faible", "batterieeinstellungen", "akkustand", "akku", "batteria",
        "salute della batteria", "impostazioni batteria", "baterai", "kesehatan baterai", "pengaturan baterai", "बैटरी",
        "बैटरी सेटिंग", "बैटरी की स्थिति", "صحة البطارية", "إعدادات البطارية", "البطارية", "电池", "电池设置", "電池設定",
        "バッテリー", "バッテリー設定", "배터리", "배터리 설정", "ব্যাটারি", "ব্যাটারি সেটিংস", "ব্যাটারির অবস্থা",
        "батарея", "настройки батареи", "состояние батареи",
    )

    private val PRIVACY_SETTINGS_INTENTS = listOf(
        "privacy", "privacy settings", "permissions", "permission settings", "app permissions", "privacidade", "permissoes",
        "permissao", "configuracoes de privacidade", "permissoes do aplicativo", "privacidad", "permisos", "ajustes de privacidad",
        "confidentialite", "autorisations", "parametres de confidentialite", "datenschutz", "berechtigungen",
        "datenschutzeinstellungen", "permessi", "impostazioni privacy", "privasi", "izin aplikasi", "pengaturan privasi",
        "गोपनीयता", "अनुमतियां", "ऐप अनुमतियां", "गोपनीयता सेटिंग", "الخصوصية", "الأذونات", "أذونات التطبيق",
        "إعدادات الخصوصية", "隐私", "权限", "应用权限", "隐私设置", "プライバシー", "権限", "アプリの権限",
        "プライバシー設定", "개인정보 보호", "권한", "앱 권한", "গোপনীয়তা", "অনুমতি", "অ্যাপের অনুমতি",
        "গোপনীয়তা সেটিংস", "конфиденциальность", "разрешения", "разрешения приложений", "настройки конфиденциальности",
    )

    private val UNINSTALL_INTENTS = listOf(
        "uninstall", "uninstall app", "remove app", "desinstalar", "desinstalar aplicativo", "remover aplicativo",
        "desinstalar aplicacion", "desinstalar app", "desinstaller", "desinstaller application", "deinstallieren",
        "app deinstallieren", "disinstallare", "disinstalla app", "uninstal aplikasi", "hapus aplikasi", "ऐप अनइंस्टॉल",
        "ऐप हटाओ", "إلغاء تثبيت", "حذف التطبيق", "卸载应用", "卸载", "アプリをアンインストール", "アプリ削除",
        "앱 제거", "앱 삭제", "অ্যাপ আনইনস্টল", "অ্যাপ সরান", "удалить приложение", "деинсталлировать",
    )

    private val APP_SETTINGS_INTENTS = listOf(
        "app settings", "application settings", "open settings", "settings", "configuration", "configurations", "configuracao",
        "configuracoes", "ajustes", "definicoes", "ajustes de aplicacion", "parametres", "reglages", "einstellungen",
        "systemeinstellungen", "impostazioni", "impostazioni app", "pengaturan", "setelan", "configuracao do aplicativo",
        "सेटिंग", "सेटिंग्स", "ऐप सेटिंग", "الإعدادات", "إعدادات التطبيق", "设置", "应用设置", "設定", "アプリ設定",
        "설정", "앱 설정", "সেটিংস", "অ্যাপ সেটিংস", "настройки", "настройки приложения",
    )

    private val VIDEO_TERMS = listOf(
        "video", "videos", "movie", "movies", "vidéo", "film", "filme", "vídeo", "वीडियो", "فيديو", "视频", "動画",
        "동영상", "ভিডিও", "видео",
    )

    private val SHRINK_TERMS = listOf(
        "encolher", "reduzir", "diminuir", "shrink", "smaller", "reduce", "compress", "comprimir", "reducir", "compresser",
        "verkleinern", "riduci", "kecilkan", "छोटा", "ضغط", "缩小", "压缩", "小さく", "圧縮", "줄이기", "압축", "ছোট",
        "কম্প্রেস", "сжать", "уменьшить",
    )

    private val COMMAND_WORDS: Set<String> by lazy {
        COMMAND_STOP_WORDS + sequenceOf(
            FIND_INTENTS, PROTECT_INTENTS, CLEAN_INTENTS, REVIEW_INTENTS, COMPRESS_INTENTS, SHRINK_TERMS,
            PHONE_DOCTOR_INTENTS, BATTERY_SETTINGS_INTENTS, PRIVACY_SETTINGS_INTENTS, UNINSTALL_INTENTS, APP_SETTINGS_INTENTS,
            PIX_TERMS, BILL_TERMS, WIFI_PASSWORD_TERMS, HEALTH_DOCUMENT_TERMS, SCREENSHOT_TERMS, VIDEO_TERMS,
        ).flatten().flatMap { normalize(it).split(' ').asSequence() }.toSet()
    }

    private val COMMAND_STOP_WORDS = setOf(
        "a", "o", "os", "as", "um", "uma", "de", "do", "da", "dos", "das", "para", "por", "com", "sem", "the", "an",
        "of", "to", "for", "my", "me", "please", "el", "la", "los", "las", "un", "una", "del", "al", "favor", "le",
        "les", "des", "du", "der", "die", "das", "ein", "eine", "den", "dem", "mein", "meine", "per", "il", "lo", "gli",
        "i", "in", "ke", "yang", "di", "dari", "saya", "मेरा", "मेरी", "को", "का", "की", "के", "من", "في", "عن",
        "我的", "的", "を", "の", "내", "에서", "আমার", "এর", "में", "из", "мои", "мой",
    )
}
