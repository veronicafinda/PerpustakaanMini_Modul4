package com.veronica.perpustakaanmini.viewmodel

import com.veronica.perpustakaanmini.model.Book

data class LibraryUiState(
    val books: List<Book> = emptyList(),
    val searchQuery: String = "",
    val favoriteIds: Set<String> = emptySet(),
    val onlyAvailable: Boolean = false
) {
    val visibleBooks: List<Book>
        get() = books.filter { book ->
            val matchesQuery = book.title.contains(searchQuery, ignoreCase = true) ||
                    book.title.contains(searchQuery, ignoreCase = true)    ||
                book.author.contains(searchQuery, ignoreCase = true)
            val matchesAvailability = if (onlyAvailable) book.stock > 0 else true
            matchesQuery && matchesAvailability
        }
    val favoriteBooks: List<Book>
    get() = books.filter { it.id in favoriteIds }
}
