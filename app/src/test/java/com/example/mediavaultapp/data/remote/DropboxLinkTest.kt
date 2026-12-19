package com.example.mediavaultapp.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DropboxLinkTest {
    @Test fun folderLinkRetainsAccessParametersAndHasOneDownloadFlag() {
        val url = toDropboxBinaryDownloadUrl(
            "www.dropbox.com/scl/fo/folder/key?rlkey=x%2By&st=abc&raw=1&dl=0#preview"
        ).toHttpUrl()
        assertEquals("/scl/fo/folder/key", url.encodedPath)
        assertEquals("x+y", url.queryParameter("rlkey"))
        assertEquals("abc", url.queryParameter("st"))
        assertEquals(listOf("1"), url.queryParameterValues("dl"))
        assertNull(url.queryParameter("raw"))
        assertNull(url.fragment)
    }

    @Test fun fileLinkWithFragmentGetsDownloadFlagInQuery() {
        assertEquals("https://www.dropbox.com/s/file/song.mp3?dl=1",
            toDropboxBinaryDownloadUrl(" https://dropbox.com/s/file/song.mp3#preview "))
    }
}
