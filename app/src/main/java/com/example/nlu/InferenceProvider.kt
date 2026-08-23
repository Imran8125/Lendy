package com.example.nlu

import com.example.data.model.Customer
import com.example.data.model.ProductWithCurrentPrice

interface InferenceProvider {
    suspend fun parseUtterance(
        transcript: String,
        products: List<ProductWithCurrentPrice>,
        customers: List<Customer>
    ): NluIntent
}
