#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const docsDir = path.join(root, "docs");
const guidesDir = path.join(docsDir, "guides");
const sitemapPath = path.join(docsDir, "sitemap.xml");
const site = "https://midiastory-df6a0.web.app";
const play = "https://play.google.com/store/apps/details?id=com.rdf112.midiastore";
const today = new Date().toISOString().slice(0, 10);

const locales = {
  pt: {
    code: "pt-br", hreflang: "pt-BR", htmlLang: "pt-BR", ogLocale: "pt_BR",
    label: "Português (Brasil)", read: "Leia o guia", related: "Guias relacionados",
    languages: "Este guia em outros idiomas", sources: "Fontes oficiais",
    cta: "Conheça o Midiastore no Google Play", home: "Início",
    playUrl: "https://play.google.com/store/apps/details?id=com.rdf112.midiastore&utm_source=midiastore_site&utm_medium=organic&utm_campaign=guides_round2&utm_content=pt-br",
    faq: "Perguntas frequentes",
  },
  id: {
    code: "id", hreflang: "id", htmlLang: "id", ogLocale: "id_ID",
    label: "Bahasa Indonesia", read: "Baca panduan", related: "Panduan terkait",
    languages: "Panduan ini dalam bahasa lain", sources: "Sumber resmi",
    cta: "Lihat Midiastore di Google Play", home: "Beranda",
    playUrl: "https://play.google.com/store/apps/details?id=com.rdf112.midiastore&utm_source=midiastore_site&utm_medium=organic&utm_campaign=guides_round2&utm_content=id",
    faq: "Pertanyaan umum",
  },
  es: {
    code: "es-419", hreflang: "es-419", htmlLang: "es", ogLocale: "es_419",
    label: "Español (Latinoamérica)", read: "Lee la guía", related: "Guías relacionadas",
    languages: "Esta guía en otros idiomas", sources: "Fuentes oficiales",
    cta: "Conoce Midiastore en Google Play", home: "Inicio",
    playUrl: "https://play.google.com/store/apps/details?id=com.rdf112.midiastore&utm_source=midiastore_site&utm_medium=organic&utm_campaign=guides_round2&utm_content=es-419",
    faq: "Preguntas frecuentes",
  },
  en: {
    code: "en-us", hreflang: "en", htmlLang: "en", ogLocale: "en_US",
    label: "English", read: "Read the guide", related: "Related guides",
    languages: "Read this guide in another language", sources: "Official sources",
    cta: "View Midiastore on Google Play", home: "Home",
    playUrl: "https://play.google.com/store/apps/details?id=com.rdf112.midiastore&utm_source=midiastore_site&utm_medium=organic&utm_campaign=guides_round2&utm_content=en",
    faq: "Frequently asked questions",
  },
};

