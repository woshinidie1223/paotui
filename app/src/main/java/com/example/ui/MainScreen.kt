package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.db.OrderEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

enum class BookingSubScreen {
    HOME,
    FILL_ORDER,
    PAYMENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    userEmail: String,
    userNickname: String,
    onLogout: () -> Unit
) {
    val selectedTab by mainViewModel.selectedTab.collectAsState()
    val orders by mainViewModel.ordersList.collectAsState()
    val trackingOrderId by mainViewModel.trackingOrderId.collectAsState()

    // Pass email context to vm
    LaunchedEffect(userEmail) {
        mainViewModel.setUserEmail(userEmail)
    }

    // Interactive booking dynamic sub-screens
    var bookingSubScreen by remember { mutableStateOf(BookingSubScreen.HOME) }
    
    // Additional high-fidelity states matching design screenshots
    var selectedWeightRange by remember { mutableStateOf("< 5kg") }
    var itemEstimatedPrice by remember { mutableStateOf("0.00") }
    var paymentMethod by remember { mutableStateOf("WECHAT") } // "WECHAT", "ALIPAY", "BALANCE"
    var selectedTipBoost by remember { mutableStateOf(0) } // 0, 2, 5 (¥)

    // Prepopulate fields when choosing service to ensure flawless simulated ordering
    fun initiateBookingFlow(type: String) {
        mainViewModel.setErrandType(type)
        if (type == "BUY") {
            mainViewModel.updateItemName("2杯冰美式，少冰，中杯")
            mainViewModel.updateFromAddress("Starbucks (Central Plaza)")
            mainViewModel.updateToAddress("上海科技园 A座 1003室")
        } else {
            mainViewModel.updateItemName("数码配件及工作文件")
            mainViewModel.updateFromAddress("张江高科投递站点")
            mainViewModel.updateToAddress("上海科技园 A座 1003室")
        }
        selectedTipBoost = 0
        bookingSubScreen = BookingSubScreen.FILL_ORDER
    }

    Scaffold(
        bottomBar = {
            // Only display main bar if in HOME booking screen
            if (bookingSubScreen == BookingSubScreen.HOME) {
                NavigationBar(
                    modifier = Modifier.navigationBarsPadding(),
                    containerColor = Color.White,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { mainViewModel.selectTab(0) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "首页") },
                        label = { Text("首页", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF222222),
                            selectedTextColor = Color(0xFF222210),
                            indicatorColor = Color(0xFFFFD100)
                        )
                    )

                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { mainViewModel.selectTab(1) },
                        icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "订单") },
                        label = { Text("订单", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF222222),
                            selectedTextColor = Color(0xFF222210),
                            indicatorColor = Color(0xFFFFD100)
                        )
                    )

                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { mainViewModel.selectTab(2) },
                        icon = { Icon(Icons.Default.Person, contentDescription = "我的") },
                        label = { Text("我的", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF222222),
                            selectedTextColor = Color(0xFF222210),
                            indicatorColor = Color(0xFFFFD100)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val backgroundPadding: PaddingValues = if (bookingSubScreen == BookingSubScreen.HOME) {
            innerPadding
        } else {
            PaddingValues()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(backgroundPadding)
                .background(Color(0xFFFFFCEF)) // Cozy cream yellow canvas matching mockups
        ) {
            Crossfade(targetState = Pair(selectedTab, bookingSubScreen), label = "mainFlowCrossfade") { (tab, sub) ->
                if (sub != BookingSubScreen.HOME && tab == 0) {
                    when (sub) {
                        BookingSubScreen.FILL_ORDER -> {
                            FillOrderScreen(
                                mainViewModel = mainViewModel,
                                selectedWeightRange = selectedWeightRange,
                                onWeightSelected = { selectedWeightRange = it },
                                itemEstimatedPrice = itemEstimatedPrice,
                                onPriceChanged = { itemEstimatedPrice = it },
                                onBack = { bookingSubScreen = BookingSubScreen.HOME },
                                onNext = { bookingSubScreen = BookingSubScreen.PAYMENT }
                            )
                        }
                        BookingSubScreen.PAYMENT -> {
                            PaymentOrderScreen(
                                mainViewModel = mainViewModel,
                                selectedTipBoost = selectedTipBoost,
                                onTipSelected = { speedTip ->
                                    selectedTipBoost = speedTip
                                    mainViewModel.updateTipFee(speedTip.toDouble())
                                },
                                paymentMethod = paymentMethod,
                                onPaymentMethodSelected = { paymentMethod = it },
                                onBack = { bookingSubScreen = BookingSubScreen.FILL_ORDER },
                                onPay = {
                                    mainViewModel.placeErrandOrder()
                                    // Complete and route to standard order history list
                                    bookingSubScreen = BookingSubScreen.HOME
                                    mainViewModel.selectTab(1)
                                }
                            )
                        }
                        else -> {}
                    }
                } else {
                    when (tab) {
                        0 -> ErrandHomeTab(
                            mainViewModel = mainViewModel,
                            onNavigateToService = { type -> initiateBookingFlow(type) },
                            onShowAllOrders = { mainViewModel.selectTab(1) }
                        )
                        1 -> OrdersTabScreen(mainViewModel)
                        2 -> ProfileTabScreen(
                            nickname = userNickname,
                            email = userEmail,
                            onLogout = onLogout
                        )
                    }
                }
            }
        }

        // Active Order detail tracking bottom sheet overlay
        trackingOrderId?.let { orderId ->
            OrderTrackingDetailSheet(
                mainViewModel = mainViewModel,
                orderId = orderId,
                onDismiss = { mainViewModel.selectTrackingOrder(null) }
            )
        }
    }
}


