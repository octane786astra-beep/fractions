package com.fractions.launcher.core.data.category

import java.util.Locale

/** Drawer order on the Tiles page follows the order of these entries. */
enum class AppCategory {
    CREATIVITY,
    ENTERTAINMENT,
    FAMILY,
    FINANCE,
    GAMES,
    LIFESTYLE,
    MESSAGING,
    MOBILITY,
    PRODUCTIVITY,
    SOCIAL,
}

/**
 * @param key identifies the tile, for example component plus user profile
 * @param systemCategory the value of ApplicationInfo.category, -1 when undefined
 */
data class CategorizerApp(
    val key: String,
    val packageName: String,
    val label: String,
    val systemCategory: Int,
)

data class CategorizedDrawer(val category: AppCategory, val apps: List<CategorizerApp>)

data class CategorizedLayout(
    val drawers: List<CategorizedDrawer>,
    val uncategorized: List<CategorizerApp>,
)

/** Sorts apps into drawers: known packages first, then keywords, then the category the app declares. */
object AppCategorizer {

    // Values of ApplicationInfo.CATEGORY_*, repeated here so this file needs no Android classes.
    private const val SYSTEM_GAME = 0
    private const val SYSTEM_AUDIO = 1
    private const val SYSTEM_VIDEO = 2
    private const val SYSTEM_IMAGE = 3
    private const val SYSTEM_SOCIAL = 4
    private const val SYSTEM_NEWS = 5
    private const val SYSTEM_MAPS = 6
    private const val SYSTEM_PRODUCTIVITY = 7

    private val alphabetical: Comparator<CategorizerApp> =
        compareBy<CategorizerApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
            .thenBy { it.key }

    private val camelCaseBorder = Regex("(?<=\\p{Ll})(?=\\p{Lu})")
    private val notALetter = Regex("[^\\p{L}\\p{M}]+")

    /** True when the category is certain, and not taken from the name or from what the app says about itself. */
    fun isKnown(packageName: String): Boolean = KnownPackages.categoryOf(packageName) != null

    fun categorize(app: CategorizerApp): AppCategory? =
        KnownPackages.categoryOf(app.packageName)
            ?: categoryFromWords(app.label.replace(camelCaseBorder, " "))
            ?: categoryFromWords(app.packageName)
            ?: categoryFromSystem(app.systemCategory)

    /**
     * Categories outside [enabled] get no drawer; their apps, and those beyond [maxPerDrawer],
     * end up in [CategorizedLayout.uncategorized]. Every app appears exactly once in the result.
     */
    fun layout(
        apps: List<CategorizerApp>,
        enabled: Set<AppCategory> = AppCategory.entries.toSet(),
        maxPerDrawer: Int = 8,
    ): CategorizedLayout {
        val limit = maxPerDrawer.coerceAtLeast(0)
        val byCategory: Map<AppCategory?, List<CategorizerApp>> =
            apps.sortedWith(alphabetical).groupBy { app ->
                val category = categorize(app)
                if (category != null && category in enabled) category else null
            }

        val drawers = mutableListOf<CategorizedDrawer>()
        val uncategorized = byCategory[null].orEmpty().toMutableList()
        for (category in AppCategory.entries) {
            val members = byCategory[category].orEmpty()
            val placed = members.take(limit)
            if (placed.isNotEmpty()) {
                drawers.add(CategorizedDrawer(category, placed))
            }
            uncategorized.addAll(members.drop(limit))
        }
        return CategorizedLayout(drawers, uncategorized.sortedWith(alphabetical))
    }

    private fun categoryFromWords(text: String): AppCategory? {
        val words = text.lowercase(Locale.ROOT).split(notALetter).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        // Surrounding spaces make "contains" match whole words and whole phrases only.
        val line = words.joinToString(separator = " ", prefix = " ", postfix = " ")
        return keywordRules.firstOrNull { rule ->
            rule.phrases.any { phrase -> line.contains(" $phrase ") }
        }?.category
    }

    private fun categoryFromSystem(systemCategory: Int): AppCategory? = when (systemCategory) {
        SYSTEM_GAME -> AppCategory.GAMES
        SYSTEM_AUDIO, SYSTEM_VIDEO, SYSTEM_NEWS -> AppCategory.ENTERTAINMENT
        SYSTEM_IMAGE -> AppCategory.CREATIVITY
        SYSTEM_SOCIAL -> AppCategory.SOCIAL
        SYSTEM_MAPS -> AppCategory.MOBILITY
        SYSTEM_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        else -> null
    }

