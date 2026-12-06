package com.asfine.mythought.data.repository

import com.asfine.mythought.data.model.UserProfile

interface AuthDataSource {
    suspend fun signInWithGoogle(idToken: String)
    suspend fun isLoggedIn(): Boolean
    suspend fun logout()
    fun currentUserId(): String?
    fun getCurrentUserProfile(): UserProfile?
}
