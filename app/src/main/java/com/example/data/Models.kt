package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val PLATFORM_ADMIN_EMAIL = "quershisarkar804@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkspaceMode {
    CUSTOMER, OWNER, POS, ADMIN;

    companion object {
        fun safeValueOf(raw: String?): WorkspaceMode =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class RestaurantStatus {
    PENDING, ACTIVE, SUSPENDED;

    companion object {
        fun safeValueOf(raw: String?): RestaurantStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class SubscriptionTier(
    val displayName: String,
    val defaultMonthlyPkr: Long,
    val defaultAnnualPkr: Long,
    val defaultMaxProducts: Long,
    val highlights: List<String>
) {
    FREE(
        displayName = "Free Trial",
        defaultMonthlyPkr = 0L,
        defaultAnnualPkr = 0L,
        defaultMaxProducts = 12L,
        highlights = listOf("Basic restaurant profile", "Up to 12 products", "Basic POS", "Limited reporting")
    ),
    STARTER(
        displayName = "Starter",
        defaultMonthlyPkr = 999L,
        defaultAnnualPkr = 9990L,
        defaultMaxProducts = 60L,
        highlights = listOf("Menu management", "Basic POS", "Order management", "Daily & weekly sales")
    ),
    PROFESSIONAL(
        displayName = "Professional",
        defaultMonthlyPkr = 1999L,
        defaultAnnualPkr = 19990L,
        defaultMaxProducts = 250L,
        highlights = listOf("Advanced POS & split pay", "Inventory & low-stock alerts", "Staff & shifts", "Customer ordering")
    ),
    ENTERPRISE(
        displayName = "Enterprise",
        defaultMonthlyPkr = 3999L,
        defaultAnnualPkr = 39990L,
        defaultMaxProducts = 2000L,
        highlights = listOf("Multi-branch ready", "Executive analytics", "Extended staff roles", "Priority AI insights")
    );

    companion object {
        fun safeValueOf(raw: String?): SubscriptionTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class OrderType {
    DELIVERY, TAKEAWAY, DINE_IN;

    companion object {
        fun safeValueOf(raw: String?): OrderType =
            entries.firstOrNull { it.name == raw } ?: DELIVERY
    }
}

enum class OrderStatus {
    PENDING, PREPARING, READY, OUT_FOR_DELIVERY, COMPLETED, CANCELLED;

    companion object {
        fun safeValueOf(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    COD("Cash on Delivery"),
    CARD("Card Payment"),
    JAZZCASH("JazzCash"),
    EASYPAISA("Easypaisa"),
    CASH("Cash (POS)"),
    SPLIT("Split Payment");

    companion object {
        fun safeValueOf(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: COD
    }
}

enum class PaymentStatus {
    PENDING, PAID, REFUNDED;

    companion object {
        fun safeValueOf(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class TableStatus {
    AVAILABLE, OCCUPIED, RESERVED;

    companion object {
        fun safeValueOf(raw: String?): TableStatus =
            entries.firstOrNull { it.name == raw } ?: AVAILABLE
    }
}

enum class StaffRole {
    MANAGER, CHEF, CASHIER, WAITER, RIDER;

    companion object {
        fun safeValueOf(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: WAITER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val preferredLanguage: String = "en",
    val darkTheme: Boolean = false,
    val activeWorkspace: String = "CUSTOMER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val street: String = "",
    val city: String = "",
    val notes: String = "",
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Restaurant(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val cuisine: String = "",
    val description: String = "",
    val phone: String = "",
    val address: String = "",
    val openingHours: String = "11:00 AM - 11:30 PM",
    val deliveryFee: Double = 150.0,
    val taxRatePercent: Double = 16.0,
    val serviceChargePercent: Double = 5.0,
    val openNow: Boolean = true,
    val status: String = "ACTIVE",
    val subscriptionPlan: String = "FREE",
    val billingCycle: String = "MONTHLY",
    val rating: Double = 4.8,
    val reviewCount: Long = 0L,
    val coverKey: String = "hero_dining",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val category: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val available: Boolean = true,
    val featured: Boolean = false,
    val imageKey: String = "biryani_royal",
    val sizes: List<String> = emptyList(),
    val toppings: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val restaurantId: String = "",
    val restaurantName: String = "",
    val restaurantOwnerId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val orderType: String = "DELIVERY",
    val tableNumber: String = "",
    val itemsSummary: List<String> = emptyList(),
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val serviceCharge: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val couponCode: String = "",
    val paymentMethod: String = "COD",
    val paymentStatus: String = "PENDING",
    val status: String = "PENDING",
    val deliveryAddress: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiningTable(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val tableNumber: String = "",
    val capacity: Long = 4L,
    val status: String = "AVAILABLE",
    val activeOrderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val unit: String = "kg",
    val quantity: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val supplierName: String = "",
    val costPerUnit: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val role: String = "WAITER",
    val shift: String = "",
    val onDuty: Boolean = true,
    val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReviewRecord(
    @DocumentId val id: String = "",
    val restaurantId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val aiSentimentTag: String = "POSITIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val category: String = "SUPPORT",
    val sentiment: String = "NEUTRAL",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlanDoc(
    @DocumentId val id: String = "",
    val code: String = "FREE",
    val name: String = "",
    val monthlyPricePkr: Long = 0L,
    val annualPricePkr: Long = 0L,
    val maxProducts: Long = 12L,
    val features: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogRecord(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartItem(
    val menuItem: MenuItem,
    val selectedSize: String,
    val selectedToppings: List<String>,
    val quantity: Int
) {
    val unitPrice: Double
        get() {
            val sizePremium = when {
                selectedSize.contains("Large", ignoreCase = true) -> 250.0
                selectedSize.contains("Family", ignoreCase = true) -> 600.0
                else -> 0.0
            }
            val toppingsTotal = selectedToppings.size * 120.0
            return menuItem.price + sizePremium + toppingsTotal
        }

    val lineTotal: Double
        get() = unitPrice * quantity

    fun toSummaryLine(): String {
        val extras = buildList {
            if (selectedSize.isNotBlank()) add(selectedSize)
            if (selectedToppings.isNotEmpty()) add("+${selectedToppings.joinToString(", ")}")
        }.joinToString(" | ")
        return if (extras.isBlank()) {
            "${quantity}x ${menuItem.name}"
        } else {
            "${quantity}x ${menuItem.name} ($extras)"
        }
    }
}

data class FeedbackInsight(
    val sentiment: String,
    val category: String,
    val summary: String,
    val suggestedAction: String
)
