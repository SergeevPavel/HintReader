package com.hintreader.app.reader.style

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleLevelsTest {

    private fun toc(vararg titles: String) = titles.mapIndexed { i, t -> TocEntry(t, 1, i) }

    /** Depths given to [titles], counted from 0. */
    private fun levels(vararg titles: String) = inferLevels(toc(*titles)).map { it.depth - 1 }

    @Test
    fun volumesPartsAndChapters() {
        assertEquals(
            listOf(0, 0, 1, 2, 2, 1, 2, 0),
            levels("Предисловие", "ТОМ ПЕРВЫЙ", "ЧАСТЬ ПЕРВАЯ.", "I.", "II.", "ЧАСТЬ ВТОРАЯ.", "I.", "Примечания"),
        )
    }

    @Test
    fun englishPartsWithTitledChapters() {
        assertEquals(
            listOf(0, 0, 1, 1, 0, 1),
            levels("TREASURE ISLAND", "PART ONE—The Old Buccaneer", "I The Old Sea-dog", "II Black Dog", "PART TWO—The Sea-cook", "VII I Go to Bristol"),
        )
    }

    @Test
    fun epilogueHoldsThePartsOrChaptersAfterIt() {
        assertEquals(listOf(0, 1, 2, 0, 1, 2), levels("Том 1", "Часть 1-я", "I", "ЭПИЛОГ.", "ЧАСТЬ ПЕРВАЯ.", "I."))
        assertEquals(listOf(0, 1, 1, 0, 1, 1), levels("Часть шестая", "I", "II", "Эпилог", "I", "II"))
        assertEquals(listOf(0, 1, 1, 0), levels("Part One", "Chapter 1", "Chapter 2", "Epilogue"))
    }

    @Test
    fun cyrillicLettersInRomanNumerals() {
        assertEquals(listOf(0, 1, 1, 1), levels("Часть первая", "IX.", "Х.", "ХVІІІ."))
    }

    @Test
    fun unnumberedTitleAmongChaptersIsAChapter() {
        assertEquals(listOf(0, 1, 1, 1, 0), levels("Part One", "Chapter 1", "Interlude", "Chapter 2", "Afterword"))
    }

    @Test
    fun booksWithoutAClearPatternStayFlat() {
        for (titles in listOf(
            arrayOf("Contents", "CHAPTER I.", "CHAPTER II.", "Epilogue"),
            arrayOf("I. A SCANDAL IN BOHEMIA", "I.", "II.", "II. THE RED-HEADED LEAGUE"),
            arrayOf("Chapter 1", "Part One", "Chapter 2"), // the lower kind comes first
            arrayOf("Part of the plan", "Chapter 1", "Книга джунглей", "Chapter 2"), // words without a number
            arrayOf("Нервы", "Дачники", "Ведьма"),
        )) assertEquals(titles.toList().toString(), titles.map { 0 }, levels(*titles))
        assertEquals(emptyList<TocEntry>(), inferLevels(emptyList()))
    }

    @Test
    fun levelsOfTheFileAreKept() {
        val nested = listOf(TocEntry("Part One", 1, 0), TocEntry("I", 2, 1), TocEntry("Chapter 3", 1, 2))
        assertEquals(nested, inferLevels(nested))
    }
}
