package com.rdf112.sweep.presentation.ui

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import android.os.Environment
import android.os.StatFs
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rdf112.sweep.R
import com.rdf112.sweep.presentation.ui.theme.MidiastoreColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.sin
private const val PREFS_NAME = "midiastore_prefs"
private const val KEY_MARIA_MUTED = "maria_voice_muted_v280"

/**
 * Tradução 100% completa nas 14 línguas oficiais do Midiastore + Adaptação Regional de Mensageiros
 * (WhatsApp no Brasil/LatAm/Índia/Europa; Chats & Downloads nos EUA/Reino Unido; WeChat na China; LINE no Japão; KakaoTalk na Coreia; Telegram na Rússia).
 */
object MariaI18n {
    fun lang(): String = (AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault()).language.lowercase(Locale.ROOT)
    fun isPt(): Boolean = lang().startsWith("pt")

    fun playbackActionLabel(isSpeaking: Boolean): String = when (lang()) {
        "pt" -> if (isSpeaking) "Parar fala da Maria" else "Ouvir a Maria"
        "es" -> if (isSpeaking) "Detener la voz de María" else "Escuchar a María"
        "fr" -> if (isSpeaking) "Arrêter la voix de Maria" else "Écouter Maria"
        "de" -> if (isSpeaking) "Maria stoppen" else "Maria anhören"
        "it" -> if (isSpeaking) "Interrompi la voce di Maria" else "Ascolta Maria"
        "ru" -> if (isSpeaking) "Остановить речь Марии" else "Слушать Марию"
        "zh" -> if (isSpeaking) "停止玛丽亚语音" else "收听玛丽亚"
        "ja" -> if (isSpeaking) "マリアの音声を停止" else "マリアの音声を聞く"
        "ko" -> if (isSpeaking) "마리아 음성 중지" else "마리아 음성 듣기"
        "ar" -> if (isSpeaking) "إيقاف صوت ماريا" else "استمع إلى ماريا"
        "hi" -> if (isSpeaking) "मारिया की आवाज़ रोकें" else "मारिया को सुनें"
        "bn" -> if (isSpeaking) "মারিয়ার কণ্ঠ থামান" else "মারিয়ার কথা শুনুন"
        "in", "id" -> if (isSpeaking) "Hentikan suara Maria" else "Dengarkan Maria"
        else -> if (isSpeaking) "Stop Maria's voice" else "Listen to Maria"
    }

    fun muteActionLabel(isMuted: Boolean): String = when (lang()) {
        "pt" -> if (isMuted) "Ativar som da Maria" else "Silenciar Maria"
        "es" -> if (isMuted) "Activar sonido de María" else "Silenciar a María"
        "fr" -> if (isMuted) "Activer le son de Maria" else "Couper le son de Maria"
        "de" -> if (isMuted) "Maria wieder einschalten" else "Maria stummschalten"
        "it" -> if (isMuted) "Attiva l'audio di Maria" else "Disattiva l'audio di Maria"
        "ru" -> if (isMuted) "Включить звук Марии" else "Отключить звук Марии"
        "zh" -> if (isMuted) "开启玛丽亚声音" else "静音玛丽亚"
        "ja" -> if (isMuted) "マリアの音声をオン" else "マリアをミュート"
        "ko" -> if (isMuted) "마리아 소리 켜기" else "마리아 음소거"
        "ar" -> if (isMuted) "تشغيل صوت ماريا" else "كتم صوت ماريا"
        "hi" -> if (isMuted) "मारिया की आवाज़ चालू करें" else "मारिया को म्यूट करें"
        "bn" -> if (isMuted) "মারিয়ার শব্দ চালু করুন" else "মারিয়াকে নীরব করুন"
        "in", "id" -> if (isMuted) "Aktifkan suara Maria" else "Bisukan Maria"
        else -> if (isMuted) "Unmute Maria" else "Mute Maria"
    }

    fun localizedSpeechLine(tabKey: String): String = when (tabKey.lowercase(Locale.ROOT)) {
        "clean" -> homeDefaultGreeting(null)
        "files" -> filesDefaultGreeting()
        "pro" -> proDefaultGreeting()
        else -> assistantBadge()
    }

    fun assistantBadge(): String = when (lang()) {
        "pt" -> "MARIA • ASSISTENTE IA"
        "es" -> "MARIA • ASISTENTE IA"
        "fr" -> "MARIA • ASSISTANTE IA"
        "de" -> "MARIA • KI-ASSISTENTIN"
        "it" -> "MARIA • ASSISTENTE IA"
        "ru" -> "МАРИЯ • ИИ-АССИСТЕНТ"
        "zh" -> "MARIA • 智能助手"
        "ja" -> "MARIA • AIアシスタント"
        "ko" -> "MARIA • AI 어시스턴트"
        "ar" -> "ماريا • مساعدة الذكاء الاصطناعي"
        "hi" -> "मारिया • एआई सहायक"
        "bn" -> "মারিয়া • এআই সহকারী"
        "in", "id" -> "MARIA • ASISTEN AI"
        else -> "MARIA • AI ASSISTANT"
    }

    fun aiShortBadge(): String = when (lang()) {
        "pt", "es", "fr", "it", "in", "id" -> "IA"
        "de" -> "KI"
        "ru" -> "ИИ"
        else -> "AI"
    }

    /** Nome regional inteligente para países que usam ou não usam WhatsApp! */
    fun socialChatTileTitle(): String = when (lang()) {
        "pt" -> "WhatsApp & Chats"
        "es" -> "WhatsApp y Chats"
        "hi" -> "WhatsApp और चैट"
        "bn" -> "WhatsApp ও চ্যাট"
        "in", "id" -> "WhatsApp & Chat"
        "ar" -> "واتساب والدردشات"
        "de" -> "WhatsApp & Chats"
        "it" -> "WhatsApp e Chat"
        "fr" -> "Chats & Réseaux"
        "ru" -> "Telegram и Чаты"
        "zh" -> "微信与聊天缓存"
        "ja" -> "LINE・SNSメディア"
        "ko" -> "카카오톡 및 채팅 미디어"
        else -> "Chats & Downloads"
    }

    fun socialChatTileSub(): String = when (lang()) {
        "pt" -> "Mídias e downloads"
        "es" -> "Videos y descargas"
        "fr" -> "Médias & fichiers"
        "de" -> "Medien & Downloads"
        "it" -> "Media e download"
        "ru" -> "Медиа и загрузки"
        "zh" -> "视频、图片与下载"
        "ja" -> "動画・ダウンロード"
        "ko" -> "동영상 및 다운로드"
        "ar" -> "الوسائط والتنزيلات"
        "hi" -> "मीडिया और डाउनलोड"
        "bn" -> "মিডিয়া ও ডাউনলোড"
        "in", "id" -> "Media & unduhan"
        else -> "Media & downloads"
    }

    fun tapToBringMariaBack(): String = when (lang()) {
        "pt" -> "Toque aqui ou aperte Voltar para abrir a Maria ▼"
        "es" -> "Toca aquí o pulsa Atrás para abrir a Maria ▼"
        "fr" -> "Touchez ici ou Retour pour ouvrir Maria ▼"
        "de" -> "Tippen oder Zurück, um Maria zu öffnen ▼"
        "zh" -> "点击此处或按返回键唤出 Maria ▼"
        "ja" -> "タップまたは戻るでMariaを表示 ▼"
        "ko" -> "탭하거나 뒤로 버튼으로 Maria 열기 ▼"
        "ru" -> "Нажмите здесь или Назад, чтобы открыть Марию ▼"
        "ar" -> "اضغط هنا أو رجوع لفتح ماريا ▼"
        "hi" -> "मारिया को खोलने के लिए यहाँ टैप करें ▼"
        "bn" -> "মারিয়া খুলতে এখানে ট্যাপ করুন ▼"
        "in", "id" -> "Ketuk di sini untuk membuka Maria ▼"
        else -> "Tap here or press Back to open Maria ▼"
    }

