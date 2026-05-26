package com.example.data.repository

import com.example.data.database.*
import kotlinx.coroutines.flow.Flow

class InventoryRepository(private val inventoryDao: InventoryDao) {
    val allProducts: Flow<List<Product>> = inventoryDao.getAllProducts()
    val allSalesWithItems: Flow<List<SaleWithItems>> = inventoryDao.getAllSalesWithItems()

    suspend fun getProductById(id: Int): Product? = inventoryDao.getProductById(id)

    suspend fun getProductByBarcode(barcode: String): Product? = inventoryDao.getProductByBarcode(barcode)

    suspend fun insertProduct(product: Product) = inventoryDao.insertProduct(product)

    suspend fun updateProduct(product: Product) = inventoryDao.updateProduct(product)

    suspend fun deleteProduct(product: Product) = inventoryDao.deleteProduct(product)

    suspend fun registerSale(sale: Sale, items: List<SaleItem>) {
        inventoryDao.registerSale(sale, items)
    }
}
