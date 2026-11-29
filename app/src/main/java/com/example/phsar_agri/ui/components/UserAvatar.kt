package com.example.phsar_agri.ui.components
// Displays a user's profile photo or initial.


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.phsar_agri.ui.theme.AccentSurface

@Composable
fun UserAvatar(
    name: String,
    imageUrl: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(AccentSurface),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = cloudinaryThumbnail(imageUrl, size),
                contentDescription = "Profile photo of $name",
                contentScale = ContentScale.Crop,   // fill the circle, no stretching
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                style = if (size >= 64.dp) MaterialTheme.typography.headlineMedium
                else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}


fun cloudinaryThumbnail(url: String, width: Dp, ratio: Float = 1f): String {
    if (!url.contains("res.cloudinary.com") || !url.contains("/upload/")) return url
    val w = (width.value * 3).toInt()          // ~3 pixels per dp on most phones
    val h = (w / ratio).toInt().coerceAtLeast(1)
    return url.replace("/upload/", "/upload/c_fill,g_center,w_$w,h_$h,f_auto,q_auto/")
}