    fun collapseLabel(): String = when (lang()) {
        "pt" -> "▲ Recolher"
        "es" -> "▲ Ocultar"
        "fr" -> "▲ Réduire"
        "de" -> "▲ Einklappen"
        "zh" -> "▲ 收起"
        "ja" -> "▲ 閉じる"
        "ko" -> "▲ 접기"
        "ru" -> "▲ Свернуть"
        "ar" -> "▲ طي"
        "hi" -> "▲ छोटा करें"
        "bn" -> "▲ লুকান"
        "in", "id" -> "▲ Tutup"
        else -> "▲ Minimize"
    }

    fun homeDefaultGreeting(recoverableLabel: String?): String = when (lang()) {
        "it" -> if (!recoverableLabel.isNullOrBlank()) {
            "Ciao! Sono Maria. Ho trovato $recoverableLabel da liberare in sicurezza."
        } else {
            "Ciao! Sono Maria. Ho analizzato il tuo telefono per liberare spazio in sicurezza."
        }
        "it" -> if (!recoverableLabel.isNullOrBlank()) {
            "Ciao! Sono Maria. Ho trovato $recoverableLabel da liberare in sicurezza."
        } else {
            "Ciao! Sono Maria. Ho analizzato il tuo telefono per liberare spazio in sicurezza."
        }
        "pt" -> if (!recoverableLabel.isNullOrBlank()) {
            "Olá! Eu sou a Maria! Encontrei $recoverableLabel prontos para liberar com segurança."
        } else {
            "Olá! Eu sou a Maria! Já analisei seu celular para liberar espaço com segurança."
        }
        "es" -> if (!recoverableLabel.isNullOrBlank()) {
            "¡Hola! Soy Maria. Encontré $recoverableLabel listos para liberar con seguridad."
        } else {
            "¡Hola! Soy Maria. Analicé tu teléfono para liberar espacio con seguridad."
        }
        "fr" -> if (!recoverableLabel.isNullOrBlank()) {
            "Bonjour ! Je suis Maria. J'ai trouvé $recoverableLabel prêts à être libérés."
        } else {
            "Bonjour ! Je suis Maria. J'ai analysé votre téléphone en toute sécurité."
        }
        "de" -> if (!recoverableLabel.isNullOrBlank()) {
            "Hallo! Ich bin Maria. $recoverableLabel können sicher freigegeben werden."
        } else {
            "Hallo! Ich bin Maria. Ihr Speicher wurde sicher analysiert."
        }
        "zh" -> if (!recoverableLabel.isNullOrBlank()) {
            "您好！我是 Maria。已发现 $recoverableLabel 可安全释放的空间。"
        } else {
            "您好！我是 Maria。已为您安全分析手机存储空间。"
        }
        "ja" -> if (!recoverableLabel.isNullOrBlank()) {
            "こんにちは！Mariaです。安全に解放できる $recoverableLabel が見つかりました。"
        } else {
            "こんにちは！Mariaです。ストレージを安全に分析しました。"
        }
        "ko" -> if (!recoverableLabel.isNullOrBlank()) {
            "안녕하세요! Maria입니다. 안전하게 확보 가능한 $recoverableLabel 를 찾았습니다."
        } else {
            "안녕하세요! Maria입니다. 저장 공간을 안전하게 분석했습니다."
        }
        "ru" -> if (!recoverableLabel.isNullOrBlank()) {
            "Привет! Я Мария. Найдено $recoverableLabel для безопасной очистки."
        } else {
            "Привет! Я Мария. Память устройства проверена."
        }
        "ar" -> if (!recoverableLabel.isNullOrBlank()) {
            "مرحباً! أنا ماريا. وجدت $recoverableLabel جاهزة للتحرير بأمان."
        } else {
            "مرحباً! أنا ماريا. قمت بتحليل ذاكرة هاتفك بأمان."
        }
        "hi" -> if (!recoverableLabel.isNullOrBlank()) {
            "नमस्ते! मैं मारिया हूँ। सुरक्षित रूप से खाली करने के लिए $recoverableLabel मिले हैं।"
        } else {
            "नमस्ते! मैं मारिया हूँ। मैंने आपके फ़ोन की स्टोरेज का विश्लेषण किया है।"
        }
        "bn" -> if (!recoverableLabel.isNullOrBlank()) {
            "হ্যালো! আমি মারিয়া। নিরাপদে খালি করার জন্য $recoverableLabel পাওয়া গেছে।"
        } else {
            "হ্যালো! আমি মারিয়া। আপনার ফোনের স্টোরেজ বিশ্লেষণ করা হয়েছে।"
        }
        "in", "id" -> if (!recoverableLabel.isNullOrBlank()) {
            "Halo! Saya Maria. Menemukan $recoverableLabel siap dibersihkan dengan aman."
        } else {
            "Halo! Saya Maria. Penyimpanan ponsel Anda telah dianalisis."
        }
        else -> if (!recoverableLabel.isNullOrBlank()) {
            "Hi! I'm Maria. I found $recoverableLabel ready to free safely."
        } else {
            "Hi! I'm Maria. I analyzed your phone storage for safe cleanup."
        }
    }

    fun filesDefaultGreeting(): String = when (lang()) {
        "it" -> "Ciao! Foto, video, audio e download sono ordinati dal più grande al più piccolo."
        "it" -> "Ciao! Foto, video, audio e download sono ordinati dal più grande al più piccolo."
        "pt" -> "Olá! Suas fotos, vídeos, áudios e downloads organizados dos maiores para os menores."
        "es" -> "¡Hola! Tus fotos, videos, audios y descargas ordenados de mayor a menor."
        "fr" -> "Vos photos, vidéos, audios et téléchargements triés par taille."
        "de" -> "Ihre Fotos, Videos, Audios und Downloads nach Größe sortiert."
        "zh" -> "您的照片、视频、音频和下载已按从大到小排序。"
        "ja" -> "写真、動画、音声、ダウンロードをサイズ順に整理しました。"
        "ko" -> "사진, 동영상, 오디오 및 다운로드가 크기순으로 정리되었습니다."
        "ru" -> "Ваши фото, видео, аудио и загрузки отсортированы по размеру."
        "ar" -> "صورك وفيديوهاتك وتنزيلاتك مرتبة من الأكبر إلى الأصغر."
        "hi" -> "आपकी फ़ोटो, वीडियो, ऑडियो और डाउनलोड आकार के अनुसार व्यवस्थित हैं।"
        "bn" -> "আপনার ছবি, ভিডিও, অডিও এবং ডাউনলোড আকার অনুযায়ী সাজানো।"
        "in", "id" -> "Foto, video, audio, dan unduhan Anda diurutkan dari yang terbesar."
        else -> "Hi! Your photos, videos, audio, and downloads sorted from largest to smallest."
    }