    private class KeywordRule(val category: AppCategory, val phrases: List<String>)

    /** The first matching rule wins, so phrases that contain a more general word come first. */
    private val keywordRules: List<KeywordRule> = listOf(
        KeywordRule(
            AppCategory.CREATIVITY,
            listOf(
                "video editor", "video maker", "photo editor", "photo studio", "music maker",
                "beat maker", "logo maker", "pixel art",
            ),
        ),
        KeywordRule(
            AppCategory.PRODUCTIVITY,
            listOf("mind map", "mind maps", "ai chat", "text editor", "file manager", "password manager"),
        ),
        KeywordRule(AppCategory.MESSAGING, listOf("video call", "video calls", "video chat")),
        KeywordRule(
            AppCategory.FAMILY,
            listOf(
                "kid", "kids", "baby", "babies", "children", "toddler", "parental", "parents",
                "parenting", "pregnancy", "family", "familie", "familia", "famille", "kinder",
            ),
        ),
        KeywordRule(
            AppCategory.GAMES,
            listOf(
                "game", "games", "gaming", "chess", "sudoku", "ludo", "solitaire", "puzzle",
                "puzzles", "poker", "casino", "rummy", "arcade", "racing", "simulator",
                "crossword", "quiz", "spiele", "juegos", "jeux",
            ),
        ),
        KeywordRule(
            AppCategory.FINANCE,
            listOf(
                "bank", "banks", "banking", "mobilebanking", "banque", "banco", "banca", "sparkasse",
                "finance", "finanzen", "money", "budget", "expense", "expenses", "wallet", "pay",
                "payment", "payments", "upi", "trading", "stocks", "invest", "investing",
                "investments", "crypto", "bitcoin", "insurance", "loan", "loans", "tax", "taxes",
            ),
        ),
        KeywordRule(
            AppCategory.MESSAGING,
            listOf(
                "message", "messages", "messaging", "messenger", "sms", "mms", "chat", "chats",
                "mail", "email", "e mail", "webmail", "contacts", "kontakte", "contactos",
                "dialer", "dialler", "correo",
            ),
        ),
        KeywordRule(
            AppCategory.LIFESTYLE,
            listOf(
                "shop", "shopping", "fashion", "grocery", "groceries",
                "supermarket", "food", "pizza", "restaurant", "restaurants", "recipe", "recipes",
                "delivery", "health", "fitness", "workout", "workouts", "gym", "yoga", "running",
                "meditation", "sleep", "diet", "calorie", "calories", "pharmacy", "weather",
                "wetter", "horoscope", "smart home",
            ),
        ),
        KeywordRule(
            AppCategory.MOBILITY,
            listOf(
                "map", "maps", "navigation", "navigator", "gps", "taxi", "cab", "cabs", "bus",
                "train", "trains", "railway", "rail", "metro", "subway", "transit", "tram",
                "bahn", "parking", "travel", "trip", "trips", "flight", "flights", "airline",
                "airlines", "airways", "hotel", "hotels", "scooter", "carsharing",
            ),
        ),
        KeywordRule(
            AppCategory.CREATIVITY,
            listOf(
                "photo", "photos", "foto", "fotos", "photography", "camera", "kamera", "gallery",
                "galerie", "draw", "drawing", "paint", "painting", "sketch", "design", "collage",
            ),
        ),
        KeywordRule(
            AppCategory.PRODUCTIVITY,
            listOf(
                "office", "docs", "documents", "spreadsheet", "pdf", "note", "notes", "notepad",
                "notizen", "calendar", "kalender", "calculator", "clock", "alarm", "tasks", "todo",
                "to do", "reminder", "reminders", "planner", "scanner", "translate", "translator",
                "dictionary", "files", "browser", "keyboard", "recorder", "authenticator",
            ),
        ),
        KeywordRule(AppCategory.SOCIAL, listOf("social", "community", "forum", "dating")),
        KeywordRule(
            AppCategory.ENTERTAINMENT,
            listOf(
                "music", "musik", "musique", "radio", "podcast", "podcasts", "video", "videos",
                "movie", "movies", "cinema", "film", "films", "tv", "television", "streaming",
                "player", "anime", "manga", "comics", "book", "books", "ebook", "ebooks",
                "audiobook", "audiobooks", "news", "magazine", "cricket", "football",
            ),
        ),
    )
}

