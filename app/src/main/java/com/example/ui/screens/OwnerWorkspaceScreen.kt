package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.RfStrings
import com.example.core.formatPkr
import com.example.core.formatPkrLong
import com.example.data.MenuItem
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.Restaurant
import com.example.data.SubscriptionPlanDoc
import com.example.data.SubscriptionTier
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.RevenueBarChart
import com.example.ui.components.StatusBadge
import com.example.ui.state.AiAssistantViewModel
import com.example.ui.state.MainViewModel

private enum class OwnerTab { DASHBOARD, MENU, ORDERS, OPS }

@Composable
fun OwnerWorkspaceScreen(
    strings: RfStrings,
    mainViewModel: MainViewModel,
    aiViewModel: AiAssistantViewModel,
    modifier: Modifier = Modifier
) {
    val ownedRestaurantsState by mainViewModel.ownedRestaurantsState.collectAsStateWithLifecycle()
    val selectedOwnerRestId by mainViewModel.selectedOwnerRestaurantId.collectAsStateWithLifecycle()
    val ownerMenuState by mainViewModel.ownerMenuState.collectAsStateWithLifecycle()
    val ownerOrdersState by mainViewModel.ownerOrdersState.collectAsStateWithLifecycle()
    val tablesState by mainViewModel.tablesState.collectAsStateWithLifecycle()
    val inventoryState by mainViewModel.inventoryState.collectAsStateWithLifecycle()
    val staffState by mainViewModel.staffState.collectAsStateWithLifecycle()
    val reviewsState by mainViewModel.ownerReviewsState.collectAsStateWithLifecycle()
    val plansState by mainViewModel.subscriptionPlansState.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(OwnerTab.DASHBOARD) }

    when (ownedRestaurantsState) {
        is UiState.Loading -> LoadingStateBox("Loading restaurant workspace...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard((ownedRestaurantsState as UiState.Error).message) }
        is UiState.Success -> {
            val restaurants = (ownedRestaurantsState as UiState.Success<List<Restaurant>>).data
            val restaurant = restaurants.firstOrNull { it.id == selectedOwnerRestId } ?: restaurants.firstOrNull()

            if (restaurant == null) {
                OwnerOnboardingScreen(
                    onLaunchStarter = { mainViewModel.launchStarterRestaurant() },
                    onRegisterCustom = { n, c, d, p, a ->
                        mainViewModel.registerRestaurant(n, c, d, p, a, "11:00 AM - 11:30 PM", 150.0, 16.0, 5.0)
                    }
                )
            } else {
                Column(modifier = modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (activeTab) {
                            OwnerTab.DASHBOARD -> OwnerDashboardTab(
                                restaurant = restaurant,
                                orders = (ownerOrdersState as? UiState.Success)?.data ?: emptyList(),
                                menuItems = (ownerMenuState as? UiState.Success)?.data ?: emptyList(),
                                reviews = (reviewsState as? UiState.Success)?.data ?: emptyList(),
                                plans = (plansState as? UiState.Success)?.data ?: emptyList(),
                                mainViewModel = mainViewModel,
                                aiViewModel = aiViewModel
                            )
                            OwnerTab.MENU -> OwnerMenuTab(
                                restaurant = restaurant,
                                menuState = ownerMenuState,
                                mainViewModel = mainViewModel
                            )
                            OwnerTab.ORDERS -> OwnerOrdersTab(
                                ordersState = ownerOrdersState,
                                mainViewModel = mainViewModel
                            )
                            OwnerTab.OPS -> OwnerOperationsTab(
                                restaurant = restaurant,
                                tablesState = tablesState,
                                inventoryState = inventoryState,
                                staffState = staffState,
                                mainViewModel = mainViewModel
                            )
                        }
                    }

                    NavigationBar {
                        NavigationBarItem(
                            selected = activeTab == OwnerTab.DASHBOARD,
                            onClick = { activeTab = OwnerTab.DASHBOARD },
                            icon = { Icon(Icons.Default.Analytics, contentDescription = strings.navDashboard) },
                            label = { Text(strings.navDashboard) }
                        )
                        NavigationBarItem(
                            selected = activeTab == OwnerTab.MENU,
                            onClick = { activeTab = OwnerTab.MENU },
                            icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = strings.navMenu) },
                            label = { Text(strings.navMenu) }
                        )
                        NavigationBarItem(
                            selected = activeTab == OwnerTab.ORDERS,
                            onClick = { activeTab = OwnerTab.ORDERS },
                            icon = { Icon(Icons.Default.ReceiptLong, contentDescription = strings.navOrders) },
                            label = { Text(strings.navOrders) }
                        )
                        NavigationBarItem(
                            selected = activeTab == OwnerTab.OPS,
                            onClick = { activeTab = OwnerTab.OPS },
                            icon = { Icon(Icons.Default.Settings, contentDescription = strings.navOps) },
                            label = { Text(strings.navOps) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerOnboardingScreen(
    onLaunchStarter: () -> Unit,
    onRegisterCustom: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var cuisine by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+92-300-") }
    var address by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Launch Your Restaurant Tenant", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "Start a 1-tap complete bistro (menu, tables, stock, staff) or register your custom brand below.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = onLaunchStarter,
                        modifier = Modifier.fillMaxWidth().testTag("owner_quick_launch_button")
                    ) {
                        Icon(Icons.Default.Storefront, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Quick-Launch Saffron & Slate Bistro")
                    }
                }
            }
        }

        item {
            Text("Or Register Custom Restaurant", style = MaterialTheme.typography.titleMedium)
        }
        item {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Restaurant Name") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = cuisine, onValueChange = { cuisine = it }, label = { Text("Cuisine Type") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Short Description") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Business Phone") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Business Address") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Button(
                onClick = { onRegisterCustom(name, cuisine, description, phone, address) },
                enabled = name.trim().length >= 2 && cuisine.trim().length >= 2 && address.trim().length >= 3,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Register Restaurant")
            }
        }
    }
}