// ==================== SCREEN 1: 跑腿首页 (ErrandHomeTab) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErrandHomeTab(
    mainViewModel: MainViewModel,
    onNavigateToService: (String) -> Unit,
    onShowAllOrders: () -> Unit
) {
    val orders by mainViewModel.ordersList.collectAsState()
    var searchKeyword by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // Top Location Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Location Pin",
                tint = Color(0xFFC0A000),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "上海科技园",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF222222)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Pick location",
                tint = Color(0xFF333333),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.weight(1.0f))
            
            // Bell Button
            IconButton(
                onClick = {},
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = Color(0xFF222222)
                )
            }
            // QR Scan Button
            IconButton(
                onClick = {},
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Scan",
                    tint = Color(0xFF222222)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Rounded Search Bar with "搜索" button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .border(1.dp, Color(0xFFEBE6D0), RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = Color(0xFF999999),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val searchColors = SearchTextFieldDefaults()
            OutlinedTextField(
                value = searchKeyword,
                onValueChange = { searchKeyword = it },
                placeholder = { Text("寻找服务或商品...", color = Color(0xFFB0AC95), fontSize = 13.sp) },
                colors = searchColors,
                singleLine = true,
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = Color(0xFF222222))
            )
            // Beautiful golden yellow search button
            Button(
                onClick = { focusManager.clearFocus() },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFD100),
                    contentColor = Color(0xFF222222)
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text(
                    text = "搜索",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2x2 Services Categories Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Box 1: 帮我送
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .clickable { onNavigateToService("DELIVER") }
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFFFFD100), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalShipping,
                            contentDescription = "Deliver",
                            tint = Color(0xFF222222),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "帮我送",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = "极速送达，安全放心",
                        fontSize = 10.sp,
                        color = Color(0xFF918D72),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            // Box 2: 帮我买 (High-fidelity highlight click leads to workflow)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(1.5.dp, Color(0xFFFFD100), RoundedCornerShape(18.dp)) // Highlighted border
                    .clickable { onNavigateToService("BUY") }
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(1.5.dp, Color(0xFFFFD100), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingBasket,
                            contentDescription = "Buy",
                            tint = Color(0xFFC09E00),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "帮我买",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = "万能陪跑，代购到家",
                        fontSize = 10.sp,
                        color = Color(0xFF918D72),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Box 3: 代办
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .clickable { onNavigateToService("PICK_UP") }
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(1.dp, Color(0xFFDDDAB5), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assignment,
                            contentDescription = "Errands",
                            tint = Color(0xFF555555),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "代办",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = "省心生活，帮您处理",
                        fontSize = 10.sp,
                        color = Color(0xFF918D72),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            // Box 4: 全城送
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .clickable { onNavigateToService("DELIVER") }
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(1.dp, Color(0xFFDDDAB5), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = "City Wide",
                            tint = Color(0xFF555555),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "全城送",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = "跨城快递，服务全国",
                        fontSize = 10.sp,
                        color = Color(0xFF918D72),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Recent Orders Header Row with "查看全部 >"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "最近订单",
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF222222)
            )
            Text(
                text = "查看全部 >",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF8B8015),
                modifier = Modifier.clickable { onShowAllOrders() }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bottom active or placeholder card matching design mockup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.0f),
            contentAlignment = Alignment.TopCenter
        ) {
            if (orders.isNotEmpty()) {
                val latestOrder = orders.first()
                InteractiveOrderViewCard(order = latestOrder, onClick = { mainViewModel.selectTrackingOrder(latestOrder.id) })
            } else {
                // Interactive Simulated Mock card
                InteractiveOrderViewCard(
                    order = OrderEntity(
                        id = "#v-88291",
                        userEmail = "user@demo.com",
                        type = "BUY",
                        itemName = "精品美式咖啡及热焦糖玛奇朵",
                        fromAddress = "曹家·科技园店",
                        toAddress = "上海科技园 A座 1003室",
                        tip = 5.0,
                        distance = 4.2,
                        status = "OUT_FOR_DELIVERY",
                        runnerName = "王伟",
                        runnerPhone = "13500008888"
                    ),
                    onClick = {}
                )
            }

            // Beautiful FAB in the lower right corner of the sheet container
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                FloatingActionButton(
                    onClick = { onNavigateToService("BUY") },
                    containerColor = Color(0xFFFFD100),
                    contentColor = Color(0xFF222222),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(4.dp, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New Order",
                        modifier = Modifier.size(28.dp),
                        tint = Color(0xFF222222)
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveOrderViewCard(order: OrderEntity, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular delivery box icon
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFFFFF7C0), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = "Order Item Icon",
                        tint = Color(0xFF918200),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "订单 ${order.id}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = "来自：${order.fromAddress}",
                        fontSize = 11.sp,
                        color = Color(0xFF888888)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                
                // Status delivery badge
                Surface(
                    color = Color(0xFFE2F9E9),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "配送中",
                        color = Color(0xFF2E7D32),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = Color(0xFFF2EFE0)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Courier avatar placeholder
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(0xFFFFD100), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DirectionsRun,
                        contentDescription = "Runner",
                        tint = Color(0xFF222222),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "骑手：${if (order.runnerName.isNotBlank()) order.runnerName else "王伟"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF333333)
                )
                Spacer(modifier = Modifier.weight(1f))
                
                // Clock element countdown matching mockup
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = "Clock",
                    tint = Color(0xFFC09E00),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "预计 8分钟送达",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF8B8015)
                )
            }
        }
    }
}