/** Well-known apps by package name, from general knowledge. Keywords cover the rest. */
private object KnownPackages {

    fun categoryOf(packageName: String): AppCategory? = categories[packageName]

    private val categories: Map<String, AppCategory> = buildMap {
        putAllOf(
            AppCategory.CREATIVITY,
            "com.google.android.apps.photos",
            "com.google.android.apps.photosgo",
            "com.google.android.GoogleCamera",
            "com.sec.android.gallery3d",
            "com.sec.android.app.camera",
            "com.sec.android.mimage.photoretouching",
            "com.samsung.android.arzone",
            "com.android.camera",
            "com.android.camera2",
            "com.miui.gallery",
            "com.oneplus.camera",
            "com.oneplus.gallery",
            "com.oppo.camera",
            "com.coloros.gallery3d",
            "com.huawei.camera",
            "com.adobe.lrmobile",
            "com.adobe.psmobile",
            "com.adobe.spark.post",
            "com.canva.editor",
            "com.niksoftware.snapseed",
            "com.picsart.studio",
            "com.vsco.cam",
            "com.lemon.lvoverseas",
            "com.camerasideas.instashot",
            "com.linecorp.b612.android",
            "com.campmobile.snow",
            "com.nexstreaming.app.kinemasterfree",
            "com.quvideo.xiaoying",
            "com.medibang.android.paint.tablet",
            "com.brakefield.painter",
            "com.adsk.sketchbook",
            "jp.ne.ibis.ibispaintx.app",
            "com.bandlab.bandlab",
            "com.vblast.flipaclip",
            "com.instagram.layout",
            "com.behance.behance",
            "com.gopro.smarty",
            "io.faceapp",
        )
        putAllOf(
            AppCategory.ENTERTAINMENT,
            "com.google.android.youtube",
            "com.google.android.apps.youtube.music",
            "com.google.android.videos",
            "com.google.android.apps.podcasts",
            "com.google.android.apps.books",
            "com.google.android.apps.magazines",
            "com.sec.android.app.music",
            "com.samsung.android.video",
            "com.samsung.android.tvplus",
            "com.miui.player",
            "com.miui.videoplayer",
            "com.netflix.mediaclient",
            "com.spotify.music",
            "com.spotify.lite",
            "com.amazon.avod.thirdpartyclient",
            "com.amazon.mp3",
            "com.amazon.kindle",
            "com.audible.application",
            "com.disney.disneyplus",
            "com.hulu.plus",
            "com.wbd.stream",
            "com.plexapp.android",
            "com.crunchyroll.crunchyroid",
            "in.startv.hotstar",
            "com.jio.media.ondemand",
            "com.jio.media.jiobeats",
            "com.gaana",
            "com.bsbportal.music",
            "com.sonyliv",
            "com.graymatrix.did",
            "tv.accedo.airtel.wynk",
            "com.mxtech.videoplayer.ad",
            "com.mxtech.videoplayer.pro",
            "org.videolan.vlc",
            "tv.twitch.android.app",
            "com.apple.android.music",
            "com.aspiro.tidal",
            "deezer.android.app",
            "com.soundcloud.android",
            "com.shazam.android",
            "com.pandora.android",
            "tunein.player",
            "com.bbc.sounds",
            "bbc.iplayer.android",
            "bbc.mobile.news.ww",
            "com.zdf.android.mediathek",
            "de.swr.avp.ard",
            "com.imdb.mobile",
            "com.goodreads",
            "wp.wattpad",
            "com.cnn.mobile.android.phone",
            "com.nytimes.android",
            "com.guardian",
            "flipboard.app",
            "com.eterno",
            "com.nis.app",
            "com.toi.reader.activities",
            "com.dailymail.online",
            "com.espn.score_center",
            "com.cricbuzz.android",
            "com.bt.bms",
        )
        putAllOf(
            AppCategory.FAMILY,
            "com.google.android.apps.youtube.kids",
            "com.google.android.apps.kids.familylink",
            "com.google.android.apps.kids.familylinkhelper",
            "com.sec.android.app.kidshome",
            "com.samsung.android.kidsinstaller",
            "com.life360.android.safetymapd",
            "com.microsoft.familysafety",
            "com.amazon.tahoe",
            "com.huckleberry_labs.app",
            "com.wte.view",
            "com.babycenter.pregnancytracker",
            "org.khankids.android",
            "org.pbskids.video",
            "com.classdojo.android",
            "com.cozi.androidfree",
            "com.tocaboca.tocalifeworld",
            "com.ancestry.android.apps.ancestry",
            "com.qustodio.qustodioapp",
        )
        putAllOf(
            AppCategory.FINANCE,
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            "com.samsung.android.spay",
            "com.samsung.android.spaylite",
            "com.mipay.wallet.in",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.dreamplug.androidapp",
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.sbi.lotusintouch",
            "com.sbi.SBIFreedomPlus",
            "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile",
            "com.axis.mobile",
            "com.msf.kbank.mobile",
            "com.zerodha.kite3",
            "com.nextbillion.groww",
            "in.upstox.app",
            "com.policybazaar",
            "com.paypal.android.p2pmobile",
            "com.venmo",
            "com.squareup.cash",
            "com.zellepay.zelle",
            "com.revolut.revolut",
            "de.number26.android",
            "com.transferwise.android",
            "co.uk.getmondo",
            "com.starlingbank.android",
            "com.myklarnamobile",
            "com.chase.sig.android",
            "com.infonow.bofa",
            "com.wf.wellsfargomobile",
            "com.citi.citimobile",
            "com.konylabs.capitalone",
            "com.americanexpress.android.acctsvcs.us",
            "com.creditkarma.mobile",
            "com.robinhood.android",
            "com.coinbase.android",
            "com.binance.dev",
            "com.etoro.openbook",
            "com.Splitwise.SplitwiseMobile",
            "com.ing.mobile",
            "com.db.pwcc.dbmobile",
            "com.starfinanz.smob.android.sfinanzstatus",
            "de.commerzbanking.mobil",
            "de.traderepublic.app",
            "com.barclays.android.barclaysmobilebanking",
            "com.bankid.bus",
            "se.bankgirot.swish",
            "com.nu.production",
            "com.mercadopago.wallet",
        )
        putAllOf(
            AppCategory.GAMES,
            "com.google.android.play.games",
            "com.samsung.android.game.gamehome",
            "com.supercell.clashofclans",
            "com.supercell.clashroyale",
            "com.supercell.brawlstars",
            "com.king.candycrushsaga",
            "com.king.candycrushsodasaga",
            "com.kiloo.subwaysurf",
            "com.imangi.templerun2",
            "com.mojang.minecraftpe",
            "com.roblox.client",
            "com.tencent.ig",
            "com.pubg.imobile",
            "com.dts.freefireth",
            "com.dts.freefiremax",
            "com.activision.callofduty.shooter",
            "com.mobile.legends",
            "com.epicgames.fortnite",
            "com.riotgames.league.wildrift",
            "com.innersloth.spacemafia",
            "com.nianticlabs.pokemongo",
            "com.miHoYo.GenshinImpact",
            "com.ludo.king",
            "com.miniclip.eightballpool",
            "com.ea.gp.fifamobile",
            "jp.konami.pesam",
            "com.playrix.homescapes",
            "com.playrix.gardenscapes",
            "com.moonactive.coinmaster",
            "com.scopely.monopolygo",
            "com.dreamgames.royalmatch",
            "com.rovio.baba",
            "com.halfbrick.fruitninjafree",
            "com.chess",
            "org.lichess.mobileapp",
            "com.nytimes.crossword",
            "com.valvesoftware.android.steam.community",
            "com.scee.psxandroid",
            "com.microsoft.xboxone.smartglass",
        )
        putAllOf(
            AppCategory.LIFESTYLE,
            "com.google.android.apps.fitness",
            "com.google.android.apps.chromecast.app",
            "com.google.android.apps.weather",
            "com.sec.android.app.shealth",
            "com.sec.android.daemonapp",
            "com.samsung.android.oneconnect",
            "com.miui.weather2",
            "com.xiaomi.smarthome",
            "com.xiaomi.hm.health",
            "com.mi.health",
            "in.amazon.mShop.android.shopping",
            "com.amazon.mShop.android.shopping",
            "com.flipkart.android",
            "com.myntra.android",
            "com.meesho.supply",
            "com.ril.ajio",
            "com.fsn.nykaa",
            "com.application.zomato",
            "in.swiggy.android",
            "com.grofers.customerapp",
            "com.zeptoconsumerapp",
            "com.bigbasket.mobileapp",
            "com.urbanclap.urbanclap",
            "com.olx.southasia",
            "com.healthifyme.basic",
            "com.aranoah.healthkart.plus",
            "com.ubercab.eats",
            "com.dd.doordash",
            "com.grubhub.android",
            "com.instacart.client",
            "com.deliveroo.orderapp",
            "com.yopeso.lieferando",
            "com.global.foodpanda.android",
            "com.wolt.android",
            "com.glovo",
            "com.starbucks.mobilecard",
            "com.mcdonalds.app",
            "com.ebay.mobile",
            "com.ebay.kleinanzeigen",
            "de.zalando.mobile",
            "com.einnovation.temu",
            "com.zzkko",
            "com.alibaba.aliexpresshd",
            "com.contextlogic.wish",
            "com.etsy.android",
            "com.walmart.android",
            "com.target.ui",
            "com.ingka.ikea.app",
            "fr.vinted",
            "fr.leboncoin",
            "com.lidl.eci.lidlplus",
            "pl.allegro",
            "com.lazada.android",
            "com.mercadolibre",
            "com.fitbit.FitbitMobile",
            "com.strava",
            "com.myfitnesspal.android",
            "com.nike.ntc",
            "com.nike.plusgps",
            "com.adidas.app",
            "com.runtastic.android",
            "com.garmin.android.apps.connectmobile",
            "com.huawei.health",
            "com.calm.android",
            "com.getsomeheadspace.android",
            "org.iggymedia.periodtracker",
        )
        putAllOf(
            AppCategory.MESSAGING,
            "com.google.android.dialer",
            "com.google.android.contacts",
            "com.google.android.apps.messaging",
            "com.google.android.gm",
            "com.google.android.gm.lite",
            "com.google.android.apps.tachyon",
            "com.google.android.apps.meetings",
            "com.google.android.apps.dynamite",
            "com.google.android.apps.googlevoice",
            "com.samsung.android.dialer",
            "com.samsung.android.app.contacts",
            "com.samsung.android.messaging",
            "com.samsung.android.email.provider",
            "com.android.dialer",
            "com.android.phone",
            "com.android.contacts",
            "com.android.mms",
            "com.android.email",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thunderdog.challegram",
            "org.thoughtcrime.securesms",
            "com.facebook.orca",
            "com.facebook.mlite",
            "com.discord",
            "com.Slack",
            "com.viber.voip",
            "jp.naver.line.android",
            "com.kakao.talk",
            "com.tencent.mm",
            "com.tencent.mobileqq",
            "com.zing.zalo",
            "com.imo.android.imoim",
            "com.skype.raider",
            "com.microsoft.teams",
            "us.zoom.videomeetings",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "ch.protonmail.android",
            "com.fsck.k9",
            "net.thunderbird.android",
            "me.bluemail.mail",
            "com.readdle.spark",
            "de.gmx.mobile.android.mail",
            "de.web.mobile.android.mail",
            "ru.mail.mailapp",
            "ch.threema.app",
            "com.wire",
            "im.vector.app",
            "network.loki.messenger",
            "com.truecaller",
            "com.enflick.android.TextNow",
            "com.jio.join",
            "com.beeper.android",
            "kik.android",
            "com.groupme.android",
        )
        putAllOf(
            AppCategory.MOBILITY,
            "com.google.android.apps.maps",
            "com.google.android.projection.gearhead",
            "com.waze",
            "com.here.app.maps",
            "net.osmand",
            "net.osmand.plus",
            "app.organicmaps",
            "com.citymapper.app.release",
            "com.tranzmate",
            "com.ubercab",
            "me.lyft.android",
            "ee.mtakso.client",
            "taxi.android.client",
            "com.olacabs.customer",
            "com.rapido.passenger",
            "in.juspay.nammayatri",
            "com.grabtaxi.passenger",
            "com.gojek.app",
            "com.didiglobal.passenger",
            "ru.yandex.taxi",
            "ru.yandex.yandexmaps",
            "com.baidu.BaiduMap",
            "com.autonavi.minimap",
            "com.nhn.android.nmap",
            "de.hafas.android.db",
            "de.flixbus.app",
            "com.comuto",
            "com.thetrainline",
            "cris.org.in.prs.ima",
            "com.whereismytrain.android",
            "com.ixigo.train.ixitrain",
            "com.ixigo",
            "in.redbus.android",
            "com.makemytrip",
            "com.goibibo",
            "com.cleartrip.android",
            "com.oyo.consumer",
            "in.goindigo.android",
            "com.airbnb.android",
            "com.booking",
            "com.expedia.bookings",
            "com.tripadvisor.tripadvisor",
            "net.skyscanner.android.main",
            "com.kayak.android",
            "com.agoda.mobile.consumer",
            "com.trivago",
            "com.ryanair.cheapflights",
            "com.flightradar24free",
            "com.limebike",
            "net.easypark.android",
            "com.teslamotors.tesla",
        )
        putAllOf(
            AppCategory.PRODUCTIVITY,
            "com.google.android.calendar",
            "com.google.android.calculator",
            "com.google.android.deskclock",
            "com.google.android.keep",
            "com.google.android.documentsui",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.docs",
            "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs.editors.slides",
            "com.google.android.apps.tasks",
            "com.google.android.apps.nbu.files",
            "com.google.android.apps.recorder",
            "com.google.android.apps.translate",
            "com.google.android.apps.classroom",
            "com.google.android.apps.bard",
            "com.google.android.apps.authenticator2",
            "com.google.ar.lens",
            "com.samsung.android.calendar",
            "com.samsung.android.app.notes",
            "com.samsung.android.app.reminder",
            "com.sec.android.app.myfiles",
            "com.sec.android.app.popupcalculator",
            "com.sec.android.app.clockpackage",
            "com.sec.android.app.voicenote",
            "com.sec.android.app.sbrowser",
            "com.android.calendar",
            "com.android.deskclock",
            "com.android.documentsui",
            "com.android.fileexplorer",
            "com.android.soundrecorder",
            "com.android.chrome",
            "com.mi.android.globalFileexplorer",
            "com.mi.globalbrowser",
            "com.miui.calculator",
            "com.miui.notes",
            "org.mozilla.firefox",
            "com.opera.browser",
            "com.opera.mini.native",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.duckduckgo.mobile.android",
            "com.openai.chatgpt",
            "com.anthropic.claude",
            "com.microsoft.copilot",
            "ai.perplexity.app.android",
            "com.microsoft.office.word",
            "com.microsoft.office.excel",
            "com.microsoft.office.powerpoint",
            "com.microsoft.office.officehubrow",
            "com.microsoft.office.onenote",
            "com.microsoft.skydrive",
            "com.microsoft.todos",
            "com.azure.authenticator",
            "com.dropbox.android",
            "notion.id",
            "com.evernote",
            "com.todoist",
            "com.ticktick.task",
            "com.trello",
            "com.asana.app",
            "com.atlassian.android.jira.core",
            "com.github.android",
            "com.adobe.reader",
            "com.adobe.scan.android",
            "com.intsig.camscanner",
            "md.obsidian",
            "com.duolingo",
            "org.coursera.android",
            "com.udemy.android",
            "org.khanacademy.android",
            "com.x8bit.bitwarden",
            "com.touchtype.swiftkey",
            "com.digilocker.android",
            "in.gov.umang.negd.g2c",
        )
        putAllOf(
            AppCategory.SOCIAL,
            "com.facebook.katana",
            "com.facebook.lite",
            "com.instagram.android",
            "com.instagram.lite",
            "com.instagram.barcelona",
            "com.twitter.android",
            "com.snapchat.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.linkedin.android",
            "com.xing.android",
            "com.pinterest",
            "com.reddit.frontpage",
            "com.tumblr",
            "com.quora.android",
            "org.joinmastodon.android",
            "xyz.blueskyweb.app",
            "com.bereal.ft",
            "com.vkontakte.android",
            "ru.ok.android",
            "com.sina.weibo",
            "com.xingin.xhs",
            "in.mohalla.sharechat",
            "in.mohalla.video",
            "com.eterno.shortvideos",
            "com.nextdoor",
            "com.clubhouse.app",
            "com.meetup",
            "com.tinder",
            "com.bumble.app",
            "co.hinge.app",
            "com.okcupid.okcupid",
            "com.badoo.mobile",
        )
    }

    private fun MutableMap<String, AppCategory>.putAllOf(
        category: AppCategory,
        vararg packageNames: String,
    ) {
        for (packageName in packageNames) put(packageName, category)
    }
}
