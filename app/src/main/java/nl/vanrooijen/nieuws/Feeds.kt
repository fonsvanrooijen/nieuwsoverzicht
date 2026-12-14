package nl.vanrooijen.nieuws

import java.net.URI
import java.time.Instant

/** De categorieën, in de volgorde waarin ze op het scherm staan. */
enum class Categorie(val titel: String) {
    BINNENLAND("Binnenland (Nederland)"),
    BUITENLAND("Buitenland"),
    BELGIE_ZWITSERLAND("België en Zwitserland"),
    DUITSLAND("Duitsland"),
    VK("Verenigd Koninkrijk"),
    VS_NOORWEGEN("VS en Noorwegen"),
    SPORT("Sport"),
    ECONOMIE("Economie"),
    TECH("Tech")
}

/** Eén nieuwsbericht uit een feed. */
data class FeedItem(
    val titel: String,
    val link: String,
    val tijd: Instant,
    val label: String?,   // onderwerplabel uit de feed (alleen VRT gebruikt dit)
    val bron: String
)

/**
 * Een feed met een regel die elk bericht in een categorie indeelt.
 * Geeft de regel null terug, dan wordt het bericht overgeslagen.
 */
class Feed(
    val bron: String,
    val omschrijving: String,
    val url: String,
    val indeling: (FeedItem) -> Categorie?
)

private fun pad(item: FeedItem): String =
    runCatching { URI(item.link).path.orEmpty() }.getOrDefault("").lowercase()

private fun host(item: FeedItem): String =
    runCatching { URI(item.link).host.orEmpty() }.getOrDefault("").lowercase()

// VRT zet per bericht een onderwerplabel in de feed (vrtns:nstag).
private val VRT_BUITENLAND = setOf(
    "europa", "europese unie", "midden-oosten", "rusland", "oekraïne",
    "verenigde staten", "china", "latijns-amerika", "afrika", "azië", "wereld", "buitenland"
)

private fun indelingVrt(item: FeedItem): Categorie {
    val label = item.label?.trim()?.lowercase().orEmpty()
    return when {
        label == "economie" -> Categorie.ECONOMIE
        listOf("sport", "voetbal", "wielrennen", "tennis").any { label.contains(it) } -> Categorie.SPORT
        label == "artificiële intelligentie" || label.contains("technologie") -> Categorie.TECH
        label in VRT_BUITENLAND -> Categorie.BUITENLAND
        else -> Categorie.BELGIE_ZWITSERLAND
    }
}

// SRF: de rubriek staat in het adres van het artikel.
private fun indelingSrf(item: FeedItem): Categorie? {
    val p = pad(item)
    return when {
        p.startsWith("/sport/") -> Categorie.SPORT
        p.startsWith("/news/wirtschaft") -> Categorie.ECONOMIE
        p.startsWith("/news/international") -> Categorie.BUITENLAND
        p.contains("/technik") || p.contains("/digital") -> Categorie.TECH
        p.startsWith("/news/") -> Categorie.BELGIE_ZWITSERLAND
        else -> null   // kultur, radio, sendungen: geen nieuws
    }
}

// ZDFheute: de rubriek staat in het adres. Video's en livestreams slaan we over.
private fun indelingZdf(item: FeedItem): Categorie? {
    if (!host(item).endsWith("zdfheute.de")) return null
    val p = pad(item)
    return when {
        p.startsWith("/politik/ausland") -> Categorie.BUITENLAND
        p.startsWith("/politik") || p.startsWith("/panorama") -> Categorie.DUITSLAND
        p.startsWith("/wirtschaft") -> Categorie.ECONOMIE
        p.startsWith("/sport") -> Categorie.SPORT
        else -> null
    }
}

// PBS: de rubriek staat in het adres.
private fun indelingPbs(item: FeedItem): Categorie {
    val p = pad(item)
    return when {
        p.startsWith("/newshour/world") -> Categorie.BUITENLAND
        p.startsWith("/newshour/economy") -> Categorie.ECONOMIE
        else -> Categorie.VS_NOORWEGEN
    }
}

private fun indelingNrk(item: FeedItem): Categorie =
    if (pad(item).contains("/sport")) Categorie.SPORT else Categorie.VS_NOORWEGEN

/**
 * Alle feeds. Status bij de test van 14-12-2026:
 *  - getest en werkend: NOS, SRF, ZDFheute, PBS
 *  - getest met kanttekening: VRT (alleen een opgeslagen kopie ontvangen)
 *  - niet zelf getest (blokkeerden de testtool): NRK, BBC
 */
val FEEDS: List<Feed> = listOf(
    Feed("NOS", "Binnenland", "https://feeds.nos.nl/nosnieuwsbinnenland") { Categorie.BINNENLAND },
    Feed("NOS", "Politiek", "https://feeds.nos.nl/nosnieuwspolitiek") { Categorie.BINNENLAND },
    Feed("NOS", "Buitenland", "https://feeds.nos.nl/nosnieuwsbuitenland") { Categorie.BUITENLAND },
    Feed("NOS", "Economie", "https://feeds.nos.nl/nosnieuwseconomie") { Categorie.ECONOMIE },
    Feed("NOS", "Tech", "https://feeds.nos.nl/nosnieuwstech") { Categorie.TECH },
    Feed("NOS", "Sport", "https://feeds.nos.nl/nossportalgemeen") { Categorie.SPORT },

    Feed("VRT", "Headlines", "https://www.vrt.be/vrtnws/nl.rss.headlines.xml", ::indelingVrt),
    Feed("SRF", "Übersicht", "https://www.srf.ch/news/bnf/rss/1646", ::indelingSrf),
    Feed("ZDFheute", "Nachrichten", "https://www.zdfheute.de/rss/zdf/nachrichten", ::indelingZdf),

    Feed("BBC", "UK", "https://feeds.bbci.co.uk/news/uk/rss.xml") { Categorie.VK },
    Feed("BBC", "Business", "https://feeds.bbci.co.uk/news/business/rss.xml") { Categorie.ECONOMIE },
    Feed("BBC", "Technology", "https://feeds.bbci.co.uk/news/technology/rss.xml") { Categorie.TECH },

    Feed("PBS", "Headlines", "https://www.pbs.org/newshour/feeds/rss/headlines", ::indelingPbs),
    Feed("NRK", "Toppsaker", "https://www.nrk.no/toppsaker.rss", ::indelingNrk)
)
