package org.sparcs.soap.app.networking.retrofitAPI

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** The Feed and Ara notification list Buddy's backend keeps. */
interface NotificationInboxApi {

    @GET("notifications")
    suspend fun fetchNotifications(
        @Query("cursor") cursor: String?,
        @Query("limit") limit: Int,
    ): Response<InboxNotificationsDTO>

    @GET("notifications/unread_count")
    suspend fun fetchUnreadCount(): Response<InboxUnreadCountDTO>

    @POST("notifications/{id}/read")
    suspend fun markRead(@Path("id") id: String): Response<Unit>

    @POST("notifications/read_all")
    suspend fun markAllRead(): Response<Unit>
}

data class InboxNotificationsDTO(
    @SerializedName("items") val items: List<InboxNotificationDTO>,
    @SerializedName("next_cursor") val nextCursor: String?,
)

data class InboxNotificationDTO(
    @SerializedName("id") val id: String,
    @SerializedName("category") val category: String,
    @SerializedName("title") val title: String?,
    @SerializedName("body") val body: String?,
    @SerializedName("subtitle_loc_args") val subtitleLocArgs: List<String>?,
    @SerializedName("data") val data: Map<String, String>?,
    @SerializedName("is_read") val isRead: Boolean,
    @SerializedName("created_at") val createdAt: String,
)

data class InboxUnreadCountDTO(
    @SerializedName("count") val count: Int,
)