const topics = [
  {
    key: "storage",
    slugs: {
      pt: "android-cheio-sem-apagar-fotos", id: "memori-android-penuh",
      es: "android-lleno-sin-borrar-fotos", en: "android-storage-full-without-deleting-photos",
    },
    copy: {
      pt: {
        title: "Android cheio? Libere espaço sem apagar suas fotos",
        description: "Um roteiro seguro para entender o que ocupa o armazenamento do Android, revisar arquivos grandes e evitar apagar fotos importantes.",
        intro: "O aviso de armazenamento cheio não diz quais arquivos são dispensáveis. Antes de excluir qualquer coisa, descubra qual categoria cresceu e revise os itens que você reconhece.",
        sections: [
          ["Confira o armazenamento nas Configurações", "Abra Configurações e procure Armazenamento. A organização muda entre marcas e versões do Android, então use a tela como um mapa, não como uma ordem para apagar. Veja se vídeos, downloads, fotos ou um aplicativo específico explicam o aumento."],
          ["Revise arquivos grandes um por um", "Na Galeria ou em um gerenciador de arquivos, comece por vídeos, downloads e documentos antigos. Abra a miniatura, confira a data e o conteúdo e mantenha qualquer arquivo que você não consiga identificar. Nomes iguais e tamanhos parecidos não provam que dois arquivos são cópias."],
          ["Não confunda cache com dados do aplicativo", "O cache costuma guardar arquivos temporários, mas a opção Limpar dados pode remover configurações, sessões ou conteúdo local. Leia o texto da confirmação antes de tocar. Não apague pastas do sistema nem desinstale algo só porque aparece na lista."],
          ["Confira cópias de segurança e lixeiras", "Excluir uma foto da Galeria pode apenas movê-la para uma lixeira e o espaço pode continuar ocupado. Confirme se há uma cópia de segurança que você consegue abrir e revise a lixeira do aplicativo antes de esvaziá-la. A remoção permanente pode não ter volta."],
        ],
        faqs: [
          ["Apagar uma foto sempre libera espaço na hora?", "Não. Muitos aplicativos mantêm itens na lixeira por um período. Confira a lixeira correspondente e só remova definitivamente depois de revisar o conteúdo."],
          ["Posso apagar uma pasta que não conheço?", "Evite. O nome pode pertencer a um aplicativo ou a uma cópia local importante. Use as Configurações, a Galeria ou o gerenciador de arquivos para identificar o conteúdo primeiro."],
        ],
      },
      id: {
        title: "Memori Android penuh? Kosongkan ruang tanpa menghapus foto",
        description: "Cara aman memeriksa penyimpanan Android, meninjau file besar, dan menjaga foto penting tetap tersimpan.",
        intro: "Peringatan penyimpanan penuh tidak menunjukkan file mana yang aman dihapus. Cari tahu kategori yang bertambah, lalu periksa item yang Anda kenali sebelum menghapus apa pun.",
        sections: [
          ["Periksa penyimpanan di Setelan", "Buka Setelan dan cari menu Penyimpanan. Susunannya berbeda menurut merek dan versi Android, jadi gunakan layar itu sebagai petunjuk, bukan perintah untuk menghapus. Periksa apakah video, unduhan, foto, atau aplikasi tertentu memakai ruang paling banyak."],
          ["Tinjau file besar satu per satu", "Mulai dari video, unduhan, dan dokumen lama di Galeri atau pengelola file. Buka pratinjau, periksa tanggal serta isinya, dan simpan file yang belum dapat Anda kenali. Nama atau ukuran yang sama tidak membuktikan bahwa dua file identik."],
          ["Bedakan cache dan data aplikasi", "Cache biasanya berisi file sementara, tetapi Hapus data dapat menghapus setelan, sesi, atau konten lokal. Baca pesan konfirmasi dengan teliti sebelum memilih. Jangan menghapus folder sistem atau aplikasi hanya karena muncul dalam daftar."],
          ["Periksa cadangan dan folder sampah", "Foto yang dihapus dari Galeri mungkin hanya dipindahkan ke folder sampah sehingga ruang belum langsung kosong. Pastikan cadangan dapat dibuka, lalu tinjau folder sampah aplikasi sebelum mengosongkannya. Penghapusan permanen mungkin tidak dapat dipulihkan."],
        ],
        faqs: [
          ["Apakah menghapus foto langsung mengosongkan ruang?", "Belum tentu. Banyak aplikasi menyimpan item di folder sampah untuk sementara. Periksa folder sampah yang sesuai dan hapus permanen hanya setelah meninjau isinya."],
          ["Bolehkah saya menghapus folder yang tidak dikenal?", "Sebaiknya jangan. Folder itu mungkin milik aplikasi atau berisi salinan lokal yang penting. Identifikasi isinya lewat Setelan, Galeri, atau pengelola file terlebih dahulu."],
        ],
      },
      es: {
        title: "¿Android lleno? Libera espacio sin borrar tus fotos",
        description: "Una guía segura para revisar el almacenamiento de Android, encontrar archivos grandes y proteger tus fotos importantes.",
        intro: "El aviso de almacenamiento lleno no indica qué archivos puedes eliminar. Primero descubre qué categoría creció y revisa los elementos que reconoces.",
        sections: [
          ["Comprueba el almacenamiento en Ajustes", "Abre Ajustes y busca Almacenamiento. Los menús cambian según la marca y la versión de Android; usa esa pantalla como referencia, no como una orden para borrar. Comprueba si ocupan más espacio los videos, las descargas, las fotos o una aplicación."],
          ["Revisa los archivos grandes uno por uno", "Empieza por videos, descargas y documentos antiguos en la Galería o el administrador de archivos. Abre cada vista previa, comprueba la fecha y el contenido, y conserva lo que no puedas identificar. Un nombre o tamaño parecido no demuestra que dos archivos sean copias."],
          ["No confundas la caché con los datos", "La caché suele guardar archivos temporales, pero Borrar datos puede quitar ajustes, sesiones o contenido local. Lee el mensaje de confirmación antes de continuar. No borres carpetas del sistema ni aplicaciones solo porque aparezcan en una lista."],
          ["Comprueba las copias y las papeleras", "Al borrar una foto de la Galería, quizá solo pase a una papelera y siga ocupando espacio. Confirma que puedes abrir la copia de seguridad y revisa la papelera de esa aplicación antes de vaciarla. El borrado permanente puede ser irreversible."],
        ],
        faqs: [
          ["¿Borrar una foto libera espacio inmediatamente?", "No siempre. Muchas aplicaciones guardan los elementos en la papelera durante un tiempo. Revisa la papelera correspondiente y elimina definitivamente solo después de comprobar su contenido."],
          ["¿Puedo borrar una carpeta que no conozco?", "Es mejor evitarlo. Puede pertenecer a una aplicación o contener una copia local importante. Identifica su contenido desde Ajustes, la Galería o el administrador de archivos."],
        ],
      },
      en: {
        title: "Android storage full? Free space without deleting photos",
        description: "A safe Android storage checklist to find large files, review what you recognize, and keep important photos.",
        intro: "A storage warning does not tell you which files are safe to remove. Find the category that grew, then review items you recognize before deleting anything.",
        sections: [
          ["Check storage in Settings", "Open Settings and look for Storage. Menus vary by Android version and device maker, so treat the screen as a map rather than a command to delete. Check whether videos, downloads, photos, or one app account for the increase."],
          ["Review large files one at a time", "Start with videos, downloads, and old documents in Gallery or a file manager. Open each preview, check its date and contents, and keep anything you cannot identify. Matching names or similar file sizes do not prove two files are copies."],
          ["Do not confuse cache with app data", "Cache usually holds temporary files, while Clear data can remove settings, sessions, or local content. Read the confirmation text before choosing. Do not remove system folders or an app just because it appears in a list."],
          ["Check backups and app trash", "Deleting a photo from Gallery may only move it to a trash folder, so storage may remain in use. Confirm that a backup opens, then review that app's trash before emptying it. Permanent removal may not be reversible."],
        ],
        faqs: [
          ["Does deleting a photo always free space right away?", "No. Many apps keep deleted items in a trash folder for a while. Check the matching app's trash and permanently remove items only after reviewing them."],
          ["Can I delete a folder I do not recognize?", "Avoid that. It may belong to an app or hold an important local copy. Identify its contents in Settings, Gallery, or a file manager first."],
        ],
      },
    },
    source: "android",
  },
  {
    key: "whatsapp",
    slugs: {
      pt: "midia-repetida-whatsapp", id: "media-whatsapp-berulang",
      es: "medios-repetidos-whatsapp", en: "repeated-whatsapp-media",
    },
    copy: {
      pt: {
        title: "Mídias repetidas do WhatsApp: como revisar sem perder arquivos",
        description: "Use o gerenciador de armazenamento do WhatsApp para revisar mídias grandes e repetidas sem apagar conversas ou arquivos importantes por engano.",
        intro: "Vídeos encaminhados e imagens salvas em mais de uma conversa podem se acumular. O próprio WhatsApp oferece uma tela para revisar o uso de armazenamento antes de excluir itens.",
        sections: [
          ["Abra Gerenciar armazenamento no WhatsApp", "No WhatsApp, procure Configurações > Armazenamento e dados > Gerenciar armazenamento. Os rótulos podem variar. A tela mostra itens grandes e mídias por conversa; use a visualização para reconhecer o conteúdo antes de selecionar."],
          ["Revise os arquivos encaminhados e maiores", "Comece por vídeos recebidos muitas vezes e por conversas que ocupam mais espaço. Confira cada miniatura e, se o aplicativo permitir, ordene por tamanho. Uma mensagem encaminhada pode parecer duplicada, mas ser a única cópia que alguém guardou."],
          ["Entenda onde cada cópia está guardada", "Excluir uma mídia pelo WhatsApp pode não apagar uma cópia salva na Galeria. Da mesma forma, limpar um arquivo visível na Galeria pode não remover todas as cópias de uma conversa. Confira os locais separadamente e não suponha que uma ação limpa tudo."],
          ["Use o WhatsApp para áreas que o Android não exibe", "O Android limita o acesso de outros aplicativos a pastas privadas. Se uma mídia não aparecer em um limpador de armazenamento, use o próprio Gerenciar armazenamento do WhatsApp. Não conceda acesso amplo nem apague pastas internas para contornar essa limitação."],
        ],
        faqs: [
          ["Apagar uma mídia no WhatsApp também apaga a da Galeria?", "Nem sempre. Uma cópia pode ter sido salva em outro local ou em outra conversa. Confira a Galeria e as conversas relevantes antes de considerar a revisão concluída."],
          ["Um limpador consegue ver todas as pastas do WhatsApp?", "Não necessariamente. O Android restringe o acesso a áreas privadas de outros aplicativos. Para conteúdo que não aparece na análise, use o gerenciador do próprio WhatsApp."],
        ],
      },
      id: {
        title: "Media WhatsApp berulang: cara meninjau tanpa kehilangan file",
        description: "Gunakan pengelola penyimpanan WhatsApp untuk meninjau media besar dan berulang sebelum menghapus file penting.",
        intro: "Video yang diteruskan dan gambar yang tersimpan di beberapa percakapan dapat menumpuk. WhatsApp menyediakan layar untuk meninjau pemakaian penyimpanan sebelum menghapus item.",
        sections: [
          ["Buka Kelola penyimpanan di WhatsApp", "Di WhatsApp, cari Setelan > Penyimpanan dan data > Kelola penyimpanan. Nama menu dapat berbeda. Layar tersebut menampilkan item besar dan media per percakapan; buka pratinjau agar Anda mengenali isinya sebelum memilih."],
          ["Tinjau file yang diteruskan dan berukuran besar", "Mulai dari video yang sering diterima dan percakapan yang memakai banyak ruang. Periksa setiap gambar dan urutkan menurut ukuran jika tersedia. Pesan yang diteruskan mungkin terlihat berulang, tetapi bisa menjadi satu-satunya salinan yang disimpan seseorang."],
          ["Pahami lokasi setiap salinan", "Menghapus media lewat WhatsApp belum tentu menghapus salinan yang tersimpan di Galeri. Sebaliknya, menghapus item dari Galeri mungkin tidak menghapus salinan di percakapan lain. Periksa setiap lokasi dan jangan menganggap satu tindakan membersihkan semuanya."],
          ["Gunakan WhatsApp untuk folder yang tidak terlihat Android", "Android membatasi akses aplikasi lain ke folder privat. Jika media tidak muncul di alat pembersih penyimpanan, gunakan Kelola penyimpanan milik WhatsApp. Jangan memberi akses luas atau menghapus folder internal untuk melewati batas ini."],
        ],
        faqs: [
          ["Apakah menghapus media di WhatsApp juga menghapusnya dari Galeri?", "Tidak selalu. Salinan mungkin tersimpan di lokasi lain atau percakapan lain. Periksa Galeri dan percakapan terkait sebelum selesai."],
          ["Bisakah alat pembersih melihat semua folder WhatsApp?", "Belum tentu. Android membatasi akses ke area privat aplikasi lain. Untuk media yang tidak terlihat, gunakan pengelola penyimpanan WhatsApp."],
        ],
      },
      es: {
        title: "Medios repetidos de WhatsApp: revísalos sin perder archivos",
        description: "Revisa los archivos grandes y repetidos desde el administrador de almacenamiento de WhatsApp antes de borrar medios importantes.",
        intro: "Los videos reenviados y las imágenes guardadas en varios chats se acumulan. WhatsApp incluye una pantalla para revisar el espacio antes de eliminar elementos.",
        sections: [
          ["Abre Administrar almacenamiento en WhatsApp", "En WhatsApp, busca Ajustes > Almacenamiento y datos > Administrar almacenamiento. Los nombres pueden variar. La pantalla muestra archivos grandes y medios por chat; abre la vista previa para reconocerlos antes de seleccionarlos."],
          ["Revisa los archivos reenviados y más grandes", "Empieza por los videos recibidos muchas veces y los chats que ocupan más. Comprueba cada miniatura y ordénala por tamaño si la opción está disponible. Un mensaje reenviado puede parecer repetido y ser, aun así, la única copia que alguien guardó."],
          ["Comprueba dónde está cada copia", "Borrar un medio desde WhatsApp no siempre elimina la copia guardada en la Galería. Del mismo modo, borrar algo visible en la Galería puede dejar copias en otros chats. Revisa cada ubicación por separado y no supongas que una acción limpia todo."],
          ["Usa WhatsApp para las carpetas privadas", "Android limita el acceso de otras aplicaciones a carpetas privadas. Si un medio no aparece en un limpiador, usa Administrar almacenamiento dentro de WhatsApp. No concedas acceso amplio ni borres carpetas internas para saltarte esa limitación."],
        ],
        faqs: [
          ["¿Borrar un medio en WhatsApp también borra el de la Galería?", "No siempre. Puede haber una copia en otro lugar o en otro chat. Revisa la Galería y las conversaciones pertinentes antes de terminar."],
          ["¿Un limpiador puede ver todas las carpetas de WhatsApp?", "No necesariamente. Android restringe el acceso a las áreas privadas de otras aplicaciones. Para los medios que no aparecen, usa el administrador de WhatsApp."],
        ],
      },
      en: {
        title: "Repeated WhatsApp media: review copies without losing files",
        description: "Use WhatsApp's storage manager to review large and repeated media before deleting anything you still need.",
        intro: "Forwarded videos and images saved in multiple chats can build up. WhatsApp has a storage screen that lets you review items before removing them.",
        sections: [
          ["Open Manage Storage in WhatsApp", "In WhatsApp, look for Settings > Storage and data > Manage storage. Labels can vary. The screen groups large items and media by chat; open a preview so you recognize each item before selecting it."],
          ["Review forwarded and largest files", "Start with videos received many times and chats that use the most space. Check each thumbnail and sort by size if the option is available. A forwarded message may look like a duplicate but still be the only copy someone kept."],
          ["Check where each copy lives", "Deleting media in WhatsApp may not remove a copy saved to Gallery. Likewise, removing a visible Gallery item may leave copies in other chats. Check each location separately instead of assuming one action removes every copy."],
          ["Use WhatsApp for private folders Android hides", "Android limits other apps' access to private app folders. If media does not appear in a storage cleaner, use WhatsApp's own Manage storage screen. Do not grant broad access or delete internal folders to work around that limit."],
        ],
        faqs: [
          ["Does deleting WhatsApp media also delete the Gallery copy?", "Not always. A copy may be saved elsewhere or appear in another chat. Check Gallery and relevant conversations before you finish."],
          ["Can a cleaner see every WhatsApp folder?", "Not necessarily. Android restricts access to other apps' private areas. Use WhatsApp's storage manager for media that is not visible elsewhere."],
        ],
      },
    },
    source: "whatsapp",
  },
  {
    key: "duplicates",
    slugs: {
      pt: "fotos-realmente-duplicadas", id: "foto-duplikat-android",
      es: "fotos-realmente-duplicadas", en: "truly-duplicate-photos-android",
    },
    copy: {
      pt: {
        title: "Fotos duplicadas no Android: confirme antes de remover",
        description: "Aprenda a distinguir cópias idênticas de fotos parecidas e revise cada imagem antes de liberar espaço no Android.",
        intro: "Uma sequência de fotos pode ter imagens quase iguais sem conter duplicatas. Compare o conteúdo e proteja a melhor cópia antes de remover qualquer arquivo.",
        sections: [
          ["Separe cópias idênticas de fotos parecidas", "Duas fotos com enquadramento semelhante podem ter foco, expressão ou detalhes diferentes. Uma duplicata exata é uma cópia igual byte a byte. Hash SHA-256 pode confirmar essa igualdade, mas não identifica qual foto parecida ficou melhor."],
          ["Não use nome ou tamanho como prova", "Arquivos podem ter nomes diferentes e ainda serem cópias, ou nomes iguais e conter imagens distintas. Tamanho igual também não basta. Abra as imagens em tamanho maior e compare resolução, data, enquadramento e detalhes que você quer preservar."],
          ["Revise o grupo e escolha o que manter", "Antes de selecionar uma cópia para remoção, confira a foto original, versões editadas e qualquer backup. Se estiver em dúvida, mantenha os arquivos. Não deixe uma seleção em massa apagar imagens sem a sua revisão."],
          ["Confirme a ação do Android e a lixeira", "Use a confirmação exibida pelo Android e verifique o destino da remoção. Um item pode ir para a lixeira em vez de desaparecer definitivamente. Só esvazie a lixeira depois de conferir que a foto preservada abre corretamente."],
        ],
        faqs: [
          ["Duas fotos do mesmo tamanho são duplicatas?", "Não. O tamanho não prova que o conteúdo é igual. Compare as imagens ou use uma verificação de hash exato e revise cada grupo."],
          ["SHA-256 encontra a foto mais nítida?", "Não. SHA-256 confirma se os arquivos são idênticos byte a byte. Ele não compara nitidez, composição ou valor sentimental de fotos parecidas."],
        ],
      },
      id: {
        title: "Foto duplikat di Android: pastikan sebelum menghapus",
        description: "Bedakan salinan yang identik dari foto yang mirip, lalu tinjau setiap gambar sebelum mengosongkan penyimpanan Android.",
        intro: "Rangkaian foto dapat terlihat mirip tanpa menjadi duplikat. Bandingkan isinya dan lindungi salinan terbaik sebelum menghapus file apa pun.",
        sections: [
          ["Bedakan salinan identik dan foto yang mirip", "Dua foto dengan komposisi serupa bisa memiliki fokus, ekspresi, atau detail berbeda. Duplikat persis adalah salinan yang sama byte demi byte. Hash SHA-256 dapat memastikan kesamaan itu, tetapi tidak memilih foto mirip yang paling bagus."],
          ["Jangan jadikan nama atau ukuran sebagai bukti", "Nama file bisa berbeda meski isinya sama, atau sama tetapi gambarnya berbeda. Ukuran yang sama juga tidak cukup. Buka gambar lebih besar dan bandingkan resolusi, tanggal, komposisi, serta detail yang ingin Anda simpan."],
          ["Tinjau grup dan pilih yang akan disimpan", "Sebelum memilih salinan untuk dihapus, periksa foto asli, hasil edit, dan cadangan. Jika ragu, simpan file tersebut. Jangan biarkan pemilihan massal menghapus gambar tanpa tinjauan Anda."],
          ["Konfirmasi tindakan Android dan folder sampah", "Gunakan konfirmasi yang ditampilkan Android dan periksa tujuan penghapusan. Item mungkin masuk ke folder sampah dan belum terhapus permanen. Kosongkan folder itu hanya setelah memastikan foto yang disimpan dapat dibuka."],
        ],
        faqs: [
          ["Apakah dua foto dengan ukuran file sama adalah duplikat?", "Tidak. Ukuran tidak membuktikan isi file sama. Bandingkan gambarnya atau gunakan pemeriksaan hash persis, lalu tinjau setiap grup."],
          ["Apakah SHA-256 menemukan foto paling tajam?", "Tidak. SHA-256 memastikan file sama byte demi byte. Metode ini tidak menilai ketajaman, komposisi, atau nilai pribadi foto yang mirip."],
        ],
      },
      es: {
        title: "Fotos duplicadas en Android: compruébalas antes de borrar",
        description: "Distingue las copias idénticas de las fotos parecidas y revisa cada imagen antes de liberar espacio en Android.",
        intro: "Una ráfaga puede incluir imágenes casi iguales que no son duplicados. Compara su contenido y protege la mejor copia antes de eliminar nada.",
        sections: [
          ["Distingue copias idénticas de fotos parecidas", "Dos fotos con un encuadre similar pueden cambiar en enfoque, expresión o detalles. Un duplicado exacto es una copia idéntica byte por byte. SHA-256 puede comprobar esa igualdad, pero no decide qué foto parecida es mejor."],
          ["No tomes el nombre o tamaño como prueba", "Los archivos pueden tener nombres distintos y ser copias, o compartir nombre y contener imágenes diferentes. El mismo tamaño tampoco basta. Abre las fotos y compara resolución, fecha, encuadre y los detalles que quieres conservar."],
          ["Revisa el grupo y decide qué guardar", "Antes de seleccionar una copia para borrar, comprueba la foto original, las versiones editadas y las copias de seguridad. Si tienes dudas, conserva los archivos. No permitas que una selección masiva elimine imágenes sin revisarlas."],
          ["Confirma la acción de Android y la papelera", "Usa la confirmación que muestra Android y comprueba dónde queda el archivo. Puede pasar a una papelera en vez de borrarse definitivamente. Vacíala solo cuando hayas confirmado que la foto conservada se abre correctamente."],
        ],
        faqs: [
          ["¿Dos fotos del mismo tamaño son duplicados?", "No. El tamaño no demuestra que el contenido sea igual. Compara las imágenes o verifica un hash exacto y revisa cada grupo."],
          ["¿SHA-256 encuentra la foto más nítida?", "No. SHA-256 confirma si los archivos son idénticos byte por byte. No mide nitidez, composición ni el valor personal de fotos parecidas."],
        ],
      },
      en: {
        title: "Duplicate photos on Android: verify before you remove them",
        description: "Tell byte-for-byte duplicate photos from similar shots, then review every image before freeing Android storage.",
        intro: "A burst of photos can look alike without containing duplicates. Compare the files and protect the copy you want before removing anything.",
        sections: [
          ["Separate exact copies from similar photos", "Two shots with a similar frame may differ in focus, expression, or detail. An exact duplicate is byte-for-byte identical. A SHA-256 hash can confirm that equality, but it cannot choose the best-looking similar photo."],
          ["Do not treat a name or file size as proof", "Files can have different names and still be copies, or share a name and contain different images. Matching size is not enough either. Open the photos and compare resolution, date, framing, and details you want to keep."],
          ["Review the group and choose what to keep", "Before selecting a copy for removal, check the original, edited versions, and any backup. Keep the files if you are unsure. Do not let a bulk selection remove photos you have not reviewed."],
          ["Confirm Android's action and check trash", "Use the confirmation Android shows and check where the item goes. It may move to a trash folder instead of disappearing permanently. Empty trash only after confirming that the retained photo opens."],
        ],
        faqs: [
          ["Are two photos with the same file size duplicates?", "No. File size does not prove equal content. Compare the images or verify an exact hash, then review every group."],
          ["Can SHA-256 find the sharpest photo?", "No. SHA-256 checks whether files are byte-for-byte identical. It does not rate sharpness, composition, or the personal value of similar photos."],
        ],
      },
    },
    source: "android",
  },
  {
    key: "videos",
    slugs: {
      pt: "encontrar-videos-grandes", id: "video-berukuran-besar",
      es: "encontrar-videos-grandes", en: "large-video-files-android",
    },
    copy: {
      pt: {
        title: "Como encontrar vídeos grandes que ocupam espaço no Android",
        description: "Encontre vídeos que ocupam mais espaço, confira cada arquivo e escolha com segurança o que manter no seu Android.",
        intro: "Um vídeo longo ou gravado em alta resolução pode ocupar mais espaço que muitas fotos. Veja como localizar os maiores arquivos sem apagar gravações importantes no impulso.",
        sections: [
          ["Procure vídeos nas Configurações e na Galeria", "A tela Armazenamento do Android mostra categorias que ajudam a orientar a busca. Depois, abra a Galeria ou um gerenciador de arquivos e procure a lista de vídeos. Se houver ordenação por tamanho, comece pelos maiores; os menus variam entre aparelhos."],
          ["Confira duração, data e conteúdo", "Abra cada vídeo ou a miniatura e veja se a gravação é importante, se existe uma versão editada e quando foi criada. Mensagens encaminhadas podem guardar cópias repetidas. Não use somente o tamanho para decidir se um vídeo é dispensável."],
          ["Faça uma cópia e valide antes de converter", "Se quiser reduzir o tamanho, escolha uma ferramenta confiável e guarde o original até verificar a cópia. Compare se ela abre, mantém o trecho e a qualidade desejados e ocupa menos espaço. Nem todo aparelho ou formato oferece a mesma opção de conversão."],
          ["Remova somente depois de revisar", "Se decidir apagar, confirme no diálogo do Android e veja se o arquivo foi para uma lixeira. A lixeira ainda pode ocupar espaço. Esvazie-a apenas depois de conferir uma cópia de segurança que você consegue reproduzir."],
        ],
        faqs: [
          ["Um vídeo maior tem sempre qualidade melhor?", "Não. O tamanho depende de duração, resolução, taxa de quadros e compressão. Abra o arquivo e confira a qualidade antes de manter ou substituir uma cópia."],
          ["Posso apagar o original depois de comprimir?", "Só depois de testar a cópia e confirmar que ela tem o trecho, o som e a qualidade necessários. Mantenha o original até essa verificação terminar."],
        ],
      },
      id: {
        title: "Cara menemukan video besar yang memenuhi penyimpanan Android",
        description: "Temukan video yang memakai banyak ruang, periksa setiap file, dan pilih dengan aman apa yang perlu disimpan.",
        intro: "Video panjang atau beresolusi tinggi dapat memakai ruang lebih besar daripada banyak foto. Temukan file terbesar tanpa terburu-buru menghapus rekaman penting.",
        sections: [
          ["Cari video melalui Setelan dan Galeri", "Layar Penyimpanan Android menunjukkan kategori yang dapat membantu pencarian. Lalu buka Galeri atau pengelola file dan lihat daftar video. Jika tersedia pengurutan berdasarkan ukuran, mulai dari file terbesar; menu dapat berbeda di tiap perangkat."],
          ["Periksa durasi, tanggal, dan isi", "Buka video atau pratinjaunya dan periksa apakah rekaman itu penting, memiliki versi edit, serta kapan dibuat. Pesan yang diteruskan bisa menyimpan salinan berulang. Jangan memutuskan hanya berdasarkan ukuran file."],
          ["Simpan salinan dan periksa sebelum mengonversi", "Jika ingin mengecilkan file, gunakan alat tepercaya dan simpan video asli sampai hasilnya diperiksa. Pastikan salinan dapat dibuka, memiliki bagian dan kualitas yang diinginkan, serta berukuran lebih kecil. Pilihan konversi berbeda menurut perangkat dan format."],
          ["Hapus hanya setelah meninjau", "Jika memilih menghapus, konfirmasikan melalui dialog Android dan periksa apakah file masuk ke folder sampah. Folder sampah masih dapat memakai ruang. Kosongkan hanya setelah memastikan cadangan dapat diputar."],
        ],
        faqs: [
          ["Apakah video yang lebih besar selalu lebih bagus?", "Tidak. Ukuran dipengaruhi durasi, resolusi, kecepatan bingkai, dan kompresi. Buka file dan periksa kualitas sebelum menyimpan atau mengganti salinan."],
          ["Bolehkah video asli dihapus setelah dikompres?", "Tunggu sampai salinan diuji dan bagian, suara, serta kualitasnya sesuai. Simpan video asli hingga pemeriksaan selesai."],
        ],
      },
      es: {
        title: "Cómo encontrar videos grandes que ocupan espacio en Android",
        description: "Localiza los videos que más espacio ocupan, revisa cada archivo y decide con seguridad qué conservar.",
        intro: "Un video largo o de alta resolución puede ocupar más espacio que muchas fotos. Encuentra los archivos grandes sin borrar grabaciones importantes por impulso.",
        sections: [
          ["Busca videos en Ajustes y en la Galería", "La pantalla Almacenamiento de Android muestra categorías que orientan la búsqueda. Después abre la Galería o el administrador de archivos y consulta los videos. Si puedes ordenarlos por tamaño, empieza por los mayores; los menús cambian según el equipo."],
          ["Comprueba duración, fecha y contenido", "Abre cada video o su vista previa y comprueba si la grabación es importante, si existe una versión editada y cuándo se creó. Los mensajes reenviados pueden guardar copias. No decidas si borrarlo solo por su tamaño."],
          ["Guarda una copia y compruébala antes de convertir", "Si quieres reducir el tamaño, usa una herramienta de confianza y conserva el original hasta revisar la copia. Comprueba que se abre, mantiene el fragmento y la calidad que necesitas y ocupa menos. Las opciones dependen del dispositivo y del formato."],
          ["Elimina solo después de revisar", "Si decides borrar, confirma el diálogo de Android y comprueba si el video pasa a una papelera. Esa papelera puede seguir ocupando espacio. Vacíala solo después de verificar que puedes reproducir la copia de seguridad."],
        ],
        faqs: [
          ["¿Un video más grande siempre tiene mejor calidad?", "No. El tamaño depende de la duración, resolución, fotogramas por segundo y compresión. Ábrelo y comprueba su calidad antes de conservar o sustituir una copia."],
          ["¿Puedo borrar el original después de comprimirlo?", "Hazlo solo después de probar la copia y confirmar que conserva el fragmento, el audio y la calidad necesarios. Mantén el original hasta terminar esa revisión."],
        ],
      },
      en: {
        title: "How to find large videos taking up Android storage",
        description: "Find the videos using the most space, inspect each file, and decide safely which recordings to keep.",
        intro: "A long or high-resolution video can take more room than many photos. Find large files without rushing to delete recordings you care about.",
        sections: [
          ["Look for videos in Settings and Gallery", "Android's Storage screen shows categories that can guide your search. Then open Gallery or a file manager and view its video list. If sorting by size is available, start with the largest files; menus differ across devices."],
          ["Check duration, date, and content", "Open each video or preview and check whether it matters, whether an edited copy exists, and when it was made. Forwarded messages can leave repeated copies. Do not decide whether to delete a video from its size alone."],
          ["Keep a copy and verify it before converting", "If you want a smaller file, use a trusted tool and keep the original until you have checked the result. Confirm it opens, retains the section and quality you need, and uses less space. Conversion options vary by device and format."],
          ["Remove a video only after review", "If you choose to delete it, confirm Android's dialog and check whether it went to a trash folder. Trash may still use storage. Empty it only after confirming that a backup copy plays."],
        ],
        faqs: [
          ["Does a larger video always have better quality?", "No. File size depends on duration, resolution, frame rate, and compression. Open it and check quality before keeping or replacing a copy."],
          ["Can I delete the original after compression?", "Only after testing the copy and confirming that its footage, audio, and quality are right. Keep the original until that review is complete."],
        ],
      },
    },
    source: "android",
  },
  {
    key: "trash",
    slugs: {
      pt: "lixeira-oculta-android", id: "folder-sampah-tersembunyi",
      es: "papelera-oculta-android", en: "hidden-trash-android",
    },
    copy: {
      pt: {
        title: "Lixeira oculta no Android: onde procurar antes de apagar",
        description: "Galeria, Google Fotos e gerenciadores de arquivos podem ter lixeiras separadas. Veja onde revisar itens antes de removê-los de vez.",
        intro: "Apagar um arquivo pode apenas movê-lo para a lixeira do aplicativo. Como cada app mantém seu próprio espaço de itens excluídos, o armazenamento pode continuar ocupado até você revisar o lugar certo.",
        sections: [
          ["Confira a lixeira do aplicativo usado", "Abra o menu da Galeria e procure Lixeira ou Itens excluídos. No Google Fotos, verifique a Lixeira da conta correta. Alguns gerenciadores de arquivos também têm uma lixeira própria. O nome e o local mudam por aplicativo e versão."],
          ["Entenda a diferença entre cópia local e backup", "Uma foto pode existir no telefone e na nuvem. Antes de usar Liberar espaço ou apagar uma cópia local, confirme no serviço de fotos que o backup terminou e que você consegue abrir a imagem. Apagar da nuvem pode afetar outros dispositivos sincronizados."],
          ["Revise cada item antes de esvaziar", "Veja miniaturas, datas e conversas associadas. Se houver dúvida, restaure o item ou mantenha-o. Esvaziar a lixeira pode apagar permanentemente e não há garantia de recuperação depois."],
          ["Não espere que uma única limpeza alcance todas as lixeiras", "A lixeira da Galeria, do Google Fotos e do gerenciador de arquivos não é necessariamente compartilhada. Revise cada aplicativo separadamente. Ferramentas de análise de armazenamento não substituem a tela de lixeira de outro app."],
        ],
        faqs: [
          ["Uma lixeira única apaga tudo do telefone?", "Não. Aplicativos diferentes podem manter suas próprias lixeiras e cópias locais ou na nuvem. Confira cada aplicativo antes de esvaziar qualquer uma."],
          ["Esvaziar a lixeira pode ser desfeito?", "Em geral, a remoção permanente não pode ser desfeita pelo aplicativo. Confirme os itens e o backup antes de esvaziar."],
        ],
      },
      id: {
        title: "Folder sampah tersembunyi di Android: periksa sebelum menghapus",
        description: "Galeri, Google Foto, dan pengelola file dapat memiliki folder sampah terpisah. Pelajari tempat meninjau item sebelum menghapus permanen.",
        intro: "File yang dihapus mungkin hanya dipindahkan ke folder sampah aplikasi. Setiap aplikasi dapat menyimpan item terhapus di tempat berbeda, sehingga ruang tetap terpakai sampai folder yang tepat diperiksa.",
        sections: [
          ["Periksa folder sampah aplikasi yang digunakan", "Buka menu Galeri dan cari Sampah atau Item terhapus. Di Google Foto, periksa folder Sampah pada akun yang benar. Beberapa pengelola file juga punya folder sendiri. Nama dan lokasinya berbeda menurut aplikasi dan versi."],
          ["Pahami perbedaan salinan lokal dan cadangan", "Foto dapat tersimpan di ponsel dan cloud. Sebelum memilih Kosongkan ruang atau menghapus salinan lokal, pastikan pencadangan selesai dan foto bisa dibuka di layanan foto. Penghapusan dari cloud dapat memengaruhi perangkat lain yang tersinkron."],
          ["Tinjau setiap item sebelum mengosongkan", "Periksa pratinjau, tanggal, dan percakapan terkait. Jika ragu, pulihkan item atau simpan. Mengosongkan folder sampah dapat menghapus permanen dan pemulihan belum tentu tersedia."],
          ["Jangan anggap satu pembersihan menjangkau semua folder sampah", "Folder sampah Galeri, Google Foto, dan pengelola file belum tentu sama. Tinjau setiap aplikasi secara terpisah. Alat analisis penyimpanan tidak menggantikan layar folder sampah aplikasi lain."],
        ],
        faqs: [
          ["Apakah satu folder sampah menghapus semuanya dari ponsel?", "Tidak. Aplikasi dapat menyimpan folder sampah serta salinan lokal atau cloud secara terpisah. Periksa setiap aplikasi sebelum mengosongkan."],
          ["Bisakah folder sampah yang dikosongkan dikembalikan?", "Penghapusan permanen umumnya tidak dapat dibatalkan melalui aplikasi. Pastikan item dan cadangannya sebelum mengosongkan."],
        ],
      },
      es: {
        title: "Papelera oculta en Android: dónde revisar antes de borrar",
        description: "La Galería, Google Fotos y los administradores de archivos pueden tener papeleras separadas. Revísalas antes de borrar definitivamente.",
        intro: "Al borrar un archivo, quizá solo pase a la papelera de una aplicación. Cada app puede guardar lo eliminado en un lugar distinto y seguir ocupando espacio hasta que revises la papelera correcta.",
        sections: [
          ["Busca la papelera de la aplicación que usaste", "Abre el menú de la Galería y busca Papelera o Elementos eliminados. En Google Fotos, revisa la papelera de la cuenta correcta. Algunos administradores de archivos tienen otra propia. El nombre y la ubicación varían según la app y su versión."],
          ["Distingue una copia local de una copia de seguridad", "Una foto puede estar en el teléfono y en la nube. Antes de usar Liberar espacio o borrar la copia local, confirma que la copia de seguridad terminó y que puedes abrir la imagen en el servicio. Borrar de la nube puede afectar a otros dispositivos sincronizados."],
          ["Revisa cada elemento antes de vaciar", "Comprueba las miniaturas, fechas y chats relacionados. Si tienes dudas, restaura el elemento o consérvalo. Vaciar la papelera puede eliminarlo definitivamente y quizá no puedas recuperarlo."],
          ["No esperes que una sola limpieza vacíe todas las papeleras", "La papelera de la Galería, Google Fotos y el administrador de archivos no tiene por qué ser la misma. Revisa cada aplicación por separado. Un análisis de almacenamiento no sustituye la papelera de otra app."],
        ],
        faqs: [
          ["¿Una sola papelera elimina todo del teléfono?", "No. Cada aplicación puede mantener su papelera y copias locales o en la nube por separado. Revisa cada app antes de vaciar cualquiera."],
          ["¿Se puede deshacer el vaciado de la papelera?", "Por lo general, la eliminación permanente no se puede deshacer desde la aplicación. Comprueba los elementos y la copia de seguridad antes de vaciarla."],
        ],
      },
      en: {
        title: "Hidden trash on Android: where to check before deleting",
        description: "Gallery, Google Photos, and file managers may have separate trash folders. Review each one before permanent removal.",
        intro: "Deleting a file may only move it to an app's trash. Since apps can keep deleted items in separate places, storage may remain in use until you review the right folder.",
        sections: [
          ["Check the trash for the app you used", "Open Gallery's menu and look for Trash or Recently deleted. In Google Photos, check Trash for the correct account. Some file managers have their own trash too. Names and locations vary by app and version."],
          ["Know the difference between a local copy and backup", "A photo can exist on your phone and in the cloud. Before using Free up space or deleting a local copy, confirm the backup finished and that you can open the image in the photo service. Deleting from cloud storage may affect synced devices."],
          ["Review every item before emptying trash", "Check thumbnails, dates, and related chats. Restore or keep an item if you are unsure. Emptying trash may remove files permanently, with no promise that the app can recover them."],
          ["Do not expect one cleanup to reach every trash folder", "Gallery, Google Photos, and a file manager may use separate trash. Review each app individually. A storage analysis tool does not replace another app's trash screen."],
        ],
        faqs: [
          ["Does one trash folder clear everything on the phone?", "No. Apps may keep separate trash folders and local or cloud copies. Check each app before emptying any of them."],
          ["Can emptying trash be undone?", "Permanent removal usually cannot be undone inside the app. Confirm the items and backup before emptying it."],
        ],
      },
    },
    source: "photos",
  },
];