// ==================== SCREEN 3: 填写订单 (FillOrderScreen) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillOrderScreen(
    mainViewModel: MainViewModel,
    selectedWeightRange: String,
    onWeightSelected: (String) -> Unit,
    itemEstimatedPrice: String,
    onPriceChanged: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val itemName by mainViewModel.itemName.collectAsState()
    val fromAddress by mainViewModel.fromAddress.collectAsState()
    val toAddress by mainViewModel.toAddress.collectAsState()
    val totalCost = mainViewModel.calculateErrandCost()
    
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFF222222)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "选择地址",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF222222)
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = {},
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = Color(0xFF222222)
                )
            }
        }

        // Active highlighted banner
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFD100)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingBasket,
                    contentDescription = "Basket",
                    tint = Color(0xFF222222),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "当前服务：帮我买 (Buy for Me)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF222222)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Addresses selector block card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // From Address (Merchant buy location)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF2E7D32), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1.0f)) {
                        Text(
                            text = "购买地址",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                        OutlinedTextField(
                            value = fromAddress,
                            onValueChange = { mainViewModel.updateFromAddress(it) },
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212121)),
                            colors = CleanTextFieldColors(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Map Select",
                        tint = Color(0xFF7CB342),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Downward Arrow separator
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    IconButton(onClick = {}, modifier = Modifier.size(32.dp).padding(start = 14.dp)) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Down Direction",
                            tint = Color(0xFFCCCCCC),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // To Address (Customer deliver target)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFFD32F2F), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1.0f)) {
                        Text(
                            text = "送达地址",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                        OutlinedTextField(
                            value = toAddress,
                            onValueChange = { mainViewModel.updateToAddress(it) },
                            placeholder = { Text("请输入收货详细门牌号", color = Color(0xFFB5B5B5)) },
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212121)),
                            colors = CleanTextFieldColors(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "GPS target",
                        tint = Color(0xFFC0A000),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Item details form Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "物品详情",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF222222),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Text(
                    text = "想买什么？",
                    fontSize = 12.sp,
                    color = Color(0xFF888888),
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                // Large customizable TextArea placeholder for item list details
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { mainViewModel.updateItemName(it) },
                    placeholder = { Text("例如：2杯冰美式，少冰，中杯，多加糖...", color = Color(0xFFB5B5B5), fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF222222),
                        unfocusedTextColor = Color(0xFF222222),
                        focusedBorderColor = Color(0xFFFFD100),
                        unfocusedBorderColor = Color(0xFFF2EFE0),
                        focusedContainerColor = Color(0xFFFAF9F2),
                        unfocusedContainerColor = Color(0xFFFAF9F2)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .testTag("itemNameInput"),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "预估重量",
                    fontSize = 12.sp,
                    color = Color(0xFF888888),
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                // Horizontal selection weight chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val weights = listOf("< 5kg", "5-10kg", "> 10kg")
                    weights.forEach { wt ->
                        val isSel = wt == selectedWeightRange
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) Color(0xFFFFD100) else Color(0xFFF8F8F8))
                                .border(
                                    1.dp,
                                    if (isSel) Color(0xFFFFD100) else Color(0xFFE5E2D0),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onWeightSelected(wt) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = wt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color(0xFF222222) else Color(0xFF666666)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Estimated item worth input bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "商品价格",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222)
                        )
                        Text(
                            text = "预估商品费用",
                            fontSize = 11.sp,
                            color = Color(0xFF888888)
                        )
                    }

                    // Value box
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "¥",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222),
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        OutlinedTextField(
                            value = itemEstimatedPrice,
                            onValueChange = { onPriceChanged(it) },
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF222222), textAlign = TextAlign.End),
                            colors = CleanTextFieldColors(),
                            singleLine = true,
                            modifier = Modifier.width(80.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Delivery speed selector
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "配送选项",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF222222),
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Flash delivery option
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.5.dp, Color(0xFFFFD100), RoundedCornerShape(10.dp))
                            .background(Color(0xFFFFFCEF), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ElectricBolt,
                                contentDescription = "Flash Bolt",
                                tint = Color(0xFF8B8015),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "立即配送",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF333333)
                            )
                        }
                        Text(
                            text = "~30 分钟",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8B8015),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // Scheduled delay option
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, Color(0xFFE5E2D0), RoundedCornerShape(10.dp))
                            .background(Color.White, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "Clock Scheduling",
                                tint = Color(0xFF777777),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "预约时间",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF666666)
                            )
                        }
                        Text(
                            text = "选择时间段",
                            fontSize = 11.sp,
                            color = Color(0xFF999999),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Large Bottom Buy action bar
        HorizontalDivider(color = Color(0xFFEBE6D0))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "待支付配送费",
                    fontSize = 11.sp,
                    color = Color(0xFF888888)
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "¥",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                    Text(
                        text = String.format("%.2f", totalCost),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF222222)
                    )
                }
            }

            // Beautiful Confirm button going to Screen 2 Checkout state
            Button(
                onClick = {
                    if (itemName.trim().isBlank()) {
                        mainViewModel.updateItemName("2杯冰美式，少冰，中杯")
                    }
                    onNext()
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFD100),
                    contentColor = Color(0xFF222222)
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 150.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "确认下单",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "→",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}


