package com.hintreader.app.catalog

import com.hintreader.app.library.Genre

/** A list of the catalog that the app names itself: the feed has no list of authors or categories. */
data class CatalogEntry(val name: String, val id: Int)

/** Authors most read on Project Gutenberg, in that order, with their numbers there. */
val POPULAR_AUTHORS = listOf(
    CatalogEntry("Charles Dickens", 37),
    CatalogEntry("Jane Austen", 68),
    CatalogEntry("William Shakespeare", 65),
    CatalogEntry("Arthur Conan Doyle", 69),
    CatalogEntry("Mark Twain", 53),
    CatalogEntry("H. G. Wells", 30),
    CatalogEntry("Alexandre Dumas", 492),
    CatalogEntry("Fyodor Dostoyevsky", 314),
    CatalogEntry("Lewis Carroll", 7),
    CatalogEntry("Jules Verne", 60),
    CatalogEntry("Leo Tolstoy", 136),
    CatalogEntry("Robert Louis Stevenson", 35),
    CatalogEntry("Oscar Wilde", 111),
    CatalogEntry("L. Frank Baum", 42),
    CatalogEntry("Herman Melville", 9),
    CatalogEntry("Edgar Allan Poe", 481),
    CatalogEntry("Rudyard Kipling", 132),
    CatalogEntry("Edith Wharton", 104),
    CatalogEntry("L. M. Montgomery", 36),
    CatalogEntry("G. K. Chesterton", 80),
    CatalogEntry("Victor Hugo", 85),
    CatalogEntry("Mary Wollstonecraft Shelley", 61),
    CatalogEntry("Jonathan Swift", 326),
    CatalogEntry("Wilkie Collins", 98),
    CatalogEntry("Louisa May Alcott", 102),
    CatalogEntry("Nathaniel Hawthorne", 28),
    CatalogEntry("O. Henry", 634),
    CatalogEntry("Frances Hodgson Burnett", 73),
    CatalogEntry("Thomas Hardy", 23),
    CatalogEntry("George Eliot", 90),
    CatalogEntry("Bram Stoker", 190),
    CatalogEntry("Jack London", 120),
    CatalogEntry("Washington Irving", 34),
    CatalogEntry("Aesop", 18),
    CatalogEntry("Elizabeth Gaskell", 220),
    CatalogEntry("Henry James", 113),
    CatalogEntry("Charlotte Brontë", 408),
    CatalogEntry("Anton Chekhov", 708),
    CatalogEntry("George MacDonald", 127),
    CatalogEntry("Walter Scott", 59),
    CatalogEntry("Daniel Defoe", 204),
    CatalogEntry("E. Nesbit", 407),
    CatalogEntry("Joseph Conrad", 125),
    CatalogEntry("Edgar Rice Burroughs", 48),
)

/** Categories of fiction, under the names of the library's genres. */
val FICTION_CATEGORIES = listOf(
    Genre.Adventure to 644,
    Genre.Children to 636,
    Genre.Classics to 649,
    Genre.Crime to 640,
    Genre.Humour to 641,
    Genre.Myths to 646,
    Genre.Novels to 645,
    Genre.Plays to 642,
    Genre.Poetry to 637,
    Genre.Romance to 639,
    Genre.Fantastic to 638,
    Genre.ShortStories to 634,
).map { (genre, id) -> CatalogEntry(genre.title, id) }

/** The site divides these finer than the library does. */
val OTHER_CATEGORIES = listOf(
    CatalogEntry("Biography", 643),
    CatalogEntry("Cooking", 678),
    CatalogEntry("Essays, letters and speeches", 647),
    CatalogEntry("History: American", 656),
    CatalogEntry("History: ancient", 659),
    CatalogEntry("History: British", 657),
    CatalogEntry("History: European", 658),
    CatalogEntry("Nature and animals", 683),
    CatalogEntry("Philosophy and ethics", 691),
    CatalogEntry("Psychology", 688),
    CatalogEntry("Religion", 692),
    CatalogEntry("Travel", 648),
)
