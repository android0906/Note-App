package com.example.note_app_kotllin.data.datasoruces.remote.services

import com.example.note_app_kotllin.core.managers.SessionScope
import com.example.note_app_kotllin.data.models.dto.ManualStyleRequest
import com.example.note_app_kotllin.data.models.dto.UserStyleResponse
import com.example.note_app_kotllin.data.models.request.UpdateUserRequest
import com.example.note_app_kotllin.data.models.response.UserResponse
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Streaming
import retrofit2.http.Tag

interface UserApiService {

    @GET("/api/users/me")
    suspend fun getUser(@Tag scope: SessionScope): UserResponse

    @GET("/api/users/me/style")
    suspend fun getUserStyle(@Tag scope: SessionScope): UserStyleResponse

    @PUT("/api/users/me/style")
    suspend fun putUserStyle(
        @Tag scope: SessionScope,
        @Body request: ManualStyleRequest
    ): UserStyleResponse

    @Streaming
    @GET("/api/users/me/avatar")
    suspend fun getAvatar(@Tag scope: SessionScope): Response<ResponseBody>

    @Streaming
    @PUT("/api/users/me/avatar")
    suspend fun putAvatar(@Tag scope: SessionScope, @Body image: RequestBody): Response<ResponseBody>

    @PATCH("/api/users/me")
    suspend fun updateUser(@Tag scope: SessionScope, @Body request: UpdateUserRequest): UserResponse
}
