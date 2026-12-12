package com.babitta.music.feature.online

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.babitta.music.core.ui.theme.BabittaMaterials
import com.babitta.music.core.ui.theme.BabittaPalette
import com.babitta.music.core.ui.theme.brushedTitaniumSurface
import com.babitta.music.core.ui.theme.rememberDeviceTilt
import com.babitta.music.data.remote.DownloadStatus
import com.babitta.music.data.remote.LegalCatalogItem
import com.babitta.music.domain.model.Track
import com.babitta.music.feature.library.OnlineDownloadUiState
import com.babitta.music.feature.player.HardwareScrew
import com.babitta.music.feature.player.HardwareToggleSwitch

@Composable
fun OnlineDiscoverScreen(
    remoteStreams: List<Track>,
    searchQuery: String,
    onlineState: OnlineDownloadUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchLegalCatalog: () -> Unit,
    onToggleWifiOnly: () -> Unit,
    onTogglePreferLossless: () -> Unit,
    onDownloadCatalogItem: (LegalCatalogItem) -> Unit,
    onDownloadDirectUrl: (title: String, url: String) -> Unit,
    onAddStream: (title: String, provider: String, url: String) -> Unit,
    onPlayStream: (queue: List<Track>, index: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val deviceTilt by rememberDeviceTilt()
    var streamTitle by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BabittaMaterials.GunmetalChassisBrush)
            .statusBarsPadding()
    ) {
        // Brushed titanium header faceplate matching Module 01 / Library
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .brushedTitaniumSurface(deviceTilt)
                .border(0.5.dp, BabittaPalette.TitaniumBevelBorder)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            HardwareScrew(modifier = Modifier.align(Alignment.TopStart), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.TopEnd), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.BottomStart), size = 10.dp)
            HardwareScrew(modifier = Modifier.align(Alignment.BottomEnd), size = 10.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "BABITTA // NETWORK RECEIVER",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFF141517)
                )
                Text(
                    text = "MODULE 05: LEGAL OFFLINE DOWNLOADS & TUNER",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF36383E)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // Data-saver hardware toggle bay
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BabittaPalette.OledScreenBg)
                        .border(1.dp, BabittaPalette.OledBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DATA-SAVER // STORAGE: Music/Babitta",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = BabittaPalette.CyanGlow
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (onlineState.wifiOnlyDownloads) {
                                "Wi-Fi Only ON — Cellular data protected"
                            } else {
                                "Cellular downloads allowed"
                            },
                            fontSize = 11.sp,
                            color = BabittaPalette.TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        HardwareToggleSwitch(
                            label = "WIFI ONLY",
                            isActive = onlineState.wifiOnlyDownloads,
                            onClick = onToggleWifiOnly
                        )
                        HardwareToggleSwitch(
                            label = "FLAC",
                            isActive = onlineState.preferLossless,
                            onClick = onTogglePreferLossless
                        )
                    }
                }
            }

            // Legal Open-License Catalog Search (Internet Archive)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BabittaPalette.CharcoalSurface)
                        .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "OPEN-LICENSE CATALOG (INTERNET ARCHIVE // CC & PUBLIC DOMAIN)",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = BabittaPalette.TitaniumLight
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search genre, artist, or mood (e.g. ambient, jazz)...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = BabittaPalette.CyanGlow) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BabittaPalette.CyanGlow,
                            unfocusedBorderColor = BabittaPalette.OledBorder,
                            focusedTextColor = BabittaPalette.TextPrimary,
                            unfocusedTextColor = BabittaPalette.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSearchLegalCatalog,
                            enabled = !onlineState.isSearchingCatalog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BabittaPalette.CyanGlow,
                                contentColor = BabittaPalette.OledScreenBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (onlineState.isSearchingCatalog) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = BabittaPalette.OledScreenBg
                                )
                            } else {
                                Text("SEARCH LEGAL AUDIO", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val encoded = Uri.encode(searchQuery.trim())
                                val ytMusicUri = Uri.parse(
                                    if (encoded.isNotEmpty()) "https://music.youtube.com/search?q=$encoded"
                                    else "https://music.youtube.com"
                                )
                                try { context.startActivity(Intent(Intent.ACTION_VIEW, ytMusicUri)) } catch (_: Exception) {}
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "YouTube Music",
                                tint = BabittaPalette.AmberTick,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("YTM", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextPrimary)
                        }
                    }

                    if (!onlineState.catalogError.isNullOrBlank()) {
                        Text(
                            text = "ERR // ${onlineState.catalogError}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = BabittaPalette.AmberTick
                        )
                    }
                }
            }

            // Catalog results with one-tap offline download
            items(onlineState.catalogResults, key = { it.id }) { item ->
                val dlStatus = onlineState.downloads[item.id] ?: DownloadStatus.Idle
                val fmt = item.preferredFormat(onlineState.preferLossless)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BabittaPalette.OledScreenBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BabittaPalette.OledBorder, RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BabittaPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.artist} • $fmt • ${item.license}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = BabittaPalette.CyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            when (dlStatus) {
                                is DownloadStatus.Completed -> {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Saved Offline",
                                        tint = BabittaPalette.CyanBright,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                is DownloadStatus.Downloading -> {
                                    Text(
                                        text = "${(dlStatus.progress * 100).toInt()}%",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = BabittaPalette.AmberTick
                                    )
                                }
                                else -> {
                                    Button(
                                        onClick = { onDownloadCatalogItem(item) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BabittaPalette.ElevatedCard,
                                            contentColor = BabittaPalette.CyanBright
                                        ),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = "Save Offline", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("SAVE", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (dlStatus is DownloadStatus.Downloading) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { dlStatus.progress },
                                color = BabittaPalette.CyanGlow,
                                trackColor = BabittaPalette.CharcoalSurface,
                                modifier = Modifier.fillMaxWidth().height(4.dp)
                            )
                        } else if (dlStatus is DownloadStatus.Failed) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = dlStatus.reason,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = BabittaPalette.AmberTick
                            )
                        }
                    }
                }
            }

            // Direct URL Download / Stream Saver
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BabittaPalette.CharcoalSurface)
                        .border(1.dp, BabittaPalette.TitaniumDark.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DIRECT AUDIO URL // DOWNLOAD OFFLINE OR STREAM",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = BabittaPalette.TitaniumLight
                    )
                    OutlinedTextField(
                        value = streamTitle,
                        onValueChange = { streamTitle = it },
                        placeholder = { Text("Track or station title", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        placeholder = { Text("https://... (.mp3, .flac, .ogg, .m4a)", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (streamUrl.isNotBlank()) {
                                    onDownloadDirectUrl(streamTitle, streamUrl)
                                    streamTitle = ""
                                    streamUrl = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BabittaPalette.CyanGlow,
                                contentColor = BabittaPalette.OledScreenBg
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SAVE OFFLINE", fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (streamUrl.isNotBlank()) {
                                    onAddStream(streamTitle, "Direct Stream", streamUrl)
                                    streamTitle = ""
                                    streamUrl = ""
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Radio, contentDescription = null, tint = BabittaPalette.TitaniumPlate, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ADD STREAM", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = BabittaPalette.TextPrimary)
                        }
                    }
                }
            }

            if (remoteStreams.isNotEmpty()) {
                item {
                    Text(
                        text = "SAVED STREAMS (${remoteStreams.size})",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = BabittaPalette.TextSecondary
                    )
                }
                itemsIndexed(remoteStreams, key = { _, t -> t.id }) { index, track ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BabittaPalette.OledScreenBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BabittaPalette.OledBorder, RoundedCornerShape(10.dp))
                            .clickable { onPlayStream(remoteStreams, index) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Radio, contentDescription = null, tint = BabittaPalette.AmberTick)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BabittaPalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    fontSize = 11.sp,
                                    color = BabittaPalette.CyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
