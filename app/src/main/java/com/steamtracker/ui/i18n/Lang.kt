package com.steamtracker.ui.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/** App language: follow the phone, or English, French, Arabic (right to left). */
enum class Lang(val code: String, val label: String) {
    System("system", "Phone language"), English("en", "English"), French("fr", "Français"), Arabic("ar", "العربية");

    /** The language actually shown. */
    fun resolved(): Lang = if (this != System) this else when (Locale.getDefault().language) {
        "fr" -> French
        "ar" -> Arabic
        else -> English
    }
}

class LangStore(context: Context) {
    private val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val _lang = MutableStateFlow(Lang.entries.firstOrNull { it.code == prefs.getString("lang", "system") } ?: Lang.System)
    val lang: StateFlow<Lang> = _lang.asStateFlow()

    fun set(lang: Lang) {
        prefs.edit().putString("lang", lang.code).apply()
        _lang.value = lang
    }
}

val LocalLang = staticCompositionLocalOf { Lang.English }

/** The shown text for [en] in the app language (English text is the key; unknown text stays English). */
@Composable
@ReadOnlyComposable
fun tr(en: String): String = when (LocalLang.current) {
    Lang.French -> Fr[en] ?: en
    Lang.Arabic -> Ar[en] ?: en
    else -> en
}

fun trIn(lang: Lang, en: String): String = when (lang) {
    Lang.French -> Fr[en] ?: en
    Lang.Arabic -> Ar[en] ?: en
    else -> en
}

private val Fr = mapOf(
    "Library" to "Bibliothèque", "Stats" to "Statistiques", "Settings" to "Réglages",
    "All games" to "Tous les jeux", "All" to "Tous", "In progress" to "En cours", "Perfect" to "Parfaits", "Not started" to "Pas commencés",
    "Recently played" to "Joués récemment", "Progress" to "Progression", "Recent unlocks" to "Débloqués récemment", "Name" to "Nom",
    "LAST PLAYED" to "DERNIER JOUÉ", "● NOW PLAYING" to "● EN COURS", "NOW PLAYING" to "EN COURS", "CONTINUE" to "CONTINUER",
    "Your games" to "Vos jeux", "Games" to "Jeux", "Perfect game" to "Jeu parfait", "Rare" to "Rare",
    "Rarest unlocks" to "Déblocages les plus rares", "Next best · easiest to get" to "À viser · les plus faciles",
    "How rare your unlocks are" to "La rareté de vos succès", "Friends' activity" to "Activité des amis",
    "Checking your friends…" to "Vérification de vos amis…", "Their recent games and unlocks" to "Leurs jeux et succès récents",
    "Nothing new from friends" to "Rien de neuf chez vos amis", "No unlocks in the last two weeks." to "Aucun succès ces deux dernières semaines.",
    "Couldn't load friends" to "Impossible de charger les amis",
    "App" to "Application", "Glass & blur" to "Verre et flou", "Game list" to "Liste des jeux", "Sync health" to "État de la synchro",
    "Crash reports" to "Rapports de plantage", "Software update" to "Mise à jour", "Steam Web API key" to "Clé API Steam Web",
    "Home style" to "Style d'accueil", "Notifications" to "Notifications", "Achievement unlocked" to "Succès débloqué",
    "Sign out" to "Se déconnecter", "Sign out?" to "Se déconnecter ?", "Language" to "Langue",
    "Tab bar glass and the blur at the top" to "Verre de la barre et flou du haut",
    "Layout, art, progress, 100% games, animation" to "Disposition, images, progression, jeux à 100 %, animation",
    "What was read from Steam, and what Steam refused" to "Ce qui a été lu sur Steam, et ce qui a été refusé",
    "Search settings" to "Rechercher un réglage", "Share" to "Partager", "Done" to "Terminé", "Continue" to "Continuer",
    "Not now" to "Plus tard", "Turn on notifications" to "Activer les notifications", "Retry" to "Réessayer", "Reset" to "Réinitialiser",
    "Sync now" to "Synchroniser", "Update" to "Mettre à jour", "Update available" to "Mise à jour disponible",
    "Last sync" to "Dernière synchro", "Status" to "État", "Last full read" to "Dernière lecture complète", "Games read" to "Jeux lus",
    "Your library" to "Votre bibliothèque", "Shown in the list" to "Affichés dans la liste", "Without achievements" to "Sans succès",
    "Not read yet" to "Pas encore lus", "Games with problems" to "Jeux avec problèmes", "Refresh everything" to "Tout actualiser",
    "No crashes" to "Aucun plantage", "Nothing has gone wrong." to "Tout fonctionne.", "Delete all" to "Tout supprimer",
    "Every achievement, in one place" to "Tous vos succès, au même endroit",
    "Your whole Steam library with progress, rare unlocks and a badge for every game you finish 100%." to "Toute votre bibliothèque Steam avec la progression, les succès rares et un badge pour chaque jeu terminé à 100 %.",
    "Only your public profile" to "Seulement votre profil public",
    "Sign in with your Steam profile link. No password, nothing to install on your PC. The app only reads what your Steam profile already shows." to "Connectez-vous avec le lien de votre profil Steam. Pas de mot de passe, rien à installer sur votre PC. L'app lit seulement ce que votre profil montre déjà.",
    "Know the moment you unlock one" to "Sachez-le dès que vous en débloquez un",
    "While you play, the app checks Steam every 10 seconds and tells you about each new achievement. You can change this any time in Settings." to "Pendant que vous jouez, l'app vérifie Steam toutes les 10 secondes et vous prévient de chaque nouveau succès. Modifiable à tout moment dans Réglages.",
    "Choose a game" to "Choisissez un jeu", "Loading achievements…" to "Chargement des succès…",
    "No achievements yet" to "Pas encore de succès", "No results" to "Aucun résultat",
    "Games with achievements appear here after a sync." to "Les jeux avec succès apparaissent ici après une synchro.",
    "Try another search or filter." to "Essayez une autre recherche ou un autre filtre.",
    "Hidden achievement" to "Succès caché", "Tap to reveal" to "Touchez pour afficher", "Locked" to "Verrouillé", "Hidden" to "Caché",
    "Offline · showing saved games" to "Hors ligne · jeux enregistrés", "Updated just now" to "Mis à jour à l'instant",
)

