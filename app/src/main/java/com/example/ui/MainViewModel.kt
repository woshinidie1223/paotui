package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.db.AppRepository
import com.example.db.OrderEntity
import com.example.db.ProductEntity
import com.example.network.RequestLevel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(private val repository: AppRepository) : ViewModel() {

    // --- Tab Selection State (0: 秒杀, 1: 跑腿, 2: 我的订单) ---
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    // --- Product level requests & active list ---
    val productsList: StateFlow<List<ProductEntity>> = repository.getProductsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _requestLevel = MutableStateFlow(RequestLevel.STANDARD)
    val requestLevel: StateFlow<RequestLevel> = _requestLevel.asStateFlow()

    private val _isRefreshingProducts = MutableStateFlow(false)
    val isRefreshingProducts: StateFlow<Boolean> = _isRefreshingProducts.asStateFlow()

    private val _productErrorMessage = MutableStateFlow<String?>(null)
    val productErrorMessage: StateFlow<String?> = _productErrorMessage.asStateFlow()

    // --- Dynamic timer tick flow (runs every second for countdowns!) ---
    private val _currentTimeSeconds = MutableStateFlow(System.currentTimeMillis())
    val currentTimeSeconds: StateFlow<Long> = _currentTimeSeconds.asStateFlow()

    private var countdownJob: Job? = null

    // --- Errands Booking Section State ---
    private val _errandType = MutableStateFlow("DELIVER") // "DELIVER", "BUY", "PICK_UP"
    val errandType: StateFlow<String> = _errandType.asStateFlow()

    private val _itemName = MutableStateFlow("")
    val itemName: StateFlow<String> = _itemName.asStateFlow()

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

    private val _fromAddress = MutableStateFlow("")
    val fromAddress: StateFlow<String> = _fromAddress.asStateFlow()

    private val _toAddress = MutableStateFlow("")
    val toAddress: StateFlow<String> = _toAddress.asStateFlow()

    private val _tipFee = MutableStateFlow(5.0) // slider value
    val tipFee: StateFlow<Double> = _tipFee.asStateFlow()

    private val _distance = MutableStateFlow(3.5) // distance slider value
    val distance: StateFlow<Double> = _distance.asStateFlow()

    private val _orderPlacementLoading = MutableStateFlow(false)
    val orderPlacementLoading: StateFlow<Boolean> = _orderPlacementLoading.asStateFlow()

    private val _orderPlacementResult = MutableStateFlow<String?>(null)
    val orderPlacementResult: StateFlow<String?> = _orderPlacementResult.asStateFlow()

    private val _orderPlacementError = MutableStateFlow<String?>(null)
    val orderPlacementError: StateFlow<String?> = _orderPlacementError.asStateFlow()

    // --- Order placement status state ---
    private val _userEmail = MutableStateFlow("")
    val userEmail: StateFlow<String> = _userEmail.asStateFlow()

    // Orders lists
    private val _ordersList = MutableStateFlow<List<OrderEntity>>(emptyList())
    val ordersList: StateFlow<List<OrderEntity>> = _ordersList.asStateFlow()

    private var ordersJob: Job? = null

    // Tracking / Detail screen order ID
    private val _trackingOrderId = MutableStateFlow<String?>(null)
    val trackingOrderId: StateFlow<String?> = _trackingOrderId.asStateFlow()

    val trackingOrder: StateFlow<OrderEntity?> = MutableStateFlow<OrderEntity?>(null).asStateFlow()

    // --- Seckill Rushing State (holds productId of currently rushing item to show spinner under state machine) ---
    private val _rushingProductIds = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val rushingProductIds: StateFlow<Map<String, Boolean>> = _rushingProductIds.asStateFlow()

    private val _seckillResultMessage = MutableStateFlow<String?>(null)
    val seckillResultMessage: StateFlow<String?> = _seckillResultMessage.asStateFlow()

    init {
        startHardwareClock()
        refreshProducts(RequestLevel.STANDARD)
    }

    fun selectTab(tab: Int) {
        _selectedTab.value = tab
        if (tab == 0) {
            // Hot section entry: automatically trigger URGENT request routing to grab immediate stock values!
            refreshProducts(RequestLevel.URGENT_SECKILL)
        }
    }

    fun setErrandType(type: String) {
        _errandType.value = type
        if (type == "DELIVER") {
            _fromAddress.value = "顺丰同城北京朝阳大屯营业点"
            _toAddress.value = ""
        } else if (type == "BUY") {
            _fromAddress.value = "就近便利店/商超 (骑手垫付)"
            _toAddress.value = ""
        } else {
            _fromAddress.value = "顺丰智能丰巢货柜 B号柜"
            _toAddress.value = ""
        }
    }

    fun updateItemName(value: String) { _itemName.value = value }
    fun updateNotes(value: String) { _notes.value = value }
    fun updateFromAddress(value: String) { _fromAddress.value = value }
    fun updateToAddress(value: String) { _toAddress.value = value }
    fun updateTipFee(value: Double) { _tipFee.value = value }
    fun updateDistance(value: Double) { _distance.value = value }

    fun setUserEmail(email: String) {
        _userEmail.value = email
        // Setup listener
        ordersJob?.cancel()
        ordersJob = viewModelScope.launch {
            repository.getOrdersFlow(email).collect { list ->
                _ordersList.value = list
            }
        }
    }

    fun selectTrackingOrder(orderId: String?) {
        _trackingOrderId.value = orderId
        // Update direct flow mapping
        if (orderId != null) {
            viewModelScope.launch {
                repository.getOrderByIdFlow(orderId).collect { order ->
                    (trackingOrder as MutableStateFlow).value = order
                }
            }
        } else {
            (trackingOrder as MutableStateFlow).value = null
        }
    }

    fun clearSeckillMessage() {
        _seckillResultMessage.value = null
    }

    fun clearOrderPlacementStatus() {
        _orderPlacementError.value = null
        _orderPlacementResult.value = null
    }

    /**
     * Start global second countdown clock tick
     */
    private fun startHardwareClock() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                _currentTimeSeconds.value = System.currentTimeMillis()
                delay(1000)
            }
        }
    }

    /**
     * Mobile Request Framework Classifications Dispatcher:
     * Dispatches network API retrieval conforming to Product-level Request Guidelines!
     */
    fun refreshProducts(level: RequestLevel) {
        viewModelScope.launch {
            _requestLevel.value = level
            _isRefreshingProducts.value = true
            _productErrorMessage.value = null

            val result = repository.refreshProducts(level)
            _isRefreshingProducts.value = false
            if (!result.success) {
                _productErrorMessage.value = result.message
            }
        }
    }

    /**
     * Action Machine: Executes Seckill rushing request logic
     */
    fun executeSeckillRush(productId: String) {
        val email = _userEmail.value
        if (email.isBlank()) {
            _seckillResultMessage.value = "请先进行邮箱验证登录！"
            return
        }

        viewModelScope.launch {
            // Update button isRushing state map
            val nextMap = _rushingProductIds.value.toMutableMap()
            nextMap[productId] = true
            _rushingProductIds.value = nextMap
            _seckillResultMessage.value = null

            // Urgent request priority dispatch
            val response = repository.rushSeckillProduct(productId, email)

            val finishedMap = _rushingProductIds.value.toMutableMap()
            finishedMap.remove(productId)
            _rushingProductIds.value = finishedMap

            _seckillResultMessage.value = response.message
            
            // Automatically switch to orders tab if success
            if (response.success && response.data != null) {
                delay(1200)
                _selectedTab.value = 2 // Move user straight to tracking list!
                clearSeckillMessage()
            }
        }
    }

    /**
     * Action Machine: Submits custom errands logistics requests
     */
    fun placeErrandOrder() {
        val email = _userEmail.value
        if (email.isBlank()) {
            _orderPlacementError.value = "请先进行邮箱验证登录！"
            return
        }

        if (_itemName.value.trim().isBlank()) {
            _orderPlacementError.value = "物品名称不能为空！"
            return
        }

        if (_fromAddress.value.trim().isBlank() || _toAddress.value.trim().isBlank()) {
            _orderPlacementError.value = "收发地址及明细均不为空！"
            return
        }

        viewModelScope.launch {
            _orderPlacementLoading.value = true
            _orderPlacementError.value = null
            _orderPlacementResult.value = null

            val response = repository.createErrandOrder(
                userEmail = email,
                type = _errandType.value,
                itemName = _itemName.value,
                notes = _notes.value,
                fromAddress = _fromAddress.value,
                toAddress = _toAddress.value,
                tip = _tipFee.value,
                distance = _distance.value
            )

            _orderPlacementLoading.value = false
            if (response.success && response.data != null) {
                _orderPlacementResult.value = response.message
                // Reset fields
                _itemName.value = ""
                _notes.value = ""
                _toAddress.value = ""
                
                delay(1200)
                _selectedTab.value = 2 // Transition to list
                clearOrderPlacementStatus()
            } else {
                _orderPlacementError.value = response.message
            }
        }
    }

    // Cost Calculator Logic
    fun calculateErrandCost(): Double {
        val baseRate = 12.0
        val distanceRate = _distance.value * 2.0
        val tips = _tipFee.value
        return baseRate + distanceRate + tips
    }

    override fun onCleared() {
        super.onCleared()
        countdownJob?.cancel()
        ordersJob?.cancel()
    }
}

class MainViewModelFactory(private val repository: AppRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
