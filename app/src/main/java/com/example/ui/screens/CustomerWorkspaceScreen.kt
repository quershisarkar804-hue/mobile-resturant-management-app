package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.RfStrings
import com.example.core.formatPkr
import com.example.core.signOutUser
import com.example.data.DeliveryAddress
import com.example.data.MenuItem
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.Restaurant
import com.example.data.ReviewRecord
import com.example.data.UiState
import com.example.data.WorkspaceMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.components.drawableForKey
import com.example.ui.state.AiAssistantViewModel
import com.example.ui.state.MainViewModel
import com.example.ui.theme.JetBrainsMonoFamily

private enum class CustomerTab { EXPLORE, ORDERS, AI_HELP, PROFILE }

@Composable
fun CustomerWorkspaceScreen(
    strings: RfStrings,
    mainViewModel: MainViewModel,
    aiViewModel: AiAssistantViewModel,
    darkTheme: Boolean,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(CustomerTab.EXPLORE) }
    val restaurantsState by mainViewModel.activeRestaurantsState.collectAsStateWithLifecycle()
    val selectedRestId by mainViewModel.selectedCustomerRestaurantId.collectAsStateWithLifecycle()
    val menuState by mainViewModel.customerMenuState.collectAsStateWithLifecycle()
    val reviewsState by mainViewModel.customerReviewsState.collectAsStateWithLifecycle()
    val ordersState by mainViewModel.customerOrdersState.collectAsStateWithLifecycle()
    val addressesState by mainViewModel.addressesState.collectAsStateWithLifecycle()
    val cart by mainViewModel.customerCart.collectAsStateWithLifecycle()
    val couponCode by mainViewModel.couponCode.collectAsStateWithLifecycle()
    val favorites by mainViewModel.favoriteRestaurantIds.collectAsStateWithLifecycle()

    var showCartDialog by remember { mutableStateOf(false) }
    var customizingDish by remember { mutableStateOf<MenuItem?>(null) }
    var showReviewDialog by remember { mutableStateOf(false) }

    val restaurants = (restaurantsState as? UiState.Success)?.data ?: emptyList()
    val activeRestaurant = restaurants.firstOrNull { it.id == selectedRestId } ?: restaurants.firstOrNull()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                CustomerTab.EXPLORE -> ExploreContent(
                    strings = strings,
                    restaurantsState = restaurantsState,
                    activeRestaurant = activeRestaurant,
                    menuState = menuState,
                    reviewsState = reviewsState,
                    favorites = favorites,
                    cartCount = cart.sumOf { it.quantity },
                    cartTotal = cart.sumOf { it.lineTotal },
                    onSelectRestaurant = { mainViewModel.selectCustomerRestaurant(it) },
                    onToggleFavorite = { mainViewModel.toggleFavoriteRestaurant(it) },
                    onCustomizeDish = { customizingDish = it },
                    onOpenCart = { showCartDialog = true },
                    onOpenReview = { showReviewDialog = true },
                    onLaunchStarter = { mainViewModel.launchStarterRestaurant() },
                    onSwitchToOwner = { mainViewModel.setWorkspace(WorkspaceMode.OWNER) }
                )
                CustomerTab.ORDERS -> CustomerOrdersContent(
                    ordersState = ordersState,
                    onCancelOrder = { mainViewModel.cancelCustomerOrder(it) }
                )
                CustomerTab.AI_HELP -> AiSupportScreen(
                    strings = strings,
                    aiViewModel = aiViewModel,
                    activeRestaurants = restaurants,
                    recentOrders = orders
                )
                CustomerTab.PROFILE -> CustomerProfileContent(
                    strings = strings,
                    userName = mainViewModel.currentUserName,
                    userEmail = mainViewModel.currentUserEmail,
                    addressesState = addressesState,
                    darkTheme = darkTheme,
                    onAddAddress = { l, s, c, n -> mainViewModel.addAddress(l, s, c, n) },
                    onToggleLanguage = {
                        mainViewModel.setLanguage(if (strings.languageCode == "en") "ur" else "en")
                    },
                    onToggleDark = { mainViewModel.setDarkTheme(!darkTheme) },
                    onSignedOut = onSignedOut
                )
            }
        }

        NavigationBar {
            NavigationBarItem(
                selected = activeTab == CustomerTab.EXPLORE,
                onClick = { activeTab = CustomerTab.EXPLORE },
                icon = { Icon(Icons.Default.Home, contentDescription = strings.navExplore) },
                label = { Text(strings.navExplore) },
                modifier = Modifier.testTag("customer_nav_explore")
            )
            NavigationBarItem(
                selected = activeTab == CustomerTab.ORDERS,
                onClick = { activeTab = CustomerTab.ORDERS },
                icon = { Icon(Icons.Default.ReceiptLong, contentDescription = strings.navOrders) },
                label = { Text(strings.navOrders) },
                modifier = Modifier.testTag("customer_nav_orders")
            )
            NavigationBarItem(
                selected = activeTab == CustomerTab.AI_HELP,
                onClick = { activeTab = CustomerTab.AI_HELP },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = strings.navAiHelp) },
                label = { Text(strings.navAiHelp) },
                modifier = Modifier.testTag("customer_nav_ai")
            )
            NavigationBarItem(
                selected = activeTab == CustomerTab.PROFILE,
                onClick = { activeTab = CustomerTab.PROFILE },
                icon = { Icon(Icons.Default.Person, contentDescription = strings.navProfile) },
                label = { Text(strings.navProfile) },
                modifier = Modifier.testTag("customer_nav_profile")
            )
        }
    }

    customizingDish?.let { dish ->
        DishCustomizationDialog(
            dish = dish,
            onDismiss = { customizingDish = null },
            onConfirm = { size, toppings ->
                mainViewModel.addToCustomerCart(dish, size, toppings)
                customizingDish = null
            }
        )
    }

    if (showCartDialog && activeRestaurant != null) {
        CheckoutDialog(
            strings = strings,
            restaurant = activeRestaurant,
            cart = cart,
            couponCode = couponCode,
            addresses = (addressesState as? UiState.Success)?.data ?: emptyList(),
            onDismiss = { showCartDialog = false },
            onUpdateQty = { idx, delta -> mainViewModel.updateCustomerCartQuantity(idx, delta) },
            onApplyCoupon = { mainViewModel.applyCoupon(it) },
            onPlaceOrder = { orderType, method, address, notes ->
                mainViewModel.placeCustomerOrder(
                    restaurant = activeRestaurant,
                    orderType = orderType,
                    paymentMethod = method,
                    deliveryAddress = address,
                    notes = notes,
                    onPlaced = {
                        showCartDialog = false
                        activeTab = CustomerTab.ORDERS
                    }
                )
            }
        )
    }

    if (showReviewDialog && activeRestaurant != null) {
        ReviewWithAiDialog(
            restaurant = activeRestaurant,
            aiViewModel = aiViewModel,
            onDismiss = { showReviewDialog = false }
        )
    }
}

