package com.notis.choir.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

private class HelpSection(val icon: ImageVector, val title: String, val points: List<String>)

private val HelpLv = listOf(
    HelpSection(
        Icons.Default.Folder, "Koncerti",
        listOf(
            "Katram koncertam izveidojiet savu mapi: sākuma ekrānā spiediet \"New concert\" un ierakstiet nosaukumu.",
            "Lai pārdēvētu vai dzēstu koncertu, spiediet trīs punktus uz tā kartītes. Dzēšot koncertu, tiek dzēstas arī tā notis un jūsu piezīmes.",
        ),
    ),
    HelpSection(
        Icons.Default.CloudDownload, "Nošu pievienošana",
        listOf(
            "Atveriet koncertu un spiediet \"Add files\", lai izvēlētos PDF vai fotogrāfijas no Google Drive, lejupielādēm vai citas mapes.",
            "Spiediet \"Scan\", lai nofotografētu papīra notis ar kameru. Lapas tiek iztaisnotas un saglabātas kā PDF.",
            "No WhatsApp, Gmail vai Google Drive spiediet \"Kopīgot\" un izvēlieties \"Notis Koristam\", tad norādiet, kuram koncertam notis pievienot.",
            "Ja vienlaikus pievienojat vairākas fotogrāfijas, tās kļūst par vienu dziesmu ar lapu katrai fotogrāfijai.",
        ),
    ),
    HelpSection(
        Icons.Default.FormatListNumbered, "Dziesmu secība",
        listOf(
            "Koncerta dziesmu sarakstā ar bultiņām ▲ ▼ pārvietojiet dziesmas koncerta programmas secībā.",
            "Ar trīs punktiem dziesmu var pārdēvēt vai dzēst.",
            "Dziesmu cilnes notīs vienmēr ir tādā pašā secībā kā sarakstā.",
        ),
    ),
    HelpSection(
        Icons.AutoMirrored.Filled.MenuBook, "Nošu lasīšana",
        listOf(
            "Spiediet uz dziesmas vai \"Open sheets\", lai atvērtu notis pa visu ekrānu.",
            "Lai pāršķirtu lapu, pavelciet pa kreisi vai pa labi, vai pieskarieties lapas labajai vai kreisajai malai.",
            "Ar cilnēm augšā pārslēdzaties starp koncerta dziesmām. Labajā pusē redzams lapas numurs.",
            "Tukšās malas ap notīm tiek apgrieztas automātiski, lai notis būtu pēc iespējas lielākas.",
            "Kamēr notis ir atvērtas, ekrāns neizslēdzas.",
        ),
    ),
    HelpSection(
        Icons.Default.ZoomIn, "Tuvināšana un pagriešana",
        listOf(
            "Izpletiet divus pirkstus, lai tuvinātu lapu (līdz 4 reizēm). Tuvinātu lapu bīdiet ar vienu pirkstu.",
            "Savelciet pirkstus vai pārejiet uz citu lapu, lai atkal redzētu visu lapu.",
            "Vertikāli turot planšeti, redzama visa lapa. Horizontāli lapa aizņem visu platumu, un to var ritināt uz augšu un leju ar vienu pirkstu.",
        ),
    ),
    HelpSection(
        Icons.Default.Edit, "Piezīmes ar irbuli",
        listOf(
            "Spiediet zīmuļa pogu rīkjoslā, lai rakstītu notīs ar irbuli. Ar pirkstu joprojām var šķirt lapas.",
            "Izvēlieties krāsu (melna, sarkana, zila, zaļa), marķieri vai dzēšgumiju. Irbuļa dzēšgumijas gals arī dzēš.",
            "Bulta atsauc pēdējo darbību, bet poga blakus tai notīra visas piezīmes šajā lapā.",
            "\"Draw with finger\" ļauj zīmēt arī ar pirkstu. \"Done\" beidz rakstīšanu.",
            "Piezīmes tiek saglabātas atsevišķi, tāpēc oriģinālais PDF paliek neskarts.",
        ),
    ),
    HelpSection(
        Icons.Default.Piano, "Klavieres toņa paņemšanai",
        listOf(
            "Spiediet klavieru pogu rīkjoslā, un no augšas izslīd vienas oktāvas klaviatūra no Do līdz Do.",
            "Ar \"Low\", \"Middle\" un \"High\" klaviatūru pārceļ oktāvu zemāk vai augstāk, taustiņi paliek tie paši.",
            "Lielais sarkanais krustiņš aizver klavieres.",
        ),
    ),
    HelpSection(
        Icons.Default.DoNotDisturbOn, "Koncerta režīms",
        listOf(
            "Koncerta režīms ieslēdz Android režīmu \"Netraucēt\": zvani, ziņas, paziņojumi, modinātāji un sistēmas skaņas paliek klusi. Klavieres joprojām skan.",
            "To ieslēdz ar pogu \"Concert mode\" koncertu un dziesmu sarakstā vai ar apļa pogu nošu rīkjoslā. Kad režīms ieslēgts, poga ir sarkana.",
            "Pirmajā reizē Android lūgs atļauju: atvērtajā sarakstā ieslēdziet \"Notis Koristam\" un atgriezieties lietotnē.",
            "Izslēdzot koncerta režīmu, atjaunojas iepriekšējie \"Netraucēt\" iestatījumi. Neaizmirstiet to izslēgt pēc koncerta.",
        ),
    ),
)

