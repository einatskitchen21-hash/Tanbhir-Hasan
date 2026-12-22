package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.AnalyzedCharacterDto
import com.example.ai.AnalyzedSceneDto
import com.example.ai.AnalyzedSegmentDto
import com.example.ai.VoiceCatalog
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AppConfig
import com.example.model.AudioLanguage
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.ExportFormat
import com.example.model.ExportRecord
import com.example.model.GenerationJob
import com.example.model.JobStatus
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.PronunciationEntry
import com.example.model.Scene
import com.example.model.SegmentStatus
import com.example.model.UsageRecord
import com.example.model.UserPlan
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AudioVerseRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun projectsCol(uid: String) = userDoc(uid).collection("projects")
    private fun projectDoc(uid: String, projectId: String) = projectsCol(uid).document(projectId)
    private fun jobsCol(uid: String) = userDoc(uid).collection("jobs")
    private fun exportsCol(uid: String) = userDoc(uid).collection("exports")
    private fun pronunciationCol(uid: String) = userDoc(uid).collection("pronunciation")
    private fun usageCol(uid: String) = userDoc(uid).collection("usage")

    // --- Real-time Observers ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        userDoc(userId)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.GET, "users/$userId")

    fun observeAppConfig(): Flow<AppConfig> =
        db.collection("app_config").document("default")
            .snapshots()
            .map { it.toObject(AppConfig::class.java, ServerTimestampBehavior.ESTIMATE) ?: AppConfig() }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(AppConfig())
            }

    fun observeProjects(userId: String): Flow<List<Project>> =
        projectsCol(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(Project::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/projects")

    fun observeScenes(userId: String, projectId: String): Flow<List<Scene>> =
        projectDoc(userId, projectId).collection("scenes")
            .orderBy("orderIndex", Query.Direction.ASCENDING)
            .snapshots()
            .map { it.toObjects(Scene::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/projects/$projectId/scenes")

    fun observeCharacters(userId: String, projectId: String): Flow<List<Character>> =
        projectDoc(userId, projectId).collection("characters")
            .snapshots()
            .map { it.toObjects(Character::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/projects/$projectId/characters")

    fun observeSegments(userId: String, projectId: String): Flow<List<DialogueSegment>> =
        projectDoc(userId, projectId).collection("segments")
            .orderBy("orderIndex", Query.Direction.ASCENDING)
            .snapshots()
            .map { it.toObjects(DialogueSegment::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/projects/$projectId/segments")

    fun observeJobs(userId: String): Flow<List<GenerationJob>> =
        jobsCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(25)
            .snapshots()
            .map { it.toObjects(GenerationJob::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/jobs")

    fun observeExports(userId: String): Flow<List<ExportRecord>> =
        exportsCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(ExportRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/exports")

    fun observePronunciation(userId: String): Flow<List<PronunciationEntry>> =
        pronunciationCol(userId)
            .snapshots()
            .map { it.toObjects(PronunciationEntry::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/pronunciation")

    fun observeUsage(userId: String): Flow<List<UsageRecord>> =
        usageCol(userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { it.toObjects(UsageRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(userId, OperationType.LIST, "users/$userId/usage")

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(fsErr ?: error, op, path)
            }
            throw error
        }

    // --- User Profile ---
    suspend fun ensureUserProfile(
        userId: String,
        email: String,
        displayName: String,
        photoUrl: String?
    ): Result<Unit> = runMutation(OperationType.CREATE, "users/$userId") {
        val uid = requireUserId(userId)
        val ref = userDoc(uid)
        val existing = ref.get().await()
        val isOwnerEmail = email.equals("einatskitchen21@gmail.com", ignoreCase = true)
        if (!existing.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "email" to email.take(200),
                "displayName" to displayName.ifBlank { "Creator" }.take(120),
                "photoUrl" to photoUrl?.take(500),
                "plan" to UserPlan.FREE.name,
                "credits" to 500L,
                "totalCreditsUsed" to 0L,
                "preferredUiLang" to "EN",
                "preferredAudioLang" to AudioLanguage.BILINGUAL.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }.mapValues { it.value!! }
            ref.set(payload).await()
            if (isOwnerEmail) {
                runCatching {
                    ref.update(
                        mapOf(
                            "plan" to UserPlan.ADMIN.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } else if (isOwnerEmail && existing.getString("plan") != UserPlan.ADMIN.name) {
            runCatching {
                ref.update(
                    mapOf(
                        "plan" to UserPlan.ADMIN.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        displayName: String,
        preferredUiLang: String,
        preferredAudioLang: String
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId") {
        val uid = requireUserId(userId)
        userDoc(uid).update(
            mapOf(
                "displayName" to displayName.trim().ifBlank { "Creator" }.take(120),
                "preferredUiLang" to preferredUiLang,
                "preferredAudioLang" to preferredAudioLang,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Projects & Script Persistence ---
    suspend fun createProject(userId: String, project: Project): Result<String> {
        val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val res = runMutation(OperationType.CREATE, "users/$userId/projects/$projectId") {
            val uid = requireUserId(userId)
            projectDoc(uid, projectId).set(project.toCreateMap(uid)).await()
        }
        return res.map { projectId }
    }

    suspend fun saveAnalyzedScript(
        userId: String,
        projectId: String,
        title: String,
        summary: String,
        detectedLanguage: String,
        scenes: List<AnalyzedSceneDto>,
        characters: List<AnalyzedCharacterDto>,
        segments: List<AnalyzedSegmentDto>,
        recommendedMusicTrackId: String
    ): Result<Unit> = runMutation(OperationType.WRITE, "users/$userId/projects/$projectId") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val pDoc = projectDoc(uid, projectId)

        val sceneIdsByOrder = mutableMapOf<Int, String>()
        scenes.forEach { sc ->
            val sceneId = "scene_${sc.orderIndex}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            sceneIdsByOrder[sc.orderIndex] = sceneId
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "projectId" to projectId,
                "orderIndex" to sc.orderIndex.toLong(),
                "title" to sc.title.take(200),
                "summary" to sc.summary.take(1500),
                "emotion" to sc.emotion.take(80),
                "intensity" to sc.intensity.coerceIn(1, 10).toLong(),
                "setting" to sc.setting.take(300),
                "directions" to sc.directions.take(1000),
                "recommendedMusicMood" to sc.recommendedMusicMood.take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Auto-assign music and SFX cues from story context on initial script creation
            val tempScene = Scene(
                orderIndex = sc.orderIndex.toLong(),
                title = sc.title,
                summary = sc.summary,
                emotion = sc.emotion,
                intensity = sc.intensity.toLong(),
                setting = sc.setting,
                directions = sc.directions,
                recommendedMusicMood = sc.recommendedMusicMood
            )
            payload["musicTrackId"] = com.example.audio.StudioProceduralMusicProvider().recommendTrackForScene(tempScene).id
            com.example.audio.StudioProceduralSfxProvider().recommendSfxForScene(tempScene)?.id?.let { cueId ->
                payload["sfxCueId"] = cueId
            }
            batch.set(pDoc.collection("scenes").document(sceneId), payload)
        }

        val distinctVoices = VoiceCatalog.assignDistinctVoices(characters)
        val charMap = mutableMapOf<String, Pair<String, String>>() // name -> (charId, voiceId)
        characters.forEachIndexed { idx, ch ->
            val charId = "char_${idx}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            val assignedVoice = distinctVoices[ch.name]
                ?: VoiceCatalog.assignDefaultVoice(idx, "${ch.role} ${ch.description} ${ch.suggestedPreset}")
            charMap[ch.name] = charId to assignedVoice.id
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "name" to ch.name.take(120),
                "role" to ch.role.take(120),
                "isNarrator" to ch.isNarrator,
                "genderHint" to ch.genderHint,
                "ageCategory" to ch.ageCategory,
                "personality" to ch.personality.take(500),
                "speakingStyle" to ch.speakingStyle.take(300),
                "description" to ch.description.take(1000),
                "language" to ch.language,
                "emotionProfile" to ch.emotionProfile.take(200),
                "voiceId" to assignedVoice.id,
                "voiceName" to assignedVoice.displayName,
                "voiceStyle" to assignedVoice.style.take(120),
                "speechRate" to 1.0,
                "pitchShift" to 0.0,
                "presetCategory" to ch.suggestedPreset.ifBlank { assignedVoice.presetCategory }.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(pDoc.collection("characters").document(charId), payload)
        }

        segments.forEachIndexed { idx, seg ->
            val segId = "seg_${idx}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            val sceneId = sceneIdsByOrder[seg.sceneOrder] ?: sceneIdsByOrder.values.first()
            val (charId, voiceId) = charMap[seg.characterName] ?: charMap.values.first()
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "sceneId" to sceneId,
                "sceneOrder" to seg.sceneOrder.toLong(),
                "orderIndex" to idx.toLong(),
                "segmentType" to if (seg.segmentType == "NARRATION") "NARRATION" else "DIALOGUE",
                "characterId" to charId,
                "characterName" to seg.characterName.take(120),
                "text" to seg.text.take(10_000),
                "emotion" to seg.emotion.take(80),
                "direction" to seg.direction.take(300),
                "pauseTag" to seg.pauseTag.take(60),
                "language" to seg.language,
                "voiceId" to voiceId,
                "audioCacheKey" to "",
                "durationMs" to 0L,
                "sampleRate" to 24000L,
                "status" to SegmentStatus.PENDING.name,
                "costCredits" to ((seg.text.length / 100L).coerceAtLeast(1L) * 4L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(pDoc.collection("segments").document(segId), payload)
        }

        batch.update(
            pDoc,
            mapOf(
                "title" to title.take(160),
                "description" to summary.take(1000),
                "language" to detectedLanguage,
                "status" to JobStatus.SCRIPT_READY.name,
                "selectedMusicTrackId" to recommendedMusicTrackId,
                "sceneCount" to scenes.size.toLong(),
                "characterCount" to characters.size.toLong(),
                "segmentCount" to segments.size.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun updateProjectMixing(
        userId: String,
        projectId: String,
        productionMode: ProductionMode,
        musicTrackId: String?,
        voiceVolume: Double,
        musicVolume: Double,
        duckingEnabled: Boolean,
        sampleRate: Long,
        exportFormat: ExportFormat,
        sfxVolume: Double = 0.45,
        duckingDepth: Double = 0.72,
        fadeInMs: Long = 2000L,
        fadeOutMs: Long = 3000L,
        crossfadeMs: Long = 1200L,
        sceneTransitionStyle: com.example.model.SceneTransitionStyle = com.example.model.SceneTransitionStyle.WHOOSH,
        autoMusicByScene: Boolean = true
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "productionMode" to productionMode.name,
            "voiceVolume" to voiceVolume.coerceIn(0.0, 2.0),
            "musicVolume" to musicVolume.coerceIn(0.0, 2.0),
            "sfxVolume" to sfxVolume.coerceIn(0.0, 2.0),
            "duckingEnabled" to duckingEnabled,
            "duckingDepth" to duckingDepth.coerceIn(0.1, 0.95),
            "fadeInMs" to fadeInMs.coerceIn(0L, 10_000L),
            "fadeOutMs" to fadeOutMs.coerceIn(0L, 12_000L),
            "crossfadeMs" to crossfadeMs.coerceIn(0L, 5_000L),
            "sceneTransitionStyle" to sceneTransitionStyle.name,
            "autoMusicByScene" to autoMusicByScene,
            "masterSampleRate" to if (sampleRate == 24000L) 24000L else 48000L,
            "exportFormat" to exportFormat.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!musicTrackId.isNullOrBlank()) {
            updates["selectedMusicTrackId"] = musicTrackId.take(128)
        }
        projectDoc(uid, projectId).update(updates).await()
    }

    suspend fun updateSceneSoundDesign(
        userId: String,
        projectId: String,
        sceneId: String,
        musicTrackId: String?,
        sfxCueId: String?,
        sfxVolumeOverride: Double? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/scenes/$sceneId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (musicTrackId.isNullOrBlank()) {
            updates["musicTrackId"] = ""
        } else {
            updates["musicTrackId"] = musicTrackId.take(128)
        }
        if (sfxCueId.isNullOrBlank()) {
            updates["sfxCueId"] = ""
        } else {
            updates["sfxCueId"] = sfxCueId.take(128)
        }
        if (sfxVolumeOverride != null) {
            updates["sfxVolumeOverride"] = sfxVolumeOverride.coerceIn(0.0, 2.0)
        }
        projectDoc(uid, projectId).collection("scenes").document(sceneId).update(updates).await()
    }

    suspend fun batchUpdateSceneSoundDesign(
        userId: String,
        projectId: String,
        assignments: List<Triple<String, String, String>> // (sceneId, musicTrackId, sfxCueId)
    ): Result<Unit> = runMutation(OperationType.WRITE, "users/$userId/projects/$projectId/scenes") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val scenesCol = projectDoc(uid, projectId).collection("scenes")
        assignments.forEach { (sceneId, trackId, cueId) ->
            batch.update(
                scenesCol.document(sceneId),
                mapOf(
                    "musicTrackId" to trackId.take(128),
                    "sfxCueId" to cueId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateProjectMastering(
        userId: String,
        projectId: String,
        eqPreset: com.example.model.EqPreset,
        eqLowGainDb: Double,
        eqMidGainDb: Double,
        eqHighGainDb: Double,
        compressorEnabled: Boolean,
        compressorThresholdDb: Double,
        compressorRatio: Double,
        compressorMakeupDb: Double,
        loudnessNormEnabled: Boolean,
        targetLufs: Double,
        segmentCrossfadeMs: Long,
        sampleRate: Long,
        exportFormat: ExportFormat
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId") {
        val uid = requireUserId(userId)
        projectDoc(uid, projectId).update(
            mapOf(
                "eqPreset" to eqPreset.name,
                "eqLowGainDb" to eqLowGainDb.coerceIn(-12.0, 12.0),
                "eqMidGainDb" to eqMidGainDb.coerceIn(-12.0, 12.0),
                "eqHighGainDb" to eqHighGainDb.coerceIn(-12.0, 12.0),
                "compressorEnabled" to compressorEnabled,
                "compressorThresholdDb" to compressorThresholdDb.coerceIn(-36.0, 0.0),
                "compressorRatio" to compressorRatio.coerceIn(1.0, 12.0),
                "compressorMakeupDb" to compressorMakeupDb.coerceIn(0.0, 12.0),
                "loudnessNormEnabled" to loudnessNormEnabled,
                "targetLufs" to targetLufs.coerceIn(-24.0, -10.0),
                "segmentCrossfadeMs" to segmentCrossfadeMs.coerceIn(0L, 150L),
                "masterSampleRate" to if (sampleRate == 24000L) 24000L else 48000L,
                "exportFormat" to exportFormat.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun updateProjectStatus(
        userId: String,
        projectId: String,
        status: JobStatus,
        activeJobId: String? = null,
        totalDurationMs: Long? = null,
        lastExportPath: String? = null,
        lastVoiceStemPath: String? = null,
        lastMusicStemPath: String? = null,
        lastSfxStemPath: String? = null,
        lastMasterLufs: Double? = null,
        lastMasterPeakDb: Double? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!activeJobId.isNullOrBlank()) updates["activeJobId"] = activeJobId
        if (totalDurationMs != null) updates["totalDurationMs"] = totalDurationMs.coerceAtLeast(0L)
        if (!lastExportPath.isNullOrBlank()) updates["lastExportPath"] = lastExportPath.take(500)
        if (!lastVoiceStemPath.isNullOrBlank()) updates["lastVoiceStemPath"] = lastVoiceStemPath.take(500)
        if (!lastMusicStemPath.isNullOrBlank()) updates["lastMusicStemPath"] = lastMusicStemPath.take(500)
        if (!lastSfxStemPath.isNullOrBlank()) updates["lastSfxStemPath"] = lastSfxStemPath.take(500)
        if (lastMasterLufs != null && lastMasterLufs.isFinite()) {
            updates["lastMasterLufs"] = lastMasterLufs.coerceIn(-70.0, 0.0)
        }
        if (lastMasterPeakDb != null && lastMasterPeakDb.isFinite()) {
            updates["lastMasterPeakDb"] = lastMasterPeakDb.coerceIn(-90.0, 6.0)
        }
        projectDoc(uid, projectId).update(updates).await()
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/projects/$projectId") {
            val uid = requireUserId(userId)
            projectDoc(uid, projectId).delete().await()
        }

    // --- Character & Segment Updates (Voice Replacement Preserves Dialogue & Order) ---
    suspend fun updateCharacterVoice(
        userId: String,
        projectId: String,
        characterId: String,
        voiceId: String,
        voiceName: String,
        voiceStyle: String,
        speechRate: Double,
        pitchShift: Double,
        affectedSegmentIds: List<String>,
        emotionProfile: String? = null,
        speakingStyle: String? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/characters/$characterId") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val pDoc = projectDoc(uid, projectId)
        val charUpdates = mutableMapOf<String, Any>(
            "voiceId" to voiceId,
            "voiceName" to voiceName,
            "voiceStyle" to voiceStyle,
            "speechRate" to speechRate.coerceIn(0.5, 2.0),
            "pitchShift" to pitchShift.coerceIn(-6.0, 6.0),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!emotionProfile.isNullOrBlank()) {
            charUpdates["emotionProfile"] = emotionProfile.trim().take(200)
        }
        if (speakingStyle != null) {
            charUpdates["speakingStyle"] = speakingStyle.trim().take(300)
        }
        batch.update(
            pDoc.collection("characters").document(characterId),
            charUpdates
        )
        // Mark only this character's segments PENDING; preserve exact text, scene order, segment IDs, and other characters' audio.
        affectedSegmentIds.forEach { segId ->
            batch.update(
                pDoc.collection("segments").document(segId),
                mapOf(
                    "voiceId" to voiceId,
                    "status" to SegmentStatus.PENDING.name,
                    "audioCacheKey" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateCharacterProfile(
        userId: String,
        projectId: String,
        character: Character,
        affectedSegmentIds: List<String>,
        renamed: Boolean
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/characters/${character.id}") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val pDoc = projectDoc(uid, projectId)
        batch.update(
            pDoc.collection("characters").document(character.id),
            mapOf(
                "name" to character.name.trim().ifBlank { "Character" }.take(120),
                "role" to character.role.trim().ifBlank { "Speaker" }.take(120),
                "isNarrator" to character.isNarrator,
                "genderHint" to character.genderHint,
                "ageCategory" to character.ageCategory,
                "personality" to character.personality.trim().take(500),
                "speakingStyle" to character.speakingStyle.trim().take(300),
                "description" to character.description.trim().take(1000),
                "language" to character.language,
                "emotionProfile" to character.emotionProfile.trim().ifBlank { "Natural" }.take(200),
                "presetCategory" to character.presetCategory.trim().take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (renamed) {
            affectedSegmentIds.forEach { segId ->
                batch.update(
                    pDoc.collection("segments").document(segId),
                    mapOf(
                        "characterName" to character.name.trim().take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.commit().await()
    }

    suspend fun batchAssignVoices(
        userId: String,
        projectId: String,
        updates: List<Pair<Character, com.example.model.VoiceInfo>>,
        allSegments: List<DialogueSegment>
    ): Result<Int> {
        var changedCount = 0
        val res = runMutation(OperationType.WRITE, "users/$userId/projects/$projectId/characters") {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val pDoc = projectDoc(uid, projectId)
            updates.forEach { (ch, voice) ->
                if (!ch.voiceId.equals(voice.id, ignoreCase = true)) {
                    changedCount++
                    batch.update(
                        pDoc.collection("characters").document(ch.id),
                        mapOf(
                            "voiceId" to voice.id,
                            "voiceName" to voice.displayName,
                            "voiceStyle" to voice.style,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    allSegments.filter { it.characterId == ch.id }.forEach { seg ->
                        batch.update(
                            pDoc.collection("segments").document(seg.id),
                            mapOf(
                                "voiceId" to voice.id,
                                "status" to SegmentStatus.PENDING.name,
                                "audioCacheKey" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            if (changedCount > 0) batch.commit().await()
        }
        return res.map { changedCount }
    }

    suspend fun updateSegmentAudio(
        userId: String,
        projectId: String,
        segmentId: String,
        voiceId: String,
        cacheKey: String,
        localPath: String,
        durationMs: Long,
        sampleRate: Int,
        status: SegmentStatus,
        errorMessage: String? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/segments/$segmentId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "voiceId" to voiceId,
            "audioCacheKey" to cacheKey.take(200),
            "localAudioPath" to localPath.take(500),
            "durationMs" to durationMs.coerceAtLeast(0L),
            "sampleRate" to if (sampleRate == 48000) 48000L else 24000L,
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!errorMessage.isNullOrBlank()) {
            updates["errorMessage"] = errorMessage.take(600)
        } else if (status == SegmentStatus.READY) {
            updates["errorMessage"] = ""
        }
        projectDoc(uid, projectId).collection("segments").document(segmentId).update(updates).await()
    }

    suspend fun updateSegmentTextAndDirection(
        userId: String,
        projectId: String,
        segmentId: String,
        text: String,
        emotion: String,
        direction: String,
        pauseTag: String,
        characterId: String? = null,
        characterName: String? = null,
        voiceId: String? = null,
        segmentType: String? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/segments/$segmentId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "text" to text.trim().take(10_000),
            "emotion" to emotion.trim().take(80),
            "direction" to direction.trim().take(300),
            "pauseTag" to pauseTag.trim().take(60),
            "status" to SegmentStatus.PENDING.name,
            "audioCacheKey" to "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!characterId.isNullOrBlank()) updates["characterId"] = characterId
        if (!characterName.isNullOrBlank()) updates["characterName"] = characterName.trim().take(120)
        if (!voiceId.isNullOrBlank()) updates["voiceId"] = voiceId
        if (segmentType in setOf("DIALOGUE", "NARRATION")) updates["segmentType"] = segmentType!!
        projectDoc(uid, projectId).collection("segments").document(segmentId).update(updates).await()
    }

    suspend fun updateSegmentClipDsp(
        userId: String,
        projectId: String,
        segmentId: String,
        trimStartMs: Long,
        trimEndMs: Long,
        clipGainDb: Double,
        fadeInMs: Long,
        fadeOutMs: Long,
        pauseTag: String
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/projects/$projectId/segments/$segmentId") {
        val uid = requireUserId(userId)
        projectDoc(uid, projectId).collection("segments").document(segmentId).update(
            mapOf(
                "trimStartMs" to trimStartMs.coerceIn(0L, 30_000L),
                "trimEndMs" to trimEndMs.coerceIn(0L, 30_000L),
                "clipGainDb" to clipGainDb.coerceIn(-12.0, 6.0),
                "fadeInMs" to fadeInMs.coerceIn(0L, 500L),
                "fadeOutMs" to fadeOutMs.coerceIn(0L, 500L),
                "pauseTag" to pauseTag.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Jobs ---
    suspend fun createJob(
        userId: String,
        projectId: String,
        jobType: String,
        totalSegments: Int,
        estimatedCredits: Long
    ): Result<String> {
        val jobId = "job_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val res = runMutation(OperationType.CREATE, "users/$userId/jobs/$jobId") {
            val uid = requireUserId(userId)
            val payload = mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "jobType" to jobType.take(80),
                "status" to JobStatus.QUEUED.name,
                "progressPercent" to 0L,
                "completedSegments" to 0L,
                "totalSegments" to totalSegments.toLong().coerceIn(0L, 5000L),
                "estimatedCredits" to estimatedCredits.coerceIn(0L, 100_000L),
                "actualCredits" to 0L,
                "refundedCredits" to 0L,
                "idempotencyKey" to "${projectId}_${jobType}_${System.currentTimeMillis() / 5000}",
                "stageMessage" to "Queued in studio pipeline",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            jobsCol(uid).document(jobId).set(payload).await()
        }
        return res.map { jobId }
    }

    suspend fun updateJob(
        userId: String,
        jobId: String,
        status: JobStatus,
        progressPercent: Int,
        completedSegments: Int? = null,
        actualCredits: Long? = null,
        refundedCredits: Long? = null,
        stageMessage: String? = null,
        errorMessage: String? = null
    ): Result<Unit> = runMutation(OperationType.UPDATE, "users/$userId/jobs/$jobId") {
        val uid = requireUserId(userId)
        val updates = mutableMapOf<String, Any>(
            "status" to status.name,
            "progressPercent" to progressPercent.coerceIn(0, 100).toLong(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (completedSegments != null) updates["completedSegments"] = completedSegments.toLong().coerceAtLeast(0L)
        if (actualCredits != null) updates["actualCredits"] = actualCredits.coerceAtLeast(0L)
        if (refundedCredits != null) updates["refundedCredits"] = refundedCredits.coerceAtLeast(0L)
        if (!stageMessage.isNullOrBlank()) updates["stageMessage"] = stageMessage.take(300)
        if (!errorMessage.isNullOrBlank()) updates["errorMessage"] = errorMessage.take(600)
        jobsCol(uid).document(jobId).update(updates).await()
    }

    // --- Credits & Usage Ledger (with Failed-Job Refunds) ---
    suspend fun recordCreditDelta(
        userId: String,
        projectId: String,
        jobId: String,
        action: String,
        modelId: String,
        delta: Long, // negative for charge, positive for refund
        reason: String
    ): Result<Unit> = runMutation(OperationType.WRITE, "users/$userId/usage") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val uRef = userDoc(uid)
        val snapshot = uRef.get().await()
        val currentCredits = (snapshot.getLong("credits") ?: 0L)
        val currentUsed = (snapshot.getLong("totalCreditsUsed") ?: 0L)
        val newCredits = (currentCredits + delta).coerceIn(0L, 10_000L)
        val newUsed = if (delta < 0) (currentUsed - delta).coerceAtLeast(0L) else (currentUsed - delta).coerceAtLeast(0L)

        batch.update(
            uRef,
            mapOf(
                "credits" to newCredits,
                "totalCreditsUsed" to newUsed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val recordId = "use_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        batch.set(
            usageCol(uid).document(recordId),
            mapOf(
                "userId" to uid,
                "projectId" to projectId.take(128),
                "jobId" to jobId.take(128),
                "action" to action.take(80),
                "modelId" to modelId.take(120),
                "creditsDelta" to delta,
                "reason" to reason.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    // --- Pronunciation Dictionary ---
    suspend fun addPronunciationEntry(
        userId: String,
        term: String,
        phoneticHint: String,
        language: AudioLanguage,
        notes: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "users/$userId/pronunciation") {
        val uid = requireUserId(userId)
        val id = "pron_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        pronunciationCol(uid).document(id).set(
            mapOf(
                "userId" to uid,
                "term" to term.trim().take(120),
                "phoneticHint" to phoneticHint.trim().take(200),
                "language" to language.name,
                "notes" to notes.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deletePronunciationEntry(userId: String, entryId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/pronunciation/$entryId") {
            val uid = requireUserId(userId)
            pronunciationCol(uid).document(entryId).delete().await()
        }

    // --- Export History ---
    suspend fun saveExportRecord(
        userId: String,
        projectId: String,
        projectTitle: String,
        format: ExportFormat,
        sampleRate: Int,
        durationMs: Long,
        fileSizeBytes: Long,
        productionMode: ProductionMode,
        localFilePath: String
    ): Result<Unit> = runMutation(OperationType.CREATE, "users/$userId/exports") {
        val uid = requireUserId(userId)
        val id = "exp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        exportsCol(uid).document(id).set(
            mapOf(
                "userId" to uid,
                "projectId" to projectId,
                "projectTitle" to projectTitle.take(160),
                "format" to format.name,
                "sampleRate" to if (sampleRate == 48000) 48000L else 24000L,
                "durationMs" to durationMs.coerceAtLeast(0L),
                "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                "productionMode" to productionMode.name,
                "localFilePath" to localFilePath.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteExportRecord(userId: String, exportId: String): Result<Unit> =
        runMutation(OperationType.DELETE, "users/$userId/exports/$exportId") {
            val uid = requireUserId(userId)
            exportsCol(uid).document(exportId).delete().await()
        }

    // --- Admin Config ---
    suspend fun updateAppConfig(config: AppConfig): Result<Unit> =
        runMutation(OperationType.WRITE, "app_config/default") {
            db.collection("app_config").document("default").set(
                mapOf(
                    "primaryAnalysisModel" to config.primaryAnalysisModel.take(100),
                    "fallbackAnalysisModel" to config.fallbackAnalysisModel.take(100),
                    "primaryTtsModel" to config.primaryTtsModel.take(100),
                    "secondaryTtsModel" to config.secondaryTtsModel.take(100),
                    "analysisCostCredits" to config.analysisCostCredits.coerceIn(0L, 1000L),
                    "ttsCostPer100Chars" to config.ttsCostPer100Chars.coerceIn(0L, 1000L),
                    "freeStarterCredits" to config.freeStarterCredits.coerceIn(0L, 100_000L),
                    "premiumMonthlyCredits" to config.premiumMonthlyCredits.coerceIn(0L, 1_000_000L),
                    "defaultCloudRegion" to config.defaultCloudRegion.take(64),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    private suspend fun runMutation(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