@Composable
private fun ExploreContent(
    strings: RfStrings,
    restaurantsState: UiState<List<Restaurant>>,
    activeRestaurant: Restaurant?,
    menuState: UiState<List<MenuItem>>,
    reviewsState: UiState<List<ReviewRecord>>,
    favorites: Set<String>,
    cartCount: Int,
    cartTotal: Double,
    onSelectRestaurant: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCustomizeDish: (MenuItem) -> Unit,
    onOpenCart: () -> Unit,
    onOpenReview: () -> Unit,
    onLaunchStarter: () -> Unit,
    onSwitchToOwner: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    Box(modifier = Modifier.fillMaxSize()) {
        when (restaurantsState) {
            is UiState.Loading -> LoadingStateBox("Loading live restaurants...")
            is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(restaurantsState.message) }
            is UiState.Success -> {
                val restaurants = restaurantsState.data
                if (restaurants.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.Storefront,
                            title = "No Restaurants Active Yet",
                            description = "Launch the Saffron & Slate Bistro in Firestore or register your own restaurant in Owner mode to start ordering."
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onLaunchStarter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_launch_bistro_button")
                        ) {
                            Text("Launch Starter Restaurant (Firestore)")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSwitchToOwner,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Owner Setup")
                        }
                    }
                } else {
                    val menuItems = (menuState as? UiState.Success)?.data ?: emptyList()
                    val categories = remember(menuItems) {
                        listOf("All") + menuItems.map { it.category }.distinct()
                    }
                    val filteredDishes = remember(menuItems, searchQuery, selectedCategory) {
                        menuItems.filter { item ->
                            val matchesCat = selectedCategory == "All" || item.category == selectedCategory
                            val matchesQuery = searchQuery.isBlank() ||
                                item.name.contains(searchQuery, ignoreCase = true) ||
                                item.description.contains(searchQuery, ignoreCase = true) ||
                                item.category.contains(searchQuery, ignoreCase = true)
                            matchesCat && matchesQuery
                        }
                    }
                    val reviews = (reviewsState as? UiState.Success)?.data ?: emptyList()

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (cartCount > 0) 92.dp else 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(strings.searchDishesHint) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_search_input")
                            )
                        }

                        if (restaurants.size > 1) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    restaurants.filter {
                                        searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true)
                                    }.forEach { rest ->
                                        FilterChip(
                                            selected = rest.id == activeRestaurant?.id,
                                            onClick = { onSelectRestaurant(rest.id) },
                                            label = { Text(rest.name) }
                                        )
                                    }
                                }
                            }
                        }

                        activeRestaurant?.let { rest ->
                            item {
                                RestaurantHeroCard(
                                    restaurant = rest,
                                    isFavorite = favorites.contains(rest.id),
                                    reviewCount = reviews.size.takeIf { it > 0 } ?: rest.reviewCount.toInt(),
                                    onToggleFavorite = { onToggleFavorite(rest.id) },
                                    onOpenReview = onOpenReview
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                        }

                        when (menuState) {
                            is UiState.Loading -> item { LoadingStateBox("Loading menu...") }
                            is UiState.Error -> item { ErrorStateCard(menuState.message) }
                            is UiState.Success -> {
                                if (filteredDishes.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            icon = Icons.Default.Restaurant,
                                            title = "No matching dishes",
                                            description = "Try clearing the filter or add menu items in Owner Mode."
                                        )
                                    }
                                } else {
                                    items(filteredDishes, key = { it.id }) { dish ->
                                        DishCard(dish = dish, onAdd = { onCustomizeDish(dish) })
                                    }
                                }
                            }
                        }

                        if (reviews.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Guest Reviews (${reviews.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            items(reviews.take(3), key = { it.id }) { rev ->
                                Card(
                                    shape = MaterialTheme.shapes.small,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${rev.authorName} • ${rev.rating}/5 ★",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            StatusBadge(text = rev.aiSentimentTag)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(text = rev.comment, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (cartCount > 0) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth()
                    .clickable { onOpenCart() }
                    .testTag("customer_cart_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "$cartCount items • ${strings.checkout}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Text(
                        text = formatPkr(cartTotal),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun RestaurantHeroCard(
    restaurant: Restaurant,
    isFavorite: Boolean,
    reviewCount: Int,
    onToggleFavorite: () -> Unit,
    onOpenReview: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(165.dp)
            ) {
                Image(
                    painter = painterResource(id = drawableForKey(restaurant.coverKey)),
                    contentDescription = restaurant.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xBB101614))
                            )
                        )
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite restaurant",
                        tint = if (isFavorite) Color(0xFFF5C451) else Color.White
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = restaurant.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = "${restaurant.cuisine} • ${restaurant.openingHours}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        text = if (restaurant.openNow) "OPEN" else "CLOSED",
                        containerColor = if (restaurant.openNow) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (restaurant.openNow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                    )
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${restaurant.rating} ($reviewCount)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "• Del ${formatPkr(restaurant.deliveryFee)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenReview, modifier = Modifier.testTag("leave_review_button")) {
                    Text("Rate & Review")
                }
            }
        }
    }
}

