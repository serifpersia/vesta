package com.serifpersia.vesta.data.api

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface WikipediaApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun getPageSummary(
        @retrofit2.http.Path("title", encoded = true) title: String,
    ): WikipediaSummary

    @GET("w/api.php")
    suspend fun searchPages(
        @Query("action") action: String = "query",
        @Query("list") list: String = "search",
        @Query("srsearch") srsearch: String,
        @Query("format") format: String = "json",
        @Query("srlimit") srlimit: Int = 3,
    ): WikipediaSearchResponse
}

data class WikipediaSearchResponse(
    val query: WikipediaQuery?,
)

data class WikipediaQuery(
    val search: List<WikipediaSearchResult>?,
)

data class WikipediaSearchResult(
    val title: String?,
    val pageid: Int?,
)

data class WikipediaSummary(
    val title: String?,
    val extract: String?,
    @SerializedName("page_id")
    val pageId: Int?,
    val thumbnail: WikipediaThumbnail?,
    @SerializedName("content_urls")
    val contentUrls: WikipediaContentUrls?,
)

data class WikipediaThumbnail(
    val source: String?,
    val width: Int?,
    val height: Int?,
)

data class WikipediaContentUrls(
    val desktop: WikipediaPageUrl?,
)

data class WikipediaPageUrl(
    val page: String?,
)

data class DrugInfoResult(
    val source: DrugInfoSource,
    val title: String = "",
    val summary: String = "",
    val url: String = "",
)

enum class DrugInfoSource {
    WIKIPEDIA, NONE
}