    fun proDefaultGreeting(): String = when (lang()) {
        "it" -> "Ciao! Scopri app inutilizzate, foto sfocate e report verificati con il 56% di sconto sul piano annuale!"
        "it" -> "Ciao! Scopri app inutilizzate, analisi delle foto sfocate e report verificati con il 56% di sconto sul piano annuale!"
        "pt" -> "Olá! Eu sou a Maria! Destrave Apps sem uso (${unusedDaysLabel()}), Fotos Borradas e Relatórios Auditados com 56% OFF no Anual!"
        "es" -> "¡Hola! Soy Maria. ¡Desbloquea Apps sin uso (${unusedDaysLabel()}), Fotos Borrosas e Informes Auditados con 56% OFF anual!"
        "fr" -> "Bonjour ! Débloquez Apps inutilisées (${unusedDaysLabel()}), Photos floues et Rapports audités (-56% sur l'annuel) !"
        "de" -> "Hallo! Unbenutzte Apps (${unusedDaysLabel()}), Unscharfe Fotos & Prüfberichte mit 56% Rabatt im Jahresabo!"
        "zh" -> "您好！解锁闲置应用（+90天）、模糊照片检测与审计报告（年付立省56%）！"
        "ja" -> "未使用アプリ(+90日)・ブレ写真診断・監査レポートを年間プラン56%OFFで解放！"
        "ko" -> "미사용 앱(+90일), 흐린 사진 진단 및 감사 보고서를 연간 플랜 56% 할인으로 이용하세요!"
        "ru" -> "Откройте поиск неиспользуемых приложений (${unusedDaysLabel()}), размытых фото и отчёты со скидкой 56% на год!"
        "ar" -> "افتح كشف التطبيقات غير المستخدمة (+90 يوماً) والصور الضبابية والتقارير المدققة بخصم 56% سنوياً!"
        "hi" -> "वार्षिक प्लान पर 56% छूट के साथ अप्रयुक्त ऐप्स (${unusedDaysLabel()}), धुंधली फ़ोटो जाँच और ऑडिट रिपोर्ट अनलॉक करें!"
        "bn" -> "বার্ষিক প্ল্যানে ৫৬% ছাড়ে অব্যবহৃত অ্যাপ (+৯০ দিন), ঝাপসা ছবি যাচাই ও অডিট রিপোর্ট আনলক করুন!"
        "in", "id" -> "Buka deteksi aplikasi tak terpakai (${unusedDaysLabel()}), foto buram & laporan audit hemat 56% di paket Tahunan!"
        else -> "Hi! I'm Maria! Unlock Unused Apps (90d+), Blurry Photos & Audited Reports with 56% OFF Annual!"
    }

    fun cameraPhotosTitle(): String = when (lang()) {
        "pt" -> "Fotos da Câmera"
        "es" -> "Fotos de Cámara"
        "fr" -> "Photos Caméra"
        "de" -> "Kamerafotos"
        "zh" -> "相机照片"
        "ja" -> "カメラ写真"
        "ko" -> "카메라 사진"
        "ru" -> "Фото с камеры"
        "ar" -> "صور الكاميرا"
        "hi" -> "कैमरा फ़ोटो"
        "bn" -> "ক্যামেরা ছবি"
        "in", "id" -> "Foto Kamera"
        else -> "Camera Photos"
    }

    fun galleryHighlight(): String = when (lang()) {
        "pt", "es", "it" -> "Galeria"
        "fr" -> "Galerie"
        "de" -> "Galerie"
        "zh" -> "相册"
        "ja" -> "ギャラリー"
        "ko" -> "갤러리"
        "ru" -> "Галерея"
        "ar" -> "المعرض"
        "hi" -> "गैलरी"
        "bn" -> "গ্যালারি"
        "in", "id" -> "Galeri"
        else -> "Gallery"
    }

    fun sortedBySizeSub(): String = when (lang()) {
        "pt" -> "Maiores primeiro"
        "es" -> "Mayores primero"
        "fr" -> "Triées par taille"
        "de" -> "Nach Größe"
        "zh" -> "按大小排序"
        "ja" -> "サイズ順"
        "ko" -> "크기순 정렬"
        "ru" -> "По размеру"
        "ar" -> "حسب الحجم"
        "hi" -> "आकार के अनुसार"
        "bn" -> "আকার অনুযায়ী"
        "in", "id" -> "Urut ukuran"
        else -> "Largest first"
    }

    fun largeVideosTitle(): String = when (lang()) {
        "pt" -> "Vídeos Grandes"
        "es" -> "Videos Grandes"
        "fr" -> "Grandes Vidéos"
        "de" -> "Große Videos"
        "zh" -> "大视频文件"
        "ja" -> "大容量動画"
        "ko" -> "대용량 동영상"
        "ru" -> "Большие видео"
        "ar" -> "فيديوهات كبيرة"
        "hi" -> "बड़े वीडियो"
        "bn" -> "বড় ভিডিও"
        "in", "id" -> "Video Besar"
        else -> "Large Videos"
    }

    fun quickReviewSub(): String = when (lang()) {
        "pt" -> "Revisão rápida"
        "es" -> "Revisión rápida"
        "fr" -> "Révision rapide"
        "de" -> "Schnellprüfung"
        "zh" -> "快速检查"
        "ja" -> "クイック確認"
        "ko" -> "빠른 검토"
        "ru" -> "Быстрый обзор"
        "ar" -> "مراجعة سريعة"
        "hi" -> "त्वरित समीक्षा"
        "bn" -> "দ্রুত রিভিউ"
        "in", "id" -> "Tinjau cepat"
        else -> "Quick review"
    }

    fun oldScreenshotsTitle(): String = when (lang()) {
        "pt" -> "Capturas Antigas"
        "es" -> "Capturas Antiguas"
        "fr" -> "Captures Anciennes"
        "de" -> "Alte Screenshots"
        "zh" -> "旧截图"
        "ja" -> "古いスクショ"
        "ko" -> "오래된 스크린샷"
        "ru" -> "Старые скриншоты"
        "ar" -> "لقطات قديمة"
        "hi" -> "पुराने स्क्रीनशॉट"
        "bn" -> "পুরনো স্ক্রিনশট"
        "in", "id" -> "Tangkapan Lama"
        else -> "Old Screenshots"
    }

    fun moreThan30DaysSub(): String = when (lang()) {
        "pt" -> "Mais de 30 dias"
        "es" -> "Más de 30 días"
        "fr" -> "Plus de 30 jours"
        "de" -> "Älter als 30 Tage"
        "zh" -> "超过30天"
        "ja" -> "30日以上前"
        "ko" -> "30일 이상"
        "ru" -> "Старше 30 дней"
        "ar" -> "أكثر من 30 يوماً"
        "hi" -> "30+ दिन पुराने"
        "bn" -> "৩০+ দিন পুরনো"
        "in", "id" -> "Lebih dari 30 hari"
        else -> "Older than 30 days"
    }

    fun duplicatesTitle(): String = when (lang()) {
        "pt" -> "Cópias idênticas"
        "es" -> "Copias idénticas"
        "fr" -> "Copies identiques"
        "de" -> "Exakte Kopien"
        "it" -> "Copie identiche"
        "zh" -> "完全相同的文件"
        "ja" -> "同一コピー"
        "ko" -> "똑같은 사본"
        "ru" -> "Точные копии"
        "ar" -> "نسخ متطابقة"
        "hi" -> "हूबहू कॉपी फ़ाइलें"
        "bn" -> "হুবহু কপি ফাইল"
        "in", "id" -> "Salinan identik"
        else -> "Exact copies"
    }

    fun unusedAppsTitle(): String = when (lang()) {
        "pt" -> "Apps sem Uso"
        "es" -> "Apps sin Uso"
        "fr" -> "Apps Inutilisées"
        "de" -> "Unbenutzte Apps"
        "zh" -> "闲置应用"
        "ja" -> "未使用アプリ"
        "ko" -> "미사용 앱"
        "ru" -> "Неиспользуемые"
        "ar" -> "تطبيقات غير مستخدمة"
        "hi" -> "अप्रयुक्त ऐप्स"
        "bn" -> "অব্যবহৃত অ্যাপ"
        "in", "id" -> "Aplikasi Tak Terpakai"
        else -> "Unused Apps"
    }