const sourceUrls = {
  android: {
    pt: "https://support.google.com/android/answer/7431795?hl=pt-BR",
    id: "https://support.google.com/android/answer/7431795?hl=id",
    es: "https://support.google.com/android/answer/7431795?hl=es",
    en: "https://support.google.com/android/answer/7431795?hl=en",
  },
  whatsapp: {
    pt: "https://faq.whatsapp.com/5503646096388294/?cms_platform=android&locale=pt_BR",
    id: "https://faq.whatsapp.com/5503646096388294/?cms_platform=android&locale=id",
    es: "https://faq.whatsapp.com/5503646096388294/?cms_platform=android&locale=es",
    en: "https://faq.whatsapp.com/5503646096388294/?cms_platform=android&locale=en_US",
  },
  photos: {
    pt: "https://support.google.com/photos/answer/6128858?co=GENIE.Platform%3DAndroid&hl=pt-BR",
    id: "https://support.google.com/photos/answer/6128858?co=GENIE.Platform%3DAndroid&hl=id",
    es: "https://support.google.com/photos/answer/6128858?co=GENIE.Platform%3DAndroid&hl=es",
    en: "https://support.google.com/photos/answer/6128858?co=GENIE.Platform%3DAndroid&hl=en",
  },
};

function escapeHtml(value) {
  return String(value).replace(/[&<>"]/g, (char) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;",
  })[char]);
}

