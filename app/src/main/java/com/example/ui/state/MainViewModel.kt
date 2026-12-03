package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuditLogRecord
import com.example.data.CartItem
import com.example.data.DeliveryAddress
import com.example.data.DiningTable
import com.example.data.InventoryItem
import com.example.data.MenuItem
import com.example.data.OperationsRepository
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.OrderType
import com.example.data.PLATFORM_ADMIN_EMAIL
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Restaurant
import com.example.data.RestaurantRepository
import com.example.data.RestaurantStatus
import com.example.data.ReviewRecord
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.SubscriptionPlanDoc
import com.example.data.SubscriptionTier
import com.example.data.TableStatus
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WorkspaceMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val restaurantRepo: RestaurantRepository,
    private val opsRepo: OperationsRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    val isPlatformAdmin: Boolean =
        currentUserEmail.equals(PLATFORM_ADMIN_EMAIL, ignoreCase = true)

    private val _selectedCustomerRestaurantId = MutableStateFlow<String?>(null)
    val selectedCustomerRestaurantId: StateFlow<String?> = _selectedCustomerRestaurantId.asStateFlow()

    private val _selectedOwnerRestaurantId = MutableStateFlow<String?>(null)
    val selectedOwnerRestaurantId: StateFlow<String?> = _selectedOwnerRestaurantId.asStateFlow()

    private val _customerCart = MutableStateFlow<List<CartItem>>(emptyList())
    val customerCart: StateFlow<List<CartItem>> = _customerCart.asStateFlow()

    private val _couponCode = MutableStateFlow("")
    val couponCode: StateFlow<String> = _couponCode.asStateFlow()

    private val _posCart = MutableStateFlow<List<CartItem>>(emptyList())
    val posCart: StateFlow<List<CartItem>> = _posCart.asStateFlow()

    private val _posDiscountPercent = MutableStateFlow(0.0)
    val posDiscountPercent: StateFlow<Double> = _posDiscountPercent.asStateFlow()

    private val _favoriteRestaurantIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteRestaurantIds: StateFlow<Set<String>> = _favoriteRestaurantIds.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                restaurantRepo.ensureUserProfile(user)
            }
        }
    }

    private fun <T> Flow<T>.asUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(tag, "Stream error", root)
                emit(UiState.Error(root.message ?: "Failed to sync data"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        restaurantRepo.observeUserProfile(currentUserId).asUiState("ProfileVM")

    val addressesState: StateFlow<UiState<List<DeliveryAddress>>> =
        restaurantRepo.observeAddresses(currentUserId).asUiState("AddressVM")

    val activeRestaurantsState: StateFlow<UiState<List<Restaurant>>> =
        restaurantRepo.observeActiveRestaurants()
            .map { list ->
                if (_selectedCustomerRestaurantId.value == null && list.isNotEmpty()) {
                    _selectedCustomerRestaurantId.value = list.first().id
                }
                list
            }
            .asUiState("ActiveRestVM")

    val ownedRestaurantsState: StateFlow<UiState<List<Restaurant>>> =
        restaurantRepo.observeOwnedRestaurants(currentUserId)
            .map { list ->
                if (_selectedOwnerRestaurantId.value == null && list.isNotEmpty()) {
                    _selectedOwnerRestaurantId.value = list.first().id
                }
                list
            }
            .asUiState("OwnedRestVM")

    val customerMenuState: StateFlow<UiState<List<MenuItem>>> =
        _selectedCustomerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else restaurantRepo.observeAvailableMenuItems(restId)
            }
            .asUiState("CustomerMenuVM")

    val customerReviewsState: StateFlow<UiState<List<ReviewRecord>>> =
        _selectedCustomerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else opsRepo.observeReviews(restId)
            }
            .asUiState("CustomerReviewsVM")

    val ownerMenuState: StateFlow<UiState<List<MenuItem>>> =
        _selectedOwnerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else restaurantRepo.observeOwnerMenuItems(restId, currentUserId)
            }
            .asUiState("OwnerMenuVM")

    val tablesState: StateFlow<UiState<List<DiningTable>>> =
        _selectedOwnerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else opsRepo.observeTables(restId, currentUserId)
            }
            .asUiState("TablesVM")

    val inventoryState: StateFlow<UiState<List<InventoryItem>>> =
        _selectedOwnerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else opsRepo.observeInventory(restId, currentUserId)
            }
            .asUiState("InventoryVM")

    val staffState: StateFlow<UiState<List<StaffMember>>> =
        _selectedOwnerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else opsRepo.observeStaff(restId, currentUserId)
            }
            .asUiState("StaffVM")

    val ownerReviewsState: StateFlow<UiState<List<ReviewRecord>>> =
        _selectedOwnerRestaurantId
            .flatMapLatest { restId ->
                if (restId.isNullOrBlank()) flowOf(emptyList())
                else opsRepo.observeReviews(restId)
            }
            .asUiState("OwnerReviewsVM")

    val customerOrdersState: StateFlow<UiState<List<OrderRecord>>> =
        opsRepo.observeCustomerOrders(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }
            .asUiState("CustomerOrdersVM")

    val ownerOrdersState: StateFlow<UiState<List<OrderRecord>>> =
        opsRepo.observeRestaurantOrders(currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }
            .asUiState("OwnerOrdersVM")

    val subscriptionPlansState: StateFlow<UiState<List<SubscriptionPlanDoc>>> =
        opsRepo.observeSubscriptionPlans().asUiState("PlansVM")

    val auditLogsState: StateFlow<UiState<List<AuditLogRecord>>> =
        opsRepo.observeAuditLogs(isPlatformAdmin, currentUserId)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }
            .asUiState("AuditVM")

    val adminRestaurantsState: StateFlow<UiState<List<Restaurant>>> =
        if (isPlatformAdmin) {
            opsRepo.observeAllRestaurantsForAdmin().asUiState("AdminRestVM")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun selectCustomerRestaurant(restaurantId: String) {
        if (_selectedCustomerRestaurantId.value != restaurantId) {
            _selectedCustomerRestaurantId.value = restaurantId
            _customerCart.value = emptyList()
        }
    }

    fun selectOwnerRestaurant(restaurantId: String) {
        _selectedOwnerRestaurantId.value = restaurantId
        _posCart.value = emptyList()
    }

    fun toggleFavoriteRestaurant(restaurantId: String) {
        val current = _favoriteRestaurantIds.value.toMutableSet()
        if (!current.add(restaurantId)) current.remove(restaurantId)
        _favoriteRestaurantIds.value = current
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            restaurantRepo.updateUserPreferences(currentUserId, preferredLanguage = lang)
        }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch {
            restaurantRepo.updateUserPreferences(currentUserId, darkTheme = dark)
        }
    }

    fun setWorkspace(mode: WorkspaceMode) {
        viewModelScope.launch {
            restaurantRepo.updateUserPreferences(currentUserId, activeWorkspace = mode)
        }
    }

    fun addAddress(label: String, street: String, city: String, notes: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = restaurantRepo.addAddress(currentUserId, label, street, city, notes)
            _isBusy.value = false
            _bannerMessage.value = res.fold(
                onSuccess = { "Delivery address saved" },
                onFailure = { it.localizedMessage ?: "Failed to save address" }
            )
        }
    }

    fun addToCustomerCart(item: MenuItem, size: String, toppings: List<String>) {
        val list = _customerCart.value.toMutableList()
        val existingIdx = list.indexOfFirst {
            it.menuItem.id == item.id && it.selectedSize == size && it.selectedToppings == toppings
        }
        if (existingIdx >= 0) {
            val cur = list[existingIdx]
            list[existingIdx] = cur.copy(quantity = cur.quantity + 1)
        } else {
            list.add(CartItem(item, size, toppings, 1))
        }
        _customerCart.value = list
        _bannerMessage.value = "Added ${item.name} to cart"
    }

    fun updateCustomerCartQuantity(index: Int, delta: Int) {
        val list = _customerCart.value.toMutableList()
        if (index !in list.indices) return
        val newQty = list[index].quantity + delta
        if (newQty <= 0) list.removeAt(index) else list[index] = list[index].copy(quantity = newQty)
        _customerCart.value = list
    }

    fun applyCoupon(code: String) {
        val normalized = code.trim().uppercase()
        _couponCode.value = normalized
        _bannerMessage.value = when (normalized) {
            "FLOW10" -> "Coupon FLOW10 applied (10% off subtotal)"
            "WELCOME200" -> "Coupon WELCOME200 applied (Rs. 200 off)"
            "" -> "Coupon cleared"
            else -> "Unknown coupon. Try FLOW10 or WELCOME200"
        }
    }

    fun placeCustomerOrder(
        restaurant: Restaurant,
        orderType: OrderType,
        paymentMethod: PaymentMethod,
        deliveryAddress: String,
        notes: String,
        onPlaced: (String) -> Unit
    ) {
        val items = _customerCart.value
        if (items.isEmpty()) {
            _bannerMessage.value = "Your cart is empty"
            return
        }
        val subtotal = items.sumOf { it.lineTotal }
        val discount = when (_couponCode.value) {
            "FLOW10" -> subtotal * 0.10
            "WELCOME200" -> minOf(200.0, subtotal)
            else -> 0.0
        }
        val taxable = (subtotal - discount).coerceAtLeast(0.0)
        val taxAmount = taxable * (restaurant.taxRatePercent / 100.0)
        val serviceCharge = taxable * (restaurant.serviceChargePercent / 100.0)
        val deliveryFee = if (orderType == OrderType.DELIVERY) restaurant.deliveryFee else 0.0
        val total = taxable + taxAmount + serviceCharge + deliveryFee

        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.placeOrder(
                restaurant = restaurant,
                customerName = currentUserName,
                orderType = orderType,
                tableNumber = "",
                itemsSummary = items.map { it.toSummaryLine() },
                subtotal = subtotal,
                taxAmount = taxAmount,
                serviceCharge = serviceCharge,
                deliveryFee = deliveryFee,
                discountAmount = discount,
                totalAmount = total,
                couponCode = _couponCode.value,
                paymentMethod = paymentMethod,
                paymentStatus = if (paymentMethod == PaymentMethod.COD) PaymentStatus.PENDING else PaymentStatus.PAID,
                deliveryAddress = deliveryAddress,
                notes = notes
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { orderNum ->
                    _customerCart.value = emptyList()
                    _couponCode.value = ""
                    _bannerMessage.value = "Order $orderNum placed!"
                    onPlaced(orderNum)
                },
                onFailure = {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to place order"
                }
            )
        }
    }

    fun cancelCustomerOrder(orderId: String) {
        viewModelScope.launch {
            val res = opsRepo.cancelPendingOrder(orderId)
            _bannerMessage.value = res.fold(
                onSuccess = { "Order cancelled" },
                onFailure = { it.localizedMessage ?: "Could not cancel order" }
            )
        }
    }

    // --- POS Cart & Billing ---
    fun addToPosCart(item: MenuItem, size: String, toppings: List<String>) {
        val list = _posCart.value.toMutableList()
        val idx = list.indexOfFirst {
            it.menuItem.id == item.id && it.selectedSize == size && it.selectedToppings == toppings
        }
        if (idx >= 0) {
            list[idx] = list[idx].copy(quantity = list[idx].quantity + 1)
        } else {
            list.add(CartItem(item, size, toppings, 1))
        }
        _posCart.value = list
    }

    fun updatePosCartQuantity(index: Int, delta: Int) {
        val list = _posCart.value.toMutableList()
        if (index !in list.indices) return
        val next = list[index].quantity + delta
        if (next <= 0) list.removeAt(index) else list[index] = list[index].copy(quantity = next)
        _posCart.value = list
    }

    fun setPosDiscountPercent(percent: Double) {
        _posDiscountPercent.value = percent.coerceIn(0.0, 50.0)
    }

    fun submitPosOrder(
        restaurant: Restaurant,
        orderType: OrderType,
        tableNumber: String,
        paymentMethod: PaymentMethod,
        customerLabel: String,
        onInvoiceReady: (String) -> Unit
    ) {
        val items = _posCart.value
        if (items.isEmpty()) {
            _bannerMessage.value = "Add items to POS bill first"
            return
        }
        val subtotal = items.sumOf { it.lineTotal }
        val discount = subtotal * (_posDiscountPercent.value / 100.0)
        val taxable = (subtotal - discount).coerceAtLeast(0.0)
        val tax = taxable * (restaurant.taxRatePercent / 100.0)
        val service = if (orderType == OrderType.DINE_IN) taxable * (restaurant.serviceChargePercent / 100.0) else 0.0
        val delivery = if (orderType == OrderType.DELIVERY) restaurant.deliveryFee else 0.0
        val total = taxable + tax + service + delivery

        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.placeOrder(
                restaurant = restaurant,
                customerName = customerLabel.ifBlank { "Walk-in Guest" },
                orderType = orderType,
                tableNumber = tableNumber,
                itemsSummary = items.map { it.toSummaryLine() },
                subtotal = subtotal,
                taxAmount = tax,
                serviceCharge = service,
                deliveryFee = delivery,
                discountAmount = discount,
                totalAmount = total,
                couponCode = if (_posDiscountPercent.value > 0) "POS-${_posDiscountPercent.value.toInt()}%" else "",
                paymentMethod = paymentMethod,
                paymentStatus = PaymentStatus.PAID,
                deliveryAddress = if (orderType == OrderType.DINE_IN) "Table $tableNumber" else "Counter Pickup",
                notes = "Created via RestaurantFlow POS"
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { orderNum ->
                    _posCart.value = emptyList()
                    _posDiscountPercent.value = 0.0
                    _bannerMessage.value = "POS Invoice $orderNum created"
                    onInvoiceReady(orderNum)
                },
                onFailure = {
                    _bannerMessage.value = it.localizedMessage ?: "POS order creation failed"
                }
            )
        }
    }

    // --- Owner Operations ---
    fun launchStarterRestaurant() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = opsRepo.launchStarterRestaurant(restaurantRepo)
            _isBusy.value = false
            res.fold(
                onSuccess = { id ->
                    _selectedOwnerRestaurantId.value = id
                    _selectedCustomerRestaurantId.value = id
                    _bannerMessage.value = "Saffron & Slate Bistro launched in Firestore!"
                },
                onFailure = {
                    _bannerMessage.value = it.localizedMessage ?: "Failed to launch starter restaurant"
                }
            )
        }
    }

    fun registerRestaurant(
        name: String,
        cuisine: String,
        description: String,
        phone: String,
        address: String,
        openingHours: String,
        deliveryFee: Double,
        taxRate: Double,
        serviceCharge: Double
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = restaurantRepo.createRestaurant(
                name, cuisine, description, phone, address, openingHours, deliveryFee, taxRate, serviceCharge
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { id ->
                    _selectedOwnerRestaurantId.value = id
                    _bannerMessage.value = "Restaurant registered!"
                },
                onFailure = {
                    _bannerMessage.value = it.localizedMessage ?: "Registration failed"
                }
            )
        }
    }

    fun updateRestaurantSettings(
        restaurantId: String,
        name: String,
        cuisine: String,
        description: String,
        openingHours: String,
        deliveryFee: Double,
        taxRate: Double,
        serviceCharge: Double,
        openNow: Boolean
    ) {
        viewModelScope.launch {
            val res = restaurantRepo.updateRestaurantSettings(
                restaurantId, name, cuisine, description, openingHours, deliveryFee, taxRate, serviceCharge, openNow
            )
            _bannerMessage.value = res.fold(
                onSuccess = { "Restaurant settings updated" },
                onFailure = { it.localizedMessage ?: "Update failed" }
            )
        }
    }

    fun upgradeSubscription(restaurantId: String, tier: SubscriptionTier, billingCycle: String) {
        viewModelScope.launch {
            val res = restaurantRepo.updateRestaurantSubscription(restaurantId, tier, billingCycle)
            _bannerMessage.value = res.fold(
                onSuccess = { "Switched plan to ${tier.displayName} ($billingCycle)" },
                onFailure = { it.localizedMessage ?: "Subscription update failed" }
            )
        }
    }

    fun addMenuItem(
        restaurantId: String,
        category: String,
        name: String,
        description: String,
        price: Double,
        imageKey: String,
        sizesCsv: String,
        toppingsCsv: String,
        featured: Boolean
    ) {
        val sizes = sizesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        val toppings = toppingsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            val res = restaurantRepo.addMenuItem(
                restaurantId, category, name, description, price, imageKey, sizes, toppings, featured
            )
            _bannerMessage.value = res.fold(
                onSuccess = { "Added $name to menu" },
                onFailure = { it.localizedMessage ?: "Failed to add dish" }
            )
        }
    }

    fun toggleMenuAvailability(restaurantId: String, itemId: String, available: Boolean) {
        viewModelScope.launch {
            restaurantRepo.toggleMenuItemAvailability(restaurantId, itemId, available)
        }
    }

    fun deleteMenuItem(restaurantId: String, itemId: String) {
        viewModelScope.launch {
            restaurantRepo.deleteMenuItem(restaurantId, itemId)
        }
    }

    fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus) {
        viewModelScope.launch {
            val paymentStatus = if (nextStatus == OrderStatus.COMPLETED) PaymentStatus.PAID else null
            val res = opsRepo.updateOrderStatus(orderId, nextStatus, paymentStatus)
            _bannerMessage.value = res.fold(
                onSuccess = { "Order marked ${nextStatus.name}" },
                onFailure = { it.localizedMessage ?: "Failed to update order" }
            )
        }
    }

    fun refundOrder(orderId: String) {
        viewModelScope.launch {
            val res = opsRepo.refundCompletedOrder(orderId)
            _bannerMessage.value = res.fold(
                onSuccess = { "Order marked REFUNDED" },
                onFailure = { it.localizedMessage ?: "Refund failed" }
            )
        }
    }

    fun addTable(restaurantId: String, tableNumber: String, capacity: Long) {
        viewModelScope.launch {
            opsRepo.addTable(restaurantId, tableNumber, capacity)
        }
    }

    fun cycleTableStatus(restaurantId: String, table: DiningTable) {
        val next = when (TableStatus.safeValueOf(table.status)) {
            TableStatus.AVAILABLE -> TableStatus.OCCUPIED
            TableStatus.OCCUPIED -> TableStatus.RESERVED
            TableStatus.RESERVED -> TableStatus.AVAILABLE
        }
        viewModelScope.launch {
            opsRepo.updateTableStatus(restaurantId, table.id, next)
        }
    }

    fun addInventoryItem(
        restaurantId: String,
        name: String,
        unit: String,
        quantity: Double,
        threshold: Double,
        supplier: String,
        costPerUnit: Double
    ) {
        viewModelScope.launch {
            opsRepo.addInventoryItem(restaurantId, name, unit, quantity, threshold, supplier, costPerUnit)
        }
    }

    fun adjustInventory(restaurantId: String, itemId: String, newQty: Double) {
        viewModelScope.launch {
            opsRepo.adjustInventoryQuantity(restaurantId, itemId, newQty)
        }
    }

    fun addStaff(restaurantId: String, name: String, role: StaffRole, shift: String, phone: String) {
        viewModelScope.launch {
            opsRepo.addStaffMember(restaurantId, name, role, shift, phone)
        }
    }

    fun toggleStaffDuty(restaurantId: String, staffId: String, onDuty: Boolean) {
        viewModelScope.launch {
            opsRepo.toggleStaffDuty(restaurantId, staffId, onDuty)
        }
    }

    // --- Super Admin Operations ---
    fun adminSetRestaurantStatus(restaurantId: String, status: RestaurantStatus) {
        viewModelScope.launch {
            val res = opsRepo.adminSetRestaurantStatus(restaurantId, status)
            _bannerMessage.value = res.fold(
                onSuccess = { "Restaurant status updated to ${status.name}" },
                onFailure = { it.localizedMessage ?: "Admin action failed" }
            )
        }
    }

    fun adminSaveSubscriptionPlan(
        tier: SubscriptionTier,
        monthlyPkr: Long,
        annualPkr: Long,
        maxProducts: Long
    ) {
        viewModelScope.launch {
            val res = opsRepo.adminUpsertSubscriptionPlan(tier, monthlyPkr, annualPkr, maxProducts)
            _bannerMessage.value = res.fold(
                onSuccess = { "Updated ${tier.displayName} pricing" },
                onFailure = { it.localizedMessage ?: "Plan update failed" }
            )
        }
    }
}
