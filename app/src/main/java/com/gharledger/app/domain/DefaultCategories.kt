package com.gharledger.app.domain

import com.gharledger.app.data.CategoryEntity
import com.gharledger.app.data.TxType

object DefaultCategories {
    const val MAINTENANCE = "maintenance"
    const val WASHERMAN = "washerman"
    const val PET_TRAYS = "pet_trays"
    const val CAR_WASHER = "car_washer"
    const val DRINKING_WATER = "drinking_water"
    const val FOODPANDA = "foodpanda"
    const val PAYMENT_RECEIVED = "payment_received"
    const val OTHER = "other"

    val all: List<CategoryEntity> = listOf(
        CategoryEntity(MAINTENANCE, "Maintenance Bill", "apartment", TxType.EXPENSE, true, 1),
        CategoryEntity(WASHERMAN, "Washerman", "laundry", TxType.EXPENSE, true, 2),
        CategoryEntity(PET_TRAYS, "Pet Trays Cleaner", "pets", TxType.EXPENSE, true, 3),
        CategoryEntity(CAR_WASHER, "Car Washer", "car_wash", TxType.EXPENSE, true, 4),
        CategoryEntity(DRINKING_WATER, "Drinking Water Bills", "water", TxType.EXPENSE, true, 5),
        CategoryEntity(FOODPANDA, "Foodpanda", "delivery", TxType.EXPENSE, true, 6),
        CategoryEntity(PAYMENT_RECEIVED, "Payments Received from You", "payments", TxType.PAYMENT, true, 7),
        CategoryEntity(OTHER, "Other Expenses", "category", TxType.EXPENSE, true, 8),
    )
}
