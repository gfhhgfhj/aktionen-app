package at.aktionen.app.data.model

import kotlinx.serialization.json.Json

/** Shared JSON config: tolerate new fields the scraper may add later. */
val DataJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}