private val Ar = mapOf(
    "Library" to "المكتبة", "Stats" to "الإحصائيات", "Settings" to "الإعدادات",
    "All games" to "كل الألعاب", "All" to "الكل", "In progress" to "قيد التقدم", "Perfect" to "مكتملة", "Not started" to "لم تبدأ",
    "Recently played" to "لُعبت مؤخرًا", "Progress" to "التقدم", "Recent unlocks" to "أحدث الإنجازات", "Name" to "الاسم",
    "LAST PLAYED" to "آخر لعبة", "● NOW PLAYING" to "● تُلعب الآن", "NOW PLAYING" to "تُلعب الآن", "CONTINUE" to "تابع",
    "Your games" to "ألعابك", "Games" to "الألعاب", "Perfect game" to "لعبة مكتملة", "Rare" to "نادر",
    "Rarest unlocks" to "أندر الإنجازات", "Next best · easiest to get" to "الأسهل للحصول عليه",
    "How rare your unlocks are" to "مدى ندرة إنجازاتك", "Friends' activity" to "نشاط الأصدقاء",
    "Checking your friends…" to "جارٍ التحقق من أصدقائك…", "Their recent games and unlocks" to "ألعابهم وإنجازاتهم الأخيرة",
    "Nothing new from friends" to "لا جديد من الأصدقاء", "No unlocks in the last two weeks." to "لا إنجازات في الأسبوعين الماضيين.",
    "Couldn't load friends" to "تعذّر تحميل الأصدقاء",
    "App" to "التطبيق", "Glass & blur" to "الزجاج والضبابية", "Game list" to "قائمة الألعاب", "Sync health" to "حالة المزامنة",
    "Crash reports" to "تقارير الأعطال", "Software update" to "تحديث التطبيق", "Steam Web API key" to "مفتاح Steam Web API",
    "Home style" to "نمط الصفحة الرئيسية", "Notifications" to "الإشعارات", "Achievement unlocked" to "تم فتح إنجاز",
    "Sign out" to "تسجيل الخروج", "Sign out?" to "تسجيل الخروج؟", "Language" to "اللغة",
    "Tab bar glass and the blur at the top" to "زجاج الشريط والضبابية في الأعلى",
    "Layout, art, progress, 100% games, animation" to "التخطيط والصور والتقدم والألعاب المكتملة والحركة",
    "What was read from Steam, and what Steam refused" to "ما قُرئ من Steam وما رفضه",
    "Search settings" to "ابحث في الإعدادات", "Share" to "مشاركة", "Done" to "تم", "Continue" to "متابعة",
    "Not now" to "ليس الآن", "Turn on notifications" to "تفعيل الإشعارات", "Retry" to "إعادة المحاولة", "Reset" to "إعادة الضبط",
    "Sync now" to "زامن الآن", "Update" to "تحديث", "Update available" to "يتوفر تحديث",
    "Last sync" to "آخر مزامنة", "Status" to "الحالة", "Last full read" to "آخر قراءة كاملة", "Games read" to "الألعاب المقروءة",
    "Your library" to "مكتبتك", "Shown in the list" to "معروضة في القائمة", "Without achievements" to "بدون إنجازات",
    "Not read yet" to "لم تُقرأ بعد", "Games with problems" to "ألعاب بها مشاكل", "Refresh everything" to "تحديث الكل",
    "No crashes" to "لا أعطال", "Nothing has gone wrong." to "كل شيء يعمل.", "Delete all" to "حذف الكل",
    "Every achievement, in one place" to "كل إنجازاتك في مكان واحد",
    "Your whole Steam library with progress, rare unlocks and a badge for every game you finish 100%." to "مكتبتك الكاملة على Steam مع التقدم والإنجازات النادرة وشارة لكل لعبة تكملها 100٪.",
    "Only your public profile" to "ملفك العام فقط",
    "Sign in with your Steam profile link. No password, nothing to install on your PC. The app only reads what your Steam profile already shows." to "سجّل الدخول برابط ملفك على Steam. بدون كلمة مرور ولا شيء لتثبيته على حاسوبك. التطبيق يقرأ فقط ما يعرضه ملفك.",
    "Know the moment you unlock one" to "اعرف لحظة فتحك لإنجاز",
    "While you play, the app checks Steam every 10 seconds and tells you about each new achievement. You can change this any time in Settings." to "أثناء اللعب، يتحقق التطبيق من Steam كل 10 ثوانٍ ويخبرك بكل إنجاز جديد. يمكنك تغيير ذلك في الإعدادات.",
    "Choose a game" to "اختر لعبة", "Loading achievements…" to "جارٍ تحميل الإنجازات…",
    "No achievements yet" to "لا إنجازات بعد", "No results" to "لا نتائج",
    "Games with achievements appear here after a sync." to "تظهر الألعاب ذات الإنجازات هنا بعد المزامنة.",
    "Try another search or filter." to "جرّب بحثًا أو فلترًا آخر.",
    "Hidden achievement" to "إنجاز مخفي", "Tap to reveal" to "المس للإظهار", "Locked" to "مقفل", "Hidden" to "مخفي",
    "Offline · showing saved games" to "غير متصل · الألعاب المحفوظة", "Updated just now" to "حُدّث الآن",
)
