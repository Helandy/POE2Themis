package com.poe2themis.domain.model


/** Категория предмета рынка (валюта, сущности, разлом и т.д.) для фильтрации и бейджей. */

enum class MarketCategory(val label: String) {
    ALL("Все"),
    CURRENCY("Валюта"),
    ESSENCE("Сущности"),
    DELIRIUM("Делириум"),
    BREACH("Разлом"),
    ABYSS("Бездна"),
    TEMPLE("Храм Атзири"),
    FRAGMENTS("Фрагменты"),
    RUNES("Руны"),
    RITUAL("Ритуал"),
    SOUL_CORES("Ядра душ"),
    IDOLS("Идолы"),
    UNCUT_GEMS("Неогранённые камни"),
    EXPEDITION("Экспедиция"),
    GEMS("Камни"),
    CONQUERORS("Завоеватели"),
}
