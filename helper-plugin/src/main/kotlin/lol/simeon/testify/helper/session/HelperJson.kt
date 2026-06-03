package lol.simeon.testify.helper.session

import kotlinx.serialization.json.Json

public object HelperJson {
    public val format: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = false
    }
}