private val HelpEn = listOf(
    HelpSection(
        Icons.Default.Folder, "Concerts",
        listOf(
            "Make a folder for each concert: on the start screen tap \"New concert\" and type a name.",
            "To rename or delete a concert, tap the three dots on its card. Deleting a concert also deletes its sheet music and your notes.",
        ),
    ),
    HelpSection(
        Icons.Default.CloudDownload, "Adding sheet music",
        listOf(
            "Open a concert and tap \"Add files\" to pick PDFs or photos from Google Drive, Downloads or any other folder.",
            "Tap \"Scan\" to photograph paper sheets with the camera. Pages are straightened and saved as a PDF.",
            "In WhatsApp, Gmail or Google Drive, tap Share and choose \"Notis Koristam\", then pick the concert to add it to.",
            "Several photos added at once become one song, with a page for each photo.",
        ),
    ),
    HelpSection(
        Icons.Default.FormatListNumbered, "Song order",
        listOf(
            "In a concert's song list, use the ▲ ▼ arrows to put the songs in program order.",
            "The three dots let you rename or delete a song.",
            "The song tabs in the sheet view always follow the same order.",
        ),
    ),
    HelpSection(
        Icons.AutoMirrored.Filled.MenuBook, "Reading sheets",
        listOf(
            "Tap a song or \"Open sheets\" to open the music full screen.",
            "Swipe left or right, or tap the right or left edge of the page, to turn pages.",
            "The tabs at the top switch between the concert's songs. The page number is on the right.",
            "Blank margins around the music are trimmed automatically, so the notes are as large as possible.",
            "The screen stays on while sheet music is open.",
        ),
    ),
    HelpSection(
        Icons.Default.ZoomIn, "Zoom and rotation",
        listOf(
            "Spread two fingers to zoom in on a page (up to 4×). Move a zoomed page with one finger.",
            "Pinch back out, or go to another page, to see the whole page again.",
            "Held upright, the tablet shows the whole page. Turned sideways, the page fills the width and you scroll up and down with one finger.",
        ),
    ),
    HelpSection(
        Icons.Default.Edit, "Notes with the stylus",
        listOf(
            "Tap the pencil button in the toolbar to write on the music with the stylus. Your finger still turns pages.",
            "Choose a color (black, red, blue, green), the highlighter or the eraser. The stylus's eraser end erases too.",
            "The arrow undoes the last change, and the button next to it clears every note on the page.",
            "\"Draw with finger\" lets you draw with a finger as well. \"Done\" stops writing.",
            "Notes are saved separately, so the original PDF never changes.",
        ),
    ),
    HelpSection(
        Icons.Default.Piano, "Piano for the starting tone",
        listOf(
            "Tap the piano button in the toolbar and a one-octave keyboard from Do to Do slides down from the top.",
            "\"Low\", \"Middle\" and \"High\" move the keyboard an octave down or up; the keys stay the same.",
            "The big red cross closes the piano.",
        ),
    ),
    HelpSection(
        Icons.Default.DoNotDisturbOn, "Concert mode",
        listOf(
            "Concert mode turns on Android's Do Not Disturb: calls, messages, notifications, alarms and system sounds stay silent. The piano still plays.",
            "Turn it on with \"Concert mode\" on the concert and song lists, or the circle button in the sheet toolbar. It shows red while it's on.",
            "The first time, Android asks for permission: in the list that opens, turn on \"Notis Koristam\" and come back to the app.",
            "Turning concert mode off restores your previous Do Not Disturb settings. Remember to turn it off after the concert.",
        ),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    var latvian by rememberSaveable { mutableStateOf(Locale.getDefault().language == "lv") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (latvian) "Palīdzība" else "Help") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, if (latvian) "Atpakaļ" else "Back") }
                },
                actions = {
                    SingleChoiceSegmentedButtonRow(Modifier.padding(end = 16.dp).width(200.dp)) {
                        SegmentedButton(
                            selected = latvian,
                            onClick = { latvian = true },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            label = { Text("LV") },
                        )
                        SegmentedButton(
                            selected = !latvian,
                            onClick = { latvian = false },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            label = { Text("EN") },
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(if (latvian) HelpLv else HelpEn) { section ->
                Column(Modifier.widthIn(max = 720.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(section.icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Text(section.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.size(8.dp))
                    section.points.forEach { point ->
                        Row(Modifier.padding(start = 48.dp, top = 6.dp)) {
                            Text("•", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.width(10.dp))
                            Text(point, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