    fun unusedDaysLabel(): String = when (lang()) {
        "pt" -> "90 dias"
        "es" -> "90 días"
        "fr" -> "90 jours"
        "de" -> "90 Tage"
        "it" -> "90 giorni"
        "ru" -> "90 дней"
        "zh" -> "90 天"
        "ja" -> "90日"
        "ko" -> "90일"
        "ar" -> "90 يومًا"
        "hi" -> "90 दिन"
        "bn" -> "90 দিন"
        "in", "id" -> "90 hari"
        else -> "90 days"
    }

    fun blurryPhotosTitle(): String = when (lang()) {
        "pt" -> "Fotos Borradas IA"
        "es" -> "Fotos Borrosas IA"
        "fr" -> "Photos Floues IA"
        "de" -> "Unscharfe Fotos KI"
        "zh" -> "模糊照片 AI"
        "ja" -> "ブレ写真 AI"
        "ko" -> "흐린 사진 AI"
        "ru" -> "Размытые фото ИИ"
        "ar" -> "صور ضبابية"
        "hi" -> "धुंधली तस्वीरें AI"
        "bn" -> "ঝাপসা ছবি AI"
        "in", "id" -> "Foto Buram AI"
        else -> "Blurry Photos AI"
    }

    fun similarPhotosTitle(): String = when (lang()) {
        "pt" -> "Fotos quase iguais"
        "es" -> "Fotos casi iguales"
        "fr" -> "Photos presque identiques"
        "de" -> "Fast gleiche Fotos"
        "it" -> "Foto quasi uguali"
        "zh" -> "相似连拍照片"
        "ja" -> "よく似た写真"
        "ko" -> "거의 같은 사진"
        "ru" -> "Похожие фото"
        "ar" -> "صور شبه متطابقة"
        "hi" -> "लगभग एक जैसी फ़ोटो"
        "bn" -> "প্রায় একই ছবি"
        "in", "id" -> "Foto hampir sama"
        else -> "Nearly identical photos"
    }

    fun bestShotProtectedSub(): String = when (lang()) {
        "pt" -> "Família protegida"
        "es" -> "Familia protegida"
        "fr" -> "Famille protégée"
        "de" -> "Familie geschützt"
        "it" -> "Famiglia protetta"
        "zh" -> "家人照片受保护"
        "ja" -> "家族の写真を保護"
        "ko" -> "가족 사진 보호됨"
        "ru" -> "Семья защищена"
        "ar" -> "حماية صور العائلة"
        "hi" -> "परिवार की फ़ोटो सुरक्षित"
        "bn" -> "পরিবারের ছবি সুরক্ষিত"
        "in", "id" -> "Keluarga terlindungi"
        else -> "Family protected"
    }

    fun videoCompressorTitle(): String = when (lang()) {
        "pt" -> "Reduzir vídeos"
        "es" -> "Reducir videos"
        "fr" -> "Réduire les vidéos"
        "de" -> "Videos verkleinern"
        "it" -> "Riduci video"
        "zh" -> "视频智能瘦身"
        "ja" -> "動画を軽量化"
        "ko" -> "동영상 용량 줄이기"
        "ru" -> "Сжатие видео"
        "ar" -> "تصغير حجم الفيديو"
        "hi" -> "वीडियो छोटा करें"
        "bn" -> "ভিডিও ছোট করুন"
        "in", "id" -> "Kecilkan video"
        else -> "Shrink large videos"
    }

    fun freeForeverBadge(): String = when (lang()) {
        "pt" -> "Grátis"
        "es" -> "Gratis"
        "fr" -> "Gratuit"
        "de" -> "Gratis"
        "it" -> "Gratis"
        "zh" -> "永久免费"
        "ja" -> "ずっと無料"
        "ko" -> "평생 무료"
        "ru" -> "Бесплатно"
        "ar" -> "مجاني"
        "hi" -> "मुफ़्त"
        "bn" -> "ফ্রি"
        "in", "id" -> "Gratis"
        else -> "Free"
    }

    fun videoCompressorSub(): String = when (lang()) {
        "pt" -> "Compressão local"
        "es" -> "Compresión local"
        "fr" -> "Compression locale"
        "de" -> "Lokal komprimiert"
        "zh" -> "本地压缩"
        "ja" -> "端末内圧縮"
        "ko" -> "기기 내 압축"
        "ru" -> "Сжатие локально"
        "ar" -> "ضغط محلي"
        "hi" -> "स्थानीय संपीड़न"
        "bn" -> "স্থানীয় সংকোচন"
        "in", "id" -> "Kompresi lokal"
        else -> "Local compression"
    }

    fun proBannerTitle(): String = when (lang()) {
        "pt" -> "Apps sem uso (${unusedDaysLabel()}), Fotos Borradas e Relatórios Auditados"
        "es" -> "Apps sin uso (${unusedDaysLabel()}), Fotos Borrosas e Informes Auditados"
        "fr" -> "Apps inutilisées (${unusedDaysLabel()}), Photos floues et Rapports audités"
        "de" -> "Unbenutzte Apps (${unusedDaysLabel()}), Unscharfe Fotos & Prüfberichte"
        "zh" -> "闲置应用（+90天）、模糊照片检测与审计报告"
        "ja" -> "未使用アプリ(+90日)・ブレ写真診断・監査レポート"
        "ko" -> "미사용 앱(+90일), 흐린 사진 진단 및 감사 보고서"
        "ru" -> "Неиспользуемые приложения (${unusedDaysLabel()}), размытые фото и отчёты"
        "ar" -> "تطبيقات غير مستخدمة (+90 يوماً) وصور ضبابية وتقارير مدققة"
        "hi" -> "अप्रयुक्त ऐप्स (${unusedDaysLabel()}), धुंधली फ़ोटो और ऑडिट रिपोर्ट"
        "bn" -> "অব্যবহৃত অ্যাপ (+৯০ দিন), ঝাপসা ছবি ও অডিট রিপোর্ট"
        "in", "id" -> "Aplikasi tak terpakai (${unusedDaysLabel()}), Foto Buram & Laporan Audit"
        else -> "Unused Apps (90d+), Blurry Photos & Audited Reports"
    }

    fun proCardBadge(): String = when (lang()) {
        "pt" -> "MIDIASTORE PRO • -56% NO ANUAL"
        "es" -> "MIDIASTORE PRO • -56% ANUAL"
        "fr" -> "MIDIASTORE PRO • -56% ANNUEL"
        "de" -> "MIDIASTORE PRO • -56% JÄHRLICH"
        "zh" -> "MIDIASTORE PRO • 年付省56%"
        "ja" -> "MIDIASTORE PRO • 年額56%OFF"
        "ko" -> "MIDIASTORE PRO • 연간 56% 할인"
        "ru" -> "MIDIASTORE PRO • -56% НА ГОД"
        "ar" -> "MIDIASTORE PRO • خصم 56% سنوياً"
        "hi" -> "MIDIASTORE PRO • वार्षिक पर 56% छूट"
        "bn" -> "MIDIASTORE PRO • বার্ষিকে ৫৬% ছাড়"
        "in", "id" -> "MIDIASTORE PRO • HEMAT 56%"
        else -> "MIDIASTORE PRO • SAVE 56%"
    }

    fun plus30DaysBadge(): String = when (lang()) {
        "pt" -> "+30 dias"
        "es" -> "+30 días"
        "fr" -> "+30j"
        "de" -> "+30T"
        "zh" -> "+30天"
        "ja" -> "+30日"
        "ko" -> "+30일"
        "ru" -> "+30 дн."
        "ar" -> "+30 يوماً"
        "hi" -> "+30 दिन"
        "bn" -> "+৩০ দিন"
        "in", "id" -> "+30 hari"
        else -> "+30d"
    }

