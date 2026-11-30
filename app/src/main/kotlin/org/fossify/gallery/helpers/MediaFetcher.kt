package org.fossify.gallery.helpers

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.BaseColumns
import android.provider.MediaStore
import android.provider.MediaStore.Files
import android.provider.MediaStore.Images
import android.text.format.DateFormat
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.*
import org.fossify.gallery.R
import org.fossify.gallery.extensions.*
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.models.ThumbnailSection
import java.io.File
import java.util.Calendar
import java.util.Locale

class MediaFetcher(
    val context: Context,
    private val filterOverride: Int? = null,
    private val cancelled: () -> Boolean = { false },
    private val reportReadFailures: Boolean = false,
    private val discoverUnindexedFolders: Boolean = false,
    private val showDotFiles: Boolean? = null
) {
    internal var noMediaSnapshot = NoMediaSnapshot()
    internal var folderFileAccess: FolderFileAccess = DeviceFolderFileAccess(context)
    internal var traceRequest = 0L
    internal var pipelineDiagnostics: MediaPipelineDiagnostics? = null
    internal var preferredFolderOrder: List<String>? = null
    internal var onPageCandidate: ((Medium, () -> Boolean) -> Unit)? = null
    internal var onFolderProgress: ((FolderMediaReadResult) -> Unit)? = null
    private var dateMetadataFailed = false
    private var allDateTakens: HashMap<String, Long>? = null
    private val folderDateCache = hashMapOf<String, HashMap<String, Long>>()
    private val folderObservations = hashMapOf<String, FolderReadObservation>()

    internal fun readFolder(
        path: String, isPickImage: Boolean, isPickVideo: Boolean, date: Boolean, modified: Boolean, size: Boolean,
        favorites: ArrayList<String>, durations: Boolean, modifieds: HashMap<String, Long>,
        dates: HashMap<String, Long>, indexed: HashMap<String, ArrayList<Medium>>?,
        sortResult: Boolean = true
    ): FolderMediaReadResult {
        folderObservations.remove(path)
        directoryReadFailures.remove(path)
        var error: Exception? = null
        val media = try {
            getFilesFrom(path, isPickImage, isPickVideo, date, modified, size, favorites, durations, modifieds, dates, indexed, sortResult)
        } catch (failure: Exception) {
            if (shouldStop || failure is java.util.concurrent.CancellationException || failure is android.os.OperationCanceledException)
                throw java.util.concurrent.CancellationException()
            error = failure
            // Index rows are a fallback only. They cannot prove a .nomedia directory complete.
            try {
                val indexedFallback = indexed ?: getAndroid11FolderMedia(isPickImage, isPickVideo, favorites,
                    false, date, dates, allowedFolders = setOf(path))
                ArrayList(indexedFallback[MediaStoreFolderKey.of(path)].orEmpty().filter {
                    !isExternalStorageManager() || File(it.path).canRead()
                })
            } catch (indexedError: Exception) {
                if (shouldStop || indexedError is android.os.OperationCanceledException || indexedError is java.util.concurrent.CancellationException)
                    throw java.util.concurrent.CancellationException()
                arrayListOf()
            }
        }
        if (shouldStop) throw java.util.concurrent.CancellationException()
        val observation = folderObservations[path] ?: FolderReadObservation()
        error = error ?: directoryReadFailures[path]
        val status = if (error != null) {
            if (media.isNotEmpty()) FolderReadStatus.PARTIAL
            else if (error is SecurityException) FolderReadStatus.ACCESS_REQUIRED else FolderReadStatus.FAILED
        } else if (observation.status == FolderReadStatus.PARTIAL && media.isEmpty() &&
            "limited_visibility" in observation.reasons) FolderReadStatus.ACCESS_REQUIRED else observation.status
        FolderRefreshDiagnostics.event(traceRequest, "read_result", media.map { it.path },
            "method=${observation.method} nomedia=${noMediaSnapshot.contains(path)} status=$status enumerated=${observation.enumerated} reasons=${observation.reasons}")
        pipelineDiagnostics?.apply {
            add("candidateCount", media.size.toLong())
            add("acceptedCount", media.size.toLong())
            add("diskEnumeratedItems", observation.enumerated.toLong())
        }
        if (status != FolderReadStatus.COMPLETE) directoryReadFailures[path] =
            error ?: java.io.IOException("Incomplete directory read: $status")
        pipelineDiagnostics?.add("directoryStatsCount")
        return FolderMediaReadResult(media, status, observation.method, observation.enumerated,
            observation.reasons.toMap(), error, observation.accessCurrent,
            org.fossify.gallery.models.DirectoryStats.calculate(media,
                org.fossify.gallery.models.DirectoryStats.scope(filterOverride ?: context.config.filterMedia,
                    showDotFiles ?: context.config.shouldShowHidden),
                if (status != FolderReadStatus.COMPLETE) 0 else
                    org.fossify.gallery.models.DirectoryStats.COUNT or
                    (if (size && "unknown_size_readable" !in observation.reasons) org.fossify.gallery.models.DirectoryStats.SIZE else 0) or
                    (if (modified && "unknown_modified_readable" !in observation.reasons) org.fossify.gallery.models.DirectoryStats.MODIFIED else 0) or
                    (if (date && !dateMetadataFailed && ("unknown_modified_readable" !in observation.reasons || media.none { it.takenIsFallback })) org.fossify.gallery.models.DirectoryStats.TAKEN else 0)))
    }
    private val directoryReadFailures = linkedMapOf<String, Exception>()
    internal val readFailures: Map<String, Exception> get() = directoryReadFailures.toMap()
    internal var folderDiscovery = FolderDiscoveryResult(emptySet(), emptySet())
        private set
    private fun acceptDiscovery(result: FolderDiscoveryResult): Set<String> {
        folderDiscovery = FolderDiscoveryResult(folderDiscovery.folders + result.folders,
            folderDiscovery.unreadablePaths + result.unreadablePaths,
            folderDiscovery.truncated || result.truncated)
        return result.folders
    }
    private val queryCancellation = android.os.CancellationSignal()
    @Volatile var shouldStop = false
        get() = field || cancelled()
        set(value) {
            field = value
            if (value) queryCancellation.cancel()
        }

    internal val cancellationSignal: android.os.CancellationSignal get() = querySignal()
    private fun querySignal(): android.os.CancellationSignal {
        if (shouldStop) queryCancellation.cancel()
        queryCancellation.throwIfCanceled()
        return queryCancellation
    }

    // on Android 11 we fetch all files at once from MediaStore and have it split by folder, use it if available
    fun getFilesFrom(
        curPath: String, isPickImage: Boolean, isPickVideo: Boolean, getProperDateTaken: Boolean, getProperLastModified: Boolean,
        getProperFileSize: Boolean, favoritePaths: ArrayList<String>, getVideoDurations: Boolean,
        lastModifieds: HashMap<String, Long>, dateTakens: HashMap<String, Long>, android11Files: HashMap<String, ArrayList<Medium>>?,
        sortResult: Boolean = true,
        onCandidateBatch: ((List<Medium>) -> Unit)? = null
    ): ArrayList<Medium> {
        val filterMedia = filterOverride ?: context.config.filterMedia
        if (filterMedia == 0) {
            return ArrayList()
        }

        val curMedia = ArrayList<Medium>()
        if (context.isPathOnOTG(curPath)) {
            if (reportReadFailures && !context.hasOTGConnected()) throw java.io.IOException("External storage is disconnected")
            if (context.hasOTGConnected()) {
                val newMedia = getMediaOnOTG(curPath, isPickImage, isPickVideo, filterMedia, favoritePaths, getVideoDurations)
                curMedia.addAll(newMedia)
            }
        } else {
            val noMediaFolder = curPath.startsWith('/') && noMediaSnapshot.contains(curPath)
            if (!noMediaFolder && curPath != FAVORITES && curPath != RECYCLE_BIN && isRPlus() && !isExternalStorageManager()) {
                val folderKey = MediaStoreFolderKey.of(curPath)
                if (android11Files?.containsKey(folderKey) == true) {
                    curMedia.addAll(android11Files[folderKey]!!)
                } else if (android11Files == null) {
                    // A single physical folder must never trigger a full-library
                    // cursor merely because its caller has no prebuilt index.
                    val files = getAndroid11FolderMedia(
                        isPickImage, isPickVideo, favoritePaths, false,
                        getProperDateTaken, dateTakens, allowedFolders = setOf(curPath)
                    )
                    files[folderKey]?.let { curMedia.addAll(it) }
                }
            }

            val physicalFolder = curPath.startsWith('/') && curPath != RECYCLE_BIN && curPath != FAVORITES
            val scopedFolder = physicalFolder && isRPlus() && !isExternalStorageManager()
            if (curMedia.isEmpty() || scopedFolder) {
                // A nonempty index is not proof of a complete directory. Keep
                // indexed-only accessible rows, and discover unindexed direct files.
                val indexed = if (scopedFolder) curMedia.associateBy { it.path }
                    else android11Files?.get(MediaStoreFolderKey.of(curPath))?.associateBy { it.path }
                val newMedia = getMediaInFolder(
                    curPath, isPickImage, isPickVideo, filterMedia, getProperDateTaken, getProperLastModified, getProperFileSize,
                    favoritePaths, getVideoDurations, lastModifieds, dateTakens,
                    indexedMetadata = indexed, onCandidateBatch = onCandidateBatch
                )

                if (curPath == FAVORITES && isRPlus()) {
                    // Favorites is a path list, not a folder: read exactly those paths
                    // in bounded batches instead of opening a whole-library cursor.
                    // This holds with and without all-files access - the index supplies
                    // _ID/DATE_TAKEN/SIZE even when File metadata is unavailable, and it
                    // is the only MediaStore read the album needs.
                    val files = getIndexedMedia(
                        isPickImage, isPickVideo, favoritePaths, true, getProperDateTaken,
                        dateTakens, emptySet(), favoritePaths.toSet()
                    )
                    FavoriteMediaSizeReconciler.apply(newMedia, files)
                    val indexedFavorites = files.values.flatten().filter {
                        context.config.shouldShowHidden || !it.path.contains("/.")
                    }
                    curMedia.addAll(FavoriteMediaLoadPolicy.mergeByPath(
                        newMedia, indexedFavorites, { it.path }
                    ))
                } else if (scopedFolder) {
                    val merged = FavoriteMediaLoadPolicy.mergeByPath(curMedia, newMedia) { it.path }
                    curMedia.clear()
                    curMedia.addAll(merged)
                } else {
                    curMedia.addAll(newMedia)
                }
            }
        }

        if (sortResult) sortMedia(curMedia, context.config.getFolderSorting(curPath))
        return curMedia
    }

    fun getFoldersToScan(indexedFolders: Set<String>? = null, continueWithoutIndex: Boolean = false): ArrayList<String> {
        return try {
            val OTGPath = context.config.OTGPath
            val folders = if (indexedFolders == null) getLatestFileFolders()
                else indexedFolders.filterTo(LinkedHashSet()) { it != "/storage/emulated/legacy" }
            folders.addAll(arrayListOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM).toString(),
                "${Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)}/Camera",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).toString()
            ).filter { context.getDoesFilePathExist(it, OTGPath) })

            val filterMedia = filterOverride ?: context.config.filterMedia
            val uri = Files.getContentUri("external")
            val projection = arrayOf(Images.Media.DATA)
            val selection = getSelectionQuery(filterMedia)
            val selectionArgs = getSelectionArgsQuery(filterMedia).toTypedArray()
            if (filterMedia == 0) return arrayListOf()
            var providerUnavailable = false
            val cursor = if (indexedFolders != null) null else try {
                context.contentResolver.query(uri, projection, selection, selectionArgs, null, querySignal())
                    ?: if (reportReadFailures) throw java.io.IOException("MediaStore did not return a cursor") else null
            } catch (error: Exception) {
                querySignal()
                if (!continueWithoutIndex) throw error
                providerUnavailable = true
                folderDiscovery = folderDiscovery.copy(truncated = true)
                null
            }
            folders.addAll(parseCursor(cursor))

            val config = context.config
            val shouldShowHidden = config.shouldShowHidden
            val excludedPaths = if (config.temporarilyShowExcluded) {
                HashSet()
            } else {
                config.excludedFolders
            }

            val includedPaths = config.includedFolders

            val folderNoMediaStatuses = HashMap<String, Boolean>()
            val distinctPathsMap = HashMap<String, String>()
            if (discoverUnindexedFolders || providerUnavailable) {
                val roots = folders + includedPaths + listOf(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).toString(),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES).toString()
                )
                folders.addAll(acceptDiscovery(FolderDiskDiscovery.find(roots.filter { File(it).isDirectory || it in includedPaths }, allowed = { path ->
                    FolderUnlockSessionManager.findProtectedAncestor(path, config::isFolderProtected) == null &&
                        path.shouldFolderBeVisible(excludedPaths, includedPaths, shouldShowHidden, folderNoMediaStatuses) { key, value ->
                            folderNoMediaStatuses[key] = value
                        }
                }, cancelled = { shouldStop })))
            }
            val distinctPaths = folders.distinctBy {
                when {
                    distinctPathsMap.containsKey(it) -> distinctPathsMap[it]
                    else -> {
                        val distinct = it.getDistinctPath()
                        distinctPathsMap[it.getParentPath()] = distinct.getParentPath()
                        distinct
                    }
                }
            }

            val noMediaFolders = context.getNoMediaFoldersSync(cancellationSignal = querySignal())
            noMediaFolders.forEach { folder ->
                folderNoMediaStatuses["$folder/$NOMEDIA"] = true
            }

            distinctPaths.filter {
                    it.shouldFolderBeVisible(excludedPaths, includedPaths, shouldShowHidden, folderNoMediaStatuses) { path, hasNoMedia ->
                    folderNoMediaStatuses[path] = hasNoMedia
                }
            }.toMutableList() as ArrayList<String>
        } catch (e: Exception) {
            if (reportReadFailures) throw e
            ArrayList()
        }
    }

    private fun getLatestFileFolders(): LinkedHashSet<String> {
        val uri = Files.getContentUri("external")
        val projection = arrayOf(Images.ImageColumns.DATA)
        val parents = LinkedHashSet<String>()
        var cursor: Cursor? = null
        try {
            if (isRPlus()) {
                val bundle = Bundle().apply {
                    putInt(ContentResolver.QUERY_ARG_LIMIT, 10)
                    putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(BaseColumns._ID))
                    putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                }

                cursor = context.contentResolver.query(uri, projection, bundle, querySignal())
                if (cursor?.moveToFirst() == true) {
                    do {
                        val path = cursor.getStringValue(Images.ImageColumns.DATA) ?: continue
                        parents.add(path.getParentPath())
                    } while (cursor.moveToNext())
                }
            } else {
                val sorting = "${BaseColumns._ID} DESC LIMIT 10"
                cursor = context.contentResolver.query(uri, projection, null, null, sorting, querySignal())
                if (cursor?.moveToFirst() == true) {
                    do {
                        val path = cursor.getStringValue(Images.ImageColumns.DATA) ?: continue
                        parents.add(path.getParentPath())
                    } while (cursor.moveToNext())
                }
            }
        } catch (e: android.os.OperationCanceledException) {
            throw e
        } catch (e: Exception) {
            context.showErrorToast(e)
        } finally {
            cursor?.close()
        }

        return parents
    }

    private fun getSelectionQuery(filterMedia: Int): String {
        val query = StringBuilder()
        if (filterMedia and TYPE_IMAGES != 0) {
            photoExtensions.forEach {
                query.append("${Images.Media.DATA} LIKE ? OR ")
            }
        }

        if (filterMedia and TYPE_PORTRAITS != 0) {
            query.append("${Images.Media.DATA} LIKE ? OR ")
            query.append("${Images.Media.DATA} LIKE ? OR ")
        }

        if (filterMedia and TYPE_VIDEOS != 0) {
            videoExtensions.forEach {
                query.append("${Images.Media.DATA} LIKE ? OR ")
            }
        }

        if (filterMedia and TYPE_GIFS != 0) {
            query.append("${Images.Media.DATA} LIKE ? OR ")
        }

        if (filterMedia and TYPE_RAWS != 0) {
            rawExtensions.forEach {
                query.append("${Images.Media.DATA} LIKE ? OR ")
            }
        }

        if (filterMedia and TYPE_SVGS != 0) {
            query.append("${Images.Media.DATA} LIKE ? OR ")
        }

        return query.toString().trim().removeSuffix("OR")
    }

    private fun getSelectionArgsQuery(filterMedia: Int): ArrayList<String> {
        val args = ArrayList<String>()
        if (filterMedia and TYPE_IMAGES != 0) {
            photoExtensions.forEach {
                args.add("%$it")
            }
        }

        if (filterMedia and TYPE_PORTRAITS != 0) {
            args.add("%.jpg")
            args.add("%.jpeg")
        }

        if (filterMedia and TYPE_VIDEOS != 0) {
            videoExtensions.forEach {
                args.add("%$it")
            }
        }

        if (filterMedia and TYPE_GIFS != 0) {
            args.add("%.gif")
        }

        if (filterMedia and TYPE_RAWS != 0) {
            rawExtensions.forEach {
                args.add("%$it")
            }
        }

        if (filterMedia and TYPE_SVGS != 0) {
            args.add("%.svg")
        }

        return args
    }

    private fun parseCursor(cursor: Cursor?): LinkedHashSet<String> {
        val foldersToIgnore = arrayListOf("/storage/emulated/legacy")
        val config = context.config
        val includedFolders = config.includedFolders
        val OTGPath = config.OTGPath
        val foldersToScan = config.everShownFolders.filter { it == FAVORITES || it == RECYCLE_BIN || context.getDoesFilePathExist(it, OTGPath) }.toHashSet()

        cursor?.use {
            if (cursor.moveToFirst()) {
                do {
                    if (shouldStop) throw java.util.concurrent.CancellationException("MediaStore folder listing retired")
                    val path = cursor.getStringValue(Images.Media.DATA)
                    val parentPath = File(path).parent ?: continue
                    if (!includedFolders.contains(parentPath) && !foldersToIgnore.contains(parentPath)) {
                        foldersToScan.add(parentPath)
                    }
                } while (cursor.moveToNext())
            }
        }

        // Preserve explicitly chosen roots even if temporarily unmounted: an
        // unmounted directory must not be treated as proof its cached media is gone.
        // Walk existing descendants iteratively with cancellation and symlink
        // protection instead of recursing through arbitrary user-selected trees.
        foldersToScan.addAll(includedFolders)
        // The full unindexed discovery below already traverses these same roots.
        // Do not walk them a second time during an explicit disk refresh.
        if (!discoverUnindexedFolders && includedFolders.isNotEmpty() && !shouldStop) {
            val excluded = if (config.temporarilyShowExcluded) HashSet<String>() else config.excludedFolders
            val statuses = HashMap<String, Boolean>()
            foldersToScan.addAll(acceptDiscovery(FolderDiskDiscovery.find(includedFolders, allowed = { path ->
                !shouldStop &&
                    FolderUnlockSessionManager.findProtectedAncestor(path, config::isFolderProtected) == null &&
                    path.shouldFolderBeVisible(excluded, includedFolders, config.shouldShowHidden, statuses) { key, present ->
                        statuses[key] = present
                    }
            }, cancelled = { shouldStop })))
        }
        if (shouldStop) throw java.util.concurrent.CancellationException("Folder enumeration retired")
        return foldersToScan.toMutableSet() as LinkedHashSet<String>
    }

    data class ProfileIndexedMedia(val mediaByPath: Map<String, Medium>, val customDatesByPath: HashMap<String, Long>)

    fun queryProfileIndexedMedia(folders: Set<String>, favoriteFiles: Set<String>, favorites: ArrayList<String>): ProfileIndexedMedia {
        if (shouldStop || (filterOverride ?: context.config.filterMedia) == 0) return ProfileIndexedMedia(emptyMap(), hashMapOf())
        val dateOverrides = HashMap<String, Long>()
        folders.toList().chunked(400).forEach { batch ->
            if (shouldStop) return ProfileIndexedMedia(emptyMap(), hashMapOf())
            runCatching { context.dateTakensDB.getDateTakensFromFolders(batch) }.getOrDefault(emptyList()).forEach { dateOverrides[it.fullPath] = it.taken }
        }
        favoriteFiles.toList().chunked(400).forEach { batch ->
            if (shouldStop) return ProfileIndexedMedia(emptyMap(), hashMapOf())
            runCatching { context.dateTakensDB.getDateTakensFromFiles(batch) }.getOrDefault(emptyList()).forEach { dateOverrides[it.fullPath] = it.taken }
        }
        val indexed = getIndexedMedia(false, false, favorites, false, true, dateOverrides, folders, favoriteFiles)
        val metadata = indexed.values.flatten().associateBy { it.path }
        return ProfileIndexedMedia(metadata, dateOverrides)
    }

    /** Supplements run after indexed publication. Indexed rows need no second Medium construction. */
    fun scanProfileFileSupplements(
        folders: Set<String>, favoriteFiles: Set<String>, favorites: ArrayList<String>, indexed: ProfileIndexedMedia,
        preferredPath: () -> String? = { null }, onBatch: (List<Medium>) -> Unit = {}
    ): ArrayList<Medium> {
        val metadata = indexed.mediaByPath
        val dateOverrides = indexed.customDatesByPath
        val result = LinkedHashMap<String, Medium>()
        val scoped = isRPlus() && !Environment.isExternalStorageManager()
        // Scoped storage can expose indexed media whose File API is inaccessible.
        if (scoped) result.putAll(metadata)
        val filter = filterOverride ?: context.config.filterMedia
        val remaining = folders.toMutableSet()
        while (remaining.isNotEmpty()) {
            if (shouldStop) throw java.util.concurrent.CancellationException()
            val preferred = preferredPath()?.substringBeforeLast('/')
            val folder = preferred?.takeIf { it in remaining } ?: remaining.first()
            remaining.remove(folder)
            val scanned = getMediaInFolder(folder, false, false, filter, true, true, true, favorites,
                context.config.showThumbnailVideoDuration, HashMap(), dateOverrides, metadata,
                onCandidateBatch = onBatch, preferredPath = preferredPath())
            scanned.forEach { result[it.path] = it }
        }
        if (favoriteFiles.isNotEmpty() && !shouldStop) {
            val scanned = getMediaInFolder(FAVORITES, false, false, filter, true, true, true, favorites,
                context.config.showThumbnailVideoDuration, HashMap(), dateOverrides, metadata,
                explicitFiles = favoriteFiles.map { File(it) }, onCandidateBatch = onBatch)
            scanned.forEach { result[it.path] = it }
        }
        return ArrayList(result.values)
    }

    /** Compatibility entry for callers that require only a final dataset. */
    fun getPhotoProfileMedia(folders: Set<String>, favoriteFiles: Set<String>, favorites: ArrayList<String>): ArrayList<Medium> {
        val indexed = queryProfileIndexedMedia(folders, favoriteFiles, favorites)
        return scanProfileFileSupplements(folders, favoriteFiles, favorites, indexed)
    }

    private fun getMediaInFolder(
        folder: String, isPickImage: Boolean, isPickVideo: Boolean, filterMedia: Int, getProperDateTaken: Boolean,
        getProperLastModified: Boolean, getProperFileSize: Boolean, favoritePaths: ArrayList<String>,
        getVideoDurations: Boolean, lastModifieds: HashMap<String, Long>, dateTakens: HashMap<String, Long>,
        indexedMetadata: Map<String, Medium>? = null, explicitFiles: List<File>? = null,
        onCandidateBatch: ((List<Medium>) -> Unit)? = null, preferredPath: String? = null
    ): ArrayList<Medium> {
        val media = ArrayList<Medium>()
        val isRecycleBin = folder == RECYCLE_BIN
        val deletedMedia = if (isRecycleBin) {
            context.getUpdatedDeletedMedia()
        } else {
            ArrayList()
        }

        val config = context.config
        val checkProperFileSize = getProperFileSize || config.fileLoadingPriority == PRIORITY_COMPROMISE
        val checkFileExistence = config.fileLoadingPriority == PRIORITY_VALIDITY
        val showHidden = showDotFiles ?: config.shouldShowHidden
        val favoritePathSet = favoritePaths.toHashSet()
        val showPortraits = filterMedia and TYPE_PORTRAITS != 0
        val fileSizes = if (!folder.startsWith('/') && !noMediaSnapshot.contains(folder) && indexedMetadata == null && (checkProperFileSize || checkFileExistence)) getFolderSizes(folder) else HashMap()

        val physical = folder.startsWith('/') && !isRecycleBin && explicitFiles == null
        val observation = if (physical) FolderReadObservation().also { folderObservations[folder] = it } else null
        val files = explicitFiles ?: when (folder) {
            FAVORITES -> favoritePaths.filter { showHidden || !it.contains("/.") }.map { File(it) }
            RECYCLE_BIN -> deletedMedia.map { File(it.path) }
            else -> try {
                val enumerationStarted = if (pipelineDiagnostics != null) android.os.SystemClock.elapsedRealtime() else 0L
                val enumeration = FolderRefreshDiagnostics.measure(traceRequest, "directory_enumeration") { folderFileAccess.enumerate(folder) }
                pipelineDiagnostics?.apply {
                    add("diskEnumerateCount")
                    add("diskEnumerateMs", (android.os.SystemClock.elapsedRealtime() - enumerationStarted).coerceAtLeast(0L))
                    if (enumeration.method.contains("saf", ignoreCase = true)) {
                        add("safOperationCount")
                        add("safOperationMs", (android.os.SystemClock.elapsedRealtime() - enumerationStarted).coerceAtLeast(0L))
                    }
                }
                observation?.apply {
                    method = enumeration.method
                    enumerated = enumeration.files.size
                    accessCurrent = enumeration.current
                    if (enumeration.limited) partial("limited_visibility")
                }
                enumeration.files
            } catch (error: Exception) {
                if (shouldStop || error is java.util.concurrent.CancellationException) throw java.util.concurrent.CancellationException()
                directoryReadFailures[folder] = error
                val hasIndexedRows = indexedMetadata?.values?.any {
                    MediaStoreFolderKey.of(it.parentPath) == MediaStoreFolderKey.of(folder)
                } == true
                if (noMediaSnapshot.contains(folder) || (reportReadFailures && !hasIndexedRows)) throw error
                return media
            }
        }

        var batchStart = 0
        var batchTime = android.os.SystemClock.elapsedRealtime()
        fun publishCandidates(force: Boolean = false) {
            if (onCandidateBatch == null || shouldStop || batchStart == media.size) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (!force && media.size - batchStart < 120 && now - batchTime < 200) return
            onCandidateBatch.invoke(ArrayList(media.subList(batchStart, media.size)))
            batchStart = media.size
            batchTime = now
        }
        var lastProgress = -500L
        fun publishScanProgress() {
            if (physical) onPageCandidate?.invoke(media.last(), observation!!.accessCurrent)
            publishCandidates()
            if (!physical || onFolderProgress == null || shouldStop) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastProgress < 500) return
            lastProgress = now
            onFolderProgress?.invoke(FolderMediaReadResult(ArrayList(media), FolderReadStatus.PARTIAL,
                observation!!.method, observation.enumerated, observation.reasons.toMap() + ("scan_in_progress" to 1),
                accessCurrent = observation.accessCurrent))
        }
        // Prioritize the live anchor without re-enumerating or changing final sorting.
        val preferredFiles = ViewerCommittedWindow.prioritize(files, preferredFolderOrder) { it.absolutePath }
        val orderedFiles = preferredPath?.let { anchor ->
            val selected = files.indexOfFirst { it.absolutePath == anchor }
            if (selected >= 0) files.subList(selected, files.size) + files.subList(0, selected) else files
        } ?: preferredFiles
        for (curFile in orderedFiles) {
            var file = curFile
            if (shouldStop) throw java.util.concurrent.CancellationException()

            var path = file.absolutePath
            var isPortrait = false
            val isImage = path.isImageFast()
            val isVideo = if (isImage) false else path.isVideoFast()
            val isGif = if (isImage || isVideo) false else path.isGif()
            val isRaw = if (isImage || isVideo || isGif) false else path.isRawFast()
            val isSvg = if (isImage || isVideo || isGif || isRaw) false else path.isSvg()

            if (!isImage && !isVideo && !isGif && !isRaw && !isSvg) {
                if (showPortraits && file.name.startsWith("img_", true) && file.isDirectory) {
                    val portraitFiles = file.listFiles() ?: continue
                    val cover = portraitFiles.firstOrNull { it.name.contains("cover", true) } ?: portraitFiles.firstOrNull()
                    if (cover != null && !files.contains(cover)) {
                        file = cover
                        path = cover.absolutePath
                        isPortrait = true
                    } else {
                        continue
                    }
                } else {
                    observation?.count("unsupported")
                    continue
                }
            }

            if (isVideo && (isPickImage || filterMedia and TYPE_VIDEOS == 0)) { observation?.count("type_filtered"); continue }

            if (isImage && (isPickVideo || filterMedia and TYPE_IMAGES == 0)) { observation?.count("type_filtered"); continue }

            if (isGif && filterMedia and TYPE_GIFS == 0) { observation?.count("type_filtered"); continue }

            if (isRaw && filterMedia and TYPE_RAWS == 0) { observation?.count("type_filtered"); continue }

            if (isSvg && filterMedia and TYPE_SVGS == 0) { observation?.count("type_filtered"); continue }

            val filename = file.name
            if (!showHidden && filename.startsWith('.')) { observation?.count("dot_filtered"); continue }

            // Profile queries already supplied complete metadata. Enumerate directories
            // only to discover unindexed files; do not re-query dates/sizes per folder.
            val indexed = indexedMetadata?.get(path)
            if (indexed != null && !isPortrait && !physical) {
                if (checkFileExistence && (!file.exists() || !file.isFile)) continue
                media.add(if (indexed.isFavorite == (path in favoritePathSet)) indexed else indexed.copy(isFavorite = path in favoritePathSet))
                publishCandidates()
                continue
            }

            val metadata = if (physical) try {
                val metadataStarted = if (pipelineDiagnostics != null) android.os.SystemClock.elapsedRealtime() else 0L
                FolderRefreshDiagnostics.measure(traceRequest, "file_metadata") { folderFileAccess.metadata(file) }.also {
                    pipelineDiagnostics?.apply {
                        add("metadataReadCount")
                        add("metadataReadMs", (android.os.SystemClock.elapsedRealtime() - metadataStarted).coerceAtLeast(0L))
                    }
                    if (!it.readable || !it.regular) {
                        if (!it.regular) observation?.count("not_file") else observation?.partial("unreadable")
                    }
                }
            } catch (error: Exception) {
                if (shouldStop || error is java.util.concurrent.CancellationException) throw java.util.concurrent.CancellationException()
                observation?.partial("metadata_failed")
                null
            } else null
            if (physical && (metadata == null || !metadata.readable || !metadata.regular)) continue
            var size = metadata?.size ?: 0L
            if (physical) {
                if (metadata!!.size == 0L) { observation?.count("zero_bytes"); continue }
                if (metadata.size == null) observation?.count("unknown_size_readable")
                if (metadata.modified == null) observation?.count("unknown_modified_readable")
            } else {
                if (checkProperFileSize || checkFileExistence) size = fileSizes.remove(path) ?: file.length()
                if ((checkProperFileSize || checkFileExistence) && size <= 0L) continue
                if (checkFileExistence && (!file.exists() || !file.isFile)) continue
            }

            if (indexed != null && !isPortrait) {
                // A fresh physical read wins over a stale MediaStore modification date/size.
                media.add(indexed.copy(isFavorite = path in favoritePathSet,
                    modified = metadata?.modified ?: indexed.modified,
                    size = metadata?.size ?: indexed.size,
                    taken = dateTakens[path] ?: if (indexed.takenIsFallback) metadata?.modified ?: indexed.taken else indexed.taken))
                publishScanProgress()
                continue
            }

            if (isRecycleBin) {
                deletedMedia.firstOrNull { it.path == path }?.apply {
                    media.add(this)
                }
            } else {
                val lastModified = metadata?.modified ?: if (getProperLastModified) {
                    file.lastModified().takeIf { it != 0L } ?: lastModifieds[path] ?: 0L
                } else 0L
                val dateTaken = if (getProperDateTaken) dateTakens[path] ?: lastModified else lastModified
                val videoDuration = if (getVideoDurations && isVideo) context.getDuration(path) ?: 0 else 0

                val type = when {
                    isVideo -> TYPE_VIDEOS
                    isGif -> TYPE_GIFS
                    isRaw -> TYPE_RAWS
                    isSvg -> TYPE_SVGS
                    isPortrait -> TYPE_PORTRAITS
                    else -> TYPE_IMAGES
                }

                val isFavorite = path in favoritePathSet
                val medium = Medium(null, filename, path, file.parent, lastModified, dateTaken, size, type, videoDuration, isFavorite, 0L, 0L,
                    takenIsFallback = path !in dateTakens)
                media.add(medium)
                publishScanProgress()
            }
        }

        if (shouldStop) throw java.util.concurrent.CancellationException()
        publishCandidates(force = true)
        FolderRefreshDiagnostics.event(traceRequest, "scan_output", media.map { it.path },
            "method=${observation?.method} status=${observation?.status} enumerated=${observation?.enumerated} reasons=${observation?.reasons}")
        return media
    }

    fun getAndroid11FolderMedia(
        isPickImage: Boolean,
        isPickVideo: Boolean,
        favoritePaths: ArrayList<String>,
        getFavoritePathsOnly: Boolean,
        getProperDateTaken: Boolean,
        dateTakens: HashMap<String, Long>,
        allowedFolders: Set<String>? = null
    ): HashMap<String, ArrayList<Medium>> {
        if (!isRPlus() || Environment.isExternalStorageManager()) return HashMap()
        return getIndexedMedia(isPickImage, isPickVideo, favoritePaths, getFavoritePathsOnly,
            getProperDateTaken, dateTakens, allowedFolders)
    }

    /** A direct-storage grant and MediaStore are independent capabilities. */
    internal fun queryPageIndex(
        isPickImage: Boolean, isPickVideo: Boolean, favorites: ArrayList<String>,
        dates: HashMap<String, Long>, folders: Set<String>?,
        onRow: (Medium) -> Unit
    ): HashMap<String, ArrayList<Medium>>? {
        return try {
            getIndexedMedia(isPickImage, isPickVideo, favorites, false, true, dates, folders, onRow = onRow)
        } catch (error: Exception) {
            querySignal()
            FolderRefreshDiagnostics.event(traceRequest, "index_preview_failed", detail = error.javaClass.simpleName)
            null
        }
    }

    /** Optional metadata can fall back to File values, but must still cancel live queries. */
    private fun queryMetadataCursor(
        uri: Uri, projection: Array<String>, selection: String? = null, args: Array<String>? = null,
        callback: (Cursor) -> Unit
    ) {
        try {
            queryMediaCursor(uri, projection, selection, args, callback)
        } catch (error: android.os.OperationCanceledException) {
            throw error
        } catch (error: Exception) {
            if (Images.Media.DATE_TAKEN in projection) dateMetadataFailed = true
            android.util.Log.w("GalleryMedia", "Optional indexed metadata unavailable", error)
        }
    }

    /** Primary scans must distinguish provider failure from a successful empty cursor. */
    private fun queryMediaCursor(
        uri: Uri, projection: Array<String>, selection: String?, args: Array<String>?,
        callback: (Cursor) -> Unit
    ) {
        val started = if (pipelineDiagnostics != null) android.os.SystemClock.elapsedRealtime() else 0L
        var rows = 0L
        pipelineDiagnostics?.add("mediaStoreQueryCount")
        try {
            val cursor = context.contentResolver.query(uri, projection, selection, args, null, querySignal())
                ?: run {
                    if (reportReadFailures) throw java.io.IOException("MediaStore did not return a cursor")
                    return
                }
            cursor.use {
                while (!shouldStop && it.moveToNext()) {
                    rows++
                    callback(it)
                }
            }
        } finally {
            pipelineDiagnostics?.apply {
                add("mediaStoreQueryMs", (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(0L))
                add("mediaStoreRows", rows)
            }
        }
    }

    /** Same complete projection in both storage permission modes. */
    private fun getIndexedMedia(
        isPickImage: Boolean, isPickVideo: Boolean, favoritePaths: ArrayList<String>,
        getFavoritePathsOnly: Boolean, getProperDateTaken: Boolean,
        dateTakens: HashMap<String, Long>, allowedFolders: Set<String>?,
        allowedPaths: Set<String> = emptySet(),
        onRow: ((Medium) -> Unit)? = null
    ): HashMap<String, ArrayList<Medium>> {
        querySignal() // Cancellation is not a successful empty library.
        val media = HashMap<String, ArrayList<Medium>>()
        val filterMedia = filterOverride ?: context.config.filterMedia
        val showHidden = showDotFiles ?: context.config.shouldShowHidden
        val favoritePathSet = favoritePaths.toHashSet()
        val folderScope = allowedFolders?.mapTo(HashSet()) { MediaStoreFolderKey.of(it) }
        if (folderScope != null && folderScope.isEmpty() && allowedPaths.isEmpty()) return media

        val projection = arrayOf(
            Images.Media._ID,
            Images.Media.DISPLAY_NAME,
            Images.Media.DATA,
            Images.Media.DATE_MODIFIED,
            Images.Media.DATE_TAKEN,
            Images.Media.SIZE,
            MediaStore.MediaColumns.DURATION
        )

        val uri = Files.getContentUri("external")
        val queries = if (folderScope == null) {
            listOf(PhotoMediaQueryPlan.Query(null, null))
        } else {
            PhotoMediaQueryPlan.folderQueries(folderScope, Images.Media.DATA) +
                PhotoMediaQueryPlan.pathQueries(allowedPaths, Images.Media.DATA)
        }
        val queryStarted = GalleryPerfTrace.begin()
        var indexedCount = 0
        var rowFailure: Exception? = null
        for (query in queries) {
            if (shouldStop) break
            queryMediaCursor(uri, projection, query.selection, query.args) { cursor ->
                if (shouldStop) {
                    return@queryMediaCursor
                }

                val accepted = try {
                    val mediaStoreId = cursor.getLongValue(Images.Media._ID)
                    val filename = cursor.getStringValue(Images.Media.DISPLAY_NAME)
                    val path = cursor.getStringValue(Images.Media.DATA)
                    if (folderScope != null && path !in allowedPaths && !PhotoMediaQueryPlan.includesDirectFile(path, folderScope)) {
                        return@queryMediaCursor
                    }
                    if (getFavoritePathsOnly && path !in favoritePathSet) {
                        return@queryMediaCursor
                    }

                    val isPortrait = false
                    val isImage = path.isImageFast()
                    val isVideo = if (isImage) false else path.isVideoFast()
                    val isGif = if (isImage || isVideo) false else path.isGif()
                    val isRaw = if (isImage || isVideo || isGif) false else path.isRawFast()
                    val isSvg = if (isImage || isVideo || isGif || isRaw) false else path.isSvg()

                    if (!isImage && !isVideo && !isGif && !isRaw && !isSvg) {
                        return@queryMediaCursor
                    }

                    if (isVideo && (isPickImage || filterMedia and TYPE_VIDEOS == 0))
                        return@queryMediaCursor

                    if (isImage && (isPickVideo || filterMedia and TYPE_IMAGES == 0))
                        return@queryMediaCursor

                    if (isGif && filterMedia and TYPE_GIFS == 0)
                        return@queryMediaCursor

                    if (isRaw && filterMedia and TYPE_RAWS == 0)
                        return@queryMediaCursor

                    if (isSvg && filterMedia and TYPE_SVGS == 0)
                        return@queryMediaCursor

                    if (!showHidden && (filename.startsWith('.') || (getFavoritePathsOnly && path.contains("/."))))
                        return@queryMediaCursor

                    val size = cursor.getLongValue(Images.Media.SIZE)
                    if (size <= 0L) {
                        return@queryMediaCursor
                    }

                    val type = when {
                        isVideo -> TYPE_VIDEOS
                        isGif -> TYPE_GIFS
                        isRaw -> TYPE_RAWS
                        isSvg -> TYPE_SVGS
                        isPortrait -> TYPE_PORTRAITS
                        else -> TYPE_IMAGES
                    }

                    val lastModified = cursor.getLongValue(Images.Media.DATE_MODIFIED) * 1000
                    var dateTaken = cursor.getLongValue(Images.Media.DATE_TAKEN)

                    if (getProperDateTaken) {
                        // Do not consume a shared override: the same mapping also
                        // serves filesystem fallbacks and other directory cards.
                        dateTaken = dateTakens[path] ?: dateTaken
                    }

                    val takenIsFallback = dateTaken == 0L
                    if (takenIsFallback) dateTaken = lastModified

                    val videoDuration = Math.round(cursor.getIntValue(MediaStore.MediaColumns.DURATION) / 1000.toDouble()).toInt()
                    val isFavorite = path in favoritePathSet
                    val medium =
                        Medium(null, filename, path, path.getParentPath(), lastModified, dateTaken, size, type, videoDuration, isFavorite, 0L, mediaStoreId, takenIsFallback = takenIsFallback)
                    val parent = MediaStoreFolderKey.of(medium.parentPath)
                    val currentFolderMedia = media[parent]
                    if (currentFolderMedia == null) {
                        media[parent] = ArrayList<Medium>()
                    }

                    media[parent]?.add(medium)
                    indexedCount++
                    medium
                } catch (e: Exception) {
                    rowFailure = e
                    android.util.Log.w("GalleryMedia", "Could not read indexed media row", e)
                    null
                }
                if (accepted != null) onRow?.invoke(accepted)
            }
        }
        GalleryPerfTrace.end(
            if (folderScope == null) "media_store_all" else "media_store_scoped",
            queryStarted, indexedCount
        )

        querySignal() // Also reject cancellation that arrived while consuming rows.
        if (reportReadFailures && indexedCount == 0 && rowFailure != null) {
            throw java.io.IOException("MediaStore returned unreadable metadata", rowFailure)
        }
        return media
    }

    private fun getMediaOnOTG(
        folder: String, isPickImage: Boolean, isPickVideo: Boolean, filterMedia: Int, favoritePaths: ArrayList<String>,
        getVideoDurations: Boolean
    ): ArrayList<Medium> {
        val media = ArrayList<Medium>()
        val files = context.getDocumentFile(folder)?.listFiles() ?: run {
            if (reportReadFailures) throw java.io.IOException("External storage is unavailable")
            return media
        }
        val checkFileExistence = context.config.fileLoadingPriority == PRIORITY_VALIDITY
        val showHidden = showDotFiles ?: context.config.shouldShowHidden
        val OTGPath = context.config.OTGPath

        for (file in files) {
            if (shouldStop) {
                break
            }

            val filename = file.name ?: continue
            val isImage = filename.isImageFast()
            val isVideo = if (isImage) false else filename.isVideoFast()
            val isGif = if (isImage || isVideo) false else filename.isGif()
            val isRaw = if (isImage || isVideo || isGif) false else filename.isRawFast()
            val isSvg = if (isImage || isVideo || isGif || isRaw) false else filename.isSvg()

            if (!isImage && !isVideo && !isGif && !isRaw && !isSvg)
                continue

            if (isVideo && (isPickImage || filterMedia and TYPE_VIDEOS == 0))
                continue

            if (isImage && (isPickVideo || filterMedia and TYPE_IMAGES == 0))
                continue

            if (isGif && filterMedia and TYPE_GIFS == 0)
                continue

            if (isRaw && filterMedia and TYPE_RAWS == 0)
                continue

            if (isSvg && filterMedia and TYPE_SVGS == 0)
                continue

            if (!showHidden && filename.startsWith('.'))
                continue

            val size = file.length()
            if (size <= 0L || (checkFileExistence && !context.getDoesFilePathExist(file.uri.toString(), OTGPath)))
                continue

            val dateTaken = file.lastModified()
            val dateModified = file.lastModified()

            val type = when {
                isVideo -> TYPE_VIDEOS
                isGif -> TYPE_GIFS
                isRaw -> TYPE_RAWS
                isSvg -> TYPE_SVGS
                else -> TYPE_IMAGES
            }

            val path = Uri.decode(
                file.uri.toString().replaceFirst("${context.config.OTGTreeUri}/document/${context.config.OTGPartition}%3A", "${context.config.OTGPath}/")
            )
            val videoDuration = if (getVideoDurations) context.getDuration(path) ?: 0 else 0
            val isFavorite = favoritePaths.contains(path)
            val medium = Medium(null, filename, path, folder, dateModified, dateTaken, size, type, videoDuration, isFavorite, 0L, 0L, takenIsFallback = true)
            media.add(medium)
        }

        return media
    }

    /** User-edited capture dates only. The indexed MediaStore cursor already supplies normal dates. */
    fun getCustomDateTakenOverrides(): HashMap<String, Long> {
        val started = GalleryPerfTrace.begin()
        val overrides = HashMap<String, Long>()
        try {
            context.dateTakensDB.getAllDateTakens().forEach { date ->
                if (!shouldStop) overrides[date.fullPath] = date.taken
            }
        } catch (_: Exception) {
            dateMetadataFailed = true
        }
        GalleryPerfTrace.end("date_overrides", started, overrides.size)
        return overrides
    }

    /** Scoped indexes already include dates. Legacy disk scans query dates only, never modification dates. */
    internal fun directoryDates(path: String): HashMap<String, Long> =
        if (isRPlus() && !isExternalStorageManager()) getSelectedFolderDateOverrides(listOf(path))
        else getFolderDateTakens(path)

    /** Only custom dates for selected profile folders; avoids loading the entire media store. */
    fun getSelectedFolderDateOverrides(folders: Collection<String>): HashMap<String, Long> {
        val dates = HashMap<String, Long>()
        folders.forEach { folder ->
            if (shouldStop) return@forEach
            runCatching { context.dateTakensDB.getDateTakensFromPath(folder) }
                .onFailure { dateMetadataFailed = true }.getOrNull()?.forEach { dates[it.fullPath] = it.taken }
        }
        return dates
    }

    fun getFolderDateTakens(folder: String): HashMap<String, Long> {
        allDateTakens?.let { return it }
        folderDateCache[folder]?.let { return it }
        val dateTakens = HashMap<String, Long>()
        if (folder != FAVORITES) {
            val projection = arrayOf(
                Images.Media.DATA,
                Images.Media.DATE_TAKEN
            )

            val uri = Files.getContentUri("external")
            val selection = "${Images.Media.DATA} LIKE ? AND ${Images.Media.DATA} NOT LIKE ?"
            val selectionArgs = arrayOf("$folder/%", "$folder/%/%")

            queryMetadataCursor(uri, projection, selection, selectionArgs) { cursor ->
                try {
                    val dateTaken = cursor.getLongValue(Images.Media.DATE_TAKEN)
                    if (dateTaken != 0L) {
                        val path = cursor.getStringValue(Images.Media.DATA)
                        if (path.getParentPath() == folder) dateTakens[path] = dateTaken
                    }
                } catch (e: Exception) {
                }
            }
        }

        val dateTakenValues = try {
            if (folder == FAVORITES) {
                context.dateTakensDB.getAllDateTakens()
            } else {
                context.dateTakensDB.getDateTakensFromPath(folder)
            }
        } catch (e: Exception) {
            dateMetadataFailed = true
            return dateTakens
        }

        dateTakenValues.forEach {
            dateTakens[it.fullPath] = it.taken
        }

        folderDateCache[folder] = dateTakens
        return dateTakens
    }

    fun getDateTakens(): HashMap<String, Long> {
        allDateTakens?.let { return it }
        val dateTakens = HashMap<String, Long>()
        val projection = arrayOf(
            Images.Media.DATA,
            Images.Media.DATE_TAKEN
        )

        val uri = Files.getContentUri("external")

        try {
            queryMetadataCursor(uri, projection) { cursor ->
                try {
                    val dateTaken = cursor.getLongValue(Images.Media.DATE_TAKEN)
                    if (dateTaken != 0L) {
                        val path = cursor.getStringValue(Images.Media.DATA)
                        dateTakens[path] = dateTaken
                    }
                } catch (e: Exception) {
                }
            }

            val dateTakenValues = context.dateTakensDB.getAllDateTakens()

            dateTakenValues.forEach {
                dateTakens[it.fullPath] = it.taken
            }
        } catch (e: Exception) {
            dateMetadataFailed = true
        }

        allDateTakens = dateTakens
        return dateTakens
    }

    fun getFolderLastModifieds(folder: String): HashMap<String, Long> {
        val lastModifieds = HashMap<String, Long>()
        if (folder != FAVORITES) {
            val projection = arrayOf(
                Images.Media.DISPLAY_NAME,
                Images.Media.DATE_MODIFIED
            )

            val uri = Files.getContentUri("external")
            val selection = "${Images.Media.DATA} LIKE ? AND ${Images.Media.DATA} NOT LIKE ?"
            val selectionArgs = arrayOf("$folder/%", "$folder/%/%")

            queryMetadataCursor(uri, projection, selection, selectionArgs) { cursor ->
                try {
                    val lastModified = cursor.getLongValue(Images.Media.DATE_MODIFIED) * 1000
                    if (lastModified != 0L) {
                        val name = cursor.getStringValue(Images.Media.DISPLAY_NAME)
                        lastModifieds["$folder/$name"] = lastModified
                    }
                } catch (e: Exception) {
                }
            }
        }

        return lastModifieds
    }

    fun getLastModifieds(): HashMap<String, Long> {
        val lastModifieds = HashMap<String, Long>()
        val projection = arrayOf(
            Images.Media.DATA,
            Images.Media.DATE_MODIFIED
        )

        val uri = Files.getContentUri("external")

        try {
            queryMetadataCursor(uri, projection) { cursor ->
                try {
                    val lastModified = cursor.getLongValue(Images.Media.DATE_MODIFIED) * 1000
                    if (lastModified != 0L) {
                        val path = cursor.getStringValue(Images.Media.DATA)
                        lastModifieds[path] = lastModified
                    }
                } catch (e: Exception) {
                }
            }
        } catch (e: Exception) {
        }

        return lastModifieds
    }

    private fun getFolderSizes(folder: String): HashMap<String, Long> {
        val sizes = HashMap<String, Long>()
        if (folder != FAVORITES) {
            val projection = arrayOf(
                Images.Media.DISPLAY_NAME,
                Images.Media.SIZE
            )

            val uri = Files.getContentUri("external")
            val selection = "${Images.Media.DATA} LIKE ? AND ${Images.Media.DATA} NOT LIKE ?"
            val selectionArgs = arrayOf("$folder/%", "$folder/%/%")

            queryMetadataCursor(uri, projection, selection, selectionArgs) { cursor ->
                try {
                    val size = cursor.getLongValue(Images.Media.SIZE)
                    if (size != 0L) {
                        val name = cursor.getStringValue(Images.Media.DISPLAY_NAME)
                        sizes["$folder/$name"] = size
                    }
                } catch (e: Exception) {
                }
            }
        }

        return sizes
    }

    fun sortMedia(media: ArrayList<Medium>, sorting: Int) {
        val diagnostics = pipelineDiagnostics
        val sortStarted = if (diagnostics != null) android.os.SystemClock.elapsedRealtime() else 0L
        diagnostics?.apply {
            add("sortCount")
            add("sortInputItems", media.size.toLong())
            set("sortMode", sorting.toLong())
        }
        try { FolderRefreshDiagnostics.measure(traceRequest, "sorting") {
        if (sorting and SORT_BY_RANDOM != 0) {
            media.shuffle()
            return
        }

        media.sortWith { o1, o2 ->
            o1 as Medium
            o2 as Medium
            var result = when {
                sorting and SORT_BY_NAME != 0 -> {
                    if (sorting and SORT_USE_NUMERIC_VALUE != 0) {
                        AlphanumericComparator().compare(o1.name.normalizeString().lowercase(Locale.getDefault()), o2.name.normalizeString().lowercase(Locale.getDefault()))
                    } else {
                        o1.name.normalizeString().lowercase(Locale.getDefault()).compareTo(o2.name.normalizeString().lowercase(Locale.getDefault()))
                    }
                }

                sorting and SORT_BY_PATH != 0 -> {
                    if (sorting and SORT_USE_NUMERIC_VALUE != 0) {
                        AlphanumericComparator().compare(o1.path.lowercase(Locale.getDefault()), o2.path.lowercase(Locale.getDefault()))
                    } else {
                        o1.path.lowercase(Locale.getDefault()).compareTo(o2.path.lowercase(Locale.getDefault()))
                    }
                }

                sorting and SORT_BY_SIZE != 0 -> o1.size.compareTo(o2.size)
                sorting and SORT_BY_DATE_MODIFIED != 0 -> o1.modified.compareTo(o2.modified)
                else -> o1.taken.compareTo(o2.taken)
            }

            // Equal dates/sizes/names must not inherit enumeration or stage order.
            // Grid and Viewer use this same total order; random remains untouched.
            if (result == 0) result = o1.path.compareTo(o2.path)
            if (sorting and SORT_DESCENDING != 0) {
                result *= -1
            }
            result
        }
        } } finally {
            if (diagnostics != null) diagnostics.add(
                "sortMs", (android.os.SystemClock.elapsedRealtime() - sortStarted).coerceAtLeast(0L)
            )
        }
    }

    fun groupMedia(media: ArrayList<Medium>, path: String): ArrayList<ThumbnailItem> {
        val pathToCheck = if (path.isEmpty()) SHOW_ALL else path
        val currentGrouping = context.config.getFolderGrouping(pathToCheck)
        if (currentGrouping and GROUP_BY_NONE != 0) {
            return media as ArrayList<ThumbnailItem>
        }

        val thumbnailItems = ArrayList<ThumbnailItem>()
        if (context.config.scrollHorizontally) {
            media.mapTo(thumbnailItems) { it }
            return thumbnailItems
        }

        val mediumGroups = LinkedHashMap<String, ArrayList<Medium>>()
        media.forEach {
            val key = it.getGroupingKey(currentGrouping)
            if (!mediumGroups.containsKey(key)) {
                mediumGroups[key] = ArrayList()
            }
            mediumGroups[key]!!.add(it)
        }

        val sortDescending = currentGrouping and GROUP_DESCENDING != 0
        val sorted = if (currentGrouping and GROUP_BY_LAST_MODIFIED_DAILY != 0 || currentGrouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0 ||
            currentGrouping and GROUP_BY_DATE_TAKEN_DAILY != 0 || currentGrouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0
        ) {
            mediumGroups.toSortedMap(if (sortDescending) compareByDescending {
                it.toLongOrNull() ?: 0L
            } else {
                compareBy { it.toLongOrNull() ?: 0L }
            })
        } else {
            mediumGroups.toSortedMap(if (sortDescending) compareByDescending { it } else compareBy { it })
        }

        mediumGroups.clear()
        for ((key, value) in sorted) {
            mediumGroups[key] = value
        }

        val today = formatDate(System.currentTimeMillis().toString(), true)
        val yesterday = formatDate((System.currentTimeMillis() - DAY_SECONDS * 1000).toString(), true)
        for ((key, value) in mediumGroups) {
            var currentGridPosition = 0
            val sectionKey = getFormattedKey(key, currentGrouping, today, yesterday, value.size)
            thumbnailItems.add(ThumbnailSection(sectionKey, "$currentGrouping:$key"))

            value.forEach {
                it.gridPosition = currentGridPosition++
            }

            thumbnailItems.addAll(value)
        }

        return thumbnailItems
    }

    private fun getFormattedKey(key: String, grouping: Int, today: String, yesterday: String, count: Int): String {
        var result = when {
            grouping and GROUP_BY_LAST_MODIFIED_DAILY != 0 || grouping and GROUP_BY_DATE_TAKEN_DAILY != 0 -> getFinalDate(
                formatDate(key, true),
                today,
                yesterday
            )

            grouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0 || grouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0 -> formatDate(key, false)
            grouping and GROUP_BY_FILE_TYPE != 0 -> getFileTypeString(key)
            grouping and GROUP_BY_EXTENSION != 0 -> key.uppercase(Locale.getDefault())
            grouping and GROUP_BY_FOLDER != 0 -> context.humanizePath(key)
            else -> key
        }

        if (result.isEmpty()) {
            result = context.getString(org.fossify.commons.R.string.unknown)
        }

        return if (grouping and GROUP_SHOW_FILE_COUNT != 0) {
            "$result ($count)"
        } else {
            result
        }
    }

    private fun getFinalDate(date: String, today: String, yesterday: String): String {
        return when (date) {
            today -> context.getString(org.fossify.commons.R.string.today)
            yesterday -> context.getString(org.fossify.commons.R.string.yesterday)
            else -> date
        }
    }

    private fun formatDate(timestamp: String, showDay: Boolean): String {
        return if (timestamp.areDigitsOnly()) {
            val cal = Calendar.getInstance(Locale.ENGLISH)
            cal.timeInMillis = timestamp.toLong()
            val format = if (showDay) context.config.dateFormat else "MMMM yyyy"
            DateFormat.format(format, cal).toString()
        } else {
            ""
        }
    }

    private fun getFileTypeString(key: String): String {
        val stringId = when (key.toInt()) {
            TYPE_IMAGES -> R.string.images
            TYPE_VIDEOS -> R.string.videos
            TYPE_GIFS -> R.string.gifs
            TYPE_RAWS -> R.string.raw_images
            TYPE_SVGS -> R.string.svgs
            else -> R.string.portraits
        }
        return context.getString(stringId)
    }
}
