package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class RestaurantRepository(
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = error.unwrapFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.take(80)?.ifBlank { "RestaurantFlow User" } ?: "RestaurantFlow User"),
                    "email" to (user.email?.take(160) ?: ""),
                    "photoUrl" to (user.photoUrl?.toString()?.take(500) ?: ""),
                    "preferredLanguage" to "en",
                    "darkTheme" to false,
                    "activeWorkspace" to "CUSTOMER",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        preferredLanguage: String? = null,
        darkTheme: Boolean? = null,
        activeWorkspace: WorkspaceMode? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot update another user's profile" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            preferredLanguage?.let { updates["preferredLanguage"] = it }
            darkTheme?.let { updates["darkTheme"] = it }
            activeWorkspace?.let { updates["activeWorkspace"] = it.name }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAddresses(userId: String): Flow<List<DeliveryAddress>> = flow {
        val path = "users/$userId/addresses"
        emitAll(
            db.collection("users").document(userId).collection("addresses")
                .snapshots()
                .map { snap -> snap.toObjects(DeliveryAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun addAddress(
        userId: String,
        label: String,
        street: String,
        city: String,
        notes: String
    ): Result<Unit> {
        val path = "users/$userId/addresses"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(label.trim().length in 1..40) { "Label must be 1-40 characters" }
            require(street.trim().length in 3..200) { "Street must be 3-200 characters" }
            require(city.trim().length in 2..80) { "City must be 2-80 characters" }
            val docId = "addr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mapOf(
                "userId" to uid,
                "label" to label.trim().take(40),
                "street" to street.trim().take(200),
                "city" to city.trim().take(80),
                "notes" to notes.trim().take(200),
                "defaultAddress" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("addresses").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeActiveRestaurants(): Flow<List<Restaurant>> = flow {
        val uid = requireUserId()
        val path = "restaurants"
        emitAll(
            db.collection("restaurants")
                .whereEqualTo("status", "ACTIVE")
                .snapshots()
                .map { snap -> snap.toObjects(Restaurant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeOwnedRestaurants(ownerId: String): Flow<List<Restaurant>> = flow {
        val path = "restaurants"
        emitAll(
            db.collection("restaurants")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap -> snap.toObjects(Restaurant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeAvailableMenuItems(restaurantId: String): Flow<List<MenuItem>> = flow {
        val uid = requireUserId()
        val path = "restaurants/$restaurantId/menuItems"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("menuItems")
                .whereEqualTo("available", true)
                .snapshots()
                .map { snap -> snap.toObjects(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeOwnerMenuItems(restaurantId: String, ownerId: String): Flow<List<MenuItem>> = flow {
        val path = "restaurants/$restaurantId/menuItems"
        emitAll(
            db.collection("restaurants").document(restaurantId).collection("menuItems")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap -> snap.toObjects(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun createRestaurant(
        name: String,
        cuisine: String,
        description: String,
        phone: String,
        address: String,
        openingHours: String,
        deliveryFee: Double,
        taxRatePercent: Double,
        serviceChargePercent: Double,
        coverKey: String = "hero_dining"
    ): Result<String> {
        val path = "restaurants"
        return try {
            val uid = requireUserId()
            require(name.trim().length in 2..100) { "Restaurant name must be 2-100 characters" }
            require(cuisine.trim().length in 2..60) { "Cuisine must be 2-60 characters" }
            require(phone.trim().length in 4..30) { "Phone must be 4-30 characters" }
            require(address.trim().length in 3..200) { "Address must be 3-200 characters" }
            val restId = "rest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mapOf(
                "ownerId" to uid,
                "name" to name.trim().take(100),
                "cuisine" to cuisine.trim().take(60),
                "description" to description.trim().take(400),
                "phone" to phone.trim().take(30),
                "address" to address.trim().take(200),
                "openingHours" to openingHours.trim().take(80).ifBlank { "11:00 AM - 11:30 PM" },
                "deliveryFee" to deliveryFee.coerceIn(0.0, 5000.0),
                "taxRatePercent" to taxRatePercent.coerceIn(0.0, 50.0),
                "serviceChargePercent" to serviceChargePercent.coerceIn(0.0, 50.0),
                "openNow" to true,
                "status" to "ACTIVE",
                "subscriptionPlan" to "FREE",
                "billingCycle" to "MONTHLY",
                "rating" to 4.9,
                "reviewCount" to 0L,
                "coverKey" to coverKey.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("restaurants").document(restId).set(payload).await()
            Result.success(restId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRestaurantSettings(
        restaurantId: String,
        name: String,
        cuisine: String,
        description: String,
        openingHours: String,
        deliveryFee: Double,
        taxRatePercent: Double,
        serviceChargePercent: Double,
        openNow: Boolean
    ): Result<Unit> {
        val path = "restaurants/$restaurantId"
        return try {
            requireUserId()
            require(name.trim().length in 2..100) { "Restaurant name must be 2-100 characters" }
            db.collection("restaurants").document(restaurantId).update(
                mapOf(
                    "name" to name.trim().take(100),
                    "cuisine" to cuisine.trim().take(60),
                    "description" to description.trim().take(400),
                    "openingHours" to openingHours.trim().take(80),
                    "deliveryFee" to deliveryFee.coerceIn(0.0, 5000.0),
                    "taxRatePercent" to taxRatePercent.coerceIn(0.0, 50.0),
                    "serviceChargePercent" to serviceChargePercent.coerceIn(0.0, 50.0),
                    "openNow" to openNow,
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

    suspend fun updateRestaurantSubscription(
        restaurantId: String,
        plan: SubscriptionTier,
        billingCycle: String
    ): Result<Unit> {
        val path = "restaurants/$restaurantId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId).update(
                mapOf(
                    "subscriptionPlan" to plan.name,
                    "billingCycle" to if (billingCycle == "ANNUAL") "ANNUAL" else "MONTHLY",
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

    suspend fun addMenuItem(
        restaurantId: String,
        category: String,
        name: String,
        description: String,
        price: Double,
        imageKey: String,
        sizes: List<String>,
        toppings: List<String>,
        featured: Boolean
    ): Result<Unit> {
        val path = "restaurants/$restaurantId/menuItems"
        return try {
            val uid = requireUserId()
            require(name.trim().length in 2..100) { "Dish name must be 2-100 characters" }
            require(category.trim().length in 1..50) { "Category must be 1-50 characters" }
            require(price >= 0.0) { "Price must be positive" }
            val itemId = "item_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mapOf(
                "restaurantId" to restaurantId,
                "ownerId" to uid,
                "category" to category.trim().take(50),
                "name" to name.trim().take(100),
                "description" to description.trim().take(300),
                "price" to price.coerceIn(0.0, 500000.0),
                "available" to true,
                "featured" to featured,
                "imageKey" to imageKey.take(60),
                "sizes" to sizes.take(8),
                "toppings" to toppings.take(12),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("restaurants").document(restaurantId)
                .collection("menuItems").document(itemId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMenuItemAvailability(
        restaurantId: String,
        itemId: String,
        available: Boolean
    ): Result<Unit> {
        val path = "restaurants/$restaurantId/menuItems/$itemId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId)
                .collection("menuItems").document(itemId)
                .update(
                    mapOf(
                        "available" to available,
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

    suspend fun deleteMenuItem(restaurantId: String, itemId: String): Result<Unit> {
        val path = "restaurants/$restaurantId/menuItems/$itemId"
        return try {
            requireUserId()
            db.collection("restaurants").document(restaurantId)
                .collection("menuItems").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
