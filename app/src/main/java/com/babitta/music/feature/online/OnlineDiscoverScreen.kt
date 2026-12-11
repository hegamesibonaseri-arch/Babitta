package com.babitta.music.feature.online

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.LocalBabittaColors
import com.babitta.music.domain.model.Track

@Composable
fun OnlineDiscoverScreen(
    remoteStreams: List<Track>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onAddStream: (title: String, provider: String, url: String) -> Unit,
    onPlayStream: (queue: List<Track>, index: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extendedColors = LocalBabittaColors.current

    var streamTitle by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BabittaPalette.ObsidianBg)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Text(
            text = "ONLINE STREAMING & DISCOVER",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = BabittaPalette.SoftGoldHighlight
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search saved streams or YouTube Music...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = {
                val encoded = Uri.encode(searchQuery.trim())
                val ytMusicUri = Uri.parse(
                    if (encoded.isNotEmpty()) "https://music.youtube.com/search?q=$encoded"
                    else "https://music.youtube.com"
                )
                try { context.startActivity(Intent(Intent.ACTION_VIEW, ytMusicUri)) } catch (_: Exception) {}
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = extendedColors.streamBadge,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Open in YouTube Music", color = BabittaPalette.TextPrimary)
        }

        Spacer(Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BabittaPalette.CharcoalSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Add Direct Audio Stream (Radio / Podcast / Server)",
                    style = MaterialTheme.typography.labelMedium,
                    color = BabittaPalette.SoftGoldHighlight
                )
                OutlinedTextField(
                    value = streamTitle,
                    onValueChange = { streamTitle = it },
                    placeholder = { Text("Station or Track Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    placeholder = { Text("https://... (.mp3, .aac, .m3u8, .flac)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onAddStream(streamTitle, "Direct Stream", streamUrl)
                        streamTitle = ""
                        streamUrl = ""
                    },
                    enabled = streamUrl.startsWith("http", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BabittaPalette.BrushedGold,
                        contentColor = BabittaPalette.ObsidianBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save & Stream in Babitta", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(remoteStreams, key = { _, item -> item.id }) { index, track ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BabittaPalette.CharcoalSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, extendedColors.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { onPlayStream(remoteStreams, index) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = BabittaPalette.BrushedGold
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BabittaPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = BabittaPalette.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
