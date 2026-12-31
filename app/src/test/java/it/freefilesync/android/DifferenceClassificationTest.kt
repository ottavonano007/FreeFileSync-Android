package it.freefilesync.android

import org.junit.Assert.assertEquals
import org.junit.Test

class DifferenceClassificationTest {
    @Test
    fun sourceOnlyIsDetected() {
        assertEquals(
            DifferenceKind.SOURCE_ONLY,
            classifyDifference(FileMetadata(10, 1_000), null)
        )
    }

    @Test
    fun destinationOnlyIsDetected() {
        assertEquals(
            DifferenceKind.DESTINATION_ONLY,
            classifyDifference(null, FileMetadata(10, 1_000))
        )
    }

    @Test
    fun differentSizesAreDetected() {
        assertEquals(
            DifferenceKind.DIFFERENT,
            classifyDifference(FileMetadata(10, 1_000), FileMetadata(11, 1_000))
        )
    }

    @Test
    fun differentKnownTimestampsAreDetected() {
        assertEquals(
            DifferenceKind.DIFFERENT,
            classifyDifference(FileMetadata(10, 1_000), FileMetadata(10, 5_000))
        )
    }

    @Test
    fun timestampsWithinTwoSecondsAreTreatedAsMatching() {
        assertEquals(
            DifferenceKind.IDENTICAL,
            classifyDifference(FileMetadata(10, 1_000), FileMetadata(10, 2_500))
        )
    }

    @Test
    fun unknownTimestampDoesNotCreateFalseDifference() {
        assertEquals(
            DifferenceKind.IDENTICAL,
            classifyDifference(FileMetadata(10, 0), FileMetadata(10, 9_000))
        )
    }
}
