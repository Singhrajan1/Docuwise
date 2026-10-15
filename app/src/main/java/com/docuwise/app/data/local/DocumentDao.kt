package com.docuwise.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.DuplicateGroupEntity
import com.docuwise.app.data.model.DuplicateType
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query("SELECT * FROM documents ORDER BY lastModified DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE category = :category ORDER BY lastModified DESC")
    fun getDocumentsByCategory(category: DocumentCategory): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE absolutePath = :path LIMIT 1")
    suspend fun getDocumentByPath(path: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE duplicateClusterId = :clusterId")
    suspend fun getDocumentsByClusterId(clusterId: String): List<DocumentEntity>

    @Query("SELECT * FROM duplicate_groups WHERE type = :type ORDER BY totalReclaimableBytes DESC")
    fun getDuplicateGroups(type: DuplicateType): Flow<List<DuplicateGroupEntity>>

    @Query("SELECT COUNT(*) FROM documents")
    fun getDocumentCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM documents")
    fun getTotalStorageBytes(): Flow<Long>

    @Query("SELECT COALESCE(SUM(totalReclaimableBytes), 0) FROM duplicate_groups")
    fun getTotalReclaimableBytes(): Flow<Long>

    @Query("SELECT COUNT(*) FROM duplicate_groups")
    fun getDuplicateGroupCount(): Flow<Int>

    @Query("SELECT * FROM documents WHERE fileSizeBytes IN (SELECT fileSizeBytes FROM documents GROUP BY fileSizeBytes HAVING COUNT(*) > 1)")
    suspend fun getPotentialExactDuplicatesBySize(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE format = 'PDF'")
    suspend fun getAllPdfDocuments(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocuments(documents: List<DocumentEntity>)

    @Update
    suspend fun updateDocument(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE absolutePath = :path")
    suspend fun deleteDocumentByPath(path: String)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDuplicateGroups(groups: List<DuplicateGroupEntity>)

    @Query("DELETE FROM duplicate_groups")
    suspend fun clearDuplicateGroups()

    @Query("UPDATE documents SET duplicateClusterId = NULL, isExactDuplicate = 0, isSimilarDuplicate = 0, similarityScore = 0")
    suspend fun resetDuplicateAssociations()

    // --- Revision Tracking Queries ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFileRevision(revision: com.docuwise.app.data.model.FileRevisionEntity): Long

    @Query("SELECT * FROM file_revisions WHERE documentId = :documentId ORDER BY revisionNumber DESC")
    fun getRevisionsForDocument(documentId: Long): Flow<List<com.docuwise.app.data.model.FileRevisionEntity>>

    @Query("SELECT * FROM file_revisions WHERE documentId = :documentId ORDER BY revisionNumber DESC")
    suspend fun getRevisionsListForDocument(documentId: Long): List<com.docuwise.app.data.model.FileRevisionEntity>

    @Query("SELECT * FROM file_revisions ORDER BY modifiedTimestamp DESC")
    fun getAllRevisions(): Flow<List<com.docuwise.app.data.model.FileRevisionEntity>>

    @Query("SELECT * FROM documents WHERE revisionCount > 1 ORDER BY lastModified DESC")
    fun getEditedDocuments(): Flow<List<DocumentEntity>>
}
