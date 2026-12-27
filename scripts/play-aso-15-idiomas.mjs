#!/usr/bin/env node
/**
 * Play Store ASO metadata for the approved storage-cleaner product.
 * Default execution and --dry-run are local-only: no credentials, network, or file writes.
 * --commit explicitly updates listing text and refuses changes while another edit is in review.
 * --review-scan only reads reviews; --write-review-queue separately opts into a local queue file.
 * Review routing stays deterministic: 4-5 stars produce draft suggestions; 1-3 stars require manual handling.
 */

import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const projectRoot = path.resolve(__dirname, "..");
const KEY_PATH = path.join(projectRoot, ".secrets", "play-service-account.json");
const PACKAGE_NAME = "com.rdf112.midiastore";
const API_BASE = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE_NAME}`;

const TITLE_MAX = 30;
const SHORT_MAX = 80;
const FULL_MAX = 4000;
const REVIEW_REPLY_MAX = 350;
const SUPPORTED_PLAY_LISTING_LOCALES = new Set([
  "pt-BR", "en-US", "es-ES", "fr-FR", "de-DE", "it-IT", "pt-PT", "hi-IN",
  "ja-JP", "zh-CN", "ar", "ru-RU", "id", "bn-BD", "ko-KR",
]);
const REQUIRED_LISTING_LOCALES = ["pt-BR", "en-US", "id"];

// Linter estrito de conformidade Google Play Metadata Policy + Engenharia Midiastore (fronteiras Unicode reais \p{L}\p{N})
const FORBIDDEN_METADATA_PATTERNS = [
  {
    label: "PROMO_FREE",
    rx: /(?<![\p{L}\p{N}])(?:gr[aá]tis|free(?!\s+(?:space|storage))|gratuit[eo]?|kostenlos|무료|無料|免费|бесплатно|फ्री|मुफ़्त|مجاني|ফ্রি)(?![\p{L}\p{N}])/iu,
  },
  {
    label: "RANKING_SUPERLATIVE",
    rx: /(?:(?:#|n[º°o]\.?)\s*1(?![\p{L}\p{N}])|(?<![\p{L}\p{N}])(?:melhor|best|mejor|meilleur|beste|migliore|terbaik|лучший|최고|ナンバーワン)(?![\p{L}\p{N}]))/iu,
  },
  {
    label: "FAKE_BOOSTER_COOLER",
    rx: /(?<![\p{L}\p{N}])(?:ram\s*boost(?:er)?|cpu\s*cooler|memory\s*booster|speed\s*booster|acelerador\s+de\s+ram|esfriar\s+celular|antiv[ií]rus)(?![\p{L}\p{N}])/iu,
  },
  {
    label: "DEPRECATED_STUDIO",
    rx: /(?<![\p{L}\p{N}])(?:est[uú]dio\s+de\s+m[ií]dia|media\s+studio|qr\s*code|exif)(?![\p{L}\p{N}])/iu,
  },
  {
    label: "UNSUPPORTED_SIZE_CLAIM",
    rx: /(?:<\s*7\s*(?:MB|Mo|МБ)|(?:under|less than|menos de|moins de|meno di|minder dan|di bawah)\s+7\s*(?:MB|Mo|МБ))/iu,
  },
  {
    label: "UNSUPPORTED_APP_CACHE_CLAIM",
    rx: /(?:app(?:lication)?\s+cache|cache\s+(?:de\s+apps?|de\s+aplicativos)|cache\s+aplikasi|clean\s+app\s+cache)/iu,
  },
  {
    label: "UNSUPPORTED_SIMILAR_PHOTO_CLAIM",
    rx: /(?:similar\s+(?:photo|photos)|fotos?\s+parecidas|detec(?:t|ción)\s+de\s+fotos\s+similares|fotos?\s+simili|ảnh\s+tương\s+tự)/iu,
  },
  {
    label: "UNSUPPORTED_VIDEO_COMPRESSION_CLAIM",
    rx: /(?:H\.?265|video\s+compress(?:ion|or)?|compressor\s+de\s+v[ií]deo|compres(?:or|i[oó]n)\s+de\s+v[ií]deo|compression\s+vid[eé]o|video\s+kompression)/iu,
  },
];

const EMOJI_IN_HEADLINE_RX = /[\p{Extended_Pictographic}]/u;

/** Fifteen localized Play listings for the current storage-cleaner scope. */
export const LISTINGS_BY_LOCALE = {
  "pt-BR": {
    title: "Midiastore: Limpar Espaço",
    shortDescription: "Veja espaço livre, encontre arquivos grandes e revise duplicatas SHA-256.",
    fullDescription:
      "Veja o espaço usado e disponível no Android. Encontre arquivos grandes e confira duplicatas exatas por SHA-256.\n\n" +
      "Você escolhe o que remover. O Android pede sua confirmação para as remoções.\n\n" +
      "A análise de mídia acontece no dispositivo.",
  },
  "en-US": {
    title: "Midiastore: Storage Cleaner",
    shortDescription: "See free space, find large files, and review exact SHA-256 duplicates.",
    fullDescription:
      "Review Android storage. See used and available space, find large files, and check exact duplicates with SHA-256.\n\n" +
      "You choose what to remove. Android asks for confirmation before removal.\n\n" +
      "Media scanning happens on your device.",
  },
  "es-ES": {
    title: "Midiastore: Limpiar espacio",
    shortDescription: "Consulta el espacio, encuentra archivos grandes y revisa duplicados SHA-256.",
    fullDescription:
      "Revisa el almacenamiento de Android. Consulta el espacio usado y disponible, encuentra archivos grandes y comprueba duplicados exactos con SHA-256.\n\n" +
      "Tú eliges qué quitar. Android solicita tu confirmación antes de eliminar.\n\n" +
      "El análisis de archivos multimedia se realiza en el dispositivo.",
  },
  "fr-FR": {
    title: "Midiastore: Nettoyer espace",
    shortDescription: "Libérez de l'espace : gros fichiers et doublons SHA-256 à vérifier.",
    fullDescription:
      "Vérifiez le stockage Android. Consultez l’espace utilisé et disponible, trouvez les gros fichiers et comparez les doublons exacts avec SHA-256.\n\n" +
      "Vous choisissez les fichiers à retirer. Android demande votre confirmation avant la suppression.\n\n" +
      "L’analyse des médias se fait sur l’appareil.",
  },
  "de-DE": {
    title: "Midiastore: Speicher reinigen",
    shortDescription: "Speicher prüfen, große Dateien finden und SHA-256-Duplikate kontrollieren.",
    fullDescription:
      "Prüfen Sie den Android-Speicher. Sehen Sie belegten und freien Speicher, finden Sie große Dateien und prüfen Sie exakte Duplikate mit SHA-256.\n\n" +
      "Sie wählen aus, was entfernt wird. Android verlangt vor dem Entfernen Ihre Bestätigung.\n\n" +
      "Medien werden auf dem Gerät analysiert.",
  },
  "it-IT": {
    title: "Midiastore: Pulizia spazio",
    shortDescription: "Controlla lo spazio, trova file grandi e verifica duplicati SHA-256.",
    fullDescription:
      "Controlla lo spazio Android. Visualizza lo spazio usato e disponibile, trova file grandi e verifica i duplicati esatti con SHA-256.\n\n" +
      "Scegli tu cosa rimuovere. Android chiede la conferma prima della rimozione.\n\n" +
      "L’analisi dei contenuti multimediali avviene sul dispositivo.",
  },
  "pt-PT": {
    title: "Midiastore: Limpar espaço",
    shortDescription: "Veja o espaço livre, encontre ficheiros grandes e reveja duplicados SHA-256.",
    fullDescription:
      "Consulte o armazenamento Android. Veja o espaço usado e disponível, encontre ficheiros grandes e verifique duplicados exatos com SHA-256.\n\n" +
      "É você que escolhe o que remover. O Android pede confirmação antes da remoção.\n\n" +
      "A análise de multimédia é feita no dispositivo.",
  },
  "hi-IN": {
    title: "Midiastore: स्टोरेज सफ़ाई",
    shortDescription: "स्टोरेज देखें, बड़ी फ़ाइलें खोजें और SHA-256 डुप्लिकेट जाँचें।",
    fullDescription:
      "Android स्टोरेज देखें। उपयोग की गई और खाली जगह जानें, बड़ी फ़ाइलें खोजें और SHA-256 से बिल्कुल समान डुप्लिकेट जाँचें।\n\n" +
      "क्या हटाना है, यह आप चुनते हैं। हटाने से पहले Android आपकी पुष्टि माँगता है।\n\n" +
      "मीडिया की जाँच डिवाइस पर होती है।",
  },
  "ja-JP": {
    title: "Midiastore: 容量を整理",
    shortDescription: "空き容量を確認し、大きなファイルとSHA-256の重複を確認できます。",
    fullDescription:
      "Androidのストレージを確認できます。使用中と空き容量を見て、大きなファイルやSHA-256で一致した重複を確認できます。\n\n" +
      "削除する項目は自分で選べます。削除前にAndroidの確認が必要です。\n\n" +
      "メディアの確認は端末内で行います。",
  },
  "zh-CN": {
    title: "Midiastore：存储清理",
    shortDescription: "查看可用空间，查找大文件并核对 SHA-256 完全重复文件。",
    fullDescription:
      "查看 Android 存储空间。了解已用和可用空间，查找大文件，并通过 SHA-256 核对完全重复的文件。\n\n" +
      "由你选择要移除的文件。移除前需要通过 Android 确认。\n\n" +
      "媒体文件在设备上分析。",
  },
  "ar": {
    title: "Midiastore: تنظيف التخزين",
    shortDescription: "اعرف المساحة المتاحة، واعثر على الملفات الكبيرة وراجع تكرارات SHA-256.",
    fullDescription:
      "راجع مساحة تخزين Android. اطّلع على المساحة المستخدمة والمتاحة، واعثر على الملفات الكبيرة وتحقق من الملفات المتطابقة باستخدام SHA-256.\n\n" +
      "أنت تختار ما تريد إزالته. يطلب Android تأكيدك قبل الإزالة.\n\n" +
      "يتم تحليل الوسائط على الجهاز.",
  },
  "ru-RU": {
    title: "Midiastore: Очистка памяти",
    shortDescription: "Проверьте место, найдите большие файлы и точные дубликаты SHA-256.",
    fullDescription:
      "Проверьте хранилище Android. Посмотрите занятое и свободное место, найдите большие файлы и проверьте точные дубликаты с SHA-256.\n\n" +
      "Вы сами выбираете, что удалить. Перед удалением Android запросит подтверждение.\n\n" +
      "Медиафайлы анализируются на устройстве.",
  },
  "id": {
    title: "Midiastore: Bersihkan ruang",
    shortDescription: "Lihat ruang tersedia, temukan file besar, dan tinjau duplikat SHA-256.",
    fullDescription:
      "Tinjau penyimpanan Android. Lihat ruang terpakai dan tersedia, temukan file besar, serta periksa duplikat persis dengan SHA-256.\n\n" +
      "Anda memilih file yang akan dihapus. Android meminta konfirmasi sebelum penghapusan.\n\n" +
      "Pemindaian media dilakukan di perangkat.",
  },
  "bn-BD": {
    title: "Midiastore: স্টোরেজ পরিষ্কার",
    shortDescription: "স্টোরেজ দেখুন, বড় ফাইল খুঁজুন এবং SHA-256 ডুপ্লিকেট যাচাই করুন।",
    fullDescription:
      "Android স্টোরেজ দেখুন। ব্যবহৃত ও খালি জায়গা জানুন, বড় ফাইল খুঁজুন এবং SHA-256 দিয়ে হুবহু ডুপ্লিকেট যাচাই করুন।\n\n" +
      "কোন ফাইল সরাবেন তা আপনি বেছে নেন। সরানোর আগে Android আপনার অনুমতি চায়।\n\n" +
      "মিডিয়া ফাইল ডিভাইসেই বিশ্লেষণ করা হয়।",
  },
  "ko-KR": {
    title: "Midiastore: 저장공간 정리",
    shortDescription: "저장 공간을 확인하고 큰 파일과 SHA-256 중복 파일을 검토하세요.",
    fullDescription:
      "Android 저장 공간을 확인하세요. 사용 중인 공간과 여유 공간을 보고 큰 파일과 SHA-256으로 확인한 정확한 중복 파일을 찾을 수 있습니다.\n\n" +
      "삭제할 파일은 직접 선택합니다. 삭제 전에 Android 확인이 필요합니다.\n\n" +
      "미디어 검사는 기기에서 진행됩니다.",
  },
};
// Deterministic draft suggestions for 4- and 5-star reviews; never auto-post replies.
const REVIEW_TEMPLATES_4_5 = {
  "pt-BR": ["Obrigado pela avaliação! Você escolhe os arquivos que quer revisar e confirma as remoções pelo Android."],
  "en-US": ["Thank you for your review! You choose which files to review and confirm removals through Android."],
  "es-ES": ["¡Gracias por tu valoración! Tú eliges qué archivos revisar y confirmas las eliminaciones mediante Android."],
  "fr-FR": ["Merci pour votre avis ! Vous choisissez les fichiers à examiner et confirmez les suppressions avec Android."],
  "de-DE": ["Vielen Dank für Ihre Bewertung! Sie wählen die Dateien aus und bestätigen das Entfernen über Android."],
  "it-IT": ["Grazie per la recensione! Scegli tu quali file controllare e confermi le rimozioni tramite Android."],
  "pt-PT": ["Obrigado pela avaliação! Escolhe os ficheiros a rever e confirma as remoções através do Android."],
  "hi-IN": ["आपकी समीक्षा के लिए धन्यवाद! आप फ़ाइलें चुनते हैं और हटाने की पुष्टि Android के माध्यम से करते हैं।"],
  "ja-JP": ["レビューありがとうございます。確認するファイルはご自身で選び、削除前にAndroidで確認できます。"],
  "zh-CN": ["感谢您的评价！您可以自行选择要检查的文件，并通过 Android 确认移除操作。"],
  "ar": ["شكرًا على تقييمك! تختار الملفات التي تريد مراجعتها وتؤكد الإزالة من خلال Android."],
  "ru-RU": ["Спасибо за отзыв! Вы сами выбираете файлы для проверки и подтверждаете удаление через Android."],
  "id-ID": ["Terima kasih atas ulasan Anda! Anda memilih file yang ditinjau dan mengonfirmasi penghapusan melalui Android."],
  "bn-BD": ["আপনার পর্যালোচনার জন্য ধন্যবাদ! কোন ফাইল দেখবেন তা আপনি বেছে নেন এবং Android-এ সরানো নিশ্চিত করেন।"],
  "ko-KR": ["리뷰 감사합니다! 검토할 파일은 직접 선택하고 Android에서 삭제를 확인합니다."],
};
export function lintAllListings(listingsMap) {
  const report = [];
  let violationsCount = 0;

  for (const [lang, item] of Object.entries(listingsMap)) {
    const titleLen = [...item.title].length;
    const shortLen = [...item.shortDescription].length;
    const fullLen = [...item.fullDescription].length;
    const issues = [];

    if (!SUPPORTED_PLAY_LISTING_LOCALES.has(lang)) issues.push("UNSUPPORTED_PLAY_LISTING_LOCALE");
    if (titleLen > TITLE_MAX) issues.push(`TITLE_TOO_LONG (${titleLen}/${TITLE_MAX})`);
    if (shortLen > SHORT_MAX) issues.push(`SHORT_TOO_LONG (${shortLen}/${SHORT_MAX})`);
    if (fullLen > FULL_MAX) issues.push(`FULL_TOO_LONG (${fullLen}/${FULL_MAX})`);

    if (EMOJI_IN_HEADLINE_RX.test(item.title) || EMOJI_IN_HEADLINE_RX.test(item.shortDescription)) {
      issues.push("EMOJI_IN_TITLE_OR_SHORT_DESC");
    }

    const combined = `${item.title}\n${item.shortDescription}\n${item.fullDescription}`;
    for (const rule of FORBIDDEN_METADATA_PATTERNS) {
      const m = combined.match(rule.rx);
      if (m) issues.push(`${rule.label}: "${m[0]}"`);
    }

    violationsCount += issues.length;
    report.push({
      lang,
      title: item.title,
      titleChars: titleLen,
      shortChars: shortLen,
      fullChars: fullLen,
      ok: issues.length === 0,
      issues,
    });
  }

  for (const requiredLocale of REQUIRED_LISTING_LOCALES) {
    if (!Object.hasOwn(listingsMap, requiredLocale)) {
      violationsCount += 1;
      report.push({
        lang: requiredLocale,
        title: "",
        titleChars: 0,
        shortChars: 0,
        fullChars: 0,
        ok: false,
        issues: ["REQUIRED_LISTING_LOCALE_MISSING"],
      });
    }
  }

  return {
    totalLanguages: report.length,
    allPassed: violationsCount === 0 && Object.keys(listingsMap).length === 15,
    violationsCount,
    locales: report,
  };
}

async function getPlayAccessToken() {
  const key = JSON.parse(fs.readFileSync(KEY_PATH, "utf8"));
  const now = Math.floor(Date.now() / 1000);
  const hdr = Buffer.from(JSON.stringify({ alg: "RS256", typ: "JWT" })).toString("base64url");
  const pld = Buffer.from(
    JSON.stringify({
      iss: key.client_email,
      scope: "https://www.googleapis.com/auth/androidpublisher",
      aud: key.token_uri,
      iat: now,
      exp: now + 3600,
    })
  ).toString("base64url");
  const sign = crypto.createSign("RSA-SHA256");
  sign.update(`${hdr}.${pld}`);
  const jwt = `${hdr}.${pld}.${sign.sign(key.private_key, "base64url")}`;

  const res = await fetch(key.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`,
    signal: AbortSignal.timeout(15000),
  });
  const data = await res.json();
  if (!data.access_token) throw new Error(`OAuth Play falhou: ${JSON.stringify(data)}`);
  return data.access_token;
}

