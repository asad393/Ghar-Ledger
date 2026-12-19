package com.gharledger.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Icon + accent colour for each category icon key. New keys can be added freely. */
object CategoryVisuals {
    data class Visual(val icon: ImageVector, val color: Color)

    private val map: Map<String, Visual> = linkedMapOf(
        "apartment" to Visual(Icons.Rounded.Apartment, Color(0xFF3A6EA5)),
        "laundry" to Visual(Icons.Rounded.LocalLaundryService, Color(0xFF7B5EA7)),
        "pets" to Visual(Icons.Rounded.Pets, Color(0xFFB7791F)),
        "car_wash" to Visual(Icons.Rounded.LocalCarWash, Color(0xFF2B8CA3)),
        "water" to Visual(Icons.Rounded.WaterDrop, Color(0xFF2F80ED)),
        "delivery" to Visual(Icons.Rounded.DeliveryDining, Color(0xFFD6336C)),
        "payments" to Visual(Icons.Rounded.Payments, Color(0xFF13885F)),
        "category" to Visual(Icons.Rounded.Category, Color(0xFF6B7280)),
        "grocery" to Visual(Icons.Rounded.LocalGroceryStore, Color(0xFF4C8C2B)),
        "shopping" to Visual(Icons.Rounded.ShoppingBag, Color(0xFFC0532E)),
        "electricity" to Visual(Icons.Rounded.Bolt, Color(0xFFE0A100)),
        "internet" to Visual(Icons.Rounded.Wifi, Color(0xFF5468D4)),
        "fuel" to Visual(Icons.Rounded.LocalGasStation, Color(0xFF8D5524)),
        "school" to Visual(Icons.Rounded.School, Color(0xFF8E44AD)),
        "medical" to Visual(Icons.Rounded.MedicalServices, Color(0xFFD64545)),
        "restaurant" to Visual(Icons.Rounded.Restaurant, Color(0xFFE67E22)),
        "cleaning" to Visual(Icons.Rounded.CleaningServices, Color(0xFF16A085)),
        "kids" to Visual(Icons.Rounded.ChildCare, Color(0xFFEC6FA0)),
        "wallet" to Visual(Icons.Rounded.AccountBalanceWallet, Color(0xFF0E6B57)),
        "savings" to Visual(Icons.Rounded.Savings, Color(0xFF1E8449)),
    )

    val pickableKeys: List<String> = map.keys.toList()

    fun of(key: String): Visual = map[key] ?: map.getValue("category")
}
