package com.example.mediavaultapp.domain.repository

import com.example.mediavaultapp.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUser: Flow<AuthUser?>
    fun getCurrentUserSnapshot(): AuthUser?
    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signUp(displayName: String, email: String, password: String): Result<AuthUser>
    fun signOut()
}