function pageUrl(localeKey, topic) {
  return site + "/guides/" + locales[localeKey].code + "/" + topic.slugs[localeKey] + "/";
}

function renderPage(localeKey, topic, topicIndex) {
  const locale = locales[localeKey];
  const copy = topic.copy[localeKey];
  const canonical = pageUrl(localeKey, topic);
  const alternates = Object.keys(locales).map((key) =>
    '<link rel="alternate" hreflang="' + locales[key].hreflang + '" href="' + pageUrl(key, topic) + '">',
  ).join("\n  ");
  const faqEntities = copy.faqs.map((item) => ({
    "@type": "Question",
    name: item[0],
    acceptedAnswer: { "@type": "Answer", text: item[1] },
  }));
  const articleJson = {
    "@context": "https://schema.org",
    "@type": "Article",
    headline: copy.title,
    description: copy.description,
    inLanguage: locale.hreflang,
    datePublished: today,
    dateModified: today,
    mainEntityOfPage: canonical,
    author: { "@type": "Organization", name: "Midiastore" },
    publisher: { "@type": "Organization", name: "Midiastore" },
  };
  const faqJson = {
    "@context": "https://schema.org",
    "@type": "FAQPage",
    mainEntity: faqEntities,
  };
  const breadcrumbJson = {
    "@context": "https://schema.org",
    "@type": "BreadcrumbList",
    itemListElement: [
      { "@type": "ListItem", position: 1, name: "Midiastore", item: site + "/" },
      { "@type": "ListItem", position: 2, name: "Android storage guides", item: site + "/guides/" },
      { "@type": "ListItem", position: 3, name: copy.title, item: canonical },
    ],
  };
  const sections = copy.sections.map((section, index) =>
    "<section><h2>" + escapeHtml(section[0]) + "</h2><p>" + escapeHtml(section[1]) + "</p></section>",
  ).join("\n");
  const questions = copy.faqs.map((item) =>
    "<section><h3>" + escapeHtml(item[0]) + "</h3><p>" + escapeHtml(item[1]) + "</p></section>",
  ).join("\n");
  const related = topics.filter((_, index) => index !== topicIndex).map((other) =>
    '<li><a href="/guides/' + locale.code + "/" + other.slugs[localeKey] + '/">' +
    escapeHtml(other.copy[localeKey].title) + "</a></li>",
  ).join("\n");
  const languageLinks = Object.keys(locales).map((key) => {
    const target = pageUrl(key, topic);
    const label = locales[key].label;
    return key === localeKey
      ? "<li><span aria-current=\"page\">" + escapeHtml(label) + "</span></li>"
      : '<li><a href="' + target + '">' + escapeHtml(label) + "</a></li>";
  }).join("\n");
  const source = sourceUrls[topic.source][localeKey];
  const sourceLabel = topic.source === "whatsapp" ? "WhatsApp Help Center" :
    topic.source === "photos" ? "Google Photos Help" : "Android Help";
  const playUrl = locale.playUrl + "-" + topic.slugs[localeKey];
  const articleJsonText = JSON.stringify(articleJson).replace(/</g, "\\u003c");
  const faqJsonText = JSON.stringify(faqJson).replace(/</g, "\\u003c");
  const breadcrumbJsonText = JSON.stringify(breadcrumbJson).replace(/</g, "\\u003c");

  return [
    "<!doctype html>",
    '<html lang="' + locale.htmlLang + '">',
    "<head>",
    '  <meta charset="utf-8">',
    '  <meta name="viewport" content="width=device-width, initial-scale=1">',
    '  <meta name="theme-color" content="#000000">',
    '  <meta name="robots" content="index,follow,max-image-preview:large">',
    '  <meta name="midiastore-guide-batch" content="round-2">',
    "  <title>" + escapeHtml(copy.title) + " | Midiastore</title>",
    '  <meta name="description" content="' + escapeHtml(copy.description) + '">',
    '  <link rel="canonical" href="' + canonical + '">',
    "  " + alternates,
    '  <link rel="alternate" hreflang="x-default" href="' + pageUrl("en", topic) + '">',
    '  <meta property="og:type" content="article">',
    '  <meta property="og:site_name" content="Midiastore">',
    '  <meta property="og:title" content="' + escapeHtml(copy.title) + '">',
    '  <meta property="og:description" content="' + escapeHtml(copy.description) + '">',
    '  <meta property="og:url" content="' + canonical + '">',
    '  <meta property="og:locale" content="' + locale.ogLocale + '">',
    '  <meta property="og:image" content="' + site + '/og-banner.png">',
    '  <meta property="og:image:alt" content="Midiastore Android storage guide">',
    '  <meta name="twitter:card" content="summary">',
    '  <meta name="twitter:title" content="' + escapeHtml(copy.title) + '">',
    '  <meta name="twitter:description" content="' + escapeHtml(copy.description) + '">',
    '  <meta name="twitter:image" content="' + site + '/og-banner.png">',
    '  <script type="application/ld+json">' + articleJsonText + "</script>",
    '  <script type="application/ld+json">' + faqJsonText + "</script>",
    '  <script type="application/ld+json">' + breadcrumbJsonText + "</script>",
    "  <style>",
    "    :root{color-scheme:dark;--bg:#000;--panel:#1C1C1E;--text:#F5F5F7;--muted:#B4B4BA;--blue:#0A84FF;--line:#333336}",
    "    *{box-sizing:border-box}",
    "    body{margin:0;background:var(--bg);color:var(--text);font:16px/1.7 system-ui,-apple-system,\"Segoe UI\",sans-serif}",
    "    header,main,footer{width:min(820px,calc(100% - 36px));margin:auto}",
    "    header{padding:18px 0;border-bottom:1px solid var(--line)}",
    "    header a,footer a{color:var(--text);text-decoration:none;font-weight:700}",
    "    main{padding:34px 0 52px}",
    "    h1{font-size:clamp(2rem,6vw,3.1rem);line-height:1.13;letter-spacing:-.035em;margin:12px 0}",
    "    h2{font-size:1.25rem;line-height:1.3;margin:28px 0 8px}",
    "    h3{font-size:1.05rem;margin:20px 0 4px}",
    "    p{color:var(--muted);margin:8px 0 14px}",
    "    a{color:#58A6FF}",
    "    nav ul{display:flex;flex-wrap:wrap;gap:8px 18px;list-style:none;padding:0}",
    "    .eyebrow{color:#58A6FF;font-size:.82rem;font-weight:700;text-transform:uppercase;letter-spacing:.06em}",
    "    .cta{display:inline-block;background:var(--blue);color:white;padding:13px 18px;border-radius:12px;text-decoration:none;font-weight:700;margin:12px 0}",
    "    .note,.faq,.related{background:var(--panel);border:1px solid var(--line);border-radius:14px;padding:16px;margin-top:22px}",
    "    .crumbs{font-size:.9rem}",
    "    footer{border-top:1px solid var(--line);padding:22px 0 34px}",
    "    @media(prefers-reduced-motion:reduce){*{scroll-behavior:auto}}",
    "  </style>",
    "</head>",
    "<body>",
    '  <header><a href="/">' + escapeHtml("Midiastore") + "</a></header>",
    "  <main>",
    '    <nav class="crumbs" aria-label="Breadcrumb"><a href="/">' + escapeHtml(locale.home) + '</a> / <a href="/guides/">' + escapeHtml("Android storage guides") + "</a></nav>",
    '    <p class="eyebrow">' + escapeHtml(locale.read) + "</p>",
    "    <h1>" + escapeHtml(copy.title) + "</h1>",
    "    <p>" + escapeHtml(copy.intro) + "</p>",
    '    <a class="cta" href="' + playUrl + '">' + escapeHtml(locale.cta) + "</a>",
    "    " + sections,
    '    <section class="note"><h2>' + escapeHtml(locale.sources) + '</h2><p><a href="' + escapeHtml(source) + '" rel="noopener noreferrer">' + sourceLabel + "</a></p></section>",
    '    <section class="faq"><h2>' + escapeHtml(locale.faq) + "</h2>" + questions + "</section>",
    '    <nav class="related" aria-label="' + escapeHtml(locale.related) + '"><h2>' + escapeHtml(locale.related) + "</h2><ul>" + related + "</ul></nav>",
    '    <nav class="related" aria-label="' + escapeHtml(locale.languages) + '"><h2>' + escapeHtml(locale.languages) + "</h2><ul>" + languageLinks + "</ul></nav>",
    "    <a class=\"cta\" href=\"" + playUrl + "\">" + escapeHtml(locale.cta) + "</a>",
    "  </main>",
    '  <footer><a href="/">' + escapeHtml("Midiastore") + "</a></footer>",
    "</body>",
    "</html>",
    "",
  ].join("\n");
}