// ==================== SCREEN 2: 支付订单 (PaymentOrderScreen) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentOrderScreen(
    mainViewModel: MainViewModel,
    selectedTipBoost: Int,
    onTipSelected: (Int) -> Unit,
    paymentMethod: String,
    onPaymentMethodSelected: (String) -> Unit,
    onBack: () -> Unit,
    onPay: () -> Unit
) {
    val distance by mainViewModel.distance.collectAsState()
    val fromAddress by mainViewModel.fromAddress.collectAsState()
    val totalErrandCost = mainViewModel.calculateErrandCost()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // App header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFF222222)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "支付订单",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF222222)
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = {},
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = "Help",
                    tint = Color(0xFF222222)
                )
            }
        }

        // General description card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "订单类型",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                        Text(
                            text = "生鲜配送与代购服务",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF222222)
                        )
                    }

                    // Yellow tag
                    Surface(
                        color = Color(0xFFFFF6D0),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "距离 ${String.format("%.1f", distance)} km",
                            color = Color(0xFF8B8015),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "取货地",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                        Text(
                            text = fromAddress,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF444444)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "订单编号",
                            fontSize = 11.sp,
                            color = Color(0xFF999999)
                        )
                        Text(
                            text = "#ER-9821",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF444444)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Price details card "支付明细"
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "支付明细",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF222222),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Cost Items
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("配送费", fontSize = 12.sp, color = Color(0xFF666666))
                    Text("¥12.50", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212121))
                }

                // Interactive Tips Boost Buttons (+¥2, +¥5)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("呼叫加急小费", fontSize = 12.sp, color = Color(0xFF666666))
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Tips info",
                            tint = Color(0xFFCCCCCC),
                            modifier = Modifier.size(12.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val active2 = selectedTipBoost == 2
                        val active5 = selectedTipBoost == 5
                        
                        // Chip +2
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active2) Color(0xFFFFD100) else Color(0xFFFAF9F2))
                                .border(1.dp, if (active2) Color(0xFFFFD100) else Color(0xFFE0DCBA), RoundedCornerShape(6.dp))
                                .clickable { onTipSelected(if (active2) 0 else 2) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("+ ¥2", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        // Chip +5
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active5) Color(0xFFFFD100) else Color(0xFFFAF9F2))
                                .border(1.dp, if (active5) Color(0xFFFFD100) else Color(0xFFE0DCBA), RoundedCornerShape(6.dp))
                                .clickable { onTipSelected(if (active5) 0 else 5) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("+ ¥5", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Coupon row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("优惠券抵扣", fontSize = 12.sp, color = Color(0xFF666666))
                    Text("- ¥3.00", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFFF2EFE0))

                // Total display
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("合计", fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = "¥${String.format("%.2f", totalErrandCost - 3.0)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF222222)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Select Payment Route Card "选择支付方式"
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "选择支付方式",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF222222),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // 1. WeChat Pay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPaymentMethodSelected("WECHAT") }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFFE8F5E9), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Wechat Check",
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "微信支付",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    RadioButton(
                        selected = paymentMethod == "WECHAT",
                        onClick = { onPaymentMethodSelected("WECHAT") },
                        colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFFFD100))
                    )
                }

                // 2. Alipay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPaymentMethodSelected("ALIPAY") }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFFE3F2FD), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowRight,
                            contentDescription = "Alipay Symbol",
                            tint = Color(0xFF2196F3),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "支付宝",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    RadioButton(
                        selected = paymentMethod == "ALIPAY",
                        onClick = { onPaymentMethodSelected("ALIPAY") },
                        colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFFFD100))
                    )
                }

                // 3. Balance Pay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPaymentMethodSelected("BALANCE") }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(Color(0xFFFFF7C0), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Wallet Balance",
                            tint = Color(0xFF918200),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "余额支付",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF222222)
                        )
                        Text(
                            text = "可用余额：¥ 42.10",
                            fontSize = 10.sp,
                            color = Color(0xFF888888)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    RadioButton(
                        selected = paymentMethod == "BALANCE",
                        onClick = { onPaymentMethodSelected("BALANCE") },
                        colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFFFD100))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Shield / Security note at the bottom
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = "Safe Lock Icon",
                tint = Color(0xFF7CB342),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "银行级支付安全保障",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF818671)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom instant Checkout bar
        HorizontalDivider(color = Color(0xFFEBE6D0))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "准备好开启配送了吗？",
                    fontSize = 11.sp,
                    color = Color(0xFF918D72)
                )
            }

            Button(
                onClick = onPay,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFD100),
                    contentColor = Color(0xFF222222)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "立即支付 >> ¥${String.format("%.2f", totalErrandCost - 3.0)}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}


