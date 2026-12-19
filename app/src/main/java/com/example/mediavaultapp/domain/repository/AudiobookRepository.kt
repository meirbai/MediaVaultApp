package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.AudiobookItem
import com.example.mediavaultapp.domain.model.MediaLoadResult

const val DEFAULT_AUDIOBOOK_QUERY = "sherlock holmes"

interface AudiobookRepository {
    suspend fun searchAudiobooks(query: String = DEFAULT_AUDIOBOOK_QUERY): MediaLoadResult<AudiobookItem>
}
