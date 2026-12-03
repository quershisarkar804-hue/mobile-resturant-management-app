package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class OperationsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun Throwable.unwrapFirestoreException(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun observeCustomerOrders(customerId: String): Flow<List<OrderRecord>> = flow {
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("customerId", customerId)
                .snapshots()
                .map { snap -> snap.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == customerId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRestaurantOrders(ownerId: String): Flow<List<OrderRecord>> = flow {
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("restaurantOwnerId", ownerId)
                .snapshots()
                .map { snap -> snap.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun placeOrder(
        restaurant: Restaurant,
        customerName: String,
        orderType: OrderType,
        tableNumber: String,
        itemsSummary: List<String>,
        subtotal: Double,
        taxAmount: Double,
        serviceCharge: Double,
        deliveryFee: Double,
        discountAmount: Double,
        totalAmount: Double,
        couponCode: String,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        deliveryAddress: String,
        notes: String
    ): Result<String> {
        val path = "orders"
        return try {
            val uid = requireUserId()
            require(itemsSummary.isNotEmpty()) { "Cart cannot be empty" }
            val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val orderNumber = "RF-${(1000..9999).random()}"
            val payload = mapOf(
                "orderNumber" to orderNumber,
                "restaurantId" to restaurant.id,
                "restaurantName" to restaurant.name.take(100),
                "restaurantOwnerId" to restaurant.ownerId,
                "customerId" to uid,
                "customerName" to customerName.trim().take(80).ifBlank { "Guest Diner" },
                "orderType" to orderType.name,
                "tableNumber" to tableNumber.trim().take(20),
                "itemsSummary" to itemsSummary.take(30),
                "subtotal" to subtotal.coerceAtLeast(0.0),
                "taxAmount" to taxAmount.coerceAtLeast(0.0),
                "serviceCharge" to serviceCharge.coerceAtLeast(0.0),
                "deliveryFee" to deliveryFee.coerceAtLeast(0.0),
                "discountAmount" to discountAmount.coerceAtLeast(0.0),
                "totalAmount" to totalAmount.coerceAtLeast(0.0),
                "couponCode" to couponCode.trim().take(32),
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to paymentStatus.name,
                "status" to OrderStatus.PENDING.name,
                "deliveryAddress" to deliveryAddress.trim().take(240),
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("orders").document(orderId).set(payload).await()
            Result.success(orderNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(
        orderId: String,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus? = null
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            newPaymentStatus?.let { updates["paymentStatus"] = it.name }
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun refundCompletedOrder(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "paymentStatus" to PaymentStatus.REFUNDED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingOrder(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTables(restaurantId: String, ownerId: String): Flow<List<DiningTable>> = flow {
        val path = "restaurants/$restaurantId/tables"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("tables")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { it.toObjects(DiningTable::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTable(restaurantId: String, tableNumber: String, capacity: Long): Result<Unit> {
        val path = "restaurants/$restaurantId/tables"
        return try {
            val uid = requireUserId()
            require(tableNumber.trim().length in 1..20)
            val id = "tbl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("restaurants").document(restaurantId).collection("tables").document(id).set(
                mapOf(
                    "restaurantId" to restaurantId,
                    "ownerId" to uid,
                    "tableNumber" to tableNumber.trim().take(20),
                    "capacity" to capacity.coerceIn(1L, 30L),
                    "status" to TableStatus.AVAILABLE.name,
                    "activeOrderId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTableStatus(restaurantId: String, tableId: String, status: TableStatus): Result<Unit> {
        val path = "restaurants/$restaurantId/tables/$tableId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId).collection("tables").document(tableId).update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeInventory(restaurantId: String, ownerId: String): Flow<List<InventoryItem>> = flow {
        val path = "restaurants/$restaurantId/inventory"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("inventory")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { it.toObjects(InventoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addInventoryItem(
        restaurantId: String,
        name: String,
        unit: String,
        quantity: Double,
        threshold: Double,
        supplier: String,
        costPerUnit: Double
    ): Result<Unit> {
        val path = "restaurants/$restaurantId/inventory"
        return try {
            val uid = requireUserId()
            val id = "inv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("restaurants").document(restaurantId).collection("inventory").document(id).set(
                mapOf(
                    "restaurantId" to restaurantId,
                    "ownerId" to uid,
                    "name" to name.trim().take(80),
                    "unit" to unit.trim().take(24).ifBlank { "kg" },
                    "quantity" to quantity.coerceAtLeast(0.0),
                    "lowStockThreshold" to threshold.coerceAtLeast(0.0),
                    "supplierName" to supplier.trim().take(100),
                    "costPerUnit" to costPerUnit.coerceAtLeast(0.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustInventoryQuantity(restaurantId: String, itemId: String, newQuantity: Double): Result<Unit> {
        val path = "restaurants/$restaurantId/inventory/$itemId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId).collection("inventory").document(itemId).update(
                mapOf(
                    "quantity" to newQuantity.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeStaff(restaurantId: String, ownerId: String): Flow<List<StaffMember>> = flow {
        val path = "restaurants/$restaurantId/staff"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("staff")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { it.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addStaffMember(
        restaurantId: String,
        name: String,
        role: StaffRole,
        shift: String,
        phone: String
    ): Result<Unit> {
        val path = "restaurants/$restaurantId/staff"
        return try {
            val uid = requireUserId()
            val id = "stf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("restaurants").document(restaurantId).collection("staff").document(id).set(
                mapOf(
                    "restaurantId" to restaurantId,
                    "ownerId" to uid,
                    "name" to name.trim().take(80),
                    "role" to role.name,
                    "shift" to shift.trim().take(60).ifBlank { "Morning 10AM - 6PM" },
                    "onDuty" to true,
                    "phone" to phone.trim().take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStaffDuty(restaurantId: String, staffId: String, onDuty: Boolean): Result<Unit> {
        val path = "restaurants/$restaurantId/staff/$staffId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId).collection("staff").document(staffId).update(
                mapOf("onDuty" to onDuty, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeReviews(restaurantId: String): Flow<List<ReviewRecord>> = flow {
        val uid = requireUserId()
        val path = "restaurants/$restaurantId/reviews"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("reviews")
                .whereEqualTo("restaurantId", restaurantId)
                .snapshots()
                .map { it.toObjects(ReviewRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitReview(
        restaurantId: String,
        authorName: String,
        rating: Int,
        comment: String,
        aiSentimentTag: String
    ): Result<Unit> {
        val path = "restaurants/$restaurantId/reviews"
        return try {
            val uid = requireUserId()
            require(comment.trim().length in 2..500) { "Review must be 2-500 characters" }
            val id = "rev_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("restaurants").document(restaurantId).collection("reviews").document(id).set(
                mapOf(
                    "restaurantId" to restaurantId,
                    "userId" to uid,
                    "authorName" to authorName.trim().take(80).ifBlank { "Diner" },
                    "rating" to rating.coerceIn(1, 5).toLong(),
                    "comment" to comment.trim().take(500),
                    "aiSentimentTag" to aiSentimentTag.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllRestaurantsForAdmin(): Flow<List<Restaurant>> = flow {
        val uid = requireUserId()
        val path = "restaurants"
        emitAll(
            db.collection("restaurants")
                .snapshots()
                .map { it.toObjects(Restaurant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(isAdmin: Boolean, userId: String): Flow<List<AuditLogRecord>> = flow {
        val path = "auditLogs"
        val query = if (isAdmin) {
            db.collection("auditLogs")
        } else {
            db.collection("auditLogs").whereEqualTo("actorId", userId)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(AuditLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun adminSetRestaurantStatus(
        restaurantId: String,
        newStatus: RestaurantStatus
    ): Result<Unit> {
        val path = "restaurants/$restaurantId"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email ?: ""
            db.collection("restaurants").document(restaurantId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to email.take(160),
                    "action" to "SET_STATUS_${newStatus.name}",
                    "targetType" to "RESTAURANT",
                    "targetId" to restaurantId,
                    "details" to "Platform Admin updated restaurant status to ${newStatus.name}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSubscriptionPlans(): Flow<List<SubscriptionPlanDoc>> = flow {
        val uid = requireUserId()
        val path = "subscriptionPlans"
        emitAll(
            db.collection("subscriptionPlans")
                .whereIn("code", listOf("FREE", "STARTER", "PROFESSIONAL", "ENTERPRISE"))
                .snapshots()
                .map { it.toObjects(SubscriptionPlanDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun adminUpsertSubscriptionPlan(
        tier: SubscriptionTier,
        monthlyPricePkr: Long,
        annualPricePkr: Long,
        maxProducts: Long
    ): Result<Unit> {
        val path = "subscriptionPlans/${tier.name}"
        return try {
            requireUserId()
            db.collection("subscriptionPlans").document(tier.name).set(
                mapOf(
                    "code" to tier.name,
                    "name" to tier.displayName,
                    "monthlyPricePkr" to monthlyPricePkr.coerceAtLeast(0L),
                    "annualPricePkr" to annualPricePkr.coerceAtLeast(0L),
                    "maxProducts" to maxProducts.coerceIn(1L, 10000L),
                    "features" to tier.highlights,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun launchStarterRestaurant(
        restaurantRepository: RestaurantRepository
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val restResult = restaurantRepository.createRestaurant(
                name = "Saffron & Slate Bistro",
                cuisine = "Pakistani & Wood-Fired Grill",
                description = "Signature saffron biryani, double wagyu smash burgers, and wood-fired burrata pizza.",
                phone = "+92-300-5550192",
                address = "MM Alam Road, Gulberg III, Lahore",
                openingHours = "11:00 AM - 11:45 PM",
                deliveryFee = 150.0,
                taxRatePercent = 16.0,
                serviceChargePercent = 5.0,
                coverKey = "hero_dining"
            )
            val restId = restResult.getOrThrow()
            restaurantRepository.addMenuItem(
                restaurantId = restId,
                category = "Signature Mains",
                name = "Royal Saffron Biryani",
                description = "Slow-steamed aged basmati with saffron-marinated chicken in copper handi.",
                price = 1450.0,
                imageKey = "biryani_royal",
                sizes = listOf("Regular", "Large", "Family Handi"),
                toppings = listOf("Mint Raita", "Smoked Seekh", "Extra Saffron"),
                featured = true
            ).getOrThrow()
            restaurantRepository.addMenuItem(
                restaurantId = restId,
                category = "Artisan Burgers",
                name = "Double Wagyu Smash",
                description = "Two seared wagyu patties, aged cheddar, caramelized onions on toasted brioche.",
                price = 1650.0,
                imageKey = "burger_deluxe",
                sizes = listOf("Single", "Large Double"),
                toppings = listOf("Truffle Mayo", "Beef Bacon", "Jalapenos"),
                featured = true
            ).getOrThrow()
            restaurantRepository.addMenuItem(
                restaurantId = restId,
                category = "Wood-Fired Pizza",
                name = "Burrata Margherita",
                description = "72-hour sourdough crust, San Marzano tomatoes, fresh basil & creamy burrata.",
                price = 2150.0,
                imageKey = "pizza_artisan",
                sizes = listOf("10-inch", "Large 14-inch"),
                toppings = listOf("Hot Honey", "Chili Oil", "Extra Burrata"),
                featured = true
            ).getOrThrow()
            addTable(restId, "T-01", 2L).getOrThrow()
            addTable(restId, "T-02", 4L).getOrThrow()
            addTable(restId, "T-03", 6L).getOrThrow()
            addInventoryItem(restId, "Aged Basmati Rice", "kg", 28.0, 10.0, "Punjab Grains", 390.0).getOrThrow()
            addInventoryItem(restId, "Wagyu Chuck Beef", "kg", 4.5, 8.0, "Prime Cuts", 3200.0).getOrThrow()
            addInventoryItem(restId, "Fresh Burrata Cheese", "pcs", 16.0, 6.0, "Artisan Dairy", 480.0).getOrThrow()
            addStaffMember(restId, "Chef Bilal", StaffRole.CHEF, "Evening 4PM - 12AM", "+92-301-1234567").getOrThrow()
            addStaffMember(restId, "Ayesha Khan", StaffRole.MANAGER, "Full Day 11AM - 9PM", "+92-321-7654321").getOrThrow()
            addStaffMember(restId, "Usman Ali", StaffRole.CASHIER, "Evening 4PM - 12AM", "+92-333-9876543").getOrThrow()
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to (auth.currentUser?.email ?: "").take(160),
                    "action" to "LAUNCH_STARTER_RESTAURANT",
                    "targetType" to "RESTAURANT",
                    "targetId" to restId,
                    "details" to "Initialized Saffron & Slate Bistro with starter menu, tables, inventory, and staff",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(restId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
