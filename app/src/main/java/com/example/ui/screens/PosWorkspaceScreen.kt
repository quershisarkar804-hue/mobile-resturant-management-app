package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.formatPkr
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.UiState
import com.example.data.WorkspaceMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.StatusBadge
import com.example.ui.state.MainViewModel
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun PosWorkspaceScreen(
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val ownedRestaurantsState by mainViewModel.ownedRestaurantsState.collectAsStateWithLifecycle()
    val selectedOwnerRestId by mainViewModel.selectedOwnerRestaurantId.collectAsStateWithLifecycle()
    val menuState by mainViewModel.ownerMenuState.collectAsStateWithLifecycle()
    val tablesState by mainViewModel.tablesState.collectAsStateWithLifecycle()
    val posCart by mainViewModel.posCart.collectAsStateWithLifecycle()
    val discountPercent by mainViewModel.posDiscountPercent.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var orderType by remember { mutableStateOf(OrderType.DINE_IN) }
    var tableNumber by remember { mutableStateOf("T-01") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var customerLabel by remember { mutableStateOf("Walk-in Guest") }
    var invoiceReceipt by remember { mutableStateOf<String?>(null) }

    val restaurants = (ownedRestaurantsState as? UiState.Success)?.data ?: emptyList()
    val restaurant = restaurants.firstOrNull { it.id == selectedOwnerRestId } ?: restaurants.firstOrNull()

    if (ownedRestaurantsState is UiState.Loading) {
        LoadingStateBox("Connecting POS terminal...")
        return
    }

    if (restaurant == null) {
        Box(modifier = modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStateCard(
                    icon = Icons.Default.PointOfSale,
                    title = "No Restaurant Assigned to POS",
                    description = "Launch or register your restaurant in Owner Mode first to open the POS register."
                )
                Button(
                    onClick = { mainViewModel.launchStarterRestaurant() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Quick-Launch Starter Bistro")
                }
                OutlinedButton(
                    onClick = { mainViewModel.setWorkspace(WorkspaceMode.OWNER) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Go to Owner Workspace")
                }
            }
        }
        return
    }

    val menuItems = (menuState as? UiState.Success)?.data?.filter { it.available } ?: emptyList()
    val tables = (tablesState as? UiState.Success)?.data ?: emptyList()
    val categories = remember(menuItems) { listOf("All") + menuItems.map { it.category }.distinct() }
    val filteredItems = remember(menuItems, searchQuery, selectedCategory) {
        menuItems.filter {
            (selectedCategory == "All" || it.category == selectedCategory) &&
                (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
        }
    }

    val subtotal = posCart.sumOf { it.lineTotal }
    val discountAmount = subtotal * (discountPercent / 100.0)
    val taxable = (subtotal - discountAmount).coerceAtLeast(0.0)
    val taxAmount = taxable * (restaurant.taxRatePercent / 100.0)
    val serviceCharge = if (orderType == OrderType.DINE_IN) taxable * (restaurant.serviceChargePercent / 100.0) else 0.0
    val deliveryFee = if (orderType == OrderType.DELIVERY) restaurant.deliveryFee else 0.0
    val finalTotal = taxable + taxAmount + serviceCharge + deliveryFee

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("POS Terminal • ${restaurant.name}", style = MaterialTheme.typography.titleLarge)
                    Text("Fast billing, split payments & invoices", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(text = "LIVE")
            }
        }

        // Order Type & Table Selector
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrderType.entries.forEach { type ->
                    FilterChip(
                        selected = orderType == type,
                        onClick = { orderType = type },
                        label = { Text(type.name.replace("_", " ")) }
                    )
                }
            }
        }

        if (orderType == OrderType.DINE_IN && tables.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tables.forEach { tbl ->
                        FilterChip(
                            selected = tableNumber == tbl.tableNumber,
                            onClick = { tableNumber = tbl.tableNumber },
                            label = { Text("Table ${tbl.tableNumber}") }
                        )
                    }
                }
            }
        }

        // Search & Categories
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search POS products...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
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

        // Quick-tap menu grid/list
        items(filteredItems, key = { it.id }) { item ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.medium)
                    .clickable {
                        mainViewModel.addToPosCart(
                            item = item,
                            size = item.sizes.firstOrNull() ?: "Regular",
                            toppings = emptyList()
                        )
                    }
                    .testTag("pos_product_${item.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = formatPkr(item.price),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Current Ticket / Bill Panel
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current POS Bill (${posCart.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleLarge)

                    if (posCart.isEmpty()) {
                        Text(
                            "Tap products above to add them to the bill.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        posCart.forEachIndexed { idx, line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(line.menuItem.name, style = MaterialTheme.typography.titleMedium)
                                    Text(formatPkr(line.lineTotal), style = MaterialTheme.typography.labelMedium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { mainViewModel.updatePosCartQuantity(idx, -1) }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                    }
                                    Text("${line.quantity}", style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { mainViewModel.updatePosCartQuantity(idx, 1) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase")
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        OutlinedTextField(
                            value = customerLabel,
                            onValueChange = { customerLabel = it },
                            label = { Text("Guest / Table Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("POS Discount", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.0, 5.0, 10.0, 15.0).forEach { pct ->
                                FilterChip(
                                    selected = discountPercent == pct,
                                    onClick = { mainViewModel.setPosDiscountPercent(pct) },
                                    label = { Text("${pct.toInt()}%") }
                                )
                            }
                        }

                        Text("Payment Tender", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                PaymentMethod.CASH,
                                PaymentMethod.CARD,
                                PaymentMethod.SPLIT,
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

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PosBillRow("Subtotal", formatPkr(subtotal))
                                if (discountAmount > 0) PosBillRow("Discount (${discountPercent.toInt()}%)", "-${formatPkr(discountAmount)}")
                                PosBillRow("Tax", formatPkr(taxAmount))
                                if (serviceCharge > 0) PosBillRow("Service", formatPkr(serviceCharge))
                                if (deliveryFee > 0) PosBillRow("Delivery", formatPkr(deliveryFee))
                                PosBillRow("TOTAL DUE", formatPkr(finalTotal), bold = true)
                            }
                        }

                        Button(
                            onClick = {
                                val snapshotItems = posCart.joinToString("\n") { "${it.toSummaryLine()} — ${formatPkr(it.lineTotal)}" }
                                mainViewModel.submitPosOrder(
                                    restaurant = restaurant,
                                    orderType = orderType,
                                    tableNumber = if (orderType == OrderType.DINE_IN) tableNumber else "",
                                    paymentMethod = paymentMethod,
                                    customerLabel = customerLabel,
                                    onInvoiceReady = { orderNum ->
                                        invoiceReceipt = """
                                            RESTAURANTFLOW TAX INVOICE
                                            Invoice #: $orderNum
                                            Store: ${restaurant.name}
                                            Type: ${orderType.name} ${if (orderType == OrderType.DINE_IN) "($tableNumber)" else ""}
                                            Payment: ${paymentMethod.label} (PAID)
                                            -----------------------------
                                            $snapshotItems
                                            -----------------------------
                                            Subtotal: ${formatPkr(subtotal)}
                                            Tax: ${formatPkr(taxAmount)}
                                            Total Paid: ${formatPkr(finalTotal)}
                                        """.trimIndent()
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("pos_charge_button")
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Charge & Generate Invoice • ${formatPkr(finalTotal)}")
                        }
                    }
                }
            }
        }
    }

    invoiceReceipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = { invoiceReceipt = null },
            title = { Text("Digital Invoice & Receipt") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = receipt,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                    )
                }
            },
            confirmButton = {
                Button(onClick = { invoiceReceipt = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun PosBillRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium
        )
        Text(
            value,
            style = (if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMonoFamily)
        )
    }
}
