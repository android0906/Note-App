package com.example.note_app_kotllin.data.datasoruces.remote.datasources

import com.example.note_app_kotllin.core.constants.AvatarLimits
import com.example.note_app_kotllin.core.exceptions.AuthException
import com.example.note_app_kotllin.core.exceptions.AvatarException
import com.example.note_app_kotllin.core.exceptions.NetworkException
import com.example.note_app_kotllin.core.exceptions.UserException
import com.example.note_app_kotllin.core.managers.AppNetworkManager
import com.example.note_app_kotllin.core.managers.SessionScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import com.example.note_app_kotllin.data.datasoruces.remote.services.UserApiService
import com.example.note_app_kotllin.data.models.request.UpdateUserRequest
import com.example.note_app_kotllin.data.models.response.UserResponse
import okio.IOException
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject

data class AvatarPayload(val bytes: ByteArray, val version: String)

class UserRemoteDataSource @Inject constructor(
    val userApiService: UserApiService,
    private val network: AppNetworkManager
) {

    suspend fun getUser(scope: SessionScope): UserResponse {
        return try {
            userApiService.getUser(scope)
        } catch (e: HttpException) {
            throw when (e.code()) {
                401 -> UserException.Unauthorized()
                404 -> UserException.UserNotFound()
                500 -> UserException.ServerError()
                else -> UserException.Unknown()
            }
        } catch (e: IOException) {
            throw NetworkException.NoInternet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthException.Unknown()
        }
    }

    suspend fun getAvatar(scope: SessionScope): AvatarPayload = avatarRequest {
        userApiService.getAvatar(scope)
    }

    suspend fun putAvatar(scope: SessionScope, image: ByteArray): AvatarPayload = avatarRequest {
        userApiService.putAvatar(scope, image.toRequestBody(AvatarLimits.JPEG_TYPE.toMediaType()))
    }

    private suspend fun avatarRequest(request: suspend () -> Response<ResponseBody>): AvatarPayload =
        withContext(Dispatchers.IO) {
            try {
                val response = request()
                if (!response.isSuccessful) {
                    response.errorBody()?.close()
                    throw when (response.code()) {
                        400, 415 -> AvatarException.InvalidImage()
                        413 -> AvatarException.TooLarge()
                        401 -> UserException.Unauthorized()
                        404 -> UserException.UserNotFound()
                        else -> UserException.ServerError()
                    }
                }

                val body = response.body() ?: throw UserException.ServerError()
                body.use {
                    val version = response.headers()["ETag"]?.removeSurrounding("\"")
                        ?: throw UserException.ServerError()
                    if (body.contentType()?.let { "${it.type}/${it.subtype}" } != AvatarLimits.JPEG_TYPE ||
                        body.contentLength() > AvatarLimits.MAX_JPEG_BYTES
                    ) {
                        throw UserException.ServerError()
                    }
                    val source = body.source()
                    if (source.request(AvatarLimits.MAX_JPEG_BYTES + 1L)) throw UserException.ServerError()
                    val bytes = source.readByteArray()
                    if (bytes.isEmpty()) throw UserException.ServerError()
                    AvatarPayload(bytes, version)
                }
            } catch (_: IOException) {
                throw NetworkException.NoInternet()
            }
        }

    suspend fun updateUser(scope: SessionScope, name: String?, email: String?): UserResponse {
        return try {
            userApiService.updateUser(scope, UpdateUserRequest(name, email))
        } catch (e: HttpException) {
            throw when (e.code()) {
                400 -> UserException.ValidationError()
                401, 403 -> UserException.Unauthorized()
                404 -> UserException.UserNotFound()
                409 -> UserException.EmailAlreadyRegistered()
                else -> UserException.ServerError()
            }
        } catch (_: IOException) {
            if (!network.isConnected.value) throw NetworkException.NoInternet()
            throw UserException.ServerError()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw UserException.Unknown()
        }
    }
}
