package com.nanzhufeng.videodownloader.domain.download

import com.nanzhufeng.videodownloader.core.model.DownloadPlatform
import com.nanzhufeng.videodownloader.core.model.MediaItem
import com.nanzhufeng.videodownloader.core.model.ResolutionPreset
import com.nanzhufeng.videodownloader.data.settings.FileNameRule
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

class OutputFilePolicy {
    fun relativePath(
        media: MediaItem,
        resolution: ResolutionPreset,
        fileNameRule: FileNameRule = FileNameRule.DATE_AND_TITLE,
        mimeType: String? = null,
    ): String = relativePath(media, resolution, fileNameRule, mimeType, normalizeDate(media.publishDate))

    private fun relativePath(
        media: MediaItem,
        resolution: ResolutionPreset,
        fileNameRule: FileNameRule,
        mimeType: String?,
        publishDate: String?,
    ): String {
        val extension = when {
            resolution == ResolutionPreset.AUDIO_MP3 -> "mp3"
            mimeType == "video/webm" -> "webm"
            else -> "mp4"
        }
        val platform = when (media.platform) {
            DownloadPlatform.DOUYIN -> "抖音"
            DownloadPlatform.YOUTUBE -> "YouTube"
            DownloadPlatform.TIKTOK -> "TikTok"
            DownloadPlatform.BILIBILI -> "哔哩哔哩"
            DownloadPlatform.XIAOHONGSHU -> "小红书"
            DownloadPlatform.PORNHUB -> "Pornhub"
            DownloadPlatform.GENERIC -> "其他网站/${sanitize(java.net.URI(media.originalUrl).host.orEmpty())}"
        }
        val creator = sanitize(media.creator.ifBlank { "未知作者" })
        val title = sanitize(media.title.ifBlank { "未知标题" })
        val root = if (resolution == ResolutionPreset.AUDIO_MP3) "Music" else "Movies"
        val baseName = when (fileNameRule) {
            FileNameRule.DATE_AND_TITLE -> publishDate?.let { "$it $title" } ?: title
            FileNameRule.TITLE_ONLY -> title
            FileNameRule.CREATOR_AND_TITLE -> "$creator $title"
        }
        return "$root/南烛枫视频下载器/$platform/$creator/$baseName.$extension"
    }

    internal fun existingPathGroups(
        media: MediaItem,
        resolution: ResolutionPreset,
        fileNameRule: FileNameRule = FileNameRule.DATE_AND_TITLE,
        segmentCount: Int = 1,
    ): List<List<String>> {
        val date = normalizeDate(media.publishDate)
        // Search the previous name when recovering a known download whose stored URI is gone.
        val dates = if (fileNameRule == FileNameRule.DATE_AND_TITLE) {
            listOf(legacyDatePrefix(media.publishDate), date).distinct()
        } else listOf(date)
        val mimeTypes = if (segmentCount == 1 && resolution != ResolutionPreset.AUDIO_MP3) {
            listOf(null, "video/webm")
        } else listOf(null)
        return dates.flatMap { prefix ->
            mimeTypes.map { mimeType ->
                splitPaths(relativePath(media, resolution, fileNameRule, mimeType, prefix), segmentCount)
            }
        }
    }

    internal fun splitPaths(base: String, requestedSegmentCount: Int): List<String> {
        val segmentCount = requestedSegmentCount.coerceIn(1, MAX_MEDIA_SEGMENTS)
        if (segmentCount == 1) return listOf(base)
        val extension = base.substringAfterLast('.', "")
        val withoutExtension = if (extension.isBlank()) base else base.removeSuffix(".$extension")
        return (1..segmentCount).map { index ->
            "$withoutExtension（第${index.toString().padStart(2, '0')}段，共${segmentCount}段）.$extension"
        }
    }

    fun displayName(
        media: MediaItem,
        resolution: ResolutionPreset,
        fileNameRule: FileNameRule = FileNameRule.DATE_AND_TITLE,
    ): String = relativePath(media, resolution, fileNameRule).substringAfterLast('/')

    fun relativeDirectory(media: MediaItem): String {
        val path = relativePath(media, ResolutionPreset.UP_TO_720P)
        return path.substringBeforeLast('/')
    }

    private fun normalizeDate(value: String): String? {
        val date = value.trim()
        val formatter = when {
            BASIC_DATE.matches(date) -> DateTimeFormatter.BASIC_ISO_DATE
            DASHED_DATE.matches(date) -> DateTimeFormatter.ISO_LOCAL_DATE
            else -> return null
        }
        return try {
            LocalDate.parse(date, formatter).takeIf { it.year > 0 }?.toString()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun legacyDatePrefix(value: String): String {
        val digits = value.filter(Char::isDigit)
        return if (digits.length >= 8) {
            "${digits.substring(0, 4)}-${digits.substring(4, 6)}-${digits.substring(6, 8)}"
        } else {
            "未知日期"
        }
    }

    private fun sanitize(value: String): String = value
        .trim()
        .replace(INVALID_PATH_CHARS, "_")
        .replace(WHITESPACE, " ")
        .trim(' ', '.')
        .ifBlank { "未命名" }
        .take(MAX_SEGMENT_LENGTH)

    private companion object {
        val INVALID_PATH_CHARS = Regex("[\\\\/:*?\"<>|]")
        val WHITESPACE = Regex("\\s+")
        val BASIC_DATE = Regex("[0-9]{8}")
        val DASHED_DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
        const val MAX_SEGMENT_LENGTH = 120
        const val MAX_MEDIA_SEGMENTS = 20
    }
}
