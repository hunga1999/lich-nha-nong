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

    @Test
    fun findsTheCommuneWhereverThePhonePutsIt() {
        fun of(vararg spots: PlaceNames.Spot) = PlaceNames.of(spots.toList())
        fun spot(sub: String? = null, loc: String? = null, dist: String? = null, road: String? = null, line: String? = null) =
            PlaceNames.Spot(sub, loc, dist, "Lao Cai", road, line)
        val want = listOf("Xã Tả Van", "Lào Cai")
        assertEquals(want, of(spot(sub = "Xã Tả Van")))
        assertEquals(want, of(spot(loc = "Xã Tả Van", dist = "Sa Pa")))
        assertEquals(want, of(spot(), spot(line = "Đường 152, Xã Tả Van, Lào Cai, Việt Nam")))
        // Khong co ten xa thi lui ve huyen, khong co nua thi chi con tinh
        assertEquals(listOf("Sa Pa", "Lào Cai"), of(spot(dist = "Sa Pa")))
        assertEquals(listOf("Lào Cai"), of(spot(loc = "Lào Cai")))
        assertEquals(listOf("Phường Kim Liên", "Lào Cai"), of(spot(road = "Xã Đàn", line = "Xã Đàn, Phường Kim Liên, Hà Nội")))
        assertEquals(emptyList<String>(), of())
    }
}
