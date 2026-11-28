package org.sparcs.soap.app.domain.repositories.taxi

import com.google.gson.Gson
import org.sparcs.soap.app.domain.models.taxi.TaxiFavoriteRoute
import org.sparcs.soap.app.domain.models.taxi.TaxiUser
import org.sparcs.soap.app.networking.responseDTO.safeApiCall
import org.sparcs.soap.app.networking.retrofitAPI.taxi.TaxiUserApi
import javax.inject.Inject

interface TaxiUserRepositoryProtocol {
    /**
     * Creates the Taxi account, or updates its name and student details, from the `ssoInfo`
     * returned at sign-in. Call it right after sign-in: the `ssoInfo` expires after five minutes.
     */
    suspend fun bootstrap(ssoInfo: String)
    suspend fun fetchUser(): TaxiUser
    suspend fun editBadge(showBadge: Boolean)
    suspend fun editNickname(nickname: String)
    suspend fun editBankAccount(account: String)
    suspend fun registerPhoneNumber(phoneNumber: String)
    suspend fun registerResidence(residence: String)
    suspend fun fetchFavoriteRoutes(): List<TaxiFavoriteRoute>
    suspend fun createFavoriteRoute(fromId: String, toId: String)
    suspend fun deleteFavoriteRoute(id: String)
}

enum class TaxiUserErrorCode(val code: Int) {
    EDIT_BANK_ACCOUNT_FAILED(2001),
    EDIT_BADGE_FAILED(2002),
    REGISTER_PHONE_NUMBER_FAILED(2003),
    REGISTER_RESIDENCE_FAILED(2004),
    FETCH_FAVORITE_FAILED(2005),
    CREATE_FAVORITE_FAILED(2006),
    DELETE_FAVORITE_FAILED(2007),
    EDIT_NICKNAME_FAILED(2008),
    BOOTSTRAP_FAILED(2009)
}

class TaxiUserRepository @Inject constructor(
    private val api: TaxiUserApi,
    private val gson: Gson = Gson(),
) : TaxiUserRepositoryProtocol {
    override suspend fun bootstrap(ssoInfo: String) = safeApiCall(gson) {
        val response = api.bootstrap(mapOf("ssoInfo" to ssoInfo))
        if (!response.isSuccessful) {
            throw Exception("Failed to bootstrap Taxi user (code=${TaxiUserErrorCode.BOOTSTRAP_FAILED.code})")
        }
    }

    override suspend fun fetchUser(): TaxiUser = safeApiCall(gson) {
        val response = api.fetchUserInfo()
        response.body() ?: throw Exception("Empty response")
    }.toModel()

    override suspend fun editBadge(showBadge: Boolean) = safeApiCall(gson) {
        val response = api.editBadge(mapOf("badge" to showBadge.toString()))
        if (!response.isSuccessful) {
            throw Exception("Failed to edit badge (code=${TaxiUserErrorCode.EDIT_BADGE_FAILED.code})")
        }
    }

    override suspend fun editNickname(nickname: String) = safeApiCall(gson) {
        val response = api.editNickname(mapOf("nickname" to nickname))
        if (!response.isSuccessful) {
            throw Exception("Failed to edit nickname (code=${TaxiUserErrorCode.EDIT_NICKNAME_FAILED.code})")
        }
    }

    override suspend fun editBankAccount(account: String) = safeApiCall(gson) {
        val response = api.editBankAccount(mapOf("account" to account))
        if (!response.isSuccessful) {
            throw Exception("Failed to edit bank account (code=${TaxiUserErrorCode.EDIT_BANK_ACCOUNT_FAILED.code})")
        }
    }

    override suspend fun registerPhoneNumber(phoneNumber: String) = safeApiCall(gson) {
        val response = api.registerPhoneNumber(mapOf("phoneNumber" to phoneNumber))
        if (!response.isSuccessful) {
            throw Exception("Failed to register phone number (code=${TaxiUserErrorCode.REGISTER_PHONE_NUMBER_FAILED.code})")
        }
    }

    override suspend fun registerResidence(residence: String) = safeApiCall(gson) {
        if (residence.isEmpty()) {
            api.deleteResidence()
        } else {
            val response = api.registerResidence(mapOf("residence" to residence))
            if (!response.isSuccessful) {
                throw Exception("Failed to register residence (code=${TaxiUserErrorCode.REGISTER_RESIDENCE_FAILED.code})")
            }
        }
    }


    override suspend fun fetchFavoriteRoutes(): List<TaxiFavoriteRoute> = safeApiCall(gson) {
        val response = api.getFavoriteRoutes()
        if (!response.isSuccessful) {
            throw Exception("Failed to fetch favorite routes (code=${TaxiUserErrorCode.FETCH_FAVORITE_FAILED.code})")
        }
        response.body()?.map { it.toModel() } ?: emptyList()
    }

    override suspend fun createFavoriteRoute(fromId: String, toId: String) = safeApiCall(gson) {
        val response = api.createFavorite(mapOf("from" to fromId, "to" to toId))
        if (!response.isSuccessful) {
            throw Exception("Failed to create favorite route (code=${TaxiUserErrorCode.CREATE_FAVORITE_FAILED.code})")
        }
    }

    override suspend fun deleteFavoriteRoute(id: String) = safeApiCall(gson) {
        val response = api.deleteFavorite(id)
        if (!response.isSuccessful) {
            throw Exception("Failed to delete favorite route (code=${TaxiUserErrorCode.DELETE_FAVORITE_FAILED.code})")
        }
    }
}
