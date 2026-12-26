package com.hintreader.app.library

import com.hintreader.app.library.Genre.*
import org.junit.Assert.assertEquals
import org.junit.Test

class GenreTest {

    private fun check(expected: Set<Genre>, vararg raw: String) = assertEquals(raw.toList().toString(), expected, genresOf(raw.toList()).toSet())

    @Test
    fun fb2Codes() {
        check(setOf(Classics), "prose_classic")
        check(setOf(Adventure), "adv_maritime")
        check(setOf(Crime, Fantastic), "sf_detective")
        check(setOf(Fantastic), "sf_some_new_code")
        check(setOf(Children, Poetry), "child_verse")
        check(setOf(History), "sci_history", "nonfiction")
    }

    /** Subjects of real files from Project Gutenberg. */
    @Test
    fun subjectsOfEpubFiles() {
        check(setOf(Adventure), "Sea stories", "Pirates -- Fiction", "Treasure troves -- Fiction", "Treasure Island (Imaginary place) -- Fiction")
        check(setOf(Crime), "Holmes, Sherlock (Fictitious character) -- Fiction", "Private investigators -- England -- Fiction", "Detective and mystery stories, English")
        check(setOf(Fantastic), "Science fiction", "Time travel -- Fiction", "Dystopias -- Fiction")
        check(setOf(Romance, Novels), "England -- Fiction", "Love stories", "Domestic fiction", "Social classes -- Fiction")
        check(setOf(Children, Fantastic), "Fantasy fiction", "Children's stories", "Imaginary places -- Juvenile fiction")
        check(setOf(Fantastic, Novels), "Didactic fiction", "Supernatural -- Fiction", "Great Britain -- History -- Victoria, 1837-1901 -- Fiction")
    }

    @Test
    fun otherSubjects() {
        check(setOf(History), "Great Britain -- History -- Victoria, 1837-1901")
        check(setOf(Philosophy), "Ethics")
        check(setOf(Science), "Algebra")
        check(setOf(Fantastic), "FICTION / Science Fiction / General")
        check(setOf(Fantastic), "Фантастика")
        check(setOf(Novels), "Fiction")
    }

    @Test
    fun categoriesOfTheCatalog() {
        check(setOf(Classics), "Classics of Literature", "British Literature")
        check(setOf(Crime), "Crime, Thrillers & Mystery")
        check(setOf(Children), "Children & Young Adult Reading")
        check(setOf(Fantastic), "Science-Fiction & Fantasy")
        check(setOf(Myths), "Mythology, Legends & Folklore")
        check(setOf(Plays), "Plays/Films/Dramas")
        check(setOf(ShortStories), "Short Stories")
        check(setOf(Novels), "Novels")
        check(setOf(Biography), "Biographies")
        check(setOf(Science), "Science - Physics")
        check(setOf(Travel), "Travel Writing")
        check(setOf(Philosophy), "Religion/Spirituality")
    }

    @Test
    fun genresAreInAlphabeticalOrderWithOtherLast() {
        val titles = Genre.entries.map { it.title }
        assertEquals(titles.dropLast(1).sortedBy { it.lowercase() } + "Other", titles)
    }

    @Test
    fun unknownIsOther() {
        check(setOf(Other))
        check(setOf(Other), "qwerty")
        check(setOf(Adventure), "qwerty", "adventure")
    }
}
