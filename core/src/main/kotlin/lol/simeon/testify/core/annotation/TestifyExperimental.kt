package lol.simeon.testify.core.annotation

/**
 * Marks APIs that are available for early adopters but may change before becoming stable.
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "This Testify API is experimental and may change in a future minor release.",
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
public annotation class TestifyExperimental