@Composable
private fun DishCard(dish: MenuItem, onAdd: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = drawableForKey(dish.imageKey)),
                contentDescription = dish.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = dish.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (dish.featured) {
                        StatusBadge(
                            text = "Chef's Pick",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = dish.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatPkr(dish.price),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(
                        onClick = onAdd,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_dish_${dish.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }
    }
}

@Composable
private fun DishCustomizationDialog(
    dish: MenuItem,
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>) -> Unit
) {
    val sizeOptions = dish.sizes.ifEmpty { listOf("Regular") }
    var selectedSize by remember { mutableStateOf(sizeOptions.first()) }
    val selectedToppings = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dish.name, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(dish.description, style = MaterialTheme.typography.bodyMedium)
                Text("Select Size", style = MaterialTheme.typography.labelLarge)
                sizeOptions.forEach { size ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSize = size }
                    ) {
                        RadioButton(selected = selectedSize == size, onClick = { selectedSize = size })
                        Text(size, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (dish.toppings.isNotEmpty()) {
                    Text("Extra Toppings (+Rs. 120 each)", style = MaterialTheme.typography.labelLarge)
                    dish.toppings.forEach { topping ->
                        val checked = selectedToppings.contains(topping)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedToppings.remove(topping) else selectedToppings.add(topping)
                                }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedToppings.add(topping) else selectedToppings.remove(topping)
                                }
                            )
                            Text(topping, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedSize, selectedToppings.toList()) }) {
                Text("Add to Cart")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CheckoutDialog(
    strings: RfStrings,
    restaurant: Restaurant,
    cart: List<com.example.data.CartItem>,
    couponCode: String,
    addresses: List<DeliveryAddress>,
    onDismiss: () -> Unit,
    onUpdateQty: (Int, Int) -> Unit,
    onApplyCoupon: (String) -> Unit,
    onPlaceOrder: (OrderType, PaymentMethod, String, String) -> Unit
) {
    var orderType by remember { mutableStateOf(OrderType.DELIVERY) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.COD) }
    var couponInput by remember(couponCode) { mutableStateOf(couponCode) }
    var addressText by remember {
        mutableStateOf(
            addresses.firstOrNull()?.let { "${it.label}: ${it.street}, ${it.city}" }
                ?: "House 24, Gulberg III, Lahore"
        )
    }
    var notes by remember { mutableStateOf("") }

    val subtotal = cart.sumOf { it.lineTotal }
    val discount = when (couponCode) {
        "FLOW10" -> subtotal * 0.10
        "WELCOME200" -> minOf(200.0, subtotal)
        else -> 0.0
    }
    val taxable = (subtotal - discount).coerceAtLeast(0.0)
    val tax = taxable * (restaurant.taxRatePercent / 100.0)
    val service = taxable * (restaurant.serviceChargePercent / 100.0)
    val delivery = if (orderType == OrderType.DELIVERY) restaurant.deliveryFee else 0.0
    val total = taxable + tax + service + delivery

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.checkout} • ${restaurant.name}") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(cart.size) { idx ->
                    val item = cart[idx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.menuItem.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${item.selectedSize} ${if (item.selectedToppings.isNotEmpty()) "+ ${item.selectedToppings.joinToString()}" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onUpdateQty(idx, -1) }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease")
                            }
                            Text("${item.quantity}", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { onUpdateQty(idx, 1) }) {
                                Icon(Icons.Default.Add, contentDescription = "Increase")
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = orderType == OrderType.DELIVERY,
                            onClick = { orderType = OrderType.DELIVERY },
                            label = { Text("Delivery") }
                        )
                        FilterChip(
                            selected = orderType == OrderType.TAKEAWAY,
                            onClick = { orderType = OrderType.TAKEAWAY },
                            label = { Text("Takeaway") }
                        )
                    }
                }

                if (orderType == OrderType.DELIVERY) {
                    item {
                        OutlinedTextField(
                            value = addressText,
                            onValueChange = { addressText = it },
                            label = { Text("Delivery Address") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = couponInput,
                            onValueChange = { couponInput = it },
                            label = { Text("Coupon (FLOW10 / WELCOME200)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { onApplyCoupon(couponInput) }) {
                            Text("Apply")
                        }
                    }
                }

                item {
                    Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            PaymentMethod.COD,
                            PaymentMethod.CARD,
                            PaymentMethod.JAZZCASH,
                            PaymentMethod.EASYPAISA
                        ).forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method.label) }
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Kitchen / Rider Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PriceLine("Subtotal", formatPkr(subtotal))
                            if (discount > 0) PriceLine("Discount", "-${formatPkr(discount)}")
                            PriceLine("Tax (${restaurant.taxRatePercent.toInt()}%)", formatPkr(tax))
                            PriceLine("Service (${restaurant.serviceChargePercent.toInt()}%)", formatPkr(service))
                            if (delivery > 0) PriceLine("Delivery Fee", formatPkr(delivery))
                            PriceLine("Total", formatPkr(total), bold = true)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPlaceOrder(orderType, paymentMethod, addressText, notes) },
                enabled = cart.isNotEmpty(),
                modifier = Modifier.testTag("place_order_button")
            ) {
                Text("${strings.placeOrder} • ${formatPkr(total)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PriceLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMonoFamily)
        )
    }
}

