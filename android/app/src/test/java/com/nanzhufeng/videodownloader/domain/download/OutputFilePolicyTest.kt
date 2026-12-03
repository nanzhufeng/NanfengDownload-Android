package com.nanzhufeng.videodownloader.domain.download

import com.nanzhufeng.videodownloader.core.model.DownloadPlatform
import com.nanzhufeng.videodownloader.core.model.DownloadSourceKind
import com.nanzhufeng.videodownloader.core.model.MediaItem
import com.nanzhufeng.videodownloader.core.model.ResolutionPreset
import com.nanzhufeng.videodownloader.data.settings.FileNameRule
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputFilePolicyTest {
    private val policy = OutputFilePolicy()

    @Test
    fun missingOrInvalidPublicationDateUsesTitleWithoutInventingADate() {
        for (date in listOf("", "未知日期", "20260230", "2026-11", "1700000000")) {
            val item = media(DownloadPlatform.DOUYIN, publishDate = date, title = "一段访谈")
            assertEquals("一段访谈.mp4", policy.displayName(item, ResolutionPreset.BEST))
        }
    }

    @Test
    fun legacyAndNewNamesRemainRecoverableWithoutMixingAudioParts() {
        val item = media(DownloadPlatform.DOUYIN, publishDate = "", title = "访谈")
        assertEquals(
            listOf("未知日期 访谈.mp4", "未知日期 访谈.webm", "访谈.mp4", "访谈.webm"),
            policy.existingPathGroups(item, ResolutionPreset.BEST).map { it.single().substringAfterLast('/') },
        )
        assertEquals(
            listOf(
                listOf("未知日期 访谈（第01段，共2段）.mp3", "未知日期 访谈（第02段，共2段）.mp3"),
                listOf("访谈（第01段，共2段）.mp3", "访谈（第02段，共2段）.mp3"),
            ),
            policy.existingPathGroups(item, ResolutionPreset.AUDIO_MP3, FileNameRule.DATE_AND_TITLE, 2)
                .map { group -> group.map { it.substringAfterLast('/') } },
        )
    }

    @Test
    fun videoPathUsesPlatformCreatorAndPublishedDate() {
        val output = policy.relativePath(
            media(
                platform = DownloadPlatform.DOUYIN,
                creator = "博主A",
                publishDate = "20260716",
                title = "标题",
            ),
            ResolutionPreset.UP_TO_720P,
        )

        assertEquals(
            "Movies/南烛枫视频下载器/抖音/博主A/2026-07-16 标题.mp4",
            output,
        )
    }

    @Test
    fun invalidPathCharactersAreReplacedWithoutLosingReadableText() {
        val output = policy.relativePath(
            media(
                platform = DownloadPlatform.YOUTUBE,
                creator = "频道:测试?",
                publishDate = "2026-07-16",
                title = "标题/第一集*",
            ),
            ResolutionPreset.BEST,
        )

        assertEquals(
            "Movies/南烛枫视频下载器/YouTube/频道_测试_/2026-07-16 标题_第一集_.mp4",
            output,
        )
    }

    @Test
    fun audioPresetUsesMp3Extension() {
        val output = policy.relativePath(
            media(platform = DownloadPlatform.TIKTOK),
            ResolutionPreset.AUDIO_MP3,
        )

        assertEquals(
            "Music/南烛枫视频下载器/TikTok/作者/2026-07-16 标题.mp3",
            output,
        )
    }

    @Test
    fun webmOutputAndExistingCandidatesKeepTheRealContainerExtension() {
        val item = media(platform = DownloadPlatform.GENERIC, title = "网页视频")
        val mp4 = policy.relativePath(item, ResolutionPreset.UP_TO_720P)
        val webm = policy.relativePath(item, ResolutionPreset.UP_TO_720P, mimeType = "video/webm")

        assertEquals("Movies/南烛枫视频下载器/其他网站/example.test/作者/2026-07-16 网页视频.webm", webm)
        assertEquals(listOf(listOf(mp4), listOf(webm)), policy.existingPathGroups(item, ResolutionPreset.UP_TO_720P))
        assertEquals(
            listOf(listOf(policy.relativePath(item, ResolutionPreset.AUDIO_MP3))),
            policy.existingPathGroups(item, ResolutionPreset.AUDIO_MP3),
        )
    }

    @Test
    fun namingRuleChangesTheActualPublishedFileName() {
        val item = media(platform = DownloadPlatform.YOUTUBE, creator = "频道A", title = "示例标题")

        assertEquals(
            "示例标题.mp4",
            policy.displayName(item, ResolutionPreset.UP_TO_1080P, FileNameRule.TITLE_ONLY),
        )
        assertEquals(
            "频道A 示例标题.mp4",
            policy.displayName(item, ResolutionPreset.UP_TO_1080P, FileNameRule.CREATOR_AND_TITLE),
        )
    }

    @Test
    fun newPlatformsUseDistinctReadableDirectories() {
        assertEquals(
            "Movies/南烛枫视频下载器/Pornhub/作者/2026-07-16 标题.mp4",
            policy.relativePath(media(DownloadPlatform.PORNHUB), ResolutionPreset.UP_TO_720P),
        )
        assertEquals(
            "Movies/南烛枫视频下载器/哔哩哔哩/作者/2026-07-16 标题.mp4",
            policy.relativePath(media(DownloadPlatform.BILIBILI), ResolutionPreset.UP_TO_720P),
        )
        assertEquals(
            "Movies/南烛枫视频下载器/小红书/作者/2026-07-16 标题.mp4",
            policy.relativePath(media(DownloadPlatform.XIAOHONGSHU), ResolutionPreset.UP_TO_720P),
        )
    }

    private fun media(
        platform: DownloadPlatform,
        creator: String = "作者",
        publishDate: String = "20260716",
        title: String = "标题",
    ) = MediaItem(
        mediaKey = "${platform.name}:one",
        platform = platform,
        contentId = "one",
        originalUrl = "https://example.test/one",
        sourceKind = DownloadSourceKind.SINGLE_VIDEO,
        title = title,
        creator = creator,
        creatorId = "creator-one",
        publishDate = publishDate,
        thumbnailUrl = "",
    )
}
