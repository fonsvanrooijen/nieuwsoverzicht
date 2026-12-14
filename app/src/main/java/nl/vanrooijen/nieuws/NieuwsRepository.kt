package nl.vanrooijen.nieuws

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Duration
import java.time.Instant

data class Resultaat(
    val perCategorie: Map<Categorie, List<FeedItem>>,
    val mislukt: List<String>,
    val opgehaaldOm: Instant
)

class NieuwsRepository {

    /** Haalt alle feeds tegelijk op en houdt alleen berichten van de afgelopen 24 uur over. */
    suspend fun laad(): Resultaat = coroutineScope {
        val nu = Instant.now()
        val grens = nu.minus(Duration.ofHours(24))
        val toekomstGrens = nu.plus(Duration.ofHours(1))   // vangt verkeerde tijdstempels af

        val pogingen = FEEDS.map { feed ->
            async(Dispatchers.IO) { feed to runCatching { FeedParser.haalOp(feed) } }
        }.awaitAll()

        val mislukt = pogingen
            .filter { it.second.isFailure }
            .map { (feed, r) -> "${feed.bron} ${feed.omschrijving} (${foutTekst(r.exceptionOrNull())})" }

        val ingedeeld = pogingen.flatMap { (feed, r) ->
            r.getOrDefault(emptyList()).mapNotNull { item ->
                if (item.tijd.isBefore(grens) || item.tijd.isAfter(toekomstGrens)) return@mapNotNull null
                val cat = feed.indeling(item) ?: return@mapNotNull null
                item to cat
            }
        }.distinctBy { it.first.link }   // zelfde artikel in twee NOS-feeds: één keer tonen

        val perCategorie = Categorie.entries.associateWith { cat ->
            ingedeeld.filter { it.second == cat }
                .map { it.first }
                .sortedByDescending { it.tijd }
        }
        Resultaat(perCategorie, mislukt, nu)
    }

    private fun foutTekst(t: Throwable?): String = when (t) {
        is UnknownHostException -> "geen verbinding"
        is SocketTimeoutException -> "time-out"
        is IOException -> t.message ?: "netwerkfout"
        null -> "onbekende fout"
        else -> "feed niet leesbaar"
    }
}
