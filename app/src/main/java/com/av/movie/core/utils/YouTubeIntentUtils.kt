package com.av.movie.core.utils

import android.content.Context
import android.content.Intent
import android.net.Uri

fun openVideoOnYouTube(
    context: Context,
    videoId: String,
    youtubeUrl: String = ""
) {
    val targetUrl = buildYouTubeWatchUrl(videoId = videoId, youtubeUrl = youtubeUrl)
    if (targetUrl.isEmpty()) return

    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}