    fun onDeviceAiSummary(): String = when (lang()) {
        "pt" -> "Análise inteligente de fotos borradas, cópias idênticas e voz neural 100% privada no seu aparelho."
        "es" -> "Análisis inteligente de fotos borrosas, copias idénticas y voz neural 100% privada en tu dispositivo."
        "fr" -> "Analyse intelligente des photos floues, copies identiques et voix neurale 100 % privée sur votre appareil."
        "de" -> "Lokale Analyse unscharfer Fotos, exakter Kopien und 100 % private Sprachassistentin auf Ihrem Gerät."
        "it" -> "Analisi locale di foto sfocate, copie identiche e assistente vocale 100% privata sul tuo telefono."
        "zh" -> "本地智能检测模糊照片与完全相同文件，配备 100% 隐私保护的语音助手。"
        "ja" -> "端末内でのブレ写真検出、同一コピー分析、100%プライベートな音声アシスタント。"
        "ko" -> "기기 내 흐린 사진 분석, 똑같은 사본 검사 및 100% 개인정보 보호 음성 어시스턴트."
        "ru" -> "Локальный поиск размытых фото, точных копий и 100% приватный голосовой ассистент на устройстве."
        "ar" -> "فحص ذكي للصور الضبابية والنسخ المتطابقة ومساعدة صوتية خاصة 100% على جهازك."
        "hi" -> "डिवाइस पर धुंधली फ़ोटो की स्मार्ट जाँच, हूबहू कॉपी और 100% निजी वॉइस असिस्टेंट।"
        "bn" -> "ডিভাইসে ঝাপসা ছবি বিশ্লেষণ, হুবহু কপি শনাক্তকরণ এবং ১০০% গোপনীয় ভয়েস সহকারী।"
        "in", "id" -> "Analisis cerdas foto buram di perangkat, salinan identik, dan asisten suara 100% privat."
        else -> "Smart on-device blurry photo check, exact copies, and 100% private neural voice assistant."
    }

    fun proBannerSub(): String = when (lang()) {
        "pt" -> "Planos Mensal, Anual (-56%) e Vitalício"
        "es" -> "Planes Mensual, Anual (-56%) y Vitalicio"
        "fr" -> "Mensuel, Annuel (-56%) et À vie"
        "de" -> "Monatlich, Jährlich (-56%) & Lifetime"
        "zh" -> "月付、年付（省56%）及终身版"
        "ja" -> "月額・年額（56%OFF）・永久プラン"
        "ko" -> "월간, 연간(56% 할인) 및 평생 플랜"
        "ru" -> "Месяц, Год (-56%) и Навсегда"
        "ar" -> "شهري وسنوي (خصم 56%) ومدى الحياة"
        "hi" -> "मासिक, वार्षिक (-56%) और लाइफटाइम"
        "bn" -> "মাসিক, বার্ষিক (-৫৬%) ও লাইফটাইম"
        "in", "id" -> "Bulanan, Tahunan (-56%) & Selamanya"
        else -> "Monthly, Annual (Save 56%) & Lifetime"
    }

    fun chatPlaceholder(): String = when (lang()) {
        "pt" -> "Pergunte qualquer coisa..."
        "es" -> "Pregunta cualquier cosa..."
        "fr" -> "Posez une question..."
        "de" -> "Frag irgendetwas..."
        "zh" -> "询问任何问题..."
        "ja" -> "何でも聞いてください..."
        "ko" -> "무엇이든 물어보세요..."
        "ru" -> "Спросите что угодно..."
        "ar" -> "اسأل أي شيء..."
        "hi" -> "कुछ भी पूछें..."
        "bn" -> "যেকোনো কিছু জিজ্ঞাসা করুন..."
        "in", "id" -> "Tanyakan apa saja..."
        else -> "Ask anything..."
    }
}