function routeReviewsDeterministically(reviewsList) {
  const autoRepliesReady = [];
  const manualDraftQueue = [];

  for (let i = 0; i < reviewsList.length; i++) {
    const rev = reviewsList[i];
    const comments = rev.comments || [];
    const userComment = comments.find((c) => c.userComment)?.userComment;
    const hasDevReply = comments.some((c) => c.developerComment);
    if (!userComment || hasDevReply) continue;

    const stars = Number(userComment.starRating || 0);
    const revLang = String(userComment.reviewerLanguage || "en-US");
    const matchedLocale =
      Object.keys(REVIEW_TEMPLATES_4_5).find((k) => k.toLowerCase() === revLang.toLowerCase()) ||
      Object.keys(REVIEW_TEMPLATES_4_5).find((k) => k.split("-")[0] === revLang.split(/[-_]/)[0]) ||
      "en-US";

    if (stars >= 4) {
      const pool = REVIEW_TEMPLATES_4_5[matchedLocale] || REVIEW_TEMPLATES_4_5["en-US"];
      const replyText = pool[i % pool.length].slice(0, REVIEW_REPLY_MAX);
      autoRepliesReady.push({
        reviewId: rev.reviewId,
        authorName: rev.authorName || "",
        stars,
        reviewerLanguage: revLang,
        matchedLocale,
        charCount: [...replyText].length,
        replyText,
      });
    } else {
      manualDraftQueue.push({
        reviewId: rev.reviewId,
        authorName: rev.authorName || "",
        stars,
        reviewerLanguage: revLang,
        userText: userComment.text || "",
        status: "DRAFT_NEEDS_OWNER_APPROVAL",
      });
    }
  }

  return { autoRepliesReady, manualDraftQueue };
}

