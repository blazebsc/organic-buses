package eu.org.blake7.organicbuses

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport
import kotlin.js.JsModule
import kotlin.js.JsNonModule

/**
 * Side-effect import that registers IANA zone rules with js-joda, which kotlinx-datetime's
 * TimeZone.of() on Kotlin/JS reads. Production DCE drops a library-only import, so main() holds it.
 */
@JsModule("@js-joda/timezone") @JsNonModule
external object JsJodaTimeZoneModule

@OptIn(ExperimentalJsExport::class) @JsExport
val jsJodaTz = JsJodaTimeZoneModule