function renderHub() {
  const grouped = Object.keys(locales).map((localeKey) => {
    const locale = locales[localeKey];
    const links = topics.map((topic) =>
      '<li><a href="/guides/' + locale.code + "/" + topic.slugs[localeKey] + '/">' +
      escapeHtml(topic.copy[localeKey].title) + "</a></li>",
    ).join("\n");
    return '<section><h2>' + escapeHtml(locale.label) + '</h2><ul>' + links + "</ul></section>";
  }).join("\n");
  return [
    "<!doctype html>",
    '<html lang="en">',
    "<head>",
    '  <meta charset="utf-8">',
    '  <meta name="viewport" content="width=device-width, initial-scale=1">',
    '  <meta name="robots" content="index,follow">',
    "  <title>20 Android storage guides in four languages | Midiastore</title>",
    '  <meta name="description" content="Practical guides in Portuguese, Indonesian, Spanish, and English for Android storage, WhatsApp media, duplicate photos, large videos, and trash folders.">',
    '  <link rel="canonical" href="' + site + '/guides/round-2/">',
    '  <meta property="og:type" content="website">',
    '  <meta property="og:title" content="Android storage guides | Midiastore">',
    '  <meta property="og:description" content="20 practical Android storage guides in four languages.">',
    '  <meta property="og:url" content="' + site + '/guides/round-2/">',
    "  <style>body{margin:0;background:#000;color:#F5F5F7;font:16px/1.7 system-ui,sans-serif}main{max-width:820px;margin:auto;padding:28px 18px 60px}section{background:#1C1C1E;border:1px solid #333336;border-radius:14px;padding:18px;margin:18px 0}a{color:#58A6FF}li{margin:8px 0}</style>",
    "</head>",
    "<body><main>",
    '<p><a href="/guides/">All Android storage guides</a></p>',
    "<h1>20 practical Android storage guides</h1>",
    "<p>Five guides in each language: Portuguese (Brazil), Indonesian, Spanish, and English.</p>",
    grouped,
    '<p><a href="' + play + '">View Midiastore on Google Play</a></p>',
    "</main></body></html>",
    "",
  ].join("\n");
}

