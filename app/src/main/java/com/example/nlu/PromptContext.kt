package com.example.nlu

import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice

data class PromptContext(
    val products: List<ProductWithCurrentPrice>,
    val recentCustomers: List<Customer>
)
