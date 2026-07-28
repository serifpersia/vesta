package com.serifpersia.vesta.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DrugInfoRepository(private val wikiLanguageCode: String = "en") {
    private val wikiApi = RetrofitClient.createWikipediaApi(wikiLanguageCode)

    suspend fun getDrugInfo(
        drugName: String,
        brandName: String = "",
    ): DrugInfoResult = withContext(Dispatchers.IO) {
        val candidates = listOfNotNull(
            drugName.ifBlank { null },
            brandName.ifBlank { null },
        ).distinct()

        for (name in candidates) {
            val result = trySummary(name)
            if (result != null) return@withContext result
            val searchResult = trySearch(name)
            if (searchResult != null) return@withContext searchResult
        }

        val label = if (brandName.isNotBlank() && brandName != drugName) {
            "$drugName / $brandName"
        } else {
            drugName
        }
        DrugInfoResult(
            source = DrugInfoSource.NONE,
            title = label,
            summary = "No drug information found for \"$label\".",
        )
    }

    private suspend fun trySummary(name: String): DrugInfoResult? {
        return try {
            val summary = wikiApi.getPageSummary(name.replace(" ", "_"))
            if (summary.title != null) {
                DrugInfoResult(
                    source = DrugInfoSource.WIKIPEDIA,
                    title = summary.title,
                    summary = summary.extract ?: "",
                    url = summary.contentUrls?.desktop?.page ?: "",
                )
            } else null
        } catch (_: Exception) { null }
    }

    private suspend fun trySearch(name: String): DrugInfoResult? {
        return try {
            val search = wikiApi.searchPages(srsearch = name)
            val firstResult = search.query?.search?.firstOrNull()
            if (firstResult?.title != null) {
                val summary = wikiApi.getPageSummary(firstResult.title.replace(" ", "_"))
                if (summary.title != null) {
                    DrugInfoResult(
                        source = DrugInfoSource.WIKIPEDIA,
                        title = summary.title,
                        summary = summary.extract ?: "",
                        url = summary.contentUrls?.desktop?.page ?: "",
                    )
                } else null
            } else null
        } catch (_: Exception) { null }
    }
}
