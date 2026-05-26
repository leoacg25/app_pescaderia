package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.Product
import com.example.data.database.Sale
import com.example.data.database.SaleItem
import com.example.data.database.SaleWithItems
import com.example.data.repository.InventoryRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CartItem(
    val product: Product,
    val quantity: Double
) {
    val totalPrice: Double
        get() = quantity * product.pricePerKg
}

class InventoryViewModel(private val repository: InventoryRepository) : ViewModel() {

    // Lista de productos
    val products: StateFlow<List<Product>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Tasa de cambio (Bs. por 1 USD)
    private val _exchangeRate = MutableStateFlow(530.5047)
    val exchangeRate: StateFlow<Double> = _exchangeRate.asStateFlow()

    fun updateExchangeRate(rate: Double) {
        _exchangeRate.value = rate
    }

    // Historial de ventas
    val salesHistory: StateFlow<List<SaleWithItems>> = repository.allSalesWithItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Estado del carrito de venta activa
    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    // Estado de éxito al realizar Checkout
    private val _checkoutSuccess = MutableSharedFlow<Boolean>()
    val checkoutSuccess = _checkoutSuccess.asSharedFlow()

    // Seeding de productos desactivado para iniciar con inventario vacío
    init {
        // Se inicia con el inventario vacío por requerimiento del usuario
    }

    private suspend fun Flow<List<Product>>.collectFirst(action: suspend (List<Product>) -> Unit) {
        this.take(1).collect(action)
    }

    private suspend fun seedProducts() {
        val defaultProducts = listOf(
            Product(name = "Merluza Fresca", barcode = "7791234567010", pricePerKg = 5.0, stock = 45.500, category = "Pescados", unit = "kg"),
            Product(name = "Salmón Rosado", barcode = "7791234567027", pricePerKg = 15.0, stock = 12.800, category = "Pescados", unit = "kg"),
            Product(name = "Filet de Gatuzo", barcode = "7791234567034", pricePerKg = 6.0, stock = 25.000, category = "Pescados", unit = "kg"),
            Product(name = "Langostinos Pelados", barcode = "7791234567041", pricePerKg = 12.50, stock = 15.200, category = "Mariscos", unit = "kg"),
            Product(name = "Mejillones Enteros", barcode = "7791234567058", pricePerKg = 7.00, stock = 30.000, category = "Mariscos", unit = "kg"),
            Product(name = "Anillos de Calamar", barcode = "7791234567065", pricePerKg = 9.50, stock = 18.500, category = "Mariscos", unit = "kg")
        )
        for (prod in defaultProducts) {
            repository.insertProduct(prod)
        }
    }

    // Operaciones del Carrito
    fun addToCart(product: Product, quantity: Double) {
        val currentList = _cart.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.product.id == product.id }
        if (existingIndex >= 0) {
            val existingItem = currentList[existingIndex]
            currentList[existingIndex] = existingItem.copy(quantity = existingItem.quantity + quantity)
        } else {
            currentList.add(CartItem(product, quantity))
        }
        _cart.value = currentList
    }

    fun updateCartQuantity(product: Product, quantity: Double) {
        val currentList = _cart.value.toMutableList()
        val index = currentList.indexOfFirst { it.product.id == product.id }
        if (index >= 0) {
            if (quantity <= 0.0) {
                currentList.removeAt(index)
            } else {
                currentList[index] = currentList[index].copy(quantity = quantity)
            }
            _cart.value = currentList
        }
    }

    fun removeFromCart(product: Product) {
        _cart.value = _cart.value.filter { it.product.id != product.id }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    // Checkout definitivo
    fun checkout(
        paymentMethod: String,
        amountCash: Double = 0.0,
        amountTransfer: Double = 0.0,
        amountDebit: Double = 0.0
    ) {
        if (_cart.value.isEmpty()) return

        val total = _cart.value.sumOf { it.totalPrice }
        val sale = Sale(
            paymentMethod = paymentMethod,
            totalAmount = total,
            amountPaidCash = amountCash,
            amountPaidTransfer = amountTransfer,
            amountPaidDebit = amountDebit
        )

        val saleItems = _cart.value.map { cartItem ->
            SaleItem(
                saleParentId = 0, // Se asigna automáticamente por Room
                productId = cartItem.product.id,
                productName = cartItem.product.name,
                quantity = cartItem.quantity,
                pricePerUnit = cartItem.product.pricePerKg,
                totalItemPrice = cartItem.totalPrice,
                unit = cartItem.product.unit
            )
        }

        viewModelScope.launch {
            try {
                repository.registerSale(sale, saleItems)
                _cart.value = emptyList() // Vaciar el carrito
                _checkoutSuccess.emit(true)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // CRUD de productos
    fun createProduct(
        name: String,
        barcode: String,
        pricePerKg: Double,
        stock: Double,
        category: String,
        unit: String,
        costPrice: Double = 0.0,
        markupPercent: Double = 0.0
    ) {
        viewModelScope.launch {
            repository.insertProduct(
                Product(
                    name = name,
                    barcode = barcode.trim(),
                    pricePerKg = pricePerKg,
                    stock = stock,
                    category = category,
                    unit = unit,
                    costPrice = costPrice,
                    markupPercent = markupPercent
                )
            )
        }
    }

    fun updateProduct(product: Product) {
        viewModelScope.launch {
            repository.updateProduct(product)
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
        }
    }

    suspend fun getProductByBarcode(barcode: String): Product? {
        return repository.getProductByBarcode(barcode.trim())
    }
}

class InventoryViewModelFactory(private val repository: InventoryRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
