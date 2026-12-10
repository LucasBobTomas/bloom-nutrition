package com.example.bloom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeFoodLookupTest {

    @Test
    fun parsesSolidProduct() {
        val body = """
            {"status":1,"product":{"product_name_fr":"Skyr nature","brands":"Siggi's, Arla",
             "quantity":"450 g","nutriments":{"energy-kcal_100g":63,"proteins_100g":11,
             "carbohydrates_100g":3.94,"fat_100g":0.2}}}
        """.trimIndent()
        val r = BarcodeFoodLookup.parse("3033490506629", body)
        assertTrue(r is BarcodeLookupResult.Found)
        val f = (r as BarcodeLookupResult.Found).food
        assertEquals("Skyr nature (Siggi's)", f.name)
        assertEquals("g", f.unit)
        assertEquals(63, f.kcal)
        assertEquals(11.0, f.prot, 0.0)
        assertEquals(3.9, f.carbs, 0.0)
        assertEquals(0.2, f.fat, 0.0)
    }

    @Test
    fun detectsLiquidAndConvertsKj() {
        val body = """
            {"status":1,"product":{"product_name":"Lait demi-écrémé","quantity":"1 L",
             "nutriments":{"energy_100g":192,"proteins_100g":3.2,"carbohydrates_100g":4.8,"fat_100g":1.5}}}
        """.trimIndent()
        val f = (BarcodeFoodLookup.parse("1", body) as BarcodeLookupResult.Found).food
        assertEquals("ml", f.unit)
        assertEquals(46, f.kcal)
    }

    @Test
    fun unknownProduct() {
        val r = BarcodeFoodLookup.parse("1", """{"status":0,"status_verbose":"product not found"}""")
        assertTrue(r is BarcodeLookupResult.NotFound)
    }
}
