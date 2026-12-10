package com.linkbox.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.linkbox.data.local.entity.LinkEntity
import java.io.File

/** v1.3：有本地封面文件就优先用文件，避免离线时封面空白。 */
fun coverModelOf(link: LinkEntity): Any? {
    val path = link.coverPath
    if (!path.isNullOrBlank()) {
        val file = File(path)
        if (file.isFile && file.length() > 0) return file
    }
    return link.imageUrl
}

@Composable
fun CoverImage(
    link: LinkEntity,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val model = coverModelOf(link) ?: return
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier
    )
}