function updateSitemap(urls) {
  if (!fs.existsSync(sitemapPath)) throw new Error("Sitemap not found: " + sitemapPath);
  let xml = fs.readFileSync(sitemapPath, "utf8");
  const added = [];
  for (const url of urls) {
    if (xml.includes("<loc>" + url + "</loc>")) continue;
    added.push(
      "  <url>\n" +
      "    <loc>" + url + "</loc>\n" +
      "    <lastmod>" + today + "</lastmod>\n" +
      "    <changefreq>monthly</changefreq>\n" +
      "    <priority>0.7</priority>\n" +
      "  </url>",
    );
  }
  if (added.length) {
    if (!xml.includes("</urlset>")) throw new Error("Sitemap has no closing urlset element");
    xml = xml.replace("</urlset>", added.join("\n") + "\n</urlset>");
    fs.writeFileSync(sitemapPath, xml, "utf8");
  }
  return { added: added.length, total: (xml.match(/<loc>/g) || []).length };
}

function updateGuideHub() {
  const hubPath = path.join(guidesDir, "index.html");
  if (!fs.existsSync(hubPath)) throw new Error("Existing guides hub not found");
  let html = fs.readFileSync(hubPath, "utf8");
  html = html.replace(/<title>[^<]*<\/title>/i, "<title>Android Storage Guides | Midiastore</title>");
  html = html.replace(/<meta name="description" content="[^"]*"/i,
    '<meta name="description" content="Practical Android storage guides for full phones, large files, duplicate media, WhatsApp and hidden trash."');
  if (!html.includes('href="/guides/round-2/"')) {
    const section = '<section class="card"><h2>20 new guides in four languages</h2><p>Step-by-step help for full Android storage, repeated WhatsApp media, duplicate photos, large videos and app trash.</p><p><a href="/guides/round-2/">Browse the 20 new practical guides</a></p></section>';
    if (html.includes("</main>")) html = html.replace("</main>", section + "\n</main>");
    else if (html.includes("</body>")) html = html.replace("</body>", section + "\n</body>");
    else throw new Error("Could not find insertion point in guides hub");
  }
  fs.writeFileSync(hubPath, html, "utf8");
}

