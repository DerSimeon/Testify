package lol.simeon.testify.core.annotation

/**
 * Marks APIs that are intentionally exposed as preview capabilities in Testify 1.0.
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "This Testify API is preview-only in 1.0 and is not covered by the production support promise.",
)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.CONSTRUCTOR,
    AnnotationTarget.FIELD,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.TYPEALIAS,
    AnnotationTarget.VALUE_PARAMETER,
)
@Retention(AnnotationRetention.BINARY)
public annotation class TestifyPreview
