package nl.vanrooijen.nieuws

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_PER_CATEGORIE = 10
private val NL: Locale = Locale.forLanguageTag("nl-NL")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val donker = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (donker) darkColorScheme() else lightColorScheme()) {
                NieuwsScherm()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NieuwsScherm(vm: NieuwsViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    var uitgeklapt by remember { mutableStateOf(setOf<Categorie>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nieuws · ${vandaagTekst()}") },
                actions = {
                    TextButton(onClick = { vm.vernieuw() }, enabled = !state.laden) {
                        Text("Vernieuw")
                    }
                }
            )
        }
    ) { binnen ->
        val r = state.resultaat
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(binnen), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = binnen) {
            if (state.laden) {
                item(key = "laden") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            Categorie.entries.forEach { cat ->
                val lijst = r.perCategorie[cat].orEmpty()
                val zichtbaar = if (cat in uitgeklapt) lijst else lijst.take(MAX_PER_CATEGORIE)

                item(key = "kop-${cat.name}") { CategorieKop(cat.titel) }
                if (lijst.isEmpty()) {
                    item(key = "leeg-${cat.name}") { Melding("Geen nieuws van de afgelopen 24 uur.") }
                }
                items(zichtbaar, key = { "${cat.name}-${it.link}" }) { bericht ->
                    NieuwsRegel(bericht) {
                        runCatching { uriHandler.openUri(bericht.link) }
                    }
                }
                if (lijst.size > MAX_PER_CATEGORIE && cat !in uitgeklapt) {
                    item(key = "meer-${cat.name}") {
                        TextButton(
                            onClick = { uitgeklapt = uitgeklapt + cat },
                            modifier = Modifier.padding(start = 4.dp)
                        ) { Text("Toon alle ${lijst.size}") }
                    }
                }
            }
            item(key = "voet") { Voettekst(r) }
        }
    }
}

@Composable
private fun CategorieKop(titel: String) {
    Text(
        text = titel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

/** Eén regel: tijd, kop en de bron tussen haakjes. Tik opent het artikel in de browser. */
@Composable
private fun NieuwsRegel(item: FeedItem, onKlik: () -> Unit) {
    val grijs = MaterialTheme.colorScheme.onSurfaceVariant
    val linkKleur = MaterialTheme.colorScheme.primary
    val tekst = buildAnnotatedString {
        withStyle(SpanStyle(color = grijs, fontSize = 13.sp)) {
            append(tijdTekst(item.tijd))
            append("  ")
        }
        append(item.titel)
        withStyle(SpanStyle(color = linkKleur)) { append(" (${item.bron})") }
    }
    Text(
        text = tekst,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onKlik)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun Melding(tekst: String) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

@Composable
private fun Voettekst(r: Resultaat) {
    Column(Modifier.padding(bottom = 16.dp)) {
        HorizontalDivider(Modifier.padding(top = 24.dp, bottom = 4.dp))
        val bereik = if (r.mislukt.isEmpty()) "Alle bronnen bereikbaar."
        else "Niet bereikbaar: " + r.mislukt.joinToString("; ") + "."
        Melding(bereik)
        Melding("Bijgewerkt om ${tijdTekst(r.opgehaaldOm)}. Alleen berichten van de afgelopen 24 uur.")
        Melding("Koppen staan in de oorspronkelijke taal.")
    }
}

private fun tijdTekst(t: Instant): String {
    val zone = ZoneId.systemDefault()
    val moment = t.atZone(zone)
    val uurMinuut = moment.format(DateTimeFormatter.ofPattern("HH:mm"))
    return if (moment.toLocalDate() == LocalDate.now(zone)) uurMinuut else "gisteren $uurMinuut"
}

private fun vandaagTekst(): String =
    LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM", NL))
