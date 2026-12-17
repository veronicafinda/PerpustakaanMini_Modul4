package com.veronica.perpustakaanmini.data

import com.veronica.perpustakaanmini.data.local.BookDao
import com.veronica.perpustakaanmini.data.local.BookEntity
import com.veronica.perpustakaanmini.data.local.toEntity
import com.veronica.perpustakaanmini.model.Book
import kotlinx.coroutines.flow.Flow

class BookRepository(private val dao: BookDao) {

    val books: Flow<List<BookEntity>> = dao.observeAll()

    suspend fun save(book: Book) {
        val old = dao.findById(book.id)
        if (old == null) {
            dao.insert(book.toEntity())
        } else {
            dao.update(
                old.copy(
                    title = book.title,
                    author = book.author,
                    category = book.category,
                    stock = book.stock
                )
            )
        }
    }

    suspend fun delete(bookId: String) {
        dao.findById(bookId)?.let { dao.delete(it) }
    }

    suspend fun toggleFavorite(bookId: String) {
        dao.findById(bookId)?.let {
            dao.update(it.copy(isFavorite = !it.isFavorite))
        }
    }

    suspend fun seedDemoBooks() {
        if (dao.countBooks() != 0) return
        val demo = listOf(
            Book("B01", "Laut Bercerita", "Leila S. Chudori", "Novel", 5),
            Book("B02", "3726 MDPL", "Nurwina Sari", "Novel", 10),
            Book("B03", "Seporsi Mie Ayam Sebelum Mati", "Brian Khrisna", "Novel", 4)
        )
        dao.insertAll(demo.map { it.toEntity() })
    }
}