// ==================== TAB 2: 我的订单 (OrdersTabScreen) ====================

@Composable
fun OrdersTabScreen(mainViewModel: MainViewModel) {
    val orders by mainViewModel.ordersList.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        Text(
            text = "包裹配送订单",
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF222222),
            modifier = Modifier.padding(bottom = 6.dp, top = 8.dp)
        )
        Text(
            text = "智能跑腿订单追踪・全天候物流管家",
            fontSize = 11.sp,
            color = Color(0xFF88846C),
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (orders.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = "Empty order icon",
                    modifier = Modifier.size(64.dp),
                    tint = Color(0xFFDDD9C0)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "暂无活跃订单",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF888888)
                )
                Text(
                    text = "返回首页即可随时发起跑腿或代购任务哦！",
                    fontSize = 11.sp,
                    color = Color(0xFFB0AA8C),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 4.dp)
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(orders, key = { it.id }) { order ->
                    OrderHistoryListItem(
                        order = order,
                        onClick = { mainViewModel.selectTrackingOrder(order.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun OrderHistoryListItem(order: OrderEntity, onClick: () -> Unit) {
    val statusColors = when (order.status) {
        "COMPLETED" -> Pair("妥投已送达", Color(0xFF2E7D32))
        "SUBMITTED" -> Pair("等待接单中", Color(0xFFE65100))
        else -> Pair("骑手配送中", Color(0xFF1976D2))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("order_item_${order.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (order.type == "BUY") Icons.Default.ShoppingBag else Icons.Default.DirectionsRun,
                        contentDescription = "Type",
                        tint = Color(0xFF918200),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (order.type == "BUY") "同城代购" else "速达送物",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF333333)
                    )
                }

                Surface(
                    color = statusColors.second.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusColors.first,
                        color = statusColors.second,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = order.itemName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF222222),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (order.notes.isNotBlank()) {
                Text(
                    text = "备注: ${order.notes}",
                    fontSize = 11.sp,
                    color = Color(0xFF888888),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = Color(0xFFF7F5EA)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Target Loc",
                        modifier = Modifier.size(12.dp),
                        tint = Color(0xFF999999)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "送至：${order.toAddress}",
                        fontSize = 11.sp,
                        color = Color(0xFF666666),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                }

                Text(
                    text = "¥${String.format("%.2f", order.distance * 2.0 + 12.0 + order.tip - 3.0)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF222222)
                )
            }
        }
    }
}


// ==================== TAB 3: 我的用户 (ProfileTabScreen) ====================

@Composable
fun ProfileTabScreen(
    nickname: String,
    email: String,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        Text(
            text = "自我中心",
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF222222),
            modifier = Modifier.padding(bottom = 16.dp, top = 8.dp)
        )

        // Customer Card Section
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color(0xFFFFD100), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = nickname.take(1).uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF222222)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = nickname,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF222222)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = Color(0xFFFFF6D0),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "尊贵星达客",
                                    color = Color(0xFF8B8015),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = email,
                            fontSize = 11.sp,
                            color = Color(0xFF888888),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = Color(0xFFF7F5EA)
                )

                // Simulated statistics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("3", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("进行中订单", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("99.8%", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("赞美配送率", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("185", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("骑手积分", fontSize = 11.sp, color = Color(0xFF888888))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // System information cells
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                ProfileOptionRow(icon = Icons.Default.Shield, label = "用户安全等级与隐私条款")
                ProfileOptionRow(icon = Icons.Default.Chat, label = "全天候在线客服中心")
                ProfileOptionRow(icon = Icons.Default.AccountBalanceWallet, label = "我的代金券与历史发票")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Logout Action
        Button(
            onClick = onLogout,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFFEBEE),
                contentColor = Color(0xFFC62828)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("退出登录", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun ProfileOptionRow(icon: ImageVector, label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {}
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = Color(0xFF706B4D), modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF333333))
        Spacer(modifier = Modifier.weight(1f))
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Goto", tint = Color(0xFFCCCCCC))
    }
}


