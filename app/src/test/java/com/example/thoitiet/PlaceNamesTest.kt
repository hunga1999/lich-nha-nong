package com.example.thoitiet

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceNamesTest {
    @Test
    fun addsAccentsAndDropsRepeats() {
        assertEquals("Hải Phòng", PlaceNames.accented("Hai Phong"))
        assertEquals("Hà Nội", PlaceNames.join(listOf("Hà Nội", "Hanoi", null)))
        assertEquals("Kiến An, Hải Phòng", PlaceNames.join(listOf("Kiến An", "Thành phố Hải Phòng".removePrefix("Thành phố "))))
        assertEquals("Yindu", PlaceNames.accented("Yindu"))
    }
}