@Composable
private fun OwnerDashboardTab(
    restaurant: Restaurant,
    orders: List<OrderRecord>,
    menuItems: List<MenuItem>,
    reviews: List<com.example.data.ReviewRecord>,
    plans: List<SubscriptionPlanDoc>,
    mainViewModel: MainViewModel,
    aiViewModel: AiAssistantViewModel
) {
    val aiInsightsState by aiViewModel.ownerInsightsState.collectAsStateWithLifecycle()
    var showSubscriptionDialog by remember { mutableStateOf(false) }

    val activeRevenue = orders.filter { it.status != "CANCELLED" && it.paymentStatus != "REFUNDED" }.sumOf { it.totalAmount }
    val pendingCount = orders.count { it.status in listOf("PENDING", "PREPARING", "READY") }
    val completedCount = orders.count { it.status == "COMPLETED" }
    val avgTicket = if (orders.isNotEmpty()) activeRevenue / orders.size else 0.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(restaurant.name, style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "${restaurant.cuisine} • ${menuItems.size} dishes",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(
                        text = "${restaurant.subscriptionPlan} PLAN",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = "Total Revenue",
                    value = formatPkr(activeRevenue),
                    subtitle = "${orders.size} orders",
                    icon = Icons.Default.AttachMoney,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Active Queue",
                    value = "$pendingCount",
                    subtitle = "$completedCount completed",
                    icon = Icons.Default.PendingActions,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricKpiCard(
                    title = "Avg Order Ticket",
                    value = formatPkr(avgTicket),
                    subtitle = "Tax ${restaurant.taxRatePercent.toInt()}% • Svc ${restaurant.serviceChargePercent.toInt()}%",
                    icon = Icons.Default.ReceiptLong,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Guest Rating",
                    value = "${restaurant.rating} ★",
                    subtitle = "${reviews.size} live reviews",
                    icon = Icons.Default.WorkspacePremium,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Order Channel Revenue", style = MaterialTheme.typography.titleMedium)
                    val deliveryRev = orders.filter { it.orderType == "DELIVERY" && it.status != "CANCELLED" }.sumOf { it.totalAmount }
                    val dineInRev = orders.filter { it.orderType == "DINE_IN" && it.status != "CANCELLED" }.sumOf { it.totalAmount }
                    val takeawayRev = orders.filter { it.orderType == "TAKEAWAY" && it.status != "CANCELLED" }.sumOf { it.totalAmount }
                    RevenueBarChart(
                        labels = listOf("Delivery", "Dine-In", "Takeaway", "Total"),
                        values = listOf(deliveryRev, dineInRev, takeawayRev, activeRevenue)
                    )
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Gemini AI Feedback & Ops Insights", style = MaterialTheme.typography.titleMedium)
                    }
                    when (val state = aiInsightsState) {
                        is UiState.Loading -> LoadingStateBox("Analyzing orders & customer feedback...")
                        is UiState.Error -> ErrorStateCard(state.message)
                        is UiState.Success -> {
                            if (state.data.isNotBlank()) {
                                Text(state.data, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text(
                                    "Generate actionable revenue, kitchen speed, and guest sentiment insights from your live Firestore orders & reviews.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val ordSummary = "Total orders=${orders.size}, Revenue=${formatPkr(activeRevenue)}, Pending=$pendingCount, Completed=$completedCount"
                            val revSummary = if (reviews.isEmpty()) "No guest reviews yet."
                            else reviews.take(5).joinToString("; ") { "${it.rating}★ (${it.aiSentimentTag}): ${it.comment}" }
                            aiViewModel.generateOwnerInsights(restaurant.name, ordSummary, revSummary)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("generate_ai_insights_button")
                    ) {
                        Text("Generate AI Insights")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showSubscriptionDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("manage_subscription_button")
            ) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Manage SaaS Subscription (${restaurant.subscriptionPlan} • ${restaurant.billingCycle})")
            }
        }
    }

    if (showSubscriptionDialog) {
        var billingCycle by remember { mutableStateOf(restaurant.billingCycle) }
        AlertDialog(
            onDismissRequest = { showSubscriptionDialog = false },
            title = { Text("RestaurantFlow SaaS Plans") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = billingCycle == "MONTHLY",
                                onClick = { billingCycle = "MONTHLY" },
                                label = { Text("Monthly") }
                            )
                            FilterChip(
                                selected = billingCycle == "ANNUAL",
                                onClick = { billingCycle = "ANNUAL" },
                                label = { Text("Annual (2 mos free)") }
                            )
                        }
                    }
                    items(SubscriptionTier.entries) { tier ->
                        val doc = plans.firstOrNull { it.code == tier.name }
                        val monthly = doc?.monthlyPricePkr ?: tier.defaultMonthlyPkr
                        val annual = doc?.annualPricePkr ?: tier.defaultAnnualPkr
                        val price = if (billingCycle == "ANNUAL") annual else monthly
                        val isCurrent = restaurant.subscriptionPlan == tier.name
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(tier.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (price == 0L) "Free" else "${formatPkrLong(price)}/${if (billingCycle == "ANNUAL") "yr" else "mo"}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                tier.highlights.forEach { feat ->
                                    Text("• $feat", style = MaterialTheme.typography.bodyMedium)
                                }
                                Button(
                                    onClick = {
                                        mainViewModel.upgradeSubscription(restaurant.id, tier, billingCycle)
                                        showSubscriptionDialog = false
                                    },
                                    enabled = !isCurrent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isCurrent) "Current Plan" else "Select ${tier.displayName}")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubscriptionDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun OwnerMenuTab(
    restaurant: Restaurant,
    menuState: UiState<List<MenuItem>>,
    mainViewModel: MainViewModel
) {
    var showAddDish by remember { mutableStateOf(false) }

    when (menuState) {
        is UiState.Loading -> LoadingStateBox("Loading menu catalog...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(menuState.message) }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { showAddDish = true },
                        modifier = Modifier.fillMaxWidth().testTag("owner_add_dish_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Food Product")
                    }
                }
                if (menuState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.RestaurantMenu,
                            title = "Empty Menu",
                            description = "Add dishes with sizes, toppings, and pricing."
                        )
                    }
                } else {
                    items(menuState.data, key = { it.id }) { item ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${item.category} • ${formatPkr(item.price)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = item.available,
                                        onCheckedChange = {
                                            mainViewModel.toggleMenuAvailability(restaurant.id, item.id, it)
                                        }
                                    )
                                    IconButton(onClick = { mainViewModel.deleteMenuItem(restaurant.id, item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete dish")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDish) {
        var category by remember { mutableStateOf("Signature Mains") }
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("1250") }
        var sizes by remember { mutableStateOf("Regular, Large") }
        var toppings by remember { mutableStateOf("Extra Cheese, Garlic Sauce") }
        var imageKey by remember { mutableStateOf("biryani_royal") }

        AlertDialog(
            onDismissRequest = { showAddDish = false },
            title = { Text("Add Menu Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") })
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Dish Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (PKR)") })
                    OutlinedTextField(value = sizes, onValueChange = { sizes = it }, label = { Text("Sizes (comma-separated)") })
                    OutlinedTextField(value = toppings, onValueChange = { toppings = it }, label = { Text("Toppings (comma-separated)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "biryani_royal" to "Biryani",
                            "burger_deluxe" to "Burger",
                            "pizza_artisan" to "Pizza"
                        ).forEach { (key, label) ->
                            FilterChip(selected = imageKey == key, onClick = { imageKey = key }, label = { Text(label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        mainViewModel.addMenuItem(
                            restaurant.id,
                            category,
                            name,
                            desc,
                            price.toDoubleOrNull() ?: 950.0,
                            imageKey,
                            sizes,
                            toppings,
                            featured = true
                        )
                        showAddDish = false
                    },
                    enabled = name.trim().length >= 2 && category.isNotBlank()
                ) { Text("Create Dish") }
            },
            dismissButton = { TextButton(onClick = { showAddDish = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun OwnerOrdersTab(
    ordersState: UiState<List<OrderRecord>>,
    mainViewModel: MainViewModel
) {
    when (ordersState) {
        is UiState.Loading -> LoadingStateBox("Syncing kitchen orders...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(ordersState.message) }
        is UiState.Success -> {
            if (ordersState.data.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Incoming Orders",
                        description = "Customer and POS orders appear here in real time."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ordersState.data, key = { it.id }) { order ->
                        val status = OrderStatus.safeValueOf(order.status)
                        val payStatus = PaymentStatus.safeValueOf(order.paymentStatus)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${order.orderNumber} • ${order.customerName}", style = MaterialTheme.typography.titleMedium)
                                    StatusBadge(text = status.name)
                                }
                                Text(
                                    "${order.orderType} ${if (order.tableNumber.isNotBlank()) "• Table ${order.tableNumber}" else ""} • ${formatPkr(order.totalAmount)} (${order.paymentMethod}/${payStatus.name})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                order.itemsSummary.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }

                                val nextStep = when (status) {
                                    OrderStatus.PENDING -> OrderStatus.PREPARING to "Accept & Prepare"
                                    OrderStatus.PREPARING -> OrderStatus.READY to "Mark Ready"
                                    OrderStatus.READY -> if (order.orderType == "DELIVERY") OrderStatus.OUT_FOR_DELIVERY to "Dispatch Rider" else OrderStatus.COMPLETED to "Complete Order"
                                    OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.COMPLETED to "Complete Order"
                                    OrderStatus.COMPLETED, OrderStatus.CANCELLED -> null
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    nextStep?.let { (next, label) ->
                                        Button(
                                            onClick = { mainViewModel.advanceOrderStatus(order.id, next) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text(label) }
                                    }
                                    if (status == OrderStatus.PENDING) {
                                        OutlinedButton(
                                            onClick = { mainViewModel.advanceOrderStatus(order.id, OrderStatus.CANCELLED) }
                                        ) { Text("Reject") }
                                    }
                                    if (status == OrderStatus.COMPLETED && payStatus != PaymentStatus.REFUNDED) {
                                        OutlinedButton(
                                            onClick = { mainViewModel.refundOrder(order.id) }
                                        ) { Text("Refund") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