@Composable
private fun ReviewWithAiDialog(
    restaurant: Restaurant,
    aiViewModel: AiAssistantViewModel,
    onDismiss: () -> Unit
) {
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    val status by aiViewModel.reviewSubmissionStatus.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = {
            aiViewModel.clearReviewStatus()
            onDismiss()
        },
        title = { Text("Rate ${restaurant.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "$star stars",
                                tint = if (star <= rating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Share your dining experience") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Gemini AI automatically tags review sentiment for the restaurant team.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                status?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { aiViewModel.submitReviewWithAiTag(restaurant.id, rating, comment) },
                enabled = comment.trim().length >= 2
            ) {
                Text("Submit Review")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                aiViewModel.clearReviewStatus()
                onDismiss()
            }) { Text("Close") }
        }
    )
}

@Composable
private fun CustomerOrdersContent(
    ordersState: UiState<List<OrderRecord>>,
    onCancelOrder: (String) -> Unit
) {
    when (ordersState) {
        is UiState.Loading -> LoadingStateBox("Syncing live order status...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateCard(ordersState.message) }
        is UiState.Success -> {
            if (ordersState.data.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "No Orders Yet",
                        description = "Browse a restaurant and place an order to track real-time kitchen updates here."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ordersState.data, key = { it.id }) { order ->
                        val statusEnum = OrderStatus.safeValueOf(order.status)
                        val progress = when (statusEnum) {
                            OrderStatus.PENDING -> 0.2f
                            OrderStatus.PREPARING -> 0.45f
                            OrderStatus.READY -> 0.7f
                            OrderStatus.OUT_FOR_DELIVERY -> 0.85f
                            OrderStatus.COMPLETED -> 1f
                            OrderStatus.CANCELLED -> 0f
                        }
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.orderNumber} • ${order.restaurantName}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    StatusBadge(text = order.status)
                                }
                                if (statusEnum != OrderStatus.CANCELLED) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                }
                                order.itemsSummary.forEach { line ->
                                    Text(text = "• $line", style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.paymentMethod} (${order.paymentStatus})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatPkr(order.totalAmount),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (statusEnum == OrderStatus.PENDING) {
                                    OutlinedButton(
                                        onClick = { onCancelOrder(order.id) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Cancel Order")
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

@Composable
private fun CustomerProfileContent(
    strings: RfStrings,
    userName: String,
    userEmail: String,
    addressesState: UiState<List<DeliveryAddress>>,
    darkTheme: Boolean,
    onAddAddress: (String, String, String, String) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleDark: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showAddAddress by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(userName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        userEmail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onToggleLanguage) {
                            Text(if (strings.languageCode == "en") "Switch to اردو" else "Switch to EN")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.darkModeLabel, style = MaterialTheme.typography.titleMedium)
                        Switch(checked = darkTheme, onCheckedChange = { onToggleDark() })
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Delivery Addresses", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddAddress = true }) { Text("+ Add") }
            }
        }

        when (addressesState) {
            is UiState.Loading -> item { LoadingStateBox("Loading addresses...") }
            is UiState.Error -> item { ErrorStateCard(addressesState.message) }
            is UiState.Success -> {
                if (addressesState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.LocationOn,
                            title = "No saved addresses",
                            description = "Add your Home or Office address for faster checkout."
                        )
                    }
                } else {
                    items(addressesState.data, key = { it.id }) { addr ->
                        Card(
                            shape = MaterialTheme.shapes.small,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(addr.label, style = MaterialTheme.typography.titleMedium)
                                    Text("${addr.street}, ${addr.city}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }

    if (showAddAddress) {
        var label by remember { mutableStateOf("Home") }
        var street by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("Lahore") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAddress = false },
            title = { Text("Add Delivery Address") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (Home/Work)") })
                    OutlinedTextField(value = street, onValueChange = { street = it }, label = { Text("Street Address") })
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Delivery Instructions") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddAddress(label, street, city, notes)
                        showAddAddress = false
                    },
                    enabled = street.trim().length >= 3 && city.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAddress = false }) { Text("Cancel") }
            }
        )
    }
}
