package com.poe2themis.domain.catalog

import com.poe2themis.data.catalog.BundledCatalogLoader


import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ItemNameMatcherTest {

    private val matcher = BundledCatalogLoader.fromJson(generatedTestCatalogJson())

    @Test
    fun `loads bundled EN and RU catalog with local icons`() {
        assertTrue(matcher.items.size > 500, "Expected >500 items in bundled catalog, got ${matcher.items.size}")
        assertTrue(matcher.items.all { it.nameEn.isNotBlank() && it.nameRu.isNotBlank() })
    }

    @Test
    fun `matches core currency metadata IDs to exact RU and EN names`() {
        val exalted = matcher.match("Metadata/Items/Currency/CurrencyAddModToRare")
        assertNotNull(exalted)
        assertEquals("Exalted Orb", exalted.nameEn)
        assertEquals("Сфера возвышения", exalted.nameRu)
        assertTrue(exalted.localIcon.isNotBlank())

        val chaos = matcher.match("Metadata/Items/Currency/CurrencyRerollRare")
        assertNotNull(chaos)
        assertEquals("Chaos Orb", chaos.nameEn)
        assertEquals("Сфера хаоса", chaos.nameRu)

        val divine = matcher.match("Metadata/Items/Currency/CurrencyModValues")
        assertNotNull(divine)
        assertEquals("Divine Orb", divine.nameEn)
        assertEquals("Божественная сфера", divine.nameRu)
    }

    @Test
    fun `matches numbered uncut skill gems without mixing levels`() {
        val gem15 = matcher.match("SkillGemUncut15")
        val gem16 = matcher.match("SkillGemUncut16")
        assertNotNull(gem15)
        assertNotNull(gem16)
        assertTrue("15" in gem15.nameEn, "Expected level 15 gem, got ${gem15.nameEn}")
        assertTrue("16" in gem16.nameEn, "Expected level 16 gem, got ${gem16.nameEn}")

        val gem1 = matcher.match("Metadata/Items/Gems/SkillGemUncut1")
        assertNotNull(gem1)
        assertEquals("Uncut Skill Gem (Level 1)", gem1.nameEn)
        assertEquals("Неогранённый камень умения (уровень 1)", gem1.nameRu)
    }

    @Test
    fun `matches poe2db metadata IDs for lineage gems, soul cores, pinnacle and conqueror items`() {
        val bloodletting = matcher.match("Metadata/Items/Gems/SupportGemAtaluiBloodletting")
        assertNotNull(bloodletting)
        assertEquals("Atalui's Bloodletting", bloodletting.nameEn)
        assertEquals("Кровопускание Аталуи", bloodletting.nameRu)

        val soulCore = matcher.match("Metadata/Items/SoulCores/SoulCoreSpecial29")
        assertNotNull(soulCore)
        assertEquals("Atziri's Soul Core of Devotion", soulCore.nameEn)
        assertEquals("Ядро душ служения Атзири", soulCore.nameRu)

        val raven = matcher.match("Metadata/Items/Currency/Delirium/DeliriumPinnacleKey")
        assertNotNull(raven)
        assertEquals("Raven's Reflection", raven.nameEn)
        assertEquals("Отражение Ворона", raven.nameRu)

        val crisis = matcher.match("Metadata/Items/Pinnacle/BurningMonolithKey1")
        assertNotNull(crisis)
        assertEquals("Ancient Crisis Fragment", crisis.nameEn)
        assertEquals("Древний переломный фрагмент", crisis.nameRu)

        val ezomyteKey = matcher.match("Metadata/Items/Currency/Conquerors/EzomyteKey")
        assertNotNull(ezomyteKey)
        assertEquals("Ezomyte Key", ezomyteKey.nameEn)
        assertEquals("Ключ эзомитов", ezomyteKey.nameRu)
    }

    @Test
    fun `all catalog items have EN and RU names and translated categories`() {
        assertTrue(matcher.items.size >= 750, "Expected >=750 items, got ${matcher.items.size}")
        assertTrue(matcher.items.all { it.nameEn.isNotBlank() && it.nameRu.isNotBlank() })
        assertTrue(matcher.items.all { it.categoryEn.isNotBlank() && it.categoryRu.isNotBlank() })
    }

    @Test
    fun `loads poe2db gold listing fees for core currencies`() {
        assertEquals(120, matcher.match("Metadata/Items/Currency/CurrencyAddModToRare")?.goldFee)
        assertEquals(160, matcher.match("Metadata/Items/Currency/CurrencyRerollRare")?.goldFee)
        assertEquals(800, matcher.match("Metadata/Items/Currency/CurrencyModValues")?.goldFee)
        assertEquals(25000, matcher.match("Metadata/Items/Currency/CurrencyDuplicate")?.goldFee)
    }
}
