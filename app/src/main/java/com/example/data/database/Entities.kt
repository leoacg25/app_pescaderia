package com.example.data.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val barcode: String = "",
    val pricePerKg: Double,
    val stock: Double = 0.0,
    val category: String = "Pescado",
    val unit: String = "kg",
    val costPrice: Double = 0.0,
    val markupPercent: Double = 0.0
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val saleId: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val paymentMethod: String, // "Efectivo", "Transferencia", "Tarjeta de débito", "Mixto"
    val totalAmount: Double,
    val amountPaidCash: Double = 0.0,
    val amountPaidTransfer: Double = 0.0,
    val amountPaidDebit: Double = 0.0
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val saleItemId: Long = 0,
    val saleParentId: Long,
    val productId: Int,
    val productName: String,
    val quantity: Double, // p.ej. 1.525
    val pricePerUnit: Double,
    val totalItemPrice: Double,
    val unit: String = "kg"
)

data class SaleWithItems(
    @Embedded val sale: Sale,
    @Relation(
        parentColumn = "saleId",
        entityColumn = "saleParentId"
    )
    val items: List<SaleItem>
)