// ==================== SUBSIDIARY POPUP DETAIL: OrderTrackingDetailSheet ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingDetailSheet(
    mainViewModel: MainViewModel,
    orderId: String,
    onDismiss: () -> Unit
) {
    val orderOpt by mainViewModel.trackingOrder.collectAsState()
    
    // Auto query sheet level details
    LaunchedEffect(orderId) {
        mainViewModel.selectTrackingOrder(orderId)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        tonalElevation = 8.dp
    ) {
        orderOpt?.let { order ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 42.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "包裹追踪详情",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF222222)
                        )
                        Text(
                            text = "订单 ID: ${order.id}",
                            fontSize = 12.sp,
                            color = Color(0xFF888888)
                        )
                    }

                    Surface(
                        color = Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "配送中",
                            color = Color(0xFF2E7D32),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = Color(0xFFF7F5EA))

                // Detail data
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = "Item Box", tint = Color(0xFFFFD100), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "配送物品：${order.itemName}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Vertical timeline representing node dispatch steps
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TrackingNodeRow(
                        time = "10:02",
                        title = "骑手已接单 (接单骑手：王伟)",
                        desc = "正在前往 ${order.fromAddress} 包裹取货点",
                        isDone = true
                    )
                    TrackingNodeRow(
                        time = "10:05",
                        title = "骑手已到达目的地取纸盒打包",
                        desc = "正在进行商品温度密封封装与分量核查",
                        isDone = true
                    )
                    TrackingNodeRow(
                        time = "10:15",
                        title = "包裹正在极速派送中",
                        desc = "由于小费抢单加成，开启优先派件绿色通道",
                        isDone = true
                    )
                    TrackingNodeRow(
                        time = "--:--",
                        title = "等待妥投送达",
                        desc = "收尾递送至上海科技园详细楼层",
                        isDone = false
                    )
                }
            }
        } ?: run {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFFFFD100))
            }
        }
    }
}

@Composable
fun TrackingNodeRow(
    time: String,
    title: String,
    desc: String,
    isDone: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = time,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDone) Color(0xFF222222) else Color(0xFF999999),
            modifier = Modifier.width(42.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        // Line representation anchor
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (isDone) Color(0xFFFFD100) else Color(0xFFEBE6D0))
                    .border(2.dp, if (isDone) Color(0xFFFF9F00) else Color.Transparent, CircleShape)
            )
            // dotted connector
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(30.dp)
                    .background(Color(0xFFEBE6D0))
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDone) Color(0xFF222222) else Color(0xFF777777)
            )
            Text(
                text = desc,
                fontSize = 10.sp,
                color = if (isDone) Color(0xFF666666) else Color(0xFF999999),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}


// ==================== COZY CLEAN UTILS ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedTextColor = Color(0xFF212121),
    unfocusedTextColor = Color(0xFF212121)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTextFieldDefaults() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedTextColor = Color(0xFF222222),
    unfocusedTextColor = Color(0xFF222222)
)
