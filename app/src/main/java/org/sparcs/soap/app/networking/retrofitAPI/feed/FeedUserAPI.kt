package org.sparcs.soap.app.networking.retrofitAPI.feed

import org.sparcs.soap.app.networking.responseDTO.feed.FeedUserDTO
import org.sparcs.soap.app.networking.responseDTO.feed.KarmaResponse
import retrofit2.http.GET

interface FeedUserApi {

    @GET("me")
    suspend fun getUser(): FeedUserDTO

    @GET("me/karma")
    suspend fun getKarma(): KarmaResponse
}
