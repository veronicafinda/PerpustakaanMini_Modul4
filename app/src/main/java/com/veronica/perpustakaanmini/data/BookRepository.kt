package com.veronica.perpustakaanmini.data

import com.veronica.perpustakaanmini.model.Book

class BookRepository {
    fun getAllBooks(): List<Book> = sampleBooks
}