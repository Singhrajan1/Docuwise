package com.docuwise.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.docuwise.app.data.model.SearchFeedbackEntity

/**
 * DAO for search feedback — stores and retrieves user "Not Relevant" feedback
 * so the search engine can suppress unwanted results for known queries.
 */
@Dao
interface SearchFeedbackDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(feedback: SearchFeedbackEntity)

    /**
     * Returns doc IDs the user marked as NOT_RELEVANT for a given (normalized) query.
     */
    @Query("SELECT documentId FROM search_feedback WHERE queryNormalized = :query AND feedbackType = 'NOT_RELEVANT'")
    suspend fun getNotRelevantDocIds(query: String): List<Long>

    /**
     * Clears all feedback entries for a deleted document (called when doc is permanently removed).
     */
    @Query("DELETE FROM search_feedback WHERE documentId = :docId")
    suspend fun clearFeedbackForDocument(docId: Long)

    @Query("DELETE FROM search_feedback")
    suspend fun clearAll()
}
