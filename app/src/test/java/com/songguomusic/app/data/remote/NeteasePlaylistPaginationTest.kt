package com.songguomusic.app.data.remote

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NeteasePlaylistPaginationTest {
    @Test fun loadsEveryPageBeyondTheFirstHundred() = runBlocking {
        val offsets = mutableListOf<Int>()
        val playlists = fetchAllNeteasePlaylists { offset, limit ->
            offsets += offset
            val end = (offset + limit).coerceAtMost(201)
            NeteaseUserPlaylistsResponse(
                code = 200,
                more = end < 201,
                playlist = (offset until end).map { NeteasePlaylist(id = it + 1L) },
            )
        }
        assertEquals(listOf(0, 100, 200), offsets)
        assertEquals(201, playlists.size)
        assertEquals(201L, playlists.last().id)
    }

    @Test fun rejectsAStalledPageInsteadOfShowingAnIncompleteCatalogue() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                fetchAllNeteasePlaylists { _, _ ->
                    NeteaseUserPlaylistsResponse(code = 200, more = true)
                }
            }
        }
    }
}