function updateLlmsTxt(urls) {
  const file = path.join(docsDir, "llms.txt");
  if (!fs.existsSync(file)) return;
  const marker = "## Programmatic storage guides — round 2";
  let text = fs.readFileSync(file, "utf8");
  const existing = text.indexOf(marker);
  if (existing >= 0) text = text.slice(0, existing).trimEnd();
  const block = [
    "",
    "",
    marker,
    "- Index: " + site + "/guides/round-2/",
    ...urls.map((url) => "- " + url),
    "",
  ].join("\n");
  fs.writeFileSync(file, text.trimEnd() + block, "utf8");
}

function expectedUrls() {
  const urls = [];
  for (const topic of topics) {
    for (const localeKey of Object.keys(locales)) urls.push(pageUrl(localeKey, topic));
  }
  return urls;
}

export const round2GuideUrls = expectedUrls();

function verify() {
  const errors = [];
  const urls = expectedUrls();
  for (const topic of topics) {
    for (const localeKey of Object.keys(locales)) {
      const file = path.join(guidesDir, locales[localeKey].code, topic.slugs[localeKey], "index.html");
      if (!fs.existsSync(file)) {
        errors.push("Missing page: " + file);
        continue;
      }
      const html = fs.readFileSync(file, "utf8");
      const expectedCanonical = pageUrl(localeKey, topic);
      if (!html.includes('<link rel="canonical" href="' + expectedCanonical + '">')) errors.push("Canonical mismatch: " + expectedCanonical);
      if (!html.includes('href="' + playUrlFor(localeKey, topic) + '"')) errors.push("Missing direct Play CTA: " + expectedCanonical);
      if (!html.includes('name="description" content="')) errors.push("Missing meta description: " + expectedCanonical);
      if (!html.includes('property="og:title"') || !html.includes('name="twitter:card"')) errors.push("Missing social meta tags: " + expectedCanonical);
      if (!html.includes('hreflang="x-default"')) errors.push("Missing x-default hreflang: " + expectedCanonical);
      if (!html.includes('application/ld+json')) errors.push("Missing structured data: " + expectedCanonical);
      const scripts = [...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)];
      for (const script of scripts) {
        try { JSON.parse(script[1]); } catch { errors.push("Invalid JSON-LD: " + expectedCanonical); }
      }
      const words = html.replace(/<[^>]+>/g, " ").replace(/&[a-z]+;/gi, " ").trim().split(/\s+/).length;
      if (words < 170) errors.push("Guide content is too short (" + words + " words): " + expectedCanonical);
      if (html.includes("6.9 MB") || html.includes("6,9 MB") || html.includes("TODO")) errors.push("Stale or placeholder claim: " + expectedCanonical);
    }
  }
  const sitemap = fs.existsSync(sitemapPath) ? fs.readFileSync(sitemapPath, "utf8") : "";
  for (const url of urls.concat(site + "/guides/round-2/")) {
    if (!sitemap.includes("<loc>" + url + "</loc>")) errors.push("Missing sitemap URL: " + url);
  }
  const hubFile = path.join(guidesDir, "round-2", "index.html");
  if (!fs.existsSync(hubFile)) errors.push("Missing round 2 index page");
  else {
    const hub = fs.readFileSync(hubFile, "utf8");
    for (const url of urls) {
      if (!hub.includes(url.replace(site, ""))) errors.push("Missing guide from round 2 index: " + url);
    }
  }
  if (errors.length) {
    console.error("SEO Round 2 verification failed:");
    for (const error of errors) console.error("- " + error);
    process.exitCode = 1;
    return;
  }
  console.log(JSON.stringify({
    ok: true,
    pages: urls.length,
    byLocale: Object.fromEntries(Object.keys(locales).map((key) => [
      locales[key].code,
      topics.length,
    ])),
    sitemapUrls: (sitemap.match(/<loc>/g) || []).length,
  }, null, 2));
}

