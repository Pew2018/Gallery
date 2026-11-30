package org.fossify.gallery.asynctasks

import android.content.Context
import android.os.AsyncTask
import org.fossify.commons.extensions.getDuration
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isRestrictedWithSAFSdk30
import org.fossify.commons.helpers.SORT_BY_RANDOM
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.SORT_BY_DATE_MODIFIED
import org.fossify.commons.helpers.SORT_BY_DATE_TAKEN
import org.fossify.commons.helpers.SORT_BY_SIZE
import org.fossify.gallery.extensions.favoriteProtection
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.getFavoritePaths
import org.fossify.gallery.helpers.*
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

internal class GetMediaAsynctask(
    val context: Context, val mPath: String, val isPickImage: Boolean = false, val isPickVideo: Boolean = false,
    val showAll: Boolean, val onFailure: (Exception) -> Unit = {},
    private val cachedMediaFallback: List<Medium> = emptyList(),
    private val onPartialFailure: (Map<String, Exception>) -> Unit = {},
    private val favoritePathsOverride: ArrayList<String>? = null,
    private val favoriteSessionId: String? = null,
    private val photoProfileId: String? = null,
    private val photoSessionId: String? = null,
    private val photoAllowPreview: Boolean = true,
    private val photoAnchorPath: String? = null,
    private val photoReuseProducer: Boolean = false,
    private val photoOrder: StagedMediaOrder? = null,
    /** Root-transition token of the tap that started this load, when there is one. */
    private val photoNavigationToken: String? = null,
    /** Process-unique diagnostic id shared with the grid-side events of the same tap. */
    private val photoDiagnosticRequestId: String? = null,
    /** Displayed rows kept for visual continuity during a refresh of the same scope. */
    private val photoRefreshBaseline: PhotoRefreshBaseline? = null,
    private val photoDisplayedGridSize: Int = 0,
    private val photoBaselineComplete: Boolean = false,
    private val photoBrowseHeadroom: () -> Int = { Int.MAX_VALUE },
    private val onPhotoResult: ((PhotoLoadResult) -> Unit)? = null,
    private val manualRefresh: Boolean = false,
    private val folderSessionId: String? = null,
    private val requestId: Long = 0,
    private val diagnosticLoadReason: String? = null,
    private val folderPriorityPaths: List<String>? = null,
    private val onScanCancelled: (() -> Unit)? = null,
    private val retainSortMetadata: Boolean = false,
    private val pagePreviewTarget: Int = 0,
    private val reuseAllMediaIndex: Boolean = false,
    private val onPagePreview: ((MediaPageBatch) -> Unit)? = null,
    private val onFolderPreview: ((FolderMediaReadResult, ArrayList<ThumbnailItem>) -> Unit)? = null,
    private val onSortingMetadataRefreshRequired: (() -> Unit)? = null,
    private val onFavoritePreview: ((List<Medium>, Set<String>) -> Unit)? = null,
    private val onFolderDetails: ((List<Medium>) -> Unit)? = null,
    val callback: (media: ArrayList<ThumbnailItem>) -> Unit
) :
    AsyncTask<Void, PhotoLoadResult, ArrayList<ThumbnailItem>>() {
    private val diagnosticSource = when {
        photoProfileId != null || mPath == PhotoProfileMediaLoader.PATH -> "PHOTO_PROFILE"
        mPath == FAVORITES -> "FAVORITES"
        mPath == RECYCLE_BIN -> "RECYCLE_BIN"
        showAll -> "FOLDER"
        else -> "FOLDER"
    }
    private val pipelineDiagnostics = if (GalleryDiagnosticLogger.isEnabled())
        MediaPipelineDiagnostics.create(
            if (photoProfileId != null) "photo-profile:$photoProfileId" else mPath,
            diagnosticSource, if (manualRefresh) "REFRESH" else diagnosticLoadReason ?: "INITIAL", requestId,
            permissionMode = when {
                android.os.Build.VERSION.SDK_INT < 30 -> "LEGACY"
                android.os.Environment.isExternalStorageManager() -> "ALL_FILES"
                else -> "SCOPED_STORAGE"
            },
            diagnosticRequestId = photoDiagnosticRequestId
        ) else null
    internal var requestDiagnostics: MediaRequestDiagnostics? = null
    private val createdAtElapsedMs = android.os.SystemClock.elapsedRealtime()
    private var queuedAtElapsedMs = createdAtElapsedMs
    private var workerStartedElapsedMs = createdAtElapsedMs
    private var workerFinishedElapsedMs = createdAtElapsedMs
    private val mediaFetcher = MediaFetcher(context, reportReadFailures = true, discoverUnindexedFolders = manualRefresh).also {
        it.traceRequest = requestId
        it.preferredFolderOrder = folderPriorityPaths
        it.pipelineDiagnostics = pipelineDiagnostics
    }
    init {
        pipelineDiagnostics?.apply {
            add("cacheLookupCount")
            if (cachedMediaFallback.isEmpty()) add("cacheMissCount") else {
                add("cacheHitCount")
                add("cachedItemCount", cachedMediaFallback.size.toLong())
            }
        }
    }
    internal var folderReadResult: FolderMediaReadResult? = null
    internal var preparedSorting: Int? = null
        private set
    internal var pageAccessCurrent: (() -> Boolean)? = null
        private set
    internal var pageAccessCurrentAfterFilterChange: (() -> Boolean)? = null
        private set
    private var sortingMetadataRefreshRequired = false
        private set
    /** Captured before cache fallback/group headers; never use an Adapter for directory counts. */
    internal var folderStatsMediaSnapshot: List<Medium> = emptyList()
        private set
    internal var scanResult = GalleryScanResult(GalleryScanState.CANCELLED)
        private set
    private val folderSubscribers = CopyOnWriteArrayList<FolderScanSubscriber>()
    private val subscriberClosed = AtomicBoolean(false)

    internal val sharesFolderScan: Boolean
        get() = !showAll && mPath.startsWith('/') && mPath != RECYCLE_BIN && mPath != FAVORITES

    internal fun matchesSharedFolder(folder: String, session: String?): Boolean =
        sharesFolderScan && mPath == folder && folderSessionId == session &&
            !isCancelled && status != AsyncTask.Status.FINISHED && !subscriberClosed.get()

    /** Returns false once this scan can no longer deliver a later result. */
    internal fun addFolderSubscriber(subscriber: FolderScanSubscriber): Boolean {
        if (!matchesSharedFolder(mPath, folderSessionId)) return false
        folderSubscribers.add(subscriber)
        if (subscriberClosed.get()) {
            folderSubscribers.remove(subscriber)
            return false
        }
        return true
    }

    internal fun removeFolderSubscriber(subscriber: FolderScanSubscriber) {
        folderSubscribers.remove(subscriber)
    }

    private fun notifyPreview(stage: DisplayedSourceStage, rows: List<Medium>) {
        if (subscriberClosed.get() || folderSubscribers.isEmpty()) return
        folderSubscribers.forEach { runCatching { it.onPreview(stage, rows) } }
    }

    private fun notifyComplete(media: List<ThumbnailItem>) {
        if (!subscriberClosed.compareAndSet(false, true)) return
        RunningFolderScan.clear(this)
        val result = scanResult
        folderSubscribers.forEach { runCatching { it.onComplete(media, result) } }
        folderSubscribers.clear()
    }

    private fun notifyFailure(error: Exception) {
        if (!subscriberClosed.compareAndSet(false, true)) return
        RunningFolderScan.clear(this)
        folderSubscribers.forEach { runCatching { it.onFailure(error) } }
        folderSubscribers.clear()
    }

    private fun notifyCancelled() {
        if (!subscriberClosed.compareAndSet(false, true)) return
        RunningFolderScan.clear(this)
        folderSubscribers.forEach { runCatching { it.onCancelled() } }
        folderSubscribers.clear()
    }

    private var successfulSources = 0
    private var scanFailure: Exception? = null
    private var folderFailures: Map<String, Exception> = emptyMap()
    private var profileResult: PhotoLoadResult? = null
    private val diagnosticProfileStages = HashSet<String>()
    /** Non-null only when a public single-folder scan was stable at start and completion. */
    internal var folderCatalogCheckpoint: FolderReturnCheckpoint? = null
        private set
    @Volatile internal var viewerScanCheckpoint: FolderReturnCheckpoint? = null
        private set
    @Volatile private var viewerFolderObservation: org.fossify.gallery.helpers.FolderScanObservation? = null
    internal val viewerFolderUnchanged get() = viewerFolderObservation?.unchanged == true
    internal val folderCatalogObservation get() = viewerFolderObservation

    private fun observeViewerFolder() {
        if (isCancelled || mediaFetcher.shouldStop) return
        val checkpoint = FolderReturnCheckpoint.captureForViewerScan(context, mPath) ?: return
        val observation = runCatching {
            org.fossify.gallery.helpers.FolderScanObservation(java.io.File(checkpoint.canonicalFolder))
        }.getOrNull() ?: return
        synchronized(this) {
            if (isCancelled || mediaFetcher.shouldStop) {
                observation.stop()
            } else {
                viewerFolderObservation = observation
                viewerScanCheckpoint = checkpoint
            }
        }
    }

    @Synchronized internal fun stopWatchingViewerFolder() {
        viewerFolderObservation?.stop()
        viewerFolderObservation = null
    }
    @Volatile var favoriteRelationshipSnapshot: Set<String>? = null
        private set

    internal var durationReader: (String) -> Int = { context.getDuration(it) ?: 0 }
    private val delivery = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onPreExecute() {
        super.onPreExecute()
        queuedAtElapsedMs = android.os.SystemClock.elapsedRealtime()
        requestDiagnostics?.admit()
    }

    private fun folderAllowed(path: String): Boolean {
        val parent = java.io.File(path).parent ?: return false
        return FolderUnlockSessionManager.findProtectedAncestor(parent, context.config::isFolderProtected) == null ||
            FolderUnlockSessionManager.isMediaAuthorized(folderSessionId, path, context.config::isFolderProtected)
    }
    override fun doInBackground(vararg params: Void): ArrayList<ThumbnailItem> {
        workerStartedElapsedMs = android.os.SystemClock.elapsedRealtime()
        requestDiagnostics?.workerStarted()
        FolderRefreshDiagnostics.event(requestId, "scan_started", detail = "source=${if (photoProfileId != null) "photo_profile" else if (showAll) "all_media" else if (mPath == FAVORITES) "favorites" else "folder"}")
        FolderRefreshDiagnostics.event(requestId, "worker_started")
        return try {
        val noMediaFolder = !showAll && mPath.startsWith('/') && photoProfileId == null &&
            mPath != PhotoProfileMediaLoader.PATH && mediaFetcher.noMediaSnapshot.contains(mPath)
        if (noMediaFolder) requestDiagnostics?.workerSource(ViewerScopeType.NOMEDIA_FOLDER)
        if (!noMediaFolder && !showAll && !isPickImage && !isPickVideo && folderSessionId == null &&
            onPagePreview != null && mPath.startsWith('/') && mPath != RECYCLE_BIN && photoProfileId == null) {
            observeViewerFolder()
        }
        if (mPath == PhotoProfileMediaLoader.PATH || photoProfileId != null) {
            val loader = PhotoProfileMediaLoader(context, mediaFetcher, photoSessionId, { isCancelled }, pipelineDiagnostics, photoOrder,
                photoNavigationToken, photoDiagnosticRequestId ?: GalleryDiagnosticLogger.nextPhotoRequestId(),
                photoRefreshBaseline, photoDisplayedGridSize, photoBaselineComplete, photoBrowseHeadroom)
            val final = loader.loadStaged(photoProfileId, photoAllowPreview && onPhotoResult != null, photoAnchorPath,
                forceScan = manualRefresh, reuseActiveProducer = photoReuseProducer) {
                if (!isCancelled) publishProgress(it.snapshotForUi())
            }
            scanResult = GalleryScanResult(if (final.stage == PhotoLoadStage.COMPLETE)
                GalleryScanState.COMPLETE else GalleryScanState.PARTIAL)
            profileResult = final.snapshotForUi()
            return ArrayList(final.media)
        }
        val pathToUse = if (showAll) SHOW_ALL else mPath
        val folderGrouping = context.config.getFolderGrouping(pathToUse)
        val folderSorting = context.config.getFolderSorting(pathToUse)
        // Retain sortable fields for physical folders and Favorites in this one
        // scan. A choice made while scanning must not restart enumeration just
        // because its numeric fields were not requested at scan start.
        val progressivePage = onPagePreview != null
        val usePageIndex = progressivePage || reuseAllMediaIndex
        val physicalSortMetadata = retainSortMetadata && (showAll || mPath.startsWith('/') || mPath == FAVORITES) &&
            mPath != RECYCLE_BIN
        val getProperDateTaken = physicalSortMetadata || folderSorting and SORT_BY_DATE_TAKEN != 0 ||
            folderGrouping and GROUP_BY_DATE_TAKEN_DAILY != 0 ||
            folderGrouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0

        val getProperLastModified = physicalSortMetadata || folderSorting and SORT_BY_DATE_MODIFIED != 0 ||
            folderGrouping and GROUP_BY_LAST_MODIFIED_DAILY != 0 ||
            folderGrouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0

        val getProperFileSize = physicalSortMetadata || folderSorting and SORT_BY_SIZE != 0
        val savedFavorites = FolderRefreshDiagnostics.measure(requestId, "favorite_relationships") { context.getFavoritePaths() }
        if (mPath == FAVORITES) favoriteRelationshipSnapshot = savedFavorites.toSet()
        val favoritePaths = if (mPath == FAVORITES) {
            val members = favoritePathsOverride ?: savedFavorites
            val allowed = if (favoriteSessionId != null) {
                FavoriteAccessSessionManager.validatePaths(favoriteSessionId, savedFavorites)?.paths
                    // A live session that merely failed to re-read its filenames must not turn
                    // into "no favorites": the hand-off batch was authorized by this same
                    // session, so keep publishing exactly what the session captured.
                    ?: FavoriteAccessSessionManager.getCapturedPaths(favoriteSessionId)?.intersect(members.toSet())
                    ?: emptySet()
            } else {
                runCatching {
                    FavoriteAccessPolicy.unprotectedPaths(
                        FavoriteAccessSessionManager.captureSnapshot(savedFavorites, context::favoriteProtection)
                    )
                }.getOrElse { error ->
                    if (error is InterruptedException) throw error
                    // Nothing can be hidden behind a lock while favorites protection is off, so
                    // an unreadable snapshot must not be interpreted as an empty album.
                    if (context.config.isFavoritePasswordProtectionOn ||
                        context.config.isFolderProtected(FAVORITES)) {
                        throw error
                    }
                    android.util.Log.w("GalleryFavorites", "Snapshot unavailable; using saved paths", error)
                    savedFavorites.toSet()
                }
            }
            members.filter { it in allowed }.toCollection(ArrayList())
        } else favoritePathsOverride ?: savedFavorites
        val ordinaryFolder = (onFolderPreview != null || progressivePage) && !showAll &&
            mPath.startsWith('/') && mPath != RECYCLE_BIN && mPath != FAVORITES
        // Publish the basic folder catalog before optional video metadata extraction.
        val getVideoDurations = context.config.showThumbnailVideoDuration && !ordinaryFolder && !progressivePage
        // MediaStore indexing and direct filesystem access are separate
        // capabilities. MANAGE_EXTERNAL_STORAGE enables the latter; it does
        // not make indexed rows unavailable as an early, validated preview.
        val scopedAvailable = isRPlus()
        val scopedFolder = MediaQueryScope.shouldUseFolderQuery(
            showAll = showAll,
            path = mPath,
            scopedStorageAvailable = scopedAvailable,
            isOtg = scopedAvailable && mPath.startsWith('/') && context.isPathOnOTG(mPath)
        )
        // The scoped cursor already returns DATE_MODIFIED and DATE_TAKEN.
        // Only user-edited dates need a separate Room lookup.
        val pageIndex = usePageIndex && (showAll ||
            (ordinaryFolder && !context.isPathOnOTG(mPath) && !noMediaFolder &&
                !context.isRestrictedWithSAFSdk30(mPath)))
        val indexedMetadata = pageIndex || (scopedAvailable && (showAll || scopedFolder))
        // Only the whole-library source owns a whole-library modification index.
        // Favorites is a path list, not a directory: it takes its modification
        // times from the files it is given instead of opening a library cursor.
        val lastModifieds = if (getProperLastModified && !indexedMetadata && !noMediaFolder && showAll) {
            mediaFetcher.getLastModifieds()
        } else HashMap()
        val dateTakens = when {
            !getProperDateTaken -> HashMap<String, Long>()
            (pageIndex || scopedAvailable) && showAll -> mediaFetcher.getCustomDateTakenOverrides()
            noMediaFolder || scopedFolder || pageIndex -> mediaFetcher.getSelectedFolderDateOverrides(listOf(mPath))
            !showAll && mPath.startsWith('/') -> mediaFetcher.getFolderDateTakens(mPath)
            // The indexed path query already carries DATE_TAKEN. Only user-edited
            // dates still need a lookup, and Room can answer that without a
            // whole-library MediaStore cursor.
            else -> mediaFetcher.getCustomDateTakenOverrides()
        }

        val access = if (progressivePage) DirectoryAccessState.capture(context) else null
        fun accessCurrent(ignoreMediaTypeFilter: Boolean = false) = runCatching {
            val sameAccess = access == null || DirectoryAccessState.capture(context).let { current ->
                (if (ignoreMediaTypeFilter) access.copy(filter = current.filter) else access) == current
            }
            sameAccess && (folderSessionId == null || FolderUnlockSessionManager.isActive(folderSessionId))
        }.getOrDefault(false)
        if (progressivePage) {
            pageAccessCurrent = { accessCurrent() }
            pageAccessCurrentAfterFilterChange = { accessCurrent(ignoreMediaTypeFilter = true) }
        }
        val visibility = MediaPageVisibility(context, showAll, ::folderAllowed)
        if (ordinaryFolder && !folderAllowed(java.io.File(mPath, "access-probe").path)) {
            throw SecurityException("Folder authorization required")
        }
        fun deliver(stage: DisplayedSourceStage, rows: List<Medium>, sourceCurrent: () -> Boolean) {
            if (isCancelled || rows.isEmpty()) return
            val batch = MediaPageBatch(stage, rows) { accessCurrent() && sourceCurrent() }
            FolderRefreshDiagnostics.event(requestId,
                if (stage == DisplayedSourceStage.INDEX_PREVIEW) "media_index_preview_ready" else "media_scan_partial",
                detail = "count=${rows.size}")
            delivery.post {
                if (!isCancelled) {
                    onPagePreview?.invoke(batch)
                    notifyPreview(stage, rows)
                }
            }
        }

        var indexAvailable = false
        val indexed = if (pageIndex) {
            val preview = LinkedHashMap<String, Medium>()
            val started = android.os.SystemClock.elapsedRealtime()
            var published = false
            // With a cache preview already on screen, the cursor-order slice would only be a
            // second, differently ordered 24-row publication; publish the sorted viewport once.
            val publishEarlySlice = IndexPreviewDecision.shouldPublishEarlySlice(cachedMediaFallback.isNotEmpty())
            fun publishIndex() {
                if (published || preview.isEmpty()) return
                published = true
                val rows = if (publishEarlySlice) {
                    CachedMediaPreviewOrder.order(preview.values.toList(), folderSorting, mediaFetcher)
                } else ArrayList(preview.values)
                deliver(DisplayedSourceStage.INDEX_PREVIEW, rows) { true }
            }
            mediaFetcher.queryPageIndex(isPickImage, isPickVideo, favoritePaths, dateTakens,
                if (showAll) null else setOf(mPath)) { item ->
                if (progressivePage && publishEarlySlice && !published) {
                    val verified = visibility.checkedIndexedFile(item)
                    if (verified != null) preview.putIfAbsent(item.path, verified)
                    if (preview.size >= pagePreviewTarget || android.os.SystemClock.elapsedRealtime() - started >= 150L) {
                        publishIndex()
                    }
                }
            }?.also {
                indexAvailable = true
                publishIndex()
                if (progressivePage) {
                    val refined = IndexedMediaViewport.select(it.values.flatten(), folderSorting,
                        mediaFetcher, visibility, pagePreviewTarget) { !isCancelled && !mediaFetcher.shouldStop }
                    if (refined.isNotEmpty()) deliver(DisplayedSourceStage.INDEX_PREVIEW, refined) { true }
                }
            } ?: hashMapOf()
        } else null

        if (progressivePage) {
            val candidates = HashSet<String>()
            val pending = ArrayList<Medium>()
            val sourceChecks = LinkedHashMap<String, () -> Boolean>()
            val cadence = MediaPreviewCadence(pagePreviewTarget, workerStartedElapsedMs)
            mediaFetcher.onPageCandidate = { item, current ->
                if (visibility.allows(item.path) && candidates.add(item.path)) {
                    if (candidates.size == 1) FolderRefreshDiagnostics.event(requestId, "media_first_candidate_ready")
                    pending.add(item.copy())
                    sourceChecks.putIfAbsent(item.parentPath, current)
                    if (cadence.shouldPublish(candidates.size, android.os.SystemClock.elapsedRealtime())) {
                        val checks = sourceChecks.values.toList()
                        deliver(DisplayedSourceStage.SCAN_PARTIAL, ArrayList(pending)) { checks.all { it() } }
                        pending.clear()
                        sourceChecks.clear()
                    }
                }
            }
        }

        successfulSources = if (showAll) 0 else 1
        val scanStarted = GalleryPerfTrace.begin()
        val media = if (showAll) {
            val foldersToScan = mediaFetcher.getFoldersToScan(indexedFolders = indexed?.keys?.takeIf { indexAvailable },
                continueWithoutIndex = usePageIndex).filter { it != RECYCLE_BIN && it != FAVORITES && FolderUnlockSessionManager.findProtectedAncestor(it, context.config::isFolderProtected) == null }
            // Scoped-storage MediaStore can be queried just once for all folders.
            // Reusing the grouped result avoids O(folderCount) full-store queries.
            val scopedFiles = indexed ?: mediaFetcher.getAndroid11FolderMedia(
                isPickImage, isPickVideo, favoritePaths, false, getProperDateTaken, dateTakens
            )
            val result = FolderMediaScan.load(foldersToScan, cachedMediaFallback,
                cancelled = { isCancelled || mediaFetcher.shouldStop }) { folder ->
                val read = mediaFetcher.readFolder(
                    folder, isPickImage, isPickVideo, getProperDateTaken, getProperLastModified, getProperFileSize,
                    favoritePaths, getVideoDurations, lastModifieds, dateTakens, scopedFiles, sortResult = !progressivePage)
                if (!read.accessCurrent()) throw SecurityException("Folder authorization expired")
                if (read.status != FolderReadStatus.COMPLETE) {
                    folderFailures = folderFailures + (folder to (read.error ?: java.io.IOException("Incomplete folder refresh")))
                    if (read.status != FolderReadStatus.PARTIAL) throw folderFailures.getValue(folder)
                }
                read.presentation(cachedMediaFallback.filter { java.io.File(it.path).parent == folder }) {
                    folderAllowed(it) && (!usePageIndex || visibility.allows(it))
                }
            }
            successfulSources = result.successfulSources
            folderFailures = folderFailures + result.failures
            val media = result.media
            if (usePageIndex) media.removeAll { !folderAllowed(it.path) || !visibility.allows(it.path) }

            if (!progressivePage) mediaFetcher.sortMedia(media, context.config.getFolderSorting(SHOW_ALL))
            media
        } else {
            val indexedFolder = indexed ?: if (noMediaFolder) hashMapOf() else if (scopedFolder) {
                mediaFetcher.getAndroid11FolderMedia(
                    isPickImage, isPickVideo, favoritePaths, false, getProperDateTaken,
                    HashMap(dateTakens), allowedFolders = setOf(mPath)
                )
            } else null
            if (mPath.startsWith('/') && mPath != RECYCLE_BIN) {
                fun allowed(path: String): Boolean {
                    val parent = java.io.File(path).parent ?: return false
                    return FolderUnlockSessionManager.findProtectedAncestor(parent, context.config::isFolderProtected) == null ||
                        FolderUnlockSessionManager.isMediaAuthorized(folderSessionId, path, context.config::isFolderProtected)
                }
                if (!allowed(java.io.File(mPath, "access-probe").path)) throw SecurityException("Folder authorization required")
                val folderKey = MediaStoreFolderKey.of(mPath)
                val indexedFolderMedia = indexedFolder?.get(folderKey).orEmpty()
                val folderCache = cachedMediaFallback.filter { item ->
                    val parent = java.io.File(item.path).parent.orEmpty()
                    MediaStoreFolderKey.of(parent) == folderKey ||
                        (item.type == TYPE_PORTRAITS &&
                            MediaStoreFolderKey.of(java.io.File(parent).parent.orEmpty()) == folderKey)
                }
                val folderProbe = java.io.File(mPath, "access-probe").path
                fun publishFolderPreview(progress: FolderMediaReadResult) {
                    if (isCancelled || onFolderPreview == null) return
                    val retained = if (progress.method == "mediastore_index_preview") progress
                        else FolderMediaProgressPreview.retainIndexedSnapshot(progress, indexedFolderMedia)
                    // A cache is a preview, not proof that the scan is finished.
                    // Keep cached rows while the live read is partial, then let a
                    // successful complete read remove paths confirmed absent.
                    val merged = retained.presentation(folderCache, ::folderAllowed)
                    if (merged.isEmpty()) return
                    mediaFetcher.sortMedia(merged, folderSorting)
                    val grouped = mediaFetcher.groupMedia(merged, pathToUse)
                    delivery.post {
                        if (!isCancelled && retained.accessCurrent()) onFolderPreview?.invoke(retained, grouped)
                    }
                }
                if (!progressivePage) mediaFetcher.onFolderProgress = ::publishFolderPreview
                if (scopedFolder && !progressivePage) {
                    val indexPreview = FolderMediaProgressPreview.fromScopedIndex(
                        indexedFolder?.get(folderKey).orEmpty()
                    ) { !isCancelled && allowed(folderProbe) }
                    if (indexPreview != null) publishFolderPreview(indexPreview)
                }
                val read = mediaFetcher.readFolder(
                    mPath, isPickImage, isPickVideo, getProperDateTaken, getProperLastModified, getProperFileSize, favoritePaths,
                    getVideoDurations, lastModifieds, dateTakens, indexedFolder, sortResult = false)
                folderReadResult = read
                folderStatsMediaSnapshot = read.media.map { it.copy() }
                when (read.status) {
                    FolderReadStatus.FAILED, FolderReadStatus.ACCESS_REQUIRED -> throw (read.error ?: SecurityException("Directory access required"))
                    FolderReadStatus.PARTIAL -> folderFailures = mapOf(mPath to (read.error ?: java.io.IOException("Incomplete folder refresh")))
                    else -> Unit
                }
                val fallback = folderCache.filter {
                    it.type and context.config.filterMedia != 0 &&
                        (context.config.shouldShowHidden || !it.name.startsWith('.')) &&
                        (!isPickImage || it.type != TYPE_VIDEOS) && (!isPickVideo || it.type != TYPE_IMAGES)
                }
                val presented = read.presentation(fallback) { allowed(it) && (!progressivePage || visibility.allows(it)) }
                if (!progressivePage) mediaFetcher.sortMedia(presented, folderSorting)
                presented
            } else {
                val staged = ArrayList<Medium>()
                var lastPreview = 0L
                mediaFetcher.getFilesFrom(
                    mPath, isPickImage, isPickVideo, getProperDateTaken, getProperLastModified, getProperFileSize, favoritePaths,
                    getVideoDurations, lastModifieds, dateTakens, indexedFolder,
                    onCandidateBatch = if (mPath == FAVORITES && onFavoritePreview != null) { batch ->
                        staged.addAll(batch)
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastPreview >= 500L && !isCancelled) {
                            lastPreview = now
                            val preview = ArrayList(staged)
                            mediaFetcher.sortMedia(preview, folderSorting)
                            val relationship = savedFavorites.toSet()
                            delivery.post {
                                if (!isCancelled) onFavoritePreview.invoke(preview, relationship)
                            }
                        }
                    } else null
                )
            }
        }
        folderFailures = folderFailures + mediaFetcher.readFailures
        val discovery = mediaFetcher.folderDiscovery
        folderFailures = folderFailures + discovery.unreadablePaths.associateWith { java.io.IOException("Directory discovery incomplete") }
        scanResult = GalleryScanResult.sources(successfulSources, folderFailures, discovery.complete)
        GalleryPerfTrace.end("media_async_scan", scanStarted, media.size)

        if (ordinaryFolder) {
            val cached = cachedMediaFallback.associateBy { it.path }
            media.forEach { item -> cached[item.path]?.let { old ->
                if (old.modified == item.modified && old.size == item.size) item.videoDuration = old.videoDuration
            } }
            // Sorting can change while a long directory read is in flight. Apply
            // the latest effective setting to the complete source before grouping
            // and publishing, so the earlier task snapshot cannot restore old order.
            val latestSorting = context.config.getFolderSorting(pathToUse)
            if (!progressivePage && latestSorting != folderSorting) {
                val needsUnavailableMetadata =
                    (latestSorting and SORT_BY_DATE_TAKEN != 0 && !getProperDateTaken) ||
                    (latestSorting and SORT_BY_DATE_MODIFIED != 0 && !getProperLastModified) ||
                    (latestSorting and SORT_BY_SIZE != 0 && !getProperFileSize)
                if (needsUnavailableMetadata) sortingMetadataRefreshRequired = true
                else mediaFetcher.sortMedia(media, latestSorting)
            }
        } else if (mPath == FAVORITES || mPath == RECYCLE_BIN) {
            // Virtual sources read from a fixed relationship/Room snapshot. Re-read
            // only the effective sort mode here; keep the one source read and do
            // not let a sort chosen during that read publish the scan-start order.
            val latestSorting = context.config.getFolderSorting(pathToUse)
            if (latestSorting != folderSorting) {
                val needsUnavailableMetadata =
                    (latestSorting and SORT_BY_DATE_TAKEN != 0 && !getProperDateTaken) ||
                    (latestSorting and SORT_BY_DATE_MODIFIED != 0 && !getProperLastModified) ||
                    (latestSorting and SORT_BY_SIZE != 0 && !getProperFileSize)
                if (needsUnavailableMetadata) sortingMetadataRefreshRequired = true
                else mediaFetcher.sortMedia(media, latestSorting)
            }
        }
        if (progressivePage) {
            media.forEach { if (it.taken <= 0L) it.taken = it.modified }
            val latestSorting = context.config.getFolderSorting(pathToUse)
            if (latestSorting and SORT_BY_RANDOM == 0) mediaFetcher.sortMedia(media, latestSorting)
            preparedSorting = latestSorting
        }
        val result = if (progressivePage && preparedSorting?.and(SORT_BY_RANDOM) != 0) {
            // The page applies its request-local random order before grouping.
            ArrayList<ThumbnailItem>(media)
        } else if (mPath == FAVORITES && favoriteSessionId != null) {
            // Favorites revalidation happens below before grouping so filtered-out
            // media cannot leave orphan ThumbnailSection headers behind.
            ArrayList<ThumbnailItem>(media)
        } else FolderRefreshDiagnostics.measure(requestId, "grouping") { mediaFetcher.groupMedia(media, pathToUse) }
        val safeResult = if (mPath == FAVORITES && favoriteSessionId != null) {
            // Revalidate the complete captured snapshot once after scanning.
            val currentFavorites = context.getFavoritePaths().toSet()
            val allowed = FavoriteAccessSessionManager.retainFavorites(favoriteSessionId, currentFavorites)
            when {
                allowed == null && Thread.currentThread().isInterrupted -> {
                    scanResult = GalleryScanResult(GalleryScanState.CANCELLED)
                    mediaFetcher.shouldStop = true
                    ArrayList()
                }
                allowed == null && (
                    !FavoriteAccessSessionManager.isActive(favoriteSessionId) ||
                        FavoriteAccessSessionManager.getCapturedPaths(favoriteSessionId) == null
                    ) -> {
                    // Session gone or credential no longer valid: publish an empty
                    // unauthorized view. Do not keep the pre-revalidation grid.
                    ArrayList()
                }
                allowed == null -> {
                    // Session is still current; snapshot read failed.
                    scanResult = GalleryScanResult(GalleryScanState.FAILED)
                    scanFailure = java.io.IOException("Favorite revalidation failed")
                    ArrayList()
                }
                allowed.isEmpty() -> ArrayList()
                else -> FolderRefreshDiagnostics.measure(requestId, "grouping") {
                    mediaFetcher.groupMedia(
                        media.filter { it.path in allowed }.toCollection(ArrayList()),
                        pathToUse,
                    )
                }
            }
        } else result
        if (mPath == FAVORITES && context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.util.Log.d("GalleryFavorites", "savedPaths=${favoritePaths.size}, scannedMedia=${safeResult.count { it is Medium }}")
        }
        val scanCheckpoint = viewerScanCheckpoint
        val folderRead = folderReadResult
        if (scanCheckpoint != null && scanResult.complete && folderRead?.status == FolderReadStatus.COMPLETE &&
            folderRead.method == "direct" && folderRead.accessCurrent() && viewerFolderUnchanged &&
            preparedSorting?.and(SORT_BY_RANDOM) == 0 && !isCancelled) {
            val freshnessStarted = GalleryPerfTrace.begin()
            val finished = FolderReturnCheckpoint.captureForViewerScan(context, mPath)
            folderCatalogCheckpoint = finished.takeIf {
                viewerFolderUnchanged && FolderReturnCheckpoint.sameSnapshot(scanCheckpoint, it)
            }
            GalleryPerfTrace.end("viewer_catalog_freshness", freshnessStarted, if (folderCatalogCheckpoint != null) 1 else 0)
        }
        safeResult
        } catch (error: Exception) {
            if (isCancelled || error is java.util.concurrent.CancellationException ||
                error is android.os.OperationCanceledException || error is InterruptedException) {
                // Cancellation is an expected scan outcome. Do not rethrow it from
                // doInBackground: AsyncTask can wrap a worker-thrown
                // CancellationException in RuntimeException and crash the process.
                scanResult = GalleryScanResult(GalleryScanState.CANCELLED)
                mediaFetcher.shouldStop = true
                return ArrayList()
            }
            scanResult = GalleryScanResult(
                if (error is SecurityException) GalleryScanState.ACCESS_REQUIRED else GalleryScanState.FAILED,
                folderFailures.keys, error
            )
            scanFailure = error
            ArrayList()
        } finally {
            workerFinishedElapsedMs = android.os.SystemClock.elapsedRealtime()
            requestDiagnostics?.workerFinished(scanResult.state, isCancelled)
            // Scan workers are pooled. A cancellation interrupt that is still pending here would
            // leak into the next scan admitted on this thread and make every interruptible
            // favorites snapshot abort, which used to surface as an empty favorites album.
            Thread.interrupted()
        }
    }

    override fun onProgressUpdate(vararg values: PhotoLoadResult) {
        if (!isCancelled) values.forEach { result ->
            if (result.context.isCurrent(context)) {
                pipelineDiagnostics?.apply {
                    add("stageCount")
                }
                if (GalleryDiagnosticLogger.isEnabled() && diagnosticProfileStages.add(result.stage.name)) GalleryDiagnosticLogger.event(
                    DiagnosticLevel.INFO, "PhotoProfile", "scan_partial_published", requestId,
                    mapOf("stage" to result.stage.name, "count" to result.media.size, "requestVersion" to result.context.revision)
                )
                onPhotoResult?.invoke(result)
            }
        }
    }

    override fun onPostExecute(media: ArrayList<ThumbnailItem>) {
        super.onPostExecute(media)
        if (isCancelled || scanResult.state == GalleryScanState.CANCELLED) {
            FolderRefreshDiagnostics.event(requestId, "scan_cancelled")
            finishPipelineDiagnostics("CANCELLED", media)
            onScanCancelled?.invoke()
            notifyCancelled()
            return
        }
        val error = scanFailure ?: if (scanResult.state == GalleryScanState.FAILED)
            scanResult.cause ?: java.io.IOException("Media scan has no reliable source") else null
        if (error != null) {
            FolderRefreshDiagnostics.event(requestId, "scan_failed", detail = "type=${error.javaClass.simpleName}")
            finishPipelineDiagnostics(if (error is SecurityException) "ACCESS_REQUIRED" else "FAILED", media)
            onFailure(error)
            notifyFailure(error)
            return
        }
        FolderRefreshDiagnostics.event(requestId, "scan_completed", detail = "count=${media.size} state=${scanResult.state.name}")
        val result = profileResult
        if (result != null) {
            if (!result.context.isCurrent(context)) {
                FolderRefreshDiagnostics.event(requestId, "scan_failed", detail = "type=PhotoLoadInvalidatedException")
                finishPipelineDiagnostics("FAILED", media)
                onFailure(PhotoLoadInvalidatedException())
                return
            }
            finishPipelineDiagnostics(scanResult.state.name, media)
            if (onPhotoResult != null) onPhotoResult.invoke(result) else callback(media)
        } else {
            if (folderFailures.isNotEmpty()) onPartialFailure(folderFailures)
            finishPipelineDiagnostics(scanResult.state.name, media)
            if (sortingMetadataRefreshRequired) {
                FolderRefreshDiagnostics.event(requestId, "sorting_refresh_required", detail = "metadata_not_loaded")
                onSortingMetadataRefreshRequired?.invoke()
                return
            }
            callback(media)
            notifyComplete(media)
            val read = folderReadResult
            if ((read != null && (onFolderPreview != null || onPagePreview != null) || showAll && onPagePreview != null) &&
                context.config.showThumbnailVideoDuration && !isCancelled) {
                fun detailsCurrent() = !isCancelled && !mediaFetcher.shouldStop &&
                    read?.accessCurrent?.invoke() != false && pageAccessCurrent?.invoke() != false
                val old = cachedMediaFallback.associateBy { it.path }
                val base = media.filterIsInstance<Medium>().map { item ->
                    val cached = old[item.path]
                    if (cached != null && cached.modified == item.modified && cached.size == item.size)
                        item.copy(videoDuration = cached.videoDuration) else item
                }
                VideoDurationEnricher.enrich(base,
                    current = ::detailsCurrent,
                    read = { path ->
                        if (!folderAllowed(path)) 0 else FolderRefreshDiagnostics.measure(requestId, "video_duration") {
                            durationReader(path)
                        }
                    }, publish = { enriched ->
                        val safe = enriched.filter { folderAllowed(it.path) }.toCollection(ArrayList())
                        // Optional details must not re-enter the scan-complete callback,
                        // regroup the catalog, or repeat cache pruning/viewer preparation.
                        delivery.post { if (detailsCurrent()) onFolderDetails?.invoke(safe) }
                    })
            }
        }
    }

    override fun onCancelled(media: ArrayList<ThumbnailItem>?) {
        stopWatchingViewerFolder()
        super.onCancelled(media)
        requestDiagnostics?.skip("cancelled_before_start")
        finishPipelineDiagnostics("CANCELLED", media.orEmpty())
        onScanCancelled?.invoke()
        notifyCancelled()
    }

    private fun finishPipelineDiagnostics(terminalState: String, media: List<ThumbnailItem>) {
        val trace = pipelineDiagnostics ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        val metrics = trace.snapshot()
        trace.finishIfOpen(
            terminalState = terminalState,
            queueWaitMs = (workerStartedElapsedMs - queuedAtElapsedMs).coerceAtLeast(0L),
            workerMs = (workerFinishedElapsedMs - workerStartedElapsedMs).coerceAtLeast(0L),
            publicationWaitMs = (now - workerFinishedElapsedMs).coerceAtLeast(0L),
            candidateCount = metrics["candidateCount"] ?: metrics["mediaStoreRows"] ?: -1L,
            acceptedCount = if (terminalState == "COMPLETE" || terminalState == "PARTIAL")
                media.count { it is Medium }.toLong() else -1L
        )
    }

    /** A timed-out business request must not be diagnosed as just CANCELLED. */
    fun reportTimedOut() {
        requestDiagnostics?.cancellationRequested("timed_out")
        finishPipelineDiagnostics("TIMED_OUT", emptyList())
    }

    /** A rejected executor never started the scan, and has no post-execute result. */
    fun reportRejectedExecution() {
        requestDiagnostics?.skip("executor_rejected")
        finishPipelineDiagnostics("FAILED", emptyList())
    }

    fun stopFetching(diagnosticReason: String = "stop_fetching") {
        requestDiagnostics?.cancellationRequested(diagnosticReason)
        scanResult = GalleryScanResult(GalleryScanState.CANCELLED)
        FolderRefreshDiagnostics.event(requestId, "scan_cancelled", detail = "reason=stop_fetching")
        mediaFetcher.shouldStop = true
        stopWatchingViewerFolder()
        cancel(true)
        delivery.removeCallbacksAndMessages(null)
        notifyCancelled()
    }
}