@Composable
fun MariaCommandInput(
    onSubmit: (String) -> Unit,
    onVoice: () -> Unit,
    isListening: Boolean,
) {
    var command by remember { mutableStateOf("") }
    val sendLabel = stringResource(R.string.maria_command_send)
    val voiceLabel = stringResource(
        if (isListening) R.string.maria_command_listening else R.string.maria_command_voice,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MidiastoreColors.CardSurfaceAlt,
        border = androidx.compose.foundation.BorderStroke(1.dp, MidiastoreColors.CardStroke),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (command.isBlank()) {
                    Text(
                        stringResource(R.string.maria_command_text_hint),
                        color = MidiastoreColors.TextMuted,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MidiastoreColors.TextPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (command.isNotBlank()) { onSubmit(command); command = "" }
                    }),
                )
            }
            androidx.compose.material3.IconButton(
                onClick = onVoice,
                modifier = Modifier.size(44.dp).semantics {
                    contentDescription = voiceLabel
                },
            ) {
                Text(
                    if (isListening) "…" else voiceLabel,
                    color = MidiastoreColors.AccentBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Button(
                onClick = { if (command.isNotBlank()) { onSubmit(command); command = "" } },
                enabled = command.isNotBlank(),
                shape = CircleShape,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                modifier = Modifier.size(48.dp).semantics { contentDescription = sendLabel },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MidiastoreColors.AccentBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MidiastoreColors.TextMuted,
                    disabledContentColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Text("↑", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun MariaHeroBanner(
    tabKey: String,
    captionText: String,
    @RawRes rawAudioResId: Int,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    speechNonce: Int = 0,
    isProBadgeActive: Boolean = false,
    bottomContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(context.applicationContext) {
        MariaLocalizedSpeech.warm(context.applicationContext)
    }
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var isMuted by remember {
        mutableStateOf(prefs.getBoolean(KEY_MARIA_MUTED, false))
    }
    var isSpeaking by remember { mutableStateOf(false) }
    var isNeuralVideoSpeaking by remember { mutableStateOf(false) }
    var userPlayTrigger by remember { mutableIntStateOf(1) }
    var voiceEnergy by remember { mutableFloatStateOf(0f) }
    var wavePhase by remember { mutableFloatStateOf(0f) }

    // Maria universal silent H.264 video (embedded resource + hardware TextureView).
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }
    var videoPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var fallbackAudioPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var videoFrameReady by remember { mutableStateOf(false) }
    var awaitingFreshVideoFrame by remember { mutableStateOf(false) }
    var decoderStartedForCurrentSpeech by remember { mutableStateOf(false) }
    var surfaceUpdatedForCurrentSpeech by remember { mutableStateOf(false) }
    var mariaTextureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var mariaVideoWidth by remember { mutableIntStateOf(480) }
    var mariaVideoHeight by remember { mutableIntStateOf(480) }
    var videoHardwareSupported by remember { mutableStateOf(true) }

    fun centerCropTextureView(view: TextureView, width: Int, height: Int, videoWidth: Int, videoHeight: Int) {
        if (width <= 0 || height <= 0 || videoWidth <= 0 || videoHeight <= 0) return
        val scale = maxOf(width.toFloat() / videoWidth, height.toFloat() / videoHeight)
        val dx = (width - videoWidth * scale) / 2f
        val dy = (height - videoHeight * scale) / 2f
        val transform = Matrix().apply {
            setValues(floatArrayOf(scale, 0f, dx, 0f, scale, dy, 0f, 0f, 1f))
        }
        view.setTransform(transform)
    }

    fun confirmFreshVideoFrameIfReady() {
        val activePlayer = videoPlayerRef ?: return
        if (
            awaitingFreshVideoFrame && decoderStartedForCurrentSpeech && surfaceUpdatedForCurrentSpeech &&
            isSpeaking && isNeuralVideoSpeaking && runCatching { activePlayer.isPlaying }.getOrDefault(false)
        ) {
            awaitingFreshVideoFrame = false
            videoFrameReady = true
            Log.i("MariaVideo", "Fresh H.264 frame confirmed after current speech start")
        }
    }

    fun releaseFallbackAudio() {
        runCatching {
            fallbackAudioPlayerRef?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        fallbackAudioPlayerRef = null
    }

    fun releaseVideoPlayer() {
        val mp = videoPlayerRef
        videoPlayerRef = null
        videoFrameReady = false
        awaitingFreshVideoFrame = false
        decoderStartedForCurrentSpeech = false
        surfaceUpdatedForCurrentSpeech = false
        runCatching {
            mp?.setOnErrorListener(null)
            mp?.setOnInfoListener(null)
            mp?.setOnVideoSizeChangedListener(null)
            mp?.setOnPreparedListener(null)
            mp?.setOnCompletionListener(null)
            if (mp?.isPlaying == true) mp.stop()
            // A MediaPlayer keeps the SurfaceTexture producer connection alive until its
            // surface is detached. Tab changes create a new player on the same TextureView.
            mp?.setSurface(null)
            mp?.release()
        }
    }

    fun stopSpeechAndReturnToIdle(stopTts: Boolean = true) {
        if (stopTts) MariaLocalizedSpeech.stop()
        releaseFallbackAudio()
        isSpeaking = false
        isNeuralVideoSpeaking = false
        voiceEnergy = 0f
        releaseVideoPlayer()
    }

    LaunchedEffect(surfaceRef, isActive, videoHardwareSupported) {
        if (!isActive) {
            MariaLocalizedSpeech.stop()
            releaseFallbackAudio()
            releaseVideoPlayer()
            isSpeaking = false
            isNeuralVideoSpeaking = false
            voiceEnergy = 0f
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                MariaLocalizedSpeech.stop()
                releaseFallbackAudio()
                releaseVideoPlayer()
                isSpeaking = false
                isNeuralVideoSpeaking = false
                voiceEnergy = 0f
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            MariaLocalizedSpeech.stop()
            releaseFallbackAudio()
            releaseVideoPlayer()
            runCatching { surfaceRef?.release() }
            surfaceRef = null
        }
    }

    // Prepare the silent visual first; audio start callbacks begin both the video and green ring.
    LaunchedEffect(userPlayTrigger, rawAudioResId, isActive) {
        if (!isActive || userPlayTrigger == 0) {
            if (!isActive) stopSpeechAndReturnToIdle()
            return@LaunchedEffect
        }
        stopSpeechAndReturnToIdle()
        if (isMuted) return@LaunchedEffect

        var waitSurfaceMs = 0L
        while (surfaceRef == null && waitSurfaceMs < 800L) { delay(40L); waitSurfaceMs += 40L }
        val surface = surfaceRef
        val canPlayUniversalVisual = videoHardwareSupported && surface != null && surface.isValid
        var preparedVideo: MediaPlayer? = null
        if (canPlayUniversalVisual && surface != null && surface.isValid) {
            releaseVideoPlayer()
            delay(50L)
            preparedVideo = runCatching {
                check(surfaceRef === surface && surface.isValid) { "Maria TextureView surface is no longer valid" }
                val mp = MediaPlayer()
                videoPlayerRef = mp
                mp.setSurface(surface)
                context.resources.openRawResourceFd(R.raw.maria_talk_universal).use { afd ->
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    mp.setOnInfoListener { callbackPlayer, what, _ ->
                        if (callbackPlayer === videoPlayerRef && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                            Log.d("MariaVideo", "Universal H.264 decoder started")
                            decoderStartedForCurrentSpeech = true
                            if (awaitingFreshVideoFrame) { videoFrameReady = true; awaitingFreshVideoFrame = false }
                        }
                        false
                    }
                    mp.setOnErrorListener { callbackPlayer, what, extra ->
                        if (callbackPlayer === videoPlayerRef) {
                            Log.w("MariaVideo", "Universal neural video error $what/$extra")
                            isNeuralVideoSpeaking = false
                            releaseVideoPlayer()
                        }
                        true
                    }
                    mp.setOnVideoSizeChangedListener { callbackPlayer, width, height ->
                        if (callbackPlayer === videoPlayerRef) {
                            mariaVideoWidth = width
                            mariaVideoHeight = height
                            mariaTextureViewRef?.let { view ->
                                view.setTransform(Matrix())
                            }
                        }
                    }
                    mp.prepare()
                }
                mp
            }.onFailure { error ->
                Log.w("MariaVideo", "Universal neural video setup failed", error)
            }.getOrNull()
        }

        runCatching {
            playLocalizedMariaSpeech(
                context,
                rawAudioResId,
                MariaI18n.localizedSpeechLine(tabKey),
                onAudioPlayerCreated = { fallbackAudioPlayerRef = it },
                onAudioStarted = {
                    isSpeaking = true
                    videoFrameReady = false
                    awaitingFreshVideoFrame = false
                    decoderStartedForCurrentSpeech = false
                    surfaceUpdatedForCurrentSpeech = false
                    mariaVideoWidth = 480
                    mariaVideoHeight = 480
                    isNeuralVideoSpeaking = false
                    val player = preparedVideo
                    if (player != null) {
                        awaitingFreshVideoFrame = true
                        runCatching { player.start() }
                            .onSuccess {
                                isNeuralVideoSpeaking = true
                                confirmFreshVideoFrameIfReady()
                            }
                            .onFailure {
                                awaitingFreshVideoFrame = false
                                Log.w("MariaVideo", "Could not start prepared universal video", it)
                            }
                    }
                },
                onAudioFinished = { stopSpeechAndReturnToIdle(stopTts = false) },
            )
        }
        fallbackAudioPlayerRef = null
        stopSpeechAndReturnToIdle(stopTts = false)
    }

    // 60 FPS VSYNC: sincronia do anel/onda sonora + fallback editorial quando necessário
    LaunchedEffect(isActive, rawAudioResId) {
        if (!isActive) {
            voiceEnergy = 0f
            return@LaunchedEffect
        }
        val visemeTrack = MariaLipSyncEnvelopes.trackForAudioRes(rawAudioResId)
        var lastFrameNs = 0L

        while (true) {
            withFrameNanos { frameNs ->
                val dtMs = if (lastFrameNs == 0L) 16.67f else ((frameNs - lastFrameNs) / 1_000_000f).coerceIn(1f, 50f)
                lastFrameNs = frameNs

                if (isSpeaking) {
                    wavePhase += dtMs * 0.013f
                    val activeAudioPlayer = fallbackAudioPlayerRef
                    val posMs = runCatching {
                        activeAudioPlayer?.takeIf { it.isPlaying }?.currentPosition
                    }.getOrNull()
                    val targetEnergy = if (posMs != null && visemeTrack.isNotEmpty()) {
                        val code = MariaLipSyncEnvelopes.visemeAtMs(visemeTrack, (posMs - 60).coerceAtLeast(0))
                        if (code in 1..7) (code / 7f) else 0.08f
                    } else {
                        (0.38f + 0.48f * sin(wavePhase.toDouble()).toFloat()).coerceIn(0.12f, 1f)
                    }
                    voiceEnergy = (voiceEnergy * 0.65f) + (targetEnergy * 0.35f)
                } else {
                    voiceEnergy = (voiceEnergy * 0.80f).let { if (it < 0.01f) 0f else it }
                }
            }
        }
    }

    val bannerHeight = 96.dp
    val avatarRingSize = 72.dp
    val avatarInnerSize = 64.dp

    val brandTextColor = MidiastoreColors.TextPrimary
    val brandAccentColor = MidiastoreColors.AccentBlue
    val brandAnnotated = remember(brandTextColor, brandAccentColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = brandTextColor, fontWeight = FontWeight.ExtraBold)) {
                append("Midia")
            }
            withStyle(SpanStyle(color = brandAccentColor, fontWeight = FontWeight.ExtraBold)) {
                append("store")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidiastoreColors.CardSurface,
        modifier = modifier
            .fillMaxWidth()
            .then(if (bottomContent == null) Modifier.heightIn(min = bannerHeight) else Modifier)
            .border(
                width = if (isSpeaking) 1.5.dp else 1.dp,
                color = when {
                    isNeuralVideoSpeaking -> Color(0xCC30D158)
                    isSpeaking -> Color(0xAA0A84FF)
                    else -> MidiastoreColors.CardStroke
                },
                shape = RoundedCornerShape(18.dp),
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                onClickLabel = MariaI18n.playbackActionLabel(isSpeaking),
                role = Role.Button,
            ) {
                if (isSpeaking) {
                    stopSpeechAndReturnToIdle()
                } else {
                    if (isMuted) {
                        isMuted = false
                        prefs.edit().putBoolean(KEY_MARIA_MUTED, false).apply()
                    }
                    userPlayTrigger++
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = bannerHeight)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // Keep the still portrait underneath; only expose fresh decoded video while speaking.
            Box(
                modifier = Modifier.size(avatarRingSize),
                contentAlignment = Alignment.Center,
            ) {
                val neuralAccentColor = MidiastoreColors.GreenSegment
                val voiceAccentColor = MidiastoreColors.AccentBlue
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseRadius = (size.minDimension / 2f) - 2.dp.toPx()
                    val activeGlowColor = if (isNeuralVideoSpeaking) neuralAccentColor else voiceAccentColor
                    if (isSpeaking && voiceEnergy > 0.02f) {
                        drawCircle(
                            color = activeGlowColor.copy(alpha = (0.20f + voiceEnergy * 0.34f).coerceIn(0f, 0.58f)),
                            radius = baseRadius + (voiceEnergy * 2.6.dp.toPx()),
                            style = Stroke(width = (2.2f + voiceEnergy * 2.2f).dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = when {
                            isNeuralVideoSpeaking && videoFrameReady -> neuralAccentColor
                            isSpeaking -> voiceAccentColor
                            else -> Color(0x660A84FF)
                        },
                        radius = baseRadius,
                        style = Stroke(width = 1.8.dp.toPx()),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(avatarInnerSize)
                        .clip(CircleShape)
                        .background(Color(0xFF050507)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (videoHardwareSupported) {
                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    mariaTextureViewRef = this
                                    isOpaque = false
                                    setTransform(Matrix())
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                            runCatching { surfaceRef?.release() }
                                            surfaceRef = Surface(st)
                                            setTransform(Matrix())
                                        }
                                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                                            setTransform(Matrix())
                                        }
                                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                            releaseVideoPlayer()
                                            runCatching { surfaceRef?.release() }
                                            surfaceRef = null
                                            videoFrameReady = false
                                            awaitingFreshVideoFrame = false
                                            decoderStartedForCurrentSpeech = false
                                            surfaceUpdatedForCurrentSpeech = false
                                            mariaTextureViewRef = null
                                            return true
                                        }
                                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                                            if (awaitingFreshVideoFrame) {
                                                surfaceUpdatedForCurrentSpeech = true
                                                videoFrameReady = true
                                                awaitingFreshVideoFrame = false
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.maria_smile),
                        contentDescription = "Maria",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = if (isSpeaking && isNeuralVideoSpeaking && videoFrameReady) 0f else 1f
                            },
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = brandAnnotated,
                        fontSize = if (bottomContent != null) 14.sp else if (isSpeaking) 15.sp else 16.sp,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (isProBadgeActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0x330A84FF),
                            modifier = Modifier.border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(6.dp)),
                        ) {
                            Text(
                                text = "PRO",
                                color = MidiastoreColors.AccentBlue,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isSpeaking) MidiastoreColors.GreenSegment else MidiastoreColors.AccentBlue),
                        )
                        Text(
                            text = when {
                                isNeuralVideoSpeaking -> "MARIA 2.0"
                                bottomContent != null -> MariaI18n.aiShortBadge()
                                else -> "MARIA"
                            },
                            color = if (isNeuralVideoSpeaking) MidiastoreColors.GreenSegment else MidiastoreColors.AccentBlue,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Text(
                    text = captionText,
                    color = if (isSpeaking) MidiastoreColors.TextPrimary else MidiastoreColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                )
            }

            // Onda sonora viva 60 FPS quando falando ou botão discreto de áudio sob demanda
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isSpeaking) Color(0x2E0A84FF) else MidiastoreColors.CardSurfaceAlt)
                    .border(
                        width = 1.dp,
                        color = if (isSpeaking) MidiastoreColors.AccentBlue else MidiastoreColors.CardStroke,
                        shape = CircleShape,
                    )
                    .clickable(
                        onClickLabel = MariaI18n.muteActionLabel(isMuted),
                        role = Role.Button,
                    ) {
                        val shouldMute = !isMuted
                        isMuted = shouldMute
                        prefs.edit().putBoolean(KEY_MARIA_MUTED, shouldMute).apply()
                        if (shouldMute) stopSpeechAndReturnToIdle()
                    },
                contentAlignment = Alignment.Center,
            ) {
                val waveAccentColor = MidiastoreColors.AccentBlue
                if (isSpeaking) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val barCount = 4
                        val spacing = size.width / (barCount + 1)
                        val centerY = size.height / 2f
                        for (i in 0 until barCount) {
                            val osc = (0.45f + 0.55f * sin((wavePhase * 1.4f + i * 1.15f).toDouble()).toFloat())
                            val halfH = (size.height * 0.42f * (0.25f + voiceEnergy * 0.75f) * osc).coerceAtLeast(2.dp.toPx())
                            val x = spacing * (i + 1)
                            drawLine(
                                color = waveAccentColor,
                                start = Offset(x, centerY - halfH),
                                end = Offset(x, centerY + halfH),
                                strokeWidth = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                } else {
                    val idleWaveColor = if (isMuted) MidiastoreColors.TextMuted else MidiastoreColors.AccentBlue
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val strokePx = 1.8.dp.toPx()
                        val centerY = size.height / 2f
                        val barHeights = floatArrayOf(0.32f, 0.68f, 0.48f, 0.30f)
                        val stepX = size.width / 5f
                        for (i in barHeights.indices) {
                            val x = stepX * (i + 1)
                            val halfH = (size.height * barHeights[i]) / 2f
                            drawLine(
                                color = idleWaveColor,
                                start = Offset(x, centerY - halfH),
                                end = Offset(x, centerY + halfH),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round,
                            )
                        }
                        if (isMuted) {
                            drawLine(
                                color = Color(0xFFFF453A),
                                start = Offset(size.width * 0.15f, size.height * 0.85f),
                                end = Offset(size.width * 0.85f, size.height * 0.15f),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
            }
            bottomContent?.let { content ->
                Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun FilesMariaHeaderSection(
    isActive: Boolean,
    onSelectPhotos: () -> Unit,
    onSelectLargeVideos: () -> Unit,
    onSelectWhatsApp: () -> Unit,
    onSelectScreenshots: () -> Unit,
    photosSizeLabel: String? = null,
    videosSizeLabel: String? = null,
    chatsSizeLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    var caption by remember {
        mutableStateOf(MariaI18n.filesDefaultGreeting())
    }
    var activeAudioRes by remember { mutableIntStateOf(R.raw.maria_files) }
    var speechNonce by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MariaHeroBanner(
            tabKey = "files",
            captionText = caption,
            rawAudioResId = activeAudioRes,
            isActive = isActive,
            speechNonce = speechNonce,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MariaSquareTile(
                    label = MariaI18n.cameraPhotosTitle(),
                    highlight = photosSizeLabel?.takeIf { it.isNotBlank() && it != "—" } ?: MariaI18n.galleryHighlight(),
                    highlightColor = Color(0xFF64D2FF),
                    subtitle = MariaI18n.sortedBySizeSub(),
                    onClick = {
                        caption = MariaI18n.cameraPhotosTitle() + " • " + MariaI18n.sortedBySizeSub()
                        activeAudioRes = R.raw.maria_files
                        speechNonce++
                        onSelectPhotos()
                    },
                    modifier = Modifier.weight(1f),
                )
                MariaSquareTile(
                    label = MariaI18n.largeVideosTitle(),
                    highlight = videosSizeLabel?.takeIf { it.isNotBlank() && it != "—" } ?: "> 10 MB",
                    highlightColor = Color(0xFFBF5AF2),
                    subtitle = MariaI18n.quickReviewSub(),
                    onClick = {
                        caption = MariaI18n.largeVideosTitle() + " (> 10 MB) • " + MariaI18n.quickReviewSub()
                        activeAudioRes = R.raw.maria_videos
                        speechNonce++
                        onSelectLargeVideos()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MariaSquareTile(
                    label = MariaI18n.socialChatTileTitle(),
                    highlight = chatsSizeLabel?.takeIf { it.isNotBlank() && it != "—" }
                        ?: stringResource(R.string.metric_not_scanned),
                    highlightColor = Color(0xFF30D158),
                    subtitle = MariaI18n.freeForeverBadge() + " • " + MariaI18n.socialChatTileSub(),
                    onClick = {
                        caption = MariaI18n.socialChatTileTitle() + " • " + MariaI18n.socialChatTileSub()
                        activeAudioRes = R.raw.maria_whatsapp
                        speechNonce++
                        onSelectWhatsApp()
                    },
                    modifier = Modifier.weight(1f),
                )
                MariaSquareTile(
                    label = MariaI18n.oldScreenshotsTitle(),
                    highlight = "+30d",
                    highlightColor = Color(0xFFFF9F0A),
                    subtitle = MariaI18n.moreThan30DaysSub(),
                    onClick = {
                        caption = MariaI18n.oldScreenshotsTitle() + " • " + MariaI18n.moreThan30DaysSub()
                        activeAudioRes = R.raw.maria_screenshots
                        speechNonce++
                        onSelectScreenshots()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun ProMariaHeaderSection(
    isActive: Boolean,
    isProActive: Boolean,
    onRunSmartDiagnosis: () -> Unit = {},
    onRunSimilarPhotos: () -> Unit = {},
    onRunVideoCompressor: () -> Unit = {},
    onRunBlurScan: () -> Unit = {},
    onRunWhatsAppClean: () -> Unit = {},
    onRunUnusedApps: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var caption by remember { mutableStateOf(MariaI18n.proDefaultGreeting()) }
    var activeAudioRes by remember { mutableIntStateOf(R.raw.maria_pro) }
    var speechNonce by remember { mutableIntStateOf(0) }
    val onDeviceLabel = stringResource(R.string.on_device_label)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MariaHeroBanner(
            tabKey = "pro",
            captionText = caption,
            rawAudioResId = activeAudioRes,
            isActive = isActive,
            speechNonce = speechNonce,
            isProBadgeActive = isProActive,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MariaSquareTile(
                    label = MariaI18n.similarPhotosTitle(),
                    highlight = onDeviceLabel,
                    highlightColor = Color(0xFF0A84FF),
                    subtitle = MariaI18n.bestShotProtectedSub(),
                    onClick = {
                        caption = MariaI18n.similarPhotosTitle() + " • " + MariaI18n.bestShotProtectedSub()
                        activeAudioRes = R.raw.maria_dup
                        speechNonce++
                        onRunSimilarPhotos()
                    },
                    modifier = Modifier.weight(1f),
                )
                MariaSquareTile(
                    label = MariaI18n.videoCompressorTitle(),
                    highlight = onDeviceLabel,
                    highlightColor = Color(0xFF30D158),
                    subtitle = MariaI18n.videoCompressorSub(),
                    onClick = {
                        caption = MariaI18n.videoCompressorTitle() + " • " + MariaI18n.videoCompressorSub()
                        activeAudioRes = R.raw.maria_videos
                        speechNonce++
                        onRunVideoCompressor()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MariaSquareTile(
                    label = MariaI18n.duplicatesTitle(),
                    highlight = "100%",
                    highlightColor = Color(0xFFFF9F0A),
                    subtitle = MariaI18n.quickReviewSub(),
                    onClick = {
                        caption = MariaI18n.duplicatesTitle() + " • " + MariaI18n.quickReviewSub()
                        activeAudioRes = R.raw.maria_dup
                        speechNonce++
                        onRunSmartDiagnosis()
                    },
                    modifier = Modifier.weight(1f),
                )
                MariaSquareTile(
                    label = MariaI18n.unusedAppsTitle(),
                    highlight = MariaI18n.unusedDaysLabel(),
                    highlightColor = Color(0xFFBF5AF2),
                    subtitle = MariaI18n.quickReviewSub(),
                    onClick = {
                        caption = MariaI18n.unusedAppsTitle() + " (" + MariaI18n.unusedDaysLabel() + ")"
                        activeAudioRes = R.raw.maria_pro
                        speechNonce++
                        onRunUnusedApps()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MariaSquareTile(
                    label = MariaI18n.blurryPhotosTitle(),
                    highlight = onDeviceLabel,
                    highlightColor = Color(0xFF64D2FF),
                    subtitle = MariaI18n.quickReviewSub(),
                    onClick = {
                        caption = MariaI18n.blurryPhotosTitle() + " • " + onDeviceLabel
                        activeAudioRes = R.raw.maria_nano
                        speechNonce++
                        onRunBlurScan()
                    },
                    modifier = Modifier.weight(1f),
                )
                MariaSquareTile(
                    label = MariaI18n.socialChatTileTitle(),
                    highlight = MariaI18n.freeForeverBadge(),
                    highlightColor = Color(0xFF30D158),
                    subtitle = MariaI18n.socialChatTileSub(),
                    onClick = {
                        caption = MariaI18n.socialChatTileTitle() + " • " + MariaI18n.socialChatTileSub()
                        activeAudioRes = R.raw.maria_whatsapp
                        speechNonce++
                        onRunWhatsAppClean()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Selo limpo de Inteligência Artificial On-Device no final da aba Pro (chat retirado conforme decisão do fundador para manter 100% foco em conversão e limpeza em 1 clique).
 */
@Composable
fun ProGeminiNanoBottomCard(
    onRunSmartDiagnosis: () -> Unit = {},
    onRunBlurScan: () -> Unit = {},
    onRunWhatsAppClean: () -> Unit = {},
    onRunUnusedApps: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidiastoreColors.CardSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp)
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable { onRunBlurScan() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = MariaI18n.assistantBadge() + " • " + stringResource(R.string.pro_on_device_badge),
                    color = MidiastoreColors.AccentBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = MariaI18n.onDeviceAiSummary(),
                    color = MidiastoreColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
fun MariaSquareTile(
    label: String,
    highlight: String,
    highlightColor: Color,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accessibleHighlight = when (highlightColor) {
        Color(0xFF64D2FF), Color(0xFF0A84FF) -> MidiastoreColors.AccentBlue
        Color(0xFF30D158) -> MidiastoreColors.GreenSegment
        Color(0xFFBF5AF2) -> MidiastoreColors.PurpleSegment
        Color(0xFFFF9F0A) -> MidiastoreColors.AmberSegment
        else -> highlightColor
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidiastoreColors.CardSurface,
        modifier = modifier
            .heightIn(min = 96.dp)
            .border(1.dp, MidiastoreColors.CardStroke, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                color = MidiastoreColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
            )
            Text(
                text = highlight,
                color = accessibleHighlight,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                color = MidiastoreColors.TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
            )
        }
    }
}
