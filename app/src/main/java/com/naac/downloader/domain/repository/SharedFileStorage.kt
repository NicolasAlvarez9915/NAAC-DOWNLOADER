package com.naac.downloader.domain.repository

import com.naac.downloader.domain.model.CopyProgress
import com.naac.downloader.domain.model.IncomingSharedFile
import com.naac.downloader.domain.model.SavedSharedFile
import com.naac.downloader.domain.model.SharedFileDestination

interface SharedFileStorage {
    suspend fun save(
        file: IncomingSharedFile,
        destination: SharedFileDestination,
        onProgress: (CopyProgress) -> Unit,
    ): SavedSharedFile

    suspend fun delete(file: SavedSharedFile)
}