function playUrlFor(localeKey, topic) {
  return locales[localeKey].playUrl + "-" + topic.slugs[localeKey];
}

async function verifyLive() {
  const urls = expectedUrls();
  const results = [];
  for (let start = 0; start < urls.length; start += 5) {
    const batch = urls.slice(start, start + 5);
    const checked = await Promise.all(batch.map(async (url) => {
      try {
        const response = await fetch(url, { redirect: "follow", signal: AbortSignal.timeout(15000) });
        const html = await response.text();
        const canonical = html.match(/<link rel="canonical" href="([^"]+)"/i)?.[1];
        return {
          url,
          status: response.status,
          canonicalMatches: canonical === url,
          hasPlayCta: html.includes("https://play.google.com/store/apps/details?id=com.rdf112.midiastore"),
        };
      } catch (error) {
        return { url, error: error.message };
      }
    }));
    results.push(...checked);
  }
  const sitemapResponse = await fetch(site + "/sitemap.xml", {
    redirect: "follow",
    signal: AbortSignal.timeout(15000),
  });
  const sitemap = await sitemapResponse.text();
  const failures = results.filter((item) =>
    item.status !== 200 || !item.canonicalMatches || !item.hasPlayCta || item.error,
  );
  const missingFromSitemap = urls.filter((url) => !sitemap.includes("<loc>" + url + "</loc>"));
  const summary = {
    ok: sitemapResponse.status === 200 && failures.length === 0 && missingFromSitemap.length === 0,
    checkedPages: results.length,
    statuses: Object.fromEntries([...new Set(results.map((item) => item.status || "error"))].map((status) => [
      String(status),
      results.filter((item) => String(item.status || "error") === String(status)).length,
    ])),
    liveSitemapStatus: sitemapResponse.status,
    liveSitemapUrlCount: (sitemap.match(/<loc>/g) || []).length,
    failures,
    missingFromSitemap,
  };
  console.log(JSON.stringify(summary, null, 2));
  if (!summary.ok) process.exitCode = 1;
}

function generate() {
  if (topics.length !== 5 || Object.keys(locales).length !== 4) {
    throw new Error("The round 2 batch must stay at exactly five topics in four locales");
  }
  for (const topic of topics) {
    for (const localeKey of Object.keys(locales)) {
      const output = path.join(guidesDir, locales[localeKey].code, topic.slugs[localeKey], "index.html");
      if (fs.existsSync(output)) {
        const existing = fs.readFileSync(output, "utf8");
        if (!existing.includes('name="midiastore-guide-batch" content="round-2"')) {
          throw new Error("Refusing to overwrite an unowned route: " + output);
        }
      }
      fs.mkdirSync(path.dirname(output), { recursive: true });
      fs.writeFileSync(output, renderPage(localeKey, topic, topics.indexOf(topic)), "utf8");
    }
  }

  const hubDir = path.join(guidesDir, "round-2");
  fs.mkdirSync(hubDir, { recursive: true });
  fs.writeFileSync(path.join(hubDir, "index.html"), renderHub(), "utf8");

  const urls = expectedUrls();
  const sitemap = updateSitemap(urls.concat(site + "/guides/round-2/"));
  updateGuideHub();
  updateLlmsTxt(urls);
  console.log(JSON.stringify({
    generatedPages: urls.length,
    locales: Object.values(locales).map((locale) => locale.code),
    sitemap,
  }, null, 2));
  verify();
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  if (process.argv.includes("--check-live")) await verifyLive();
  else if (process.argv.includes("--check")) verify();
  else generate();
}