async function main() {
  const args = new Set(process.argv.slice(2));
  const allowedArgs = new Set(["--dry-run", "--commit", "--review-scan", "--write-review-queue"]);
  const unknownArgs = [...args].filter((arg) => !allowedArgs.has(arg));
  if (unknownArgs.length > 0) throw new Error("Unknown argument(s): " + unknownArgs.join(", "));

  const shouldCommit = args.has("--commit");
  const shouldScanReviews = args.has("--review-scan");
  const shouldWriteQueue = args.has("--write-review-queue");
  if (shouldCommit && args.has("--dry-run")) throw new Error("Use either --dry-run or --commit, not both.");
  if (shouldCommit && shouldScanReviews) throw new Error("Run listing commit and review scan as separate commands.");
  if (args.has("--dry-run") && shouldScanReviews) throw new Error("--dry-run is local-only; use --review-scan for a read-only Play review fetch.");
  if (shouldWriteQueue && !shouldScanReviews) throw new Error("--write-review-queue requires --review-scan.");

  const lintReport = lintAllListings(LISTINGS_BY_LOCALE);
  if (!lintReport.allPassed) {
    throw new Error("Listing lint failed: " + JSON.stringify(lintReport, null, 2));
  }

  if (shouldCommit) {
    const token = await getPlayAccessToken();
    const editRes = await fetch(API_BASE + "/edits", {
      method: "POST",
      headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
      body: "{}",
      signal: AbortSignal.timeout(15000),
    });
    const edit = await editRes.json();
    if (!editRes.ok) throw new Error("Could not create Play edit: " + JSON.stringify(edit));

    let editCommitted = false;
    try {
      const liveRes = await fetch(API_BASE + "/edits/" + edit.id + "/listings", {
        headers: { Authorization: "Bearer " + token },
        signal: AbortSignal.timeout(15000),
      });
      const liveData = await liveRes.json();
      if (!liveRes.ok) throw new Error("Could not read current listings: " + JSON.stringify(liveData));
      const liveMap = new Map((liveData.listings || []).map((listing) => [listing.language, listing]));
      const diffs = [];

      for (const [lang, target] of Object.entries(LISTINGS_BY_LOCALE)) {
        const current = liveMap.get(lang);
        const unchanged = current &&
          current.title === target.title &&
          current.shortDescription === target.shortDescription &&
          current.fullDescription === target.fullDescription;
        diffs.push({ language: lang, action: unchanged ? "UNCHANGED" : current ? "UPDATE" : "CREATE" });
        if (unchanged) continue;

        const putRes = await fetch(API_BASE + "/edits/" + edit.id + "/listings/" + lang, {
          method: "PUT",
          headers: { Authorization: "Bearer " + token, "Content-Type": "application/json" },
          body: JSON.stringify({
            language: lang,
            title: target.title,
            shortDescription: target.shortDescription,
            fullDescription: target.fullDescription,
          }),
          signal: AbortSignal.timeout(15000),
        });
        if (!putRes.ok) throw new Error("PUT listing " + lang + " failed (" + putRes.status + "): " + await putRes.text());
      }

      const commitRes = await fetch(
        API_BASE + "/edits/" + edit.id + ":commit?changesInReviewBehavior=ERROR_IF_IN_REVIEW",
        {
          method: "POST",
          headers: { Authorization: "Bearer " + token },
          signal: AbortSignal.timeout(20000),
        }
      );
      const commitData = await commitRes.json();
      if (!commitRes.ok) throw new Error("Play commit blocked (" + commitRes.status + "): " + JSON.stringify(commitData));
      editCommitted = true;
      console.log(JSON.stringify({ mode: "COMMIT_ERROR_IF_IN_REVIEW", editCommitted, release: commitData, diffs }, null, 2));
      return;
    } catch (err) {
      if (!editCommitted) {
        try {
          await fetch(API_BASE + "/edits/" + edit.id, {
            method: "DELETE",
            headers: { Authorization: "Bearer " + token },
            signal: AbortSignal.timeout(15000),
          });
        } catch {}
      }
      throw err;
    }
  }

  if (shouldScanReviews) {
    const token = await getPlayAccessToken();
    const revRes = await fetch(API_BASE + "/reviews?maxResults=50", {
      headers: { Authorization: "Bearer " + token },
      signal: AbortSignal.timeout(15000),
    });
    const revData = revRes.ok ? await revRes.json() : { reviews: [] };
    if (!revRes.ok) throw new Error("Play review read failed (" + revRes.status + "): " + JSON.stringify(revData));
    const routedReviews = routeReviewsDeterministically(revData.reviews || []);
    let queuePath = null;
    if (shouldWriteQueue) {
      const outDir = path.join(projectRoot, "docs", "aso");
      fs.mkdirSync(outDir, { recursive: true });
      queuePath = path.join(outDir, "play-reviews-manual-queue.json");
      fs.writeFileSync(
        queuePath,
        JSON.stringify({
          updatedAt: new Date().toISOString(),
          rule: "1-3 star reviews remain manual drafts; 4-5 star replies are suggestions only",
          pendingManualCount: routedReviews.manualDraftQueue.length,
          items: routedReviews.manualDraftQueue,
        }, null, 2) + "\n",
        "utf8"
      );
    }
    console.log(JSON.stringify({
      mode: shouldWriteQueue ? "REVIEW_SCAN_WITH_LOCAL_QUEUE_WRITE" : "READ_ONLY_REVIEW_SCAN",
      fetched: (revData.reviews || []).length,
      suggestedReplies45Stars: routedReviews.autoRepliesReady.length,
      manualDrafts13Stars: routedReviews.manualDraftQueue.length,
      queuePath,
    }, null, 2));
    return;
  }

  console.log(JSON.stringify({
    mode: "LOCAL_DRY_RUN",
    networkUsed: false,
    credentialsRead: false,
    filesystemWrites: false,
    linterSummary: {
      totalLanguages: lintReport.totalLanguages,
      allPassed: lintReport.allPassed,
      violationsCount: lintReport.violationsCount,
    },
    listings: Object.entries(LISTINGS_BY_LOCALE).map(([language, listing]) => ({
      language,
      title: listing.title,
      shortDescription: listing.shortDescription,
      fullDescription: listing.fullDescription,
    })),
  }, null, 2));
}
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch((err) => {
    console.error("PLAY_ASO_15_ERR:", err.message);
    process.exit(1);
  });
}
