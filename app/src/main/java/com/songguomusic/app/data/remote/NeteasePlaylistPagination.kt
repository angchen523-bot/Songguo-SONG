package com.songguomusic.app.data.remote

/** Collect every account playlist page while rejecting a stalled or incomplete catalogue. */
internal suspend fun fetchAllNeteasePlaylists(
    pageSize: Int = 100,
    request: suspend (offset: Int, limit: Int) -> NeteaseUserPlaylistsResponse,
): List<NeteasePlaylist> {
    require(pageSize > 0)
    val result = ArrayList<NeteasePlaylist>()
    val seenIds = HashSet<Long>()
    var offset = 0
    repeat(100) {
        val page = request(offset, pageSize)
        check(page.code == 200) { "网易云歌单加载失败（${page.code}）" }
        check(page.playlist.all { it.id > 0 && it.trackCount >= 0 }) { "网易云歌单目录响应不完整" }
        val previousSize = result.size
        page.playlist.forEach { if (seenIds.add(it.id)) result += it }
        if (!page.more) return result
        check(page.playlist.isNotEmpty() && result.size > previousSize) { "网易云歌单分页未推进" }
        offset += page.playlist.size
    }
    error("网易云歌单分页超过安全上限，请稍后重试")